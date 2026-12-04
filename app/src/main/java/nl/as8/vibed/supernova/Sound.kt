package nl.as8.vibed.supernova

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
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
        val harmonics = doubleArrayOf(1.0, 0.5, 0.28, 0.14, 0.07)
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / rate
            var v = 0.0
            for ((h, a) in harmonics.withIndex()) {
                // Higher harmonics die out faster, like a struck string.
                v += a * exp(-t * (2.5 + h * 1.8)) * sin(2 * PI * f * (h + 1) * t)
            }
            val attack = minOf(1.0, t / 0.005)
            val release = if (t > 1.1) (1.2 - t) / 0.1 else 1.0
            out[i] = (v * attack * release * 0.32 * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }
}

/** Runs [f] and ignores any error: a missing click sound must never crash a lesson. */
private inline fun quietly(f: () -> Unit) {
    try { f() } catch (ignored: Exception) { }
}
