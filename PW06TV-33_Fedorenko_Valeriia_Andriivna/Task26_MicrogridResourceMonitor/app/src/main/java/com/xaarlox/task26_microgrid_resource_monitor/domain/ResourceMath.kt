package com.xaarlox.task26_microgrid_resource_monitor.domain

/**
 * CPU usage of the app between two samples.
 * Since Android 8 an app cannot read the device-wide /proc/stat, so the monitor measures what is
 * legally available: CPU time of its own process (Process.getElapsedCpuTime) relative to wall time
 * and to the number of cores. 100 % = all cores fully busy with this app.
 */
class CpuUsageCalculator {
    private var lastCpuMs: Long? = null
    private var lastWallMs: Long? = null

    fun update(cpuTimeMs: Long, wallTimeMs: Long, cores: Int): Double? {
        val prevCpu = lastCpuMs
        val prevWall = lastWallMs
        lastCpuMs = cpuTimeMs
        lastWallMs = wallTimeMs
        if (prevCpu == null || prevWall == null || cores <= 0) return null
        val wall = wallTimeMs - prevWall
        val cpu = cpuTimeMs - prevCpu
        if (wall <= 0 || cpu < 0) return null
        return (cpu.toDouble() / (wall * cores) * 100.0).coerceIn(0.0, 100.0)
    }
}

/**
 * Throughput from cumulative byte counters (TrafficStats).
 * Handles the special cases: the counter is unsupported (-1) or was reset (new value smaller than the old one)
 */
class ThroughputCalculator {
    private var lastBytes: Long? = null
    private var lastTimeMs: Long? = null

    fun update(totalBytes: Long, timeMs: Long): Double? {
        if (totalBytes < 0) { // TrafficStats.UNSUPPORTED
            lastBytes = null
            return null
        }
        val prevBytes = lastBytes
        val prevTime = lastTimeMs
        lastBytes = totalBytes
        lastTimeMs = timeMs
        if (prevBytes == null || prevTime == null) return null
        val dt = timeMs - prevTime
        val diff = totalBytes - prevBytes
        if (dt <= 0 || diff < 0) return null
        return diff * 1000.0 / dt
    }
}

/** Fixed-size history for charts (oldest values are dropped) */
class History(private val capacity: Int) {
    private val values = ArrayDeque<Float>(capacity)

    fun add(value: Float) {
        if (values.size == capacity) values.removeFirst()
        values.addLast(value)
    }

    fun snapshot(): List<Float> = values.toList()
    fun clear() = values.clear()
}

/**
 * Thresholds that turn values into Levels.
 * Battery is critical when low AND not charging; temperature has its own scale
 */
object Thresholds {
    fun cpu(percent: Double?): Level = when {
        percent == null -> Level.UNKNOWN
        percent >= 60 -> Level.CRITICAL
        percent >= 25 -> Level.WARNING
        else -> Level.OK
    }

    fun memory(m: MemoryState): Level = when {
        m.totalBytes <= 0 -> Level.UNKNOWN
        m.lowMemory || m.usedPercent >= 90 -> Level.CRITICAL
        m.usedPercent >= 75 || m.heapPercent >= 80 -> Level.WARNING
        else -> Level.OK
    }

    fun battery(b: BatteryState): Level {
        val level = b.levelPercent ?: return Level.UNKNOWN
        val charging = b.status == ChargeStatus.CHARGING || b.status == ChargeStatus.FULL
        val hot = (b.temperatureC ?: 0.0) >= 45
        return when {
            hot || (level <= 10 && !charging) -> Level.CRITICAL
            (b.temperatureC ?: 0.0) >= 40 || (level <= 25 && !charging) -> Level.WARNING
            else -> Level.OK
        }
    }

    fun network(n: NetworkState): Level = when {
        n.transport == Transport.NONE -> Level.CRITICAL
        !n.validated -> Level.WARNING
        else -> Level.OK
    }

    fun storage(s: StorageState): Level = when {
        s.totalBytes <= 0 -> Level.UNKNOWN
        s.usedPercent >= 95 -> Level.CRITICAL
        s.usedPercent >= 85 -> Level.WARNING
        else -> Level.OK
    }

    fun thermal(t: ThermalStatus): Level = when (t) {
        ThermalStatus.NONE, ThermalStatus.LIGHT -> Level.OK
        ThermalStatus.MODERATE -> Level.WARNING
        ThermalStatus.UNKNOWN -> Level.UNKNOWN
        else -> Level.CRITICAL
    }

    /** Overall status of the device = the worst level among the resources */
    fun overall(s: ResourceSnapshot): Level {
        val levels = listOf(
            cpu(s.cpu.appUsagePercent),
            memory(s.memory),
            battery(s.battery),
            network(s.network),
            storage(s.storage),
            thermal(s.cpu.thermalStatus)
        )
        return when {
            Level.CRITICAL in levels -> Level.CRITICAL
            Level.WARNING in levels -> Level.WARNING
            levels.all { it == Level.UNKNOWN } -> Level.UNKNOWN
            else -> Level.OK
        }
    }
}

/** Human-readable units */
object Units {
    fun bytes(value: Long): String = bytes(value.toDouble())

    fun bytes(value: Double): String {
        val units = listOf("Б", "КБ", "МБ", "ГБ", "ТБ")
        var v = value
        var i = 0
        while (v >= 1024 && i < units.lastIndex) {
            v /= 1024; i++
        }
        return if (i == 0) "${v.toLong()} ${units[i]}" else String.format(
            java.util.Locale.forLanguageTag(
                "uk-UA"
            ), "%.1f %s", v, units[i]
        )
    }

    fun rate(bytesPerSec: Double?): String = bytesPerSec?.let { "${bytes(it)}/с" } ?: "—"

    /** Remaining time estimate from capacity change; used for battery "time to empty/full" */
    fun duration(minutes: Double): String {
        if (minutes.isNaN() || minutes.isInfinite() || minutes < 0) return "—"
        val h = (minutes / 60).toInt()
        val m = (minutes % 60).toInt()
        return if (h > 0) "$h год $m хв" else "$m хв"
    }
}