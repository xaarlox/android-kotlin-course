package com.xaarlox.task26_microgrid_resource_monitor.data

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import android.os.Process
import android.os.StatFs
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.xaarlox.task26_microgrid_resource_monitor.domain.BatteryState
import com.xaarlox.task26_microgrid_resource_monitor.domain.ChargeStatus
import com.xaarlox.task26_microgrid_resource_monitor.domain.CpuState
import com.xaarlox.task26_microgrid_resource_monitor.domain.CpuUsageCalculator
import com.xaarlox.task26_microgrid_resource_monitor.domain.MemoryState
import com.xaarlox.task26_microgrid_resource_monitor.domain.NetworkState
import com.xaarlox.task26_microgrid_resource_monitor.domain.PowerSource
import com.xaarlox.task26_microgrid_resource_monitor.domain.ResourceSnapshot
import com.xaarlox.task26_microgrid_resource_monitor.domain.StorageState
import com.xaarlox.task26_microgrid_resource_monitor.domain.ThermalStatus
import com.xaarlox.task26_microgrid_resource_monitor.domain.ThroughputCalculator
import com.xaarlox.task26_microgrid_resource_monitor.domain.Transport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import java.io.File

/** Network state delivered by ConnectivityManager callbacks (without throughput) */
private data class LinkState(
    val transport: Transport = Transport.NONE,
    val validated: Boolean = false,
    val metered: Boolean = false,
    val downKbps: Int? = null,
    val upKbps: Int? = null
)

/** Values that require polling */
private data class Polled(
    val cpu: CpuState,
    val memory: MemoryState,
    val storage: StorageState,
    val currentMa: Int?,
    val chargeCounterMah: Int?,
    val rx: Double?, val tx: Double?, val appRx: Double?, val appTx: Double?
)

/**
 * Collects device resources from three independent sources that work on different threads:
 *  - polling loop (CPU, memory, traffic, storage, battery current) — on Dispatchers.IO;
 *  - battery broadcasts (ACTION_BATTERY_CHANGED) — event-driven, no polling at all;
 *  - network callbacks (ConnectivityManager) — event-driven.
 * They are merged with `combine` on Dispatchers.Default; the UI thread only draws the result.
 * Every listener is unregistered in awaitClose when the screen stops collecting.
 */
class ResourceMonitor(context: Context) {

    private val app = context.applicationContext
    private val activityManager = app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val batteryManager = app.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    private val powerManager = app.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val connectivity =
        app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val cores = Runtime.getRuntime().availableProcessors()

    fun snapshots(intervalMs: Long): Flow<ResourceSnapshot> =
        combine(polling(intervalMs), batteryEvents(), linkEvents()) { p, battery, link ->
            ResourceSnapshot(
                timestamp = System.currentTimeMillis(),
                cpu = p.cpu,
                memory = p.memory,
                battery = battery.copy(
                    currentMa = p.currentMa,
                    chargeCounterMah = p.chargeCounterMah
                ),
                network = NetworkState(
                    transport = link.transport,
                    validated = link.validated,
                    metered = link.metered,
                    downstreamKbps = link.downKbps,
                    upstreamKbps = link.upKbps,
                    rxBytesPerSec = p.rx,
                    txBytesPerSec = p.tx,
                    appRxBytesPerSec = p.appRx,
                    appTxBytesPerSec = p.appTx
                ),
                storage = p.storage
            )
        }
            .conflate() // if drawing is slow, skip intermediate samples instead of queueing them
            .flowOn(Dispatchers.Default)

    // Polling

    private fun polling(intervalMs: Long): Flow<Polled> = flow {
        val cpuCalc = CpuUsageCalculator()
        val rxCalc = ThroughputCalculator()
        val txCalc = ThroughputCalculator()
        val appRxCalc = ThroughputCalculator()
        val appTxCalc = ThroughputCalculator()
        val uid = Process.myUid()
        var tick = 0
        var dirSizes: Pair<Long?, Long?> = null to null

        while (currentCoroutineContext().isActive) {
            val now = SystemClock.elapsedRealtime()
            // Walking the app folders is the slowest part: it is done in parallel and only every 10th sample
            if (tick % 10 == 0) {
                dirSizes = coroutineScope {
                    val files = async { folderSize(app.filesDir) }
                    val cache = async { folderSize(app.cacheDir) }
                    files.await() to cache.await()
                }
            }
            val memInfo = ActivityManager.MemoryInfo().also { activityManager.getMemoryInfo(it) }
            val runtime = Runtime.getRuntime()
            val stat = StatFs(app.filesDir.path)

            emit(
                Polled(
                    cpu = CpuState(
                        appUsagePercent = cpuCalc.update(Process.getElapsedCpuTime(), now, cores),
                        cores = cores,
                        coreFrequenciesMhz = (0 until cores).map {
                            readKhz("/sys/devices/system/cpu/cpu$it/cpufreq/scaling_cur_freq")?.div(
                                1000
                            )
                        },
                        maxFrequencyMhz = (0 until cores).mapNotNull { readKhz("/sys/devices/system/cpu/cpu$it/cpufreq/cpuinfo_max_freq") }
                            .maxOrNull()?.div(1000),
                        threads = Thread.activeCount(),
                        thermalStatus = thermal()
                    ),
                    memory = MemoryState(
                        totalBytes = memInfo.totalMem,
                        availableBytes = memInfo.availMem,
                        lowMemory = memInfo.lowMemory,
                        thresholdBytes = memInfo.threshold,
                        appHeapUsedBytes = runtime.totalMemory() - runtime.freeMemory(),
                        appHeapMaxBytes = runtime.maxMemory(),
                        nativeHeapBytes = Debug.getNativeHeapAllocatedSize()
                    ),
                    storage = StorageState(
                        stat.totalBytes,
                        stat.availableBytes,
                        dirSizes.first,
                        dirSizes.second
                    ),
                    currentMa = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
                        .takeIf { it != Int.MIN_VALUE && it != 0 }?.let { normalizeCurrent(it) },
                    chargeCounterMah = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
                        .takeIf { it > 0 && it != Int.MIN_VALUE }?.div(1000),
                    rx = rxCalc.update(TrafficStats.getTotalRxBytes(), now),
                    tx = txCalc.update(TrafficStats.getTotalTxBytes(), now),
                    appRx = appRxCalc.update(TrafficStats.getUidRxBytes(uid), now),
                    appTx = appTxCalc.update(TrafficStats.getUidTxBytes(uid), now)
                )
            )
            tick++
            delay(intervalMs)
        }
    }.flowOn(Dispatchers.IO)

    /** /sys files are readable on most devices but not all — any failure simply means "unknown" */
    private fun readKhz(path: String): Int? = try {
        File(path).readText().trim().toIntOrNull()
    } catch (e: Exception) {
        null
    }

    /** CURRENT_NOW is specified in µA, but some vendors report mA: values below 10 A are treated as mA */
    private fun normalizeCurrent(raw: Int): Int =
        if (kotlin.math.abs(raw) > 10_000) raw / 1000 else raw

    private fun thermal(): ThermalStatus {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return ThermalStatus.UNKNOWN
        return when (powerManager.currentThermalStatus) {
            PowerManager.THERMAL_STATUS_NONE -> ThermalStatus.NONE
            PowerManager.THERMAL_STATUS_LIGHT -> ThermalStatus.LIGHT
            PowerManager.THERMAL_STATUS_MODERATE -> ThermalStatus.MODERATE
            PowerManager.THERMAL_STATUS_SEVERE -> ThermalStatus.SEVERE
            PowerManager.THERMAL_STATUS_CRITICAL -> ThermalStatus.CRITICAL
            PowerManager.THERMAL_STATUS_EMERGENCY -> ThermalStatus.EMERGENCY
            PowerManager.THERMAL_STATUS_SHUTDOWN -> ThermalStatus.SHUTDOWN
            else -> ThermalStatus.UNKNOWN
        }
    }

    private fun folderSize(dir: File): Long? = try {
        dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    } catch (e: SecurityException) {
        null
    }

    // Battery (event-driven)

    private fun batteryEvents(): Flow<BatteryState> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(parseBattery(intent))
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        }
        // ACTION_BATTERY_CHANGED is sticky: registration immediately returns the last value
        ContextCompat.registerReceiver(app, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            ?.takeIf { it.action == Intent.ACTION_BATTERY_CHANGED }
            ?.let { trySend(parseBattery(it)) }
        awaitClose { app.unregisterReceiver(receiver) }
    }.distinctUntilChanged()

    private var lastBattery = BatteryState()

    private fun parseBattery(intent: Intent): BatteryState {
        if (intent.action != Intent.ACTION_BATTERY_CHANGED) {
            lastBattery = lastBattery.copy(powerSaveMode = powerManager.isPowerSaveMode)
            return lastBattery
        }
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val status = when (intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)) {
            BatteryManager.BATTERY_STATUS_CHARGING -> ChargeStatus.CHARGING
            BatteryManager.BATTERY_STATUS_DISCHARGING -> ChargeStatus.DISCHARGING
            BatteryManager.BATTERY_STATUS_FULL -> ChargeStatus.FULL
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> ChargeStatus.NOT_CHARGING
            else -> ChargeStatus.UNKNOWN
        }
        val source = when (intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)) {
            BatteryManager.BATTERY_PLUGGED_AC -> PowerSource.AC
            BatteryManager.BATTERY_PLUGGED_USB -> PowerSource.USB
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> PowerSource.WIRELESS
            8 /* BATTERY_PLUGGED_DOCK, API 33 */ -> PowerSource.DOCK
            else -> PowerSource.BATTERY
        }
        val health = when (intent.getIntExtra(BatteryManager.EXTRA_HEALTH, 0)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Добрий"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Перегрів"
            BatteryManager.BATTERY_HEALTH_COLD -> "Переохолодження"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Зношена"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Перенапруга"
            else -> "—"
        }
        val temperature = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val voltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)
        lastBattery = BatteryState(
            levelPercent = if (level >= 0 && scale > 0) level * 100 / scale else null,
            status = status,
            source = source,
            temperatureC = if (temperature != Int.MIN_VALUE) temperature / 10.0 else null, // tenths of °C
            voltageMv = voltage.takeIf { it > 0 },
            health = health,
            powerSaveMode = powerManager.isPowerSaveMode
        )
        return lastBattery
    }

    // Network (event-driven)

    private fun linkEvents(): Flow<LinkState> = callbackFlow {
        trySend(LinkState()) // until the first callback arrives
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                trySend(
                    LinkState(
                        transport = when {
                            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> Transport.VPN
                            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> Transport.WIFI
                            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> Transport.CELLULAR
                            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> Transport.ETHERNET
                            else -> Transport.OTHER
                        },
                        validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
                        metered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
                        downKbps = caps.linkDownstreamBandwidthKbps.takeIf { it > 0 },
                        upKbps = caps.linkUpstreamBandwidthKbps.takeIf { it > 0 }
                    )
                )
            }

            override fun onLost(network: Network) {
                trySend(LinkState())
            }
        }
        connectivity.registerDefaultNetworkCallback(callback)
        awaitClose { connectivity.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()
}