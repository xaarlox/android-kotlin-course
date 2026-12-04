package com.xaarlox.task18_microgrid_notifications.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import com.xaarlox.task18_microgrid_notifications.domain.MicrogridSnapshot
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlin.math.abs
import kotlin.math.sqrt

/** Phone battery state = the state of the microgrid energy storage system (ESS) */
data class StorageState(val percent: Int?, val temperatureC: Float?, val charging: Boolean)

/**
 * Sources of real data for the notifications:
 *  - light sensor (insolation of PV), accelerometer (WT vibration) — via SensorManager;
 *  - battery (ESS) — via the sticky system broadcast ACTION_BATTERY_CHANGED.
 * Each source is a callbackFlow, the listeners are removed in awaitClose
 */
class MicrogridMonitor(private val context: Context) {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    fun snapshots(): Flow<MicrogridSnapshot> = combine(
        sensorValues(Sensor.TYPE_LIGHT) { it[0] }.onStart { emit(null) },
        sensorValues(Sensor.TYPE_ACCELEROMETER) { v ->
            // Vibration = deviation of the acceleration magnitude from gravity
            abs(sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]) - SensorManager.STANDARD_GRAVITY)
        }.onStart { emit(null) },
        storage()
    ) { light, vibration, storage ->
        MicrogridSnapshot(
            lightLux = light,
            vibration = vibration,
            storagePercent = storage.percent,
            storageTempC = storage.temperatureC,
            storageCharging = storage.charging,
            timestampMs = System.currentTimeMillis()
        )
    }.conflate()

    private fun sensorValues(type: Int, derive: (FloatArray) -> Float): Flow<Float?> {
        val sensor = sensorManager.getDefaultSensor(type) ?: return flowOf(null)
        return callbackFlow {
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent?) {
                    val values = event?.values ?: return
                    val value = derive(values)
                    // Basic validation: NaN/Infinity are ignored
                    if (value.isFinite()) trySend(value)
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
            awaitClose { sensorManager.unregisterListener(listener) }
        }
    }

    private fun storage(): Flow<StorageState> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(parseBattery(intent))
            }
        }
        // ACTION_BATTERY_CHANGED is sticky: registerReceiver immediately returns the last known state
        val sticky = context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        trySend(sticky?.let { parseBattery(it) } ?: StorageState(null, null, false))
        awaitClose { context.unregisterReceiver(receiver) }
    }

    private fun parseBattery(intent: Intent): StorageState {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val temperature = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        return StorageState(
            percent = if (level >= 0 && scale > 0) level * 100 / scale else null,
            // The system reports tenths of a degree Celsius
            temperatureC = if (temperature != Int.MIN_VALUE) temperature / 10f else null,
            charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL
        )
    }
}