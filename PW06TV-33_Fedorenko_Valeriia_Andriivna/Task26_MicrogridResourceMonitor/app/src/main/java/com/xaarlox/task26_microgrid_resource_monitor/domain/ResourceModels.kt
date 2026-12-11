package com.xaarlox.task26_microgrid_resource_monitor.domain

/** Severity of a resource state; drives colors and animations of the indicators */
enum class Level { OK, WARNING, CRITICAL, UNKNOWN }

data class CpuState(
    /** CPU time used by this app as a share of the whole device capacity (all cores), % */
    val appUsagePercent: Double? = null,
    val cores: Int = 0,
    /** Current frequency of each core, MHz (null if /sys is not readable on this device) */
    val coreFrequenciesMhz: List<Int?> = emptyList(),
    val maxFrequencyMhz: Int? = null,
    val threads: Int = 0,
    val thermalStatus: ThermalStatus = ThermalStatus.UNKNOWN
)

enum class ThermalStatus(val title: String) {
    NONE("Норма"), LIGHT("Легкий нагрів"), MODERATE("Помірний нагрів"), SEVERE("Сильний нагрів"),
    CRITICAL("Критичний"), EMERGENCY("Аварійний"), SHUTDOWN("Вимкнення"), UNKNOWN("Невідомо")
}

data class MemoryState(
    val totalBytes: Long = 0,
    val availableBytes: Long = 0,
    val lowMemory: Boolean = false,
    val thresholdBytes: Long = 0,
    val appHeapUsedBytes: Long = 0,
    val appHeapMaxBytes: Long = 0,
    val nativeHeapBytes: Long = 0
) {
    val usedBytes: Long get() = (totalBytes - availableBytes).coerceAtLeast(0)
    val usedPercent: Double get() = if (totalBytes > 0) usedBytes * 100.0 / totalBytes else 0.0
    val heapPercent: Double get() = if (appHeapMaxBytes > 0) appHeapUsedBytes * 100.0 / appHeapMaxBytes else 0.0
}

enum class ChargeStatus(val title: String) {
    CHARGING("Заряджається"), DISCHARGING("Розряджається"), FULL(
        "Повністю заряджено"
    ),
    NOT_CHARGING("Не заряджається"), UNKNOWN("Невідомо")
}

enum class PowerSource(val title: String) {
    AC("Мережа"), USB("USB"), WIRELESS("Бездротова"), DOCK("Док-станція"), BATTERY(
        "Батарея"
    )
}

data class BatteryState(
    val levelPercent: Int? = null,
    val status: ChargeStatus = ChargeStatus.UNKNOWN,
    val source: PowerSource = PowerSource.BATTERY,
    val temperatureC: Double? = null,
    val voltageMv: Int? = null,
    /** Instant current, mA; > 0 charging, < 0 discharging (null if the device does not report it) */
    val currentMa: Int? = null,
    /** Remaining charge, mAh (BATTERY_PROPERTY_CHARGE_COUNTER), used for the time estimate */
    val chargeCounterMah: Int? = null,
    val health: String = "—",
    val powerSaveMode: Boolean = false
) {
    /** Minutes until empty (discharging) or full (charging) at the current current; null if unknown */
    fun minutesLeft(capacityMah: Int? = null): Double? {
        val current = currentMa ?: return null
        val counter = chargeCounterMah ?: return null
        if (current == 0) return null
        return if (current < 0) counter.toDouble() / -current * 60
        else capacityMah?.let { (it - counter).coerceAtLeast(0).toDouble() / current * 60 }
    }
}

enum class Transport(val title: String) {
    WIFI("Wi-Fi"), CELLULAR("Мобільна"), ETHERNET("Ethernet"), VPN(
        "VPN"
    ),
    OTHER("Інша"), NONE("Немає мережі")
}

data class NetworkState(
    val transport: Transport = Transport.NONE,
    val validated: Boolean = false,
    val metered: Boolean = false,
    val downstreamKbps: Int? = null,
    val upstreamKbps: Int? = null,
    /** Throughput of the whole device, bytes per second */
    val rxBytesPerSec: Double? = null,
    val txBytesPerSec: Double? = null,
    /** Traffic of this app only */
    val appRxBytesPerSec: Double? = null,
    val appTxBytesPerSec: Double? = null
)

data class StorageState(
    val totalBytes: Long = 0,
    val availableBytes: Long = 0,
    val appFilesBytes: Long? = null,
    val appCacheBytes: Long? = null
) {
    val usedPercent: Double get() = if (totalBytes > 0) (totalBytes - availableBytes) * 100.0 / totalBytes else 0.0
}

/** One snapshot of all resources at [timestamp] */
data class ResourceSnapshot(
    val timestamp: Long = 0,
    val cpu: CpuState = CpuState(),
    val memory: MemoryState = MemoryState(),
    val battery: BatteryState = BatteryState(),
    val network: NetworkState = NetworkState(),
    val storage: StorageState = StorageState()
)

/** Sampling interval chosen by the user */
enum class SamplingInterval(val title: String, val millis: Long) {
    FAST("0,5 с", 500), NORMAL("1 с", 1_000), SLOW("2 с", 2_000), ECO("5 с", 5_000)
}

enum class ThemeMode(val title: String) { SYSTEM("Як у системі"), LIGHT("Світла"), DARK("Темна") }

/** User preferences that are persisted between launches */
data class UiPreferences(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val interval: SamplingInterval = SamplingInterval.NORMAL,
    val animations: Boolean = true
)