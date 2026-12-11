package com.xaarlox.task21_microgrid_animated_dashboard.ui

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xaarlox.task21_microgrid_animated_dashboard.data.MotionSensorRepository
import com.xaarlox.task21_microgrid_animated_dashboard.domain.ClockState
import com.xaarlox.task21_microgrid_animated_dashboard.domain.ControlState
import com.xaarlox.task21_microgrid_animated_dashboard.domain.DashboardEngine
import com.xaarlox.task21_microgrid_animated_dashboard.domain.DashboardSettings
import com.xaarlox.task21_microgrid_animated_dashboard.domain.DashboardSnapshot
import com.xaarlox.task21_microgrid_animated_dashboard.domain.MotionSensor
import com.xaarlox.task21_microgrid_animated_dashboard.domain.ScaleMode
import com.xaarlox.task21_microgrid_animated_dashboard.domain.SensorFrame
import com.xaarlox.task21_microgrid_animated_dashboard.domain.SimSpeed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Connects three independent "reactive" sources into one StateFlow of the dashboard:
 *  1) motion sensors (≈30 frames per second after `sample`);
 *  2) the simulated clock (ticks every 100 ms);
 *  3) user input: settings, manual panel angles, time slider.
 *
 * All sources are cold and started by `stateIn(WhileSubscribed)`: when the screen is stopped,
 * collectAsStateWithLifecycle unsubscribes and after 5 s the sensors and the clock stop too
 */
@OptIn(FlowPreview::class)
class DashboardViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = MotionSensorRepository(application)

    val availableSensors: Set<MotionSensor> =
        MotionSensor.entries.filter { repository.isAvailable(it) }.toSet()

    /** Without an accelerometer (most emulators have one, but not all) only manual mode makes sense */
    val canUseSensors: Boolean = MotionSensor.ACCELEROMETER in availableSensors

    private val engine = DashboardEngine()
    private val clock = MutableStateFlow(ClockState())
    private val settings = MutableStateFlow(DashboardSettings())
    private val control = MutableStateFlow(ControlState(manualMode = !canUseSensors))
    private var frameSeq = 0L

    private val sensorFrames: Flow<SensorFrame> = combine(
        repository.vectors(MotionSensor.ACCELEROMETER).onStart { emit(null) },
        repository.vectors(MotionSensor.GYROSCOPE).onStart { emit(null) },
        repository.vectors(MotionSensor.MAGNETOMETER).onStart { emit(null) }
    ) { accel, gyro, mag -> SensorFrame(accel, gyro, mag, ++frameSeq) }
        // Sensors deliver up to 50–200 Hz; 30 FPS is enough for smooth animation
        .sample(FRAME_MS)
        .onStart { emit(SensorFrame()) }

    /** Clock values; while somebody collects this flow, an internal loop advances the time */
    private val ticking: Flow<ClockState> = channelFlow {
        launch {
            var last = SystemClock.elapsedRealtimeNanos()
            while (isActive) {
                delay(TICK_MS)
                val now = SystemClock.elapsedRealtimeNanos()
                val dtSeconds = (now - last) / 1e9
                last = now
                clock.update { it.advanced(dtSeconds) }
            }
        }
        clock.collect { send(it) }
    }

    val uiState: StateFlow<DashboardSnapshot> =
        combine(sensorFrames, ticking, settings, control) { frame, clockState, s, c ->
            engine.update(frame, clockState, s, c)
        }
            // The engine holds mutable state, but is used by this single collector only
            .flowOn(Dispatchers.Default)
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                DashboardSnapshot(control = control.value)
            )

    // Clock

    fun togglePlay() = clock.update { it.copy(autoplay = !it.autoplay) }

    fun setSpeed(speed: SimSpeed) = clock.update { it.copy(speed = speed) }

    /** Slider jump: flagged as "scrubbed" so the battery is not charged for skipped hours */
    fun setHour(hour: Double) =
        clock.update { it.copy(hour = hour.coerceIn(0.0, 23.99), scrubbed = true) }

    fun setDayOfYear(day: Int) =
        clock.update { it.copy(dayOfYear = day.coerceIn(1, 365), scrubbed = true) }

    // Panel control

    fun setManualMode(enabled: Boolean) {
        control.update { it.copy(manualMode = enabled || !canUseSensors) }
    }

    fun setManualAngles(tiltDeg: Double, azimuthDeg: Double) {
        control.update {
            it.copy(manualTiltDeg = tiltDeg.coerceIn(0.0, 90.0), manualAzimuthDeg = azimuthDeg)
        }
    }

    /** "Take the current phone position" — copies sensor angles into manual mode */
    fun freezeCurrentOrientation() {
        val panel = uiState.value.panel
        control.update {
            it.copy(
                manualMode = true,
                manualTiltDeg = panel.tiltDeg,
                manualAzimuthDeg = panel.azimuthDeg
            )
        }
    }

    // Component settings

    fun updateSettings(transform: (DashboardSettings) -> DashboardSettings) =
        settings.update(transform)

    /** Pinch gesture on a chart: multiplies the fixed scale and switches the chart to FIXED mode */
    fun zoomCharts(zoom: Float) {
        if (zoom <= 0f || zoom == 1f) return
        settings.update { s ->
            val current = uiState.value
            val accelBase =
                if (s.scaleMode == ScaleMode.AUTO) current.autoAccelScale() else s.accelScale
            val gyroBase =
                if (s.scaleMode == ScaleMode.AUTO) current.autoGyroScale() else s.gyroScale
            s.copy(
                scaleMode = ScaleMode.FIXED,
                accelScale = (accelBase / zoom).coerceIn(
                    DashboardSettings.MIN_ACCEL_SCALE, DashboardSettings.MAX_ACCEL_SCALE
                ),
                gyroScale = (gyroBase / zoom).coerceIn(
                    DashboardSettings.MIN_GYRO_SCALE, DashboardSettings.MAX_GYRO_SCALE
                )
            )
        }
    }

    fun resetSettings() = settings.update { DashboardSettings() }

    companion object {
        const val FRAME_MS = 33L
        const val TICK_MS = 100L
    }
}