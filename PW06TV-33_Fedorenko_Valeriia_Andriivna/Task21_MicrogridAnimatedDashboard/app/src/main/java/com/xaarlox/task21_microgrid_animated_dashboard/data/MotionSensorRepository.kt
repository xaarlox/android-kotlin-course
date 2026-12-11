package com.xaarlox.task21_microgrid_animated_dashboard.data

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.xaarlox.task21_microgrid_animated_dashboard.domain.MotionSensor
import com.xaarlox.task21_microgrid_animated_dashboard.domain.Vec3
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf

private val MotionSensor.androidType: Int
    get() = when (this) {
        MotionSensor.ACCELEROMETER -> Sensor.TYPE_ACCELEROMETER
        MotionSensor.GYROSCOPE -> Sensor.TYPE_GYROSCOPE
        MotionSensor.MAGNETOMETER -> Sensor.TYPE_MAGNETIC_FIELD
    }

/**
 * Motion sensors as cold Kotlin flows.
 * The listener is registered only while the flow is collected and is removed in awaitClose,
 * so the sensors stop automatically when the dashboard leaves the screen
 */
class MotionSensorRepository(context: Context) {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    fun isAvailable(sensor: MotionSensor): Boolean =
        sensorManager.getDefaultSensor(sensor.androidType) != null

    /** Emits null once if the device has no such sensor (e.g. an emulator without a gyroscope) */
    fun vectors(sensor: MotionSensor): Flow<Vec3?> {
        val hardware = sensorManager.getDefaultSensor(sensor.androidType) ?: return flowOf(null)
        return callbackFlow {
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent?) {
                    val values = event?.values ?: return
                    if (values.size < 3) return
                    val vector = Vec3.of(values)
                    if (vector.isFinite()) trySend(vector)
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            sensorManager.registerListener(listener, hardware, SensorManager.SENSOR_DELAY_GAME)
            awaitClose { sensorManager.unregisterListener(listener) }
        }.buffer(Channel.CONFLATED) // UI needs only the newest value
    }
}