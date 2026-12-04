package com.xaarlox.task20_microgrid_sensor_widgets.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xaarlox.task20_microgrid_sensor_widgets.data.MotionSensorRepository
import com.xaarlox.task20_microgrid_sensor_widgets.domain.MotionSensor
import com.xaarlox.task20_microgrid_sensor_widgets.domain.Orientation
import com.xaarlox.task20_microgrid_sensor_widgets.domain.Vec3
import com.xaarlox.task20_microgrid_sensor_widgets.domain.WidgetSettings
import com.xaarlox.task20_microgrid_sensor_widgets.domain.WidgetStyle
import com.xaarlox.task20_microgrid_sensor_widgets.domain.lowPass
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Processed sensor data (after filtering) + derived orientation values */
data class SensorData(
    val accel: Vec3? = null,
    val gyro: Vec3? = null,
    val mag: Vec3? = null,
    val tiltDeg: Float? = null,
    val azimuthDeg: Float? = null,
    val orientationIndex: Float? = null,
    val accelHistory: List<Vec3> = emptyList(),
    val gyroHistory: List<Vec3> = emptyList()
)

data class SensorWidgetsUiState(
    val data: SensorData = SensorData(),
    val settings: WidgetSettings = WidgetSettings(),
    val available: Set<MotionSensor> = emptySet(),
    val paused: Boolean = false
)

/**
 * Collects accelerometer, gyroscope and magnetometer, filters them and exposes one StateFlow.
 * The custom components only draw this state — they do not know where the numbers come from,
 * so they can be reused with any data source (and shown in @Preview with fixed values)
 */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class SensorWidgetsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = MotionSensorRepository(application)
    private val available = MotionSensor.entries.filter { repository.isAvailable(it) }.toSet()

    private val settings = MutableStateFlow(WidgetSettings())
    private val paused = MutableStateFlow(false)
    private val foreground = MutableStateFlow(false)
    private val data = MutableStateFlow(SensorData())

    /** Gyroscope zero offset (drift), set by the "calibrate" button */
    private var gyroBias = Vec3.ZERO
    private var lastRawGyro: Vec3? = null

    init {
        viewModelScope.launch {
            combine(paused, foreground) { isPaused, isVisible -> !isPaused && isVisible }
                .distinctUntilChanged()
                .flatMapLatest { active ->
                    if (!active) emptyFlow<Triple<Vec3?, Vec3?, Vec3?>>()
                    else combine(
                        repository.vectors(MotionSensor.ACCELEROMETER).onStart { emit(null) },
                        repository.vectors(MotionSensor.GYROSCOPE).onStart { emit(null) },
                        repository.vectors(MotionSensor.MAGNETOMETER).onStart { emit(null) }
                    ) { a, g, m -> Triple(a, g, m) }
                }
                // ~30 frames per second is enough for smooth animations
                .sample(FRAME_MS)
                .collect { (a, g, m) -> onFrame(a, g, m) }
        }
    }

    val uiState: StateFlow<SensorWidgetsUiState> = combine(data, settings, paused) { d, s, p ->
        SensorWidgetsUiState(data = d, settings = s, available = available, paused = p)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        SensorWidgetsUiState(available = available)
    )

    private fun onFrame(rawAccel: Vec3?, rawGyro: Vec3?, rawMag: Vec3?) {
        val alpha = settings.value.smoothing
        lastRawGyro = rawGyro
        data.update { prev ->
            val accel = rawAccel?.let { lowPass(prev.accel, it, alpha) }
            val gyro = rawGyro?.let { lowPass(prev.gyro, it - gyroBias, alpha) }
            val mag = rawMag?.let { lowPass(prev.mag, it, alpha) }
            val tilt = accel?.let { Orientation.tiltDegrees(it) }
            val azimuth =
                if (accel != null && mag != null) Orientation.azimuthDegrees(accel, mag) else null
            SensorData(
                accel = accel,
                gyro = gyro,
                mag = mag,
                tiltDeg = tilt,
                azimuthDeg = azimuth,
                orientationIndex = tilt?.let { Orientation.orientationIndex(it, azimuth) },
                accelHistory = accel?.let { (prev.accelHistory + it).takeLast(HISTORY_SIZE) }
                    ?: prev.accelHistory,
                gyroHistory = gyro?.let { (prev.gyroHistory + it).takeLast(HISTORY_SIZE) }
                    ?: prev.gyroHistory
            )
        }
    }

    fun setForeground(visible: Boolean) {
        foreground.value = visible
    }

    fun togglePause() = paused.update { !it }

    /** The current gyroscope reading is considered zero (removes the drift); the history is cleared */
    fun calibrate() {
        gyroBias = lastRawGyro ?: Vec3.ZERO
        data.update {
            it.copy(
                gyro = Vec3.ZERO,
                accelHistory = emptyList(),
                gyroHistory = emptyList()
            )
        }
    }

    fun setAccelColor(argb: Long) = settings.update { it.copy(accelColor = argb) }
    fun setGyroColor(argb: Long) = settings.update { it.copy(gyroColor = argb) }
    fun setCompassColor(argb: Long) = settings.update { it.copy(compassColor = argb) }
    fun setScale(scale: Float) = settings.update { it.copy(scale = scale) }
    fun setSize(sizeDp: Float) = settings.update { it.copy(sizeDp = sizeDp.toInt()) }
    fun setStrokeWidth(widthDp: Float) = settings.update { it.copy(strokeWidthDp = widthDp) }
    fun setStyle(style: WidgetStyle) = settings.update { it.copy(style = style) }
    fun setSmoothing(alpha: Float) = settings.update { it.copy(smoothing = alpha) }
    fun toggleGrid() = settings.update { it.copy(showGrid = !it.showGrid) }

    fun toggleSensor(sensor: MotionSensor) = settings.update {
        val set =
            if (sensor in it.visibleSensors) it.visibleSensors - sensor else it.visibleSensors + sensor
        it.copy(visibleSensors = set)
    }

    fun resetSettings() {
        settings.value = WidgetSettings()
    }

    private companion object {
        const val FRAME_MS = 33L
        const val HISTORY_SIZE = 120
    }
}