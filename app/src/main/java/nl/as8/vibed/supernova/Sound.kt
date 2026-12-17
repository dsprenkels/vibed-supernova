package nl.as8.vibed.supernova

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/**
 * Plays a short piano-like tone for a key. The tone is built from a few harmonics with a
 * fast attack and a decaying tail, so the app needs no sound files.
 */
class KeySound {
    private val rate = 44100
    private val cache = java.util.concurrent.ConcurrentHashMap<Int, ShortArray>()
    /** Building a tone and starting audio happen off the main thread, so taps never stutter. */
    private val worker = java.util.concurrent.Executors.newSingleThreadExecutor()
    /** A few recent tones keep ringing (no hard cut-off clicks); older ones are released. */
    private val playing = ArrayDeque<AudioTrack>()

    fun play(midi: Int) {
        worker.execute { quietly { start(midi) } }
    }

    private fun start(midi: Int) {
        val pcm = cache.getOrPut(midi) { synth(midi) }
        while (playing.size >= 3) playing.removeFirst().let { t -> quietly { t.stop(); t.release() } }
        playing.addLast(AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * 2)
            .build()
            .also { it.write(pcm, 0, pcm.size); it.play() })
    }

    fun release() {
        worker.execute { while (playing.isNotEmpty()) playing.removeFirst().let { t -> quietly { t.release() } } }
        worker.shutdown()
    }

    private fun synth(midi: Int): ShortArray {
        val f = 440.0 * 2.0.pow((midi - 69) / 12.0)
        val n = (rate * 1.2).toInt()
        val harmonics = harmonics(midi).withIndex().filter { (h, _) -> f * (h + 1) < 18000 }
        val v = DoubleArray(n)
        var peak = 1e-9
        for (i in 0 until n) {
            val t = i.toDouble() / rate
            var x = 0.0
            for ((h, a) in harmonics) {
                // Higher harmonics die out faster, like a struck string.
                x += a * exp(-t * decay(h)) * sin(2 * PI * f * (h + 1) * t)
            }
            val attack = minOf(1.0, t / 0.005)
            val release = if (t > 1.1) (1.2 - t) / 0.1 else 1.0
            v[i] = x * attack * release
            peak = maxOf(peak, abs(v[i]))
        }
        // Every key about equally loud through a phone speaker: scale to the same heard
        // loudness, but never past what the samples can hold.
        val gain = minOf(10.0.pow((TARGET_DB - loudnessDb(f, harmonics)) / 20), 0.95 / peak)
        return ShortArray(n) { i -> (v[i] * gain * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort() }
    }

    private fun decay(h: Int) = 2.5 + h * 1.8

    /**
     * Overtone strengths. Low notes get more and stronger overtones: a phone speaker can't
     * play their fundamental, so the ear hears their pitch from the overtones, like the
     * bright bass strings of a real piano. High notes stay mellow.
     */
    private fun harmonics(midi: Int): List<Double> {
        val t = ((midi - 36) / 48.0).coerceIn(0.0, 1.0)
        val p = 0.55 + 0.75 * t
        return List(if (midi < 60) 10 else 6) { h -> 1.0 / (h + 1.0).pow(p) }
    }

    /** Roughly how loud a tone sounds from a phone: the ear's A-weighting times a small speaker's bass roll-off. */
    private fun loudnessDb(f: Double, harmonics: List<IndexedValue<Double>>): Double {
        var e = 0.0
        for ((h, a) in harmonics) {
            val fh = f * (h + 1)
            val w = aWeight(fh) * speaker(fh)
            e += (a * w).pow(2) / (2 * decay(h))
        }
        return 10 * log10(e)
    }

    private fun aWeight(f: Double): Double {
        val f2 = f * f
        val ra = 12194.0.pow(2) * f2 * f2 / ((f2 + 20.6.pow(2)) * sqrt((f2 + 107.7.pow(2)) * (f2 + 737.9.pow(2))) * (f2 + 12194.0.pow(2)))
        return ra * 10.0.pow(2.0 / 20)
    }

    private fun speaker(f: Double): Double { val r = (f / 450).pow(2); return r / sqrt(1 + r * r) }

    private companion object {
        /** About 3 dB under the middle keys before this change, so the top keys come down and the low ones up. */
        const val TARGET_DB = -16.0
    }
}

/** Runs [f] and ignores any error: a missing click sound must never crash a lesson. */
private inline fun quietly(f: () -> Unit) {
    try { f() } catch (ignored: Exception) { }
}
