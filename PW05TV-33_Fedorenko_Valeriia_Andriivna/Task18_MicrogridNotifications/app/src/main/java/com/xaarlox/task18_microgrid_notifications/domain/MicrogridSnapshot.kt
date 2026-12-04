package com.xaarlox.task18_microgrid_notifications.domain

import java.util.Locale

/**
 * Current state of the microgrid, built from phone data (variant 19 — microgrid with renewable sources):
 *  - light sensor          → insolation of the solar power plant (PV);
 *  - accelerometer         → vibration of the wind turbine (WT);
 *  - phone battery         → energy storage system (ESS): state of charge, temperature, charging.
 * Null means "no data yet" or "the device does not have this sensor"
 */
data class MicrogridSnapshot(
    val lightLux: Float? = null,
    val vibration: Float? = null,
    val storagePercent: Int? = null,
    val storageTempC: Float? = null,
    val storageCharging: Boolean = false,
    val timestampMs: Long = 0L
) {
    /** Estimated PV power: ~120 000 lx is full sun, which gives the rated power */
    val pvPowerKw: Float?
        get() = lightLux?.let { (it / FULL_SUN_LUX).coerceIn(0f, 1f) * PV_RATED_KW }

    companion object {
        const val FULL_SUN_LUX = 120_000f
        const val PV_RATED_KW = 30f
    }
}

/** Thresholds of the automatic event detector */
data class AlertThresholds(
    val vibration: Float = 3f,
    val lowLightLux: Float = 200f,
    val storageLowPercent: Int = 20,
    val storageHotC: Float = 40f
)

private val Uk: Locale = Locale.forLanguageTag("uk-UA")
fun fmt(value: Float, digits: Int = 1): String = String.format(Uk, "%.${digits}f", value)

/** Whether the condition of the event holds for the snapshot (null — no data to decide) */
fun AlertKind.isTriggered(s: MicrogridSnapshot, t: AlertThresholds): Boolean? = when (this) {
    AlertKind.WIND_VIBRATION -> s.vibration?.let { it > t.vibration }
    AlertKind.STORAGE_OVERHEAT -> s.storageTempC?.let { it > t.storageHotC }
    AlertKind.LOW_INSOLATION -> s.lightLux?.let { it < t.lowLightLux }
    AlertKind.STORAGE_LOW -> s.storagePercent?.let { it < t.storageLowPercent && !s.storageCharging }
    AlertKind.MAINTENANCE -> null // reminders come from the scheduler, not from sensors
}

/** Notification text with the actual sensor values */
fun AlertKind.describe(s: MicrogridSnapshot, t: AlertThresholds): String = when (this) {
    AlertKind.WIND_VIBRATION ->
        "Вібрація ${fmt(s.vibration ?: 0f)} м/с² (норма до ${fmt(t.vibration)}). Рекомендовано зупинити турбіну для огляду."

    AlertKind.STORAGE_OVERHEAT ->
        "Температура акумуляторів ${fmt(s.storageTempC ?: 0f)} °C (норма до ${
            fmt(
                t.storageHotC,
                0
            )
        } °C). Обмежте струм заряду."

    AlertKind.LOW_INSOLATION ->
        "Освітленість ${
            fmt(
                s.lightLux ?: 0f,
                0
            )
        } лк, генерація СЕС ≈ ${fmt(s.pvPowerKw ?: 0f)} кВт. Навантаження переходить на СНЕ."

    AlertKind.STORAGE_LOW ->
        "Заряд СНЕ ${s.storagePercent ?: 0} % (мінімум ${t.storageLowPercent} %). Увімкніть резервне живлення або зменште навантаження."

    AlertKind.MAINTENANCE -> "Планове обслуговування мікромережі."
}

/** A snapshot with an extreme value — for the "simulate an event" buttons (convenient on the emulator) */
fun AlertKind.simulated(base: MicrogridSnapshot, t: AlertThresholds): MicrogridSnapshot =
    when (this) {
        AlertKind.WIND_VIBRATION -> base.copy(vibration = t.vibration * 2.2f)
        AlertKind.STORAGE_OVERHEAT -> base.copy(storageTempC = t.storageHotC + 7f)
        AlertKind.LOW_INSOLATION -> base.copy(lightLux = t.lowLightLux / 4f)
        AlertKind.STORAGE_LOW -> base.copy(
            storagePercent = t.storageLowPercent - 8,
            storageCharging = false
        )

        AlertKind.MAINTENANCE -> base
    }

/**
 * Turns a stream of snapshots into events. Protection against "notification spam":
 *  - debounce: the condition must hold continuously for [sustainMs] (a short shake is not an accident);
 *  - one event per episode: while the condition stays true, it is not raised again;
 *  - cooldown: after an event of the same kind, a new one is possible only after [cooldownMs].
 * Pure logic without Android — covered by unit tests
 */
class AlertDetector(
    var thresholds: AlertThresholds = AlertThresholds(),
    private val sustainMs: Long = 2_000L,
    private val cooldownMs: Long = 60_000L
) {
    private val conditionSince = mutableMapOf<AlertKind, Long>()
    private val raisedInEpisode = mutableSetOf<AlertKind>()
    private val lastRaisedAt = mutableMapOf<AlertKind, Long>()

    fun evaluate(snapshot: MicrogridSnapshot): List<AlertKind> {
        val now = snapshot.timestampMs
        val result = mutableListOf<AlertKind>()
        for (kind in AlertKind.entries) {
            val triggered = kind.isTriggered(snapshot, thresholds) ?: continue
            if (!triggered) {
                // The episode is over — the next crossing will be a new event
                conditionSince.remove(kind)
                raisedInEpisode.remove(kind)
                continue
            }
            val since = conditionSince.getOrPut(kind) { now }
            val sustained = now - since >= sustainMs
            val cooledDown = lastRaisedAt[kind]?.let { now - it >= cooldownMs } ?: true
            if (sustained && cooledDown && kind !in raisedInEpisode) {
                raisedInEpisode += kind
                lastRaisedAt[kind] = now
                result += kind
            }
        }
        return result
    }
}