package com.example.engine

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class TimePreset(val hour: Float, val auto: Boolean = false) {
    DAWN(6.2f),
    DAY(12.0f),
    SUNSET(18.2f),
    NIGHT(22.6f),
    MIDNIGHT_NY(0.0f),
    AUTO(17.8f, auto = true),
}

/**
 * Computes rich atmospheric sunrise, daylight, golden sunset, and moonrise lighting parameters.
 */
class TimeOfDaySystem {
    // Start at cinematic golden sunset over Tashkent (mirrors iconic GTA V mood!)
    var hour: Float = 17.85f
    var autoCycle: Boolean = true
    var cycleSpeedHoursPerSec: Float = 0.08f // ~5 min full day-night cycle

    val zenithColor = FloatArray(3)
    val midColor = FloatArray(3)
    val horizonColor = FloatArray(3)
    val sunColor = FloatArray(3)
    val sunDiscColor = FloatArray(3)
    val skyAmbient = FloatArray(3)
    val groundAmbient = FloatArray(3)
    val fogColor = FloatArray(3)
    val sunDir = FloatArray(3)
    val moonDir = FloatArray(3)

    var fogDensity: Float = 0.0020f
    var nightFactor: Float = 0f
    var sunsetFactor: Float = 0f

    // Keyframe palettes
    private val nightZenith = floatArrayOf(0.03f, 0.05f, 0.14f)
    private val nightMid = floatArrayOf(0.06f, 0.10f, 0.22f)
    private val nightHorizon = floatArrayOf(0.11f, 0.14f, 0.28f)
    private val nightLight = floatArrayOf(0.28f, 0.36f, 0.56f)
    private val nightSkyAmb = floatArrayOf(0.16f, 0.20f, 0.34f)
    private val nightGndAmb = floatArrayOf(0.08f, 0.09f, 0.14f)

    private val dawnZenith = floatArrayOf(0.18f, 0.30f, 0.58f)
    private val dawnMid = floatArrayOf(0.55f, 0.45f, 0.62f)
    private val dawnHorizon = floatArrayOf(0.98f, 0.62f, 0.42f)
    private val dawnLight = floatArrayOf(1.00f, 0.72f, 0.48f)
    private val dawnSkyAmb = floatArrayOf(0.46f, 0.40f, 0.50f)
    private val dawnGndAmb = floatArrayOf(0.24f, 0.20f, 0.18f)

    private val dayZenith = floatArrayOf(0.14f, 0.42f, 0.85f)
    private val dayMid = floatArrayOf(0.36f, 0.64f, 0.94f)
    private val dayHorizon = floatArrayOf(0.76f, 0.86f, 0.95f)
    private val dayLight = floatArrayOf(1.00f, 0.96f, 0.88f)
    private val daySkyAmb = floatArrayOf(0.54f, 0.64f, 0.78f)
    private val dayGndAmb = floatArrayOf(0.30f, 0.28f, 0.22f)

    private val sunsetZenith = floatArrayOf(0.14f, 0.20f, 0.46f)
    private val sunsetMid = floatArrayOf(0.68f, 0.36f, 0.38f)
    private val sunsetHorizon = floatArrayOf(1.00f, 0.52f, 0.24f)
    private val sunsetLight = floatArrayOf(1.00f, 0.58f, 0.28f)
    private val sunsetSkyAmb = floatArrayOf(0.46f, 0.32f, 0.38f)
    private val sunsetGndAmb = floatArrayOf(0.24f, 0.16f, 0.14f)

    init {
        recompute()
    }

    fun applyPreset(preset: TimePreset) {
        if (preset.auto) {
            autoCycle = true
        } else {
            autoCycle = false
            hour = preset.hour
        }
        recompute()
    }

    fun update(dt: Float) {
        if (autoCycle) {
            hour = (hour + dt * cycleSpeedHoursPerSec) % 24f
            if (hour < 0f) hour += 24f
        }
        recompute()
    }

    fun formattedClock(): String {
        val h = hour.toInt().coerceIn(0, 23)
        val m = ((hour - h) * 60f).toInt().coerceIn(0, 59)
        return "%02d:%02d".format(h, m)
    }

    fun recompute() {
        // Sun arc: sunrise ~06:00 (East +X), noon 12:00 (Overhead), sunset ~18:30 (West -X)
        val angle = ((hour - 6f) / 12f) * PI.toFloat()
        val sx = cos(angle) * 0.90f
        val sy = sin(angle)
        val sz = -0.35f + 0.18f * cos(angle * 0.5f)
        val slen = kotlin.math.sqrt(sx * sx + sy * sy + sz * sz).coerceAtLeast(1e-4f)
        sunDir[0] = sx / slen
        sunDir[1] = sy / slen
        sunDir[2] = sz / slen

        // Moon opposite to sun
        moonDir[0] = -sunDir[0]
        moonDir[1] = -sunDir[1]
        moonDir[2] = -sunDir[2]

        // Blend keyframes across 24h
        when {
            hour < 5.0f || hour >= 20.5f -> {
                copyColor(zenithColor, nightZenith)
                copyColor(midColor, nightMid)
                copyColor(horizonColor, nightHorizon)
                copyColor(sunColor, nightLight)
                copyColor(skyAmbient, nightSkyAmb)
                copyColor(groundAmbient, nightGndAmb)
                nightFactor = 1.0f
                sunsetFactor = 0.0f
            }
            hour < 6.8f -> { // Night -> Dawn
                val t = Math3D.smoothStep(5.0f, 6.8f, hour)
                Math3D.lerpColor(zenithColor, nightZenith, dawnZenith, t)
                Math3D.lerpColor(midColor, nightMid, dawnMid, t)
                Math3D.lerpColor(horizonColor, nightHorizon, dawnHorizon, t)
                Math3D.lerpColor(sunColor, nightLight, dawnLight, t)
                Math3D.lerpColor(skyAmbient, nightSkyAmb, dawnSkyAmb, t)
                Math3D.lerpColor(groundAmbient, nightGndAmb, dawnGndAmb, t)
                nightFactor = 1.0f - t * 0.85f
                sunsetFactor = t * 0.95f
            }
            hour < 9.0f -> { // Dawn -> Day
                val t = Math3D.smoothStep(6.8f, 9.0f, hour)
                Math3D.lerpColor(zenithColor, dawnZenith, dayZenith, t)
                Math3D.lerpColor(midColor, dawnMid, dayMid, t)
                Math3D.lerpColor(horizonColor, dawnHorizon, dayHorizon, t)
                Math3D.lerpColor(sunColor, dawnLight, dayLight, t)
                Math3D.lerpColor(skyAmbient, dawnSkyAmb, daySkyAmb, t)
                Math3D.lerpColor(groundAmbient, dawnGndAmb, dayGndAmb, t)
                nightFactor = (1.0f - t) * 0.15f
                sunsetFactor = (1.0f - t) * 0.90f
            }
            hour < 16.5f -> { // Full crisp daylight
                copyColor(zenithColor, dayZenith)
                copyColor(midColor, dayMid)
                copyColor(horizonColor, dayHorizon)
                copyColor(sunColor, dayLight)
                copyColor(skyAmbient, daySkyAmb)
                copyColor(groundAmbient, dayGndAmb)
                nightFactor = 0.0f
                sunsetFactor = 0.0f
            }
            hour < 18.6f -> { // Day -> Golden Sunset
                val t = Math3D.smoothStep(16.5f, 18.6f, hour)
                Math3D.lerpColor(zenithColor, dayZenith, sunsetZenith, t)
                Math3D.lerpColor(midColor, dayMid, sunsetMid, t)
                Math3D.lerpColor(horizonColor, dayHorizon, sunsetHorizon, t)
                Math3D.lerpColor(sunColor, dayLight, sunsetLight, t)
                Math3D.lerpColor(skyAmbient, daySkyAmb, sunsetSkyAmb, t)
                Math3D.lerpColor(groundAmbient, dayGndAmb, sunsetGndAmb, t)
                nightFactor = t * 0.45f
                sunsetFactor = t
            }
            else -> { // Sunset -> Night (moonrise)
                val t = Math3D.smoothStep(18.6f, 20.5f, hour)
                Math3D.lerpColor(zenithColor, sunsetZenith, nightZenith, t)
                Math3D.lerpColor(midColor, sunsetMid, nightMid, t)
                Math3D.lerpColor(horizonColor, sunsetHorizon, nightHorizon, t)
                Math3D.lerpColor(sunColor, sunsetLight, nightLight, t)
                Math3D.lerpColor(skyAmbient, sunsetSkyAmb, nightSkyAmb, t)
                Math3D.lerpColor(groundAmbient, sunsetGndAmb, nightGndAmb, t)
                nightFactor = 0.45f + t * 0.55f
                sunsetFactor = 1.0f - t
            }
        }

        // At night, swap directional light to come from the moon!
        if (nightFactor > 0.65f) {
            sunDir[0] = moonDir[0]
            sunDir[1] = moonDir[1].coerceAtLeast(0.28f)
            sunDir[2] = moonDir[2]
        }

        Math3D.lerpColor(sunDiscColor, dayLight, floatArrayOf(1.0f, 0.56f, 0.22f), sunsetFactor)
        copyColor(fogColor, horizonColor)
        fogDensity = Math3D.lerp(0.0018f, 0.0025f, nightFactor * 0.7f + sunsetFactor * 0.3f)
    }

    private fun copyColor(dst: FloatArray, src: FloatArray) {
        dst[0] = src[0]; dst[1] = src[1]; dst[2] = src[2]
    }
}
