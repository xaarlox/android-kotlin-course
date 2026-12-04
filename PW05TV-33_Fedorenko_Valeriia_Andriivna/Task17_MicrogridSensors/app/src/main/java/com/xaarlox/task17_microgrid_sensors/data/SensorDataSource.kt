package com.xaarlox.task17_microgrid_sensors.data

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.xaarlox.task17_microgrid_sensors.domain.SensorChannel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow

/** A raw sensor event, copied out of SensorEvent (the system reuses that object) */
class RawReading(
    val channel: SensorChannel,
    val values: FloatArray,
    val timestampMs: Long
)

/** Which android.hardware.Sensor type models each microgrid channel */
val SensorChannel.androidType: Int
    get() = when (this) {
        SensorChannel.LIGHT -> Sensor.TYPE_LIGHT
        SensorChannel.ACCELEROMETER -> Sensor.TYPE_ACCELEROMETER
        SensorChannel.GYROSCOPE -> Sensor.TYPE_GYROSCOPE
        SensorChannel.MAGNETOMETER -> Sensor.TYPE_MAGNETIC_FIELD
        SensorChannel.PRESSURE -> Sensor.TYPE_PRESSURE
        SensorChannel.TEMPERATURE -> Sensor.TYPE_AMBIENT_TEMPERATURE
        SensorChannel.HUMIDITY -> Sensor.TYPE_RELATIVE_HUMIDITY
    }

/**
 * Wraps SensorManager into Kotlin Flow.
 *
 * How the work with a sensor goes:
 *  1) SensorManager.getDefaultSensor(type) — find the sensor (null = the device does not have it);
 *  2) registerListener(...) — the system starts calling onSensorChanged() with new values;
 *  3) unregisterListener(...) — mandatory, otherwise the sensor keeps working and drains the battery.
 * callbackFlow ties steps 2 and 3 to the lifecycle of the collector: as soon as nobody collects the flow,
 * awaitClose { } unregisters the listener
 */
class SensorDataSource(context: Context) {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    fun isAvailable(channel: SensorChannel): Boolean =
        sensorManager.getDefaultSensor(channel.androidType) != null

    /** "Name (vendor)" of the hardware sensor — shown in the card for reference */
    fun hardwareName(channel: SensorChannel): String? =
        sensorManager.getDefaultSensor(channel.androidType)?.let { "${it.name} (${it.vendor})" }

    fun readings(channel: SensorChannel): Flow<RawReading> {
        val sensor = sensorManager.getDefaultSensor(channel.androidType) ?: return emptyFlow()
        return callbackFlow {
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent?) {
                    event ?: return
                    // values.copyOf(): SensorEvent is reused by the system, so the array must be copied
                    trySend(RawReading(channel, event.values.copyOf(), System.currentTimeMillis()))
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            // SENSOR_DELAY_UI (~60 ms) is enough for a monitoring panel and saves the battery
            sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            awaitClose { sensorManager.unregisterListener(listener) }
        }
            // If the UI is slower than the sensor, only the latest event is kept
            .buffer(Channel.CONFLATED)
    }
}