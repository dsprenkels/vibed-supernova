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
    private val cache = HashMap<Int, ShortArray>()
    private var track: AudioTrack? = null

    fun play(midi: Int) {
        val pcm = cache.getOrPut(midi) { synth(midi) }
        track?.runCatching { stop(); release() }
        track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * 2)
            .build()
            .also { it.write(pcm, 0, pcm.size); it.play() }
    }

    fun release() { track?.runCatching { release() }; track = null }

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
