package com.example.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural PCM sound effects engine for gunfire, metallic crashes, explosions, horns, and UI clicks.
 */
class SoundEngine {
    @Volatile
    var muted: Boolean = false

    private val sampleRate = 22050
    private val executor = Executors.newSingleThreadExecutor()

    private val akSamples: ShortArray by lazy { synthGunshot(durationSec = 0.14f, punchFreq = 145f, noiseMix = 0.78f, decay = 22f) }
    private val m4Samples: ShortArray by lazy { synthGunshot(durationSec = 0.11f, punchFreq = 210f, noiseMix = 0.72f, decay = 28f) }
    private val pistolSamples: ShortArray by lazy { synthGunshot(durationSec = 0.09f, punchFreq = 290f, noiseMix = 0.65f, decay = 36f) }
    private val crashSamples: ShortArray by lazy { synthCrash() }
    private val explosionSamples: ShortArray by lazy { synthExplosion() }
    private val hornSamples: ShortArray by lazy { synthHorn() }
    private val reloadSamples: ShortArray by lazy { synthClick() }
    private val eatSamples: ShortArray by lazy { synthEat() }
    private val cashSamples: ShortArray by lazy { synthCash() }
    private val wastedSamples: ShortArray by lazy { synthWasted() }
    private val sirenSamples: ShortArray by lazy { synthSiren() }

    fun playAkShot() = play(akSamples, 0.72f)
    fun playM4Shot() = play(m4Samples, 0.64f)
    fun playPistolShot() = play(pistolSamples, 0.58f)
    fun playCrash(intensity: Float = 0.8f) = play(crashSamples, intensity.coerceIn(0.25f, 1f) * 0.85f)
    fun playExplosion() = play(explosionSamples, 0.95f)
    fun playHorn() = play(hornSamples, 0.48f)
    fun playWeaponSwitch() = play(reloadSamples, 0.45f)
    fun playEat() = play(eatSamples, 0.55f)
    fun playCash() = play(cashSamples, 0.55f)
    fun playWasted() = play(wastedSamples, 0.85f)
    fun playSirenBlip() = play(sirenSamples, 0.34f)

    private fun play(samples: ShortArray, volume: Float) {
        if (muted) return
        executor.execute {
            try {
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(samples.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(samples, 0, samples.size)
                track.setVolume(volume)
                track.play()
                val ms = (samples.size * 1000L / sampleRate) + 40L
                Thread.sleep(ms)
                track.stop()
                track.release()
            } catch (_: Throwable) {
                // Gracefully ignore audio errors on headless environments
            }
        }
    }

    private fun synthGunshot(durationSec: Float, punchFreq: Float, noiseMix: Float, decay: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        var phase = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * decay)
            val freq = punchFreq * (0.4f + 1.2f * exp(-t * 35f))
            phase += (2f * PI.toFloat() * freq) / sampleRate
            val tone = sin(phase)
            val noise = Random.nextFloat() * 2f - 1f
            val s = ((tone * (1f - noiseMix) + noise * noiseMix) * env * 0.95f).coerceIn(-1f, 1f)
            out[i] = (s * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthCrash(): ShortArray {
        val count = (sampleRate * 0.28f).toInt()
        val out = ShortArray(count)
        var low = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 11f)
            val noise = Random.nextFloat() * 2f - 1f
            low = low * 0.72f + noise * 0.28f
            val clang = sin(t * 2f * PI.toFloat() * (190f + 70f * sin(t * 48f))) * 0.35f
            val s = ((low * 0.75f + clang) * env).coerceIn(-1f, 1f)
            out[i] = (s * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthExplosion(): ShortArray {
        val count = (sampleRate * 0.75f).toInt()
        val out = ShortArray(count)
        var low = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 4.5f)
            val noise = Random.nextFloat() * 2f - 1f
            low = low * 0.86f + noise * 0.14f
            val boom = sin(t * 2f * PI.toFloat() * (68f * exp(-t * 2.5f))) * 0.55f
            val s = ((low * 0.95f + boom) * env * 1.1f).coerceIn(-1f, 1f)
            out[i] = (s * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthHorn(): ShortArray {
        val count = (sampleRate * 0.22f).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = if (t < 0.02f) t / 0.02f else if (t > 0.18f) (0.22f - t) / 0.04f else 1f
            val s = (sin(t * 2f * PI.toFloat() * 392f) * 0.45f + sin(t * 2f * PI.toFloat() * 494f) * 0.45f) * env * 0.6f
            out[i] = (s * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthClick(): ShortArray {
        val count = (sampleRate * 0.05f).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 70f)
            val s = sin(t * 2f * PI.toFloat() * 980f) * env * 0.7f
            out[i] = (s * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthEat(): ShortArray {
        val count = (sampleRate * 0.24f).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val pulse = if ((t * 14f).toInt() % 2 == 0) 1f else 0.15f
            val env = exp(-t * 7f) * pulse
            val noise = Random.nextFloat() * 2f - 1f
            val s = (noise * 0.45f + sin(t * 2f * PI.toFloat() * 260f) * 0.3f) * env
            out[i] = (s * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthCash(): ShortArray {
        val count = (sampleRate * 0.22f).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val freq = if (t < 0.09f) 988f else 1318f
            val env = exp(-t * 14f)
            val s = sin(t * 2f * PI.toFloat() * freq) * env * 0.65f
            out[i] = (s * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthWasted(): ShortArray {
        val count = (sampleRate * 0.85f).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 2.8f)
            val freq = 140f * exp(-t * 1.1f)
            val s = (sin(t * 2f * PI.toFloat() * freq) * 0.8f + (Random.nextFloat() * 2f - 1f) * 0.12f) * env
            out[i] = (s.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthSiren(): ShortArray {
        val count = (sampleRate * 0.36f).toInt()
        val out = ShortArray(count)
        var phase = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val freq = 680f + sin(t * 2f * PI.toFloat() * 2.8f) * 260f
            phase += (2f * PI.toFloat() * freq) / sampleRate
            val env = if (t < 0.03f) t / 0.03f else if (t > 0.30f) (0.36f - t) / 0.06f else 1f
            val s = sin(phase) * env * 0.42f
            out[i] = (s * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    fun shutdown() {
        executor.shutdownNow()
    }
}
