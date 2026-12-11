package com.xaarlox.task21_microgrid_animated_dashboard.domain

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/** Irradiance on the panel plane (plane-of-array), W/m² */
data class PlaneIrradiance(
    val directWm2: Double,
    val diffuseWm2: Double,
    val incidenceDeg: Double
) {
    val totalWm2: Double get() = directWm2 + diffuseWm2
}

/**
 * Simplified clear-sky PV model:
 *  - DNI by the Meinel air-mass formula: DNI = 1361 · 0.7^(AM^0.678);
 *  - direct component on the plane: DNI · cos θ (θ — angle of incidence);
 *  - isotropic diffuse sky: DHI · (1 + cos β) / 2 (β — tilt);
 *  - clouds reduce the direct beam and partially turn it into diffuse light.
 */
object PvModel {
    const val SOLAR_CONSTANT = 1361.0
    const val STC_IRRADIANCE = 1000.0

    /** Inverter, wiring and soiling losses */
    const val SYSTEM_EFFICIENCY = 0.9

    fun clearSkyDni(elevationDeg: Double): Double {
        if (elevationDeg <= 0.0) return 0.0
        val airMass = 1.0 / sin(max(elevationDeg, 1.0).toRad())
        return SOLAR_CONSTANT * 0.7.pow(airMass.pow(0.678))
    }

    /**
     * @param cloudFactor sky transparency 0..1 (1 — clear sky)
     */
    fun planeIrradiance(
        sun: SunPosition,
        panel: PanelOrientation,
        cloudFactor: Double
    ): PlaneIrradiance {
        val incidence = OrientationMath.incidenceDeg(panel, sun)
        if (!sun.isUp) return PlaneIrradiance(0.0, 0.0, incidence)
        val clouds = cloudFactor.coerceIn(0.0, 1.0)
        val dniClear = clearSkyDni(sun.elevationDeg)
        val cosTheta = cos(incidence.toRad()).coerceAtLeast(0.0)
        val direct = dniClear * clouds * cosTheta
        val dhi = dniClear * (0.1 + 0.25 * (1.0 - clouds))
        val diffuse = dhi * (1.0 + cos(panel.tiltDeg.toRad())) / 2.0
        return PlaneIrradiance(direct, diffuse, incidence)
    }

    fun powerKw(ratedKw: Double, irradiance: PlaneIrradiance): Double =
        (ratedKw * irradiance.totalWm2 / STC_IRRADIANCE * SYSTEM_EFFICIENCY)
            .coerceIn(0.0, ratedKw)

    /** Power of an ideal two-axis tracker (panel always faces the sun) — reference for the gauge */
    fun trackerPowerKw(ratedKw: Double, sun: SunPosition, cloudFactor: Double): Double {
        if (!sun.isUp) return 0.0
        val tracker = PanelOrientation.fromAngles(
            90.0 - sun.elevationDeg, sun.azimuthDeg, OrientationSource.MANUAL
        )
        return powerKw(ratedKw, planeIrradiance(sun, tracker, cloudFactor))
    }

    /** Share of the ideal tracker power the current orientation reaches, % */
    fun alignmentPercent(actualKw: Double, trackerKw: Double): Double =
        if (trackerKw <= 1e-6) 0.0 else (actualKw / trackerKw * 100.0).coerceIn(0.0, 100.0)
}