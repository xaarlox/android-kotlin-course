package com.xaarlox.task21_microgrid_animated_dashboard.domain

/** Installed equipment of the demo microgrid */
data class MicrogridConfig(
    val pvRatedKw: Double = 60.0,
    val windRatedKw: Double = 20.0,
    val batteryCapacityKwh: Double = 100.0,
    val batteryMaxKw: Double = 40.0,
    val baseLoadKw: Double = 40.0,
    val gridLimitKw: Double = 50.0,
    val socMinPercent: Double = 10.0,
    val socMaxPercent: Double = 95.0,
    val latitudeDeg: Double = 50.45
)

enum class OperatingMode(val title: String) {
    SELF_SUFFICIENT("Автономна робота"),
    EXPORTING("Експорт у мережу"),
    IMPORTING("Імпорт з мережі"),
    DEFICIT("Дефіцит потужності")
}

/**
 * Power flows at one moment. Signs:
 * [batteryKw] > 0 — charging, < 0 — discharging; [gridKw] > 0 — import, < 0 — export
 */
data class EnergyFlows(
    val pvKw: Double = 0.0,
    val windKw: Double = 0.0,
    val loadKw: Double = 0.0,
    val batteryKw: Double = 0.0,
    val gridKw: Double = 0.0,
    val curtailedKw: Double = 0.0,
    val unservedKw: Double = 0.0,
    val socPercent: Double = 50.0
) {
    val generationKw: Double get() = pvKw + windKw

    val mode: OperatingMode
        get() = when {
            unservedKw > 0.05 -> OperatingMode.DEFICIT
            gridKw > 0.05 -> OperatingMode.IMPORTING
            gridKw < -0.05 -> OperatingMode.EXPORTING
            else -> OperatingMode.SELF_SUFFICIENT
        }

    /** Share of load covered without the grid, % */
    val autonomyPercent: Double
        get() = if (loadKw <= 0.0) 100.0
        else ((loadKw - gridKw.coerceAtLeast(0.0) - unservedKw) / loadKw * 100.0).coerceIn(
            0.0,
            100.0
        )
}

/**
 * Self-consumption dispatch: surplus → battery → export → curtailment,
 * deficit → battery → import → unserved load.
 * Battery power is limited by the inverter and by the energy left inside [socMin; socMax]
 */
object EnergyBalance {

    fun dispatch(
        pvKw: Double,
        windKw: Double,
        loadKw: Double,
        socPercent: Double,
        config: MicrogridConfig,
        dtHours: Double
    ): EnergyFlows {
        val generation = pvKw.coerceAtLeast(0.0) + windKw.coerceAtLeast(0.0)
        val load = loadKw.coerceAtLeast(0.0)
        val net = generation - load
        val capacity = config.batteryCapacityKwh
        // With dt = 0 (paused clock) only the inverter limit applies
        val dt = dtHours.coerceAtLeast(1e-6)

        return if (net >= 0) {
            val roomKwh =
                ((config.socMaxPercent - socPercent) / 100.0 * capacity).coerceAtLeast(0.0)
            val charge = minOf(net, config.batteryMaxKw, roomKwh / dt)
            val export = minOf(net - charge, config.gridLimitKw)
            val curtailed = (net - charge - export).coerceAtLeast(0.0)
            EnergyFlows(
                pvKw, windKw, load,
                batteryKw = charge,
                gridKw = -export,
                curtailedKw = curtailed,
                socPercent = updatedSoc(socPercent, charge, capacity, dtHours)
            )
        } else {
            val deficit = -net
            val availableKwh =
                ((socPercent - config.socMinPercent) / 100.0 * capacity).coerceAtLeast(0.0)
            val discharge = minOf(deficit, config.batteryMaxKw, availableKwh / dt)
            val import = minOf(deficit - discharge, config.gridLimitKw)
            val unserved = (deficit - discharge - import).coerceAtLeast(0.0)
            EnergyFlows(
                pvKw, windKw, load,
                batteryKw = -discharge,
                gridKw = import,
                unservedKw = unserved,
                socPercent = updatedSoc(socPercent, -discharge, capacity, dtHours)
            )
        }
    }

    private fun updatedSoc(
        soc: Double,
        batteryKw: Double,
        capacityKwh: Double,
        dtHours: Double
    ): Double {
        if (capacityKwh <= 0.0 || dtHours <= 0.0) return soc
        return (soc + batteryKw * dtHours / capacityKwh * 100.0).coerceIn(0.0, 100.0)
    }
}