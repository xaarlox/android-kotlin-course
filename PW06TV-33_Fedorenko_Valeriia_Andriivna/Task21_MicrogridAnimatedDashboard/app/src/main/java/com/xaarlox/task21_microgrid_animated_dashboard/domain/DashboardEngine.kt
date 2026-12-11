package com.xaarlox.task21_microgrid_animated_dashboard.domain

/** Latest raw sensor readings (device frame). [seq] grows with every new frame */
data class SensorFrame(
    val accel: Vec3? = null,
    val gyro: Vec3? = null,
    val mag: Vec3? = null,
    val seq: Long = 0
)

/** Manual control of the virtual panel (used when sensors are absent or the user prefers it) */
data class ControlState(
    val manualMode: Boolean = false,
    val manualTiltDeg: Double = 35.0,
    val manualAzimuthDeg: Double = 180.0
)

/**
 * Simulated clock.
 * @property scrubbed true right after the user dragged the time slider:
 * such a jump must not be integrated into the battery state of charge
 */
data class ClockState(
    val hour: Double = 10.0,
    val dayOfYear: Int = 172,
    val autoplay: Boolean = true,
    val speed: SimSpeed = SimSpeed.FASTER,
    val scrubbed: Boolean = false
) {
    fun advanced(realSeconds: Double): ClockState {
        if (!autoplay || realSeconds <= 0.0) return copy(scrubbed = false)
        val next = (hour + realSeconds * speed.factor / 3600.0) % 24.0
        return copy(hour = if (next < 0) next + 24.0 else next, scrubbed = false)
    }
}

/** Everything the dashboard draws, computed in one place */
data class DashboardSnapshot(
    val clock: ClockState = ClockState(),
    val sun: SunPosition = SunPosition(0.0, 180.0),
    val panel: PanelOrientation = PanelOrientation.DEFAULT,
    val irradiance: PlaneIrradiance = PlaneIrradiance(0.0, 0.0, 90.0),
    val pvKw: Double = 0.0,
    val trackerKw: Double = 0.0,
    val alignmentPercent: Double = 0.0,
    val weather: Weather = Weather(),
    val flows: EnergyFlows = EnergyFlows(),
    val accel: Vec3? = null,
    val gyro: Vec3? = null,
    val accelHistory: List<Vec3> = emptyList(),
    val gyroHistory: List<Vec3> = emptyList(),
    val settings: DashboardSettings = DashboardSettings(),
    val control: ControlState = ControlState()
)

/**
 * Multi-level reactive chain of the dashboard:
 * sensors → panel orientation → angle of incidence → PV power → energy balance → BESS / grid.
 *
 * Pure Kotlin and fully deterministic for a given [WeatherModel], so it is covered by unit tests;
 * the ViewModel only feeds it with flows
 */
class DashboardEngine(
    private val config: MicrogridConfig = MicrogridConfig(),
    private val weatherModel: WeatherModel = WeatherModel(),
    initialSoc: Double = 60.0,
    historySize: Int = HISTORY_SIZE
) {
    private var soc = initialSoc
    private var weather = Weather()
    private var lastHour: Double? = null
    private var lastSeq = -1L

    private var accel: Vec3? = null
    private var gyro: Vec3? = null
    private var mag: Vec3? = null
    private val accelHistory = TrendBuffer<Vec3>(historySize)
    private val gyroHistory = TrendBuffer<Vec3>(historySize)

    fun update(
        frame: SensorFrame,
        clock: ClockState,
        settings: DashboardSettings,
        control: ControlState
    ): DashboardSnapshot {
        // 1. Sensor filtering (only when a new frame arrived)
        if (frame.seq != lastSeq) {
            lastSeq = frame.seq
            accel = frame.accel?.takeIf { it.isFinite() }?.lowPass(accel, settings.smoothing)
            gyro = frame.gyro?.takeIf { it.isFinite() }?.lowPass(gyro, settings.smoothing)
            mag = frame.mag?.takeIf { it.isFinite() }?.lowPass(mag, settings.smoothing)
            accel?.let(accelHistory::add)
            gyro?.let(gyroHistory::add)
        }

        // 2. Simulated time step (a slider jump is not a real time step)
        val dtHours = simulatedStep(clock)
        weather = weatherModel.advance(weather, dtHours)

        // 3. Panel orientation
        val panel = orientation(control)

        // 4. Sun and PV generation
        val sun = SolarGeometry.position(config.latitudeDeg, clock.dayOfYear, clock.hour)
        val irradiance = PvModel.planeIrradiance(sun, panel, weather.cloudFactor)
        val pv = PvModel.powerKw(config.pvRatedKw, irradiance)
        val tracker = PvModel.trackerPowerKw(config.pvRatedKw, sun, weather.cloudFactor)

        // 5. Microgrid balance
        val wind = WindTurbine.powerKw(config.windRatedKw, weather.windSpeedMs)
        val load = config.baseLoadKw * LoadProfile.factor(clock.hour)
        val flows = EnergyBalance.dispatch(pv, wind, load, soc, config, dtHours)
        soc = flows.socPercent

        return DashboardSnapshot(
            clock = clock,
            sun = sun,
            panel = panel,
            irradiance = irradiance,
            pvKw = pv,
            trackerKw = tracker,
            alignmentPercent = PvModel.alignmentPercent(pv, tracker),
            weather = weather,
            flows = flows,
            accel = accel,
            gyro = gyro,
            accelHistory = accelHistory.snapshot(),
            gyroHistory = gyroHistory.snapshot(),
            settings = settings,
            control = control
        )
    }

    private fun orientation(control: ControlState): PanelOrientation {
        val manual = PanelOrientation.fromAngles(
            control.manualTiltDeg, control.manualAzimuthDeg, OrientationSource.MANUAL
        )
        if (control.manualMode) return manual
        val gravity = accel ?: return manual
        return OrientationMath.fromSensors(gravity, mag) ?: manual
    }

    private fun simulatedStep(clock: ClockState): Double {
        val previous = lastHour
        lastHour = clock.hour
        if (previous == null || clock.scrubbed) return 0.0
        val diff = (clock.hour - previous + 24.0) % 24.0
        // Larger jumps can only come from user actions — ignore them
        return if (diff > MAX_STEP_HOURS) 0.0 else diff
    }

    companion object {
        const val HISTORY_SIZE = 120
        const val MAX_STEP_HOURS = 1.0
    }
}