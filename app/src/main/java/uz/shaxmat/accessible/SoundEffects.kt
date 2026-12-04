package uz.shaxmat.accessible

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural Wooden Chess & Mechanical Clock Sound Synthesizer (16-bit PCM)
 * - playPiecesPour(): Sound of wooden chess pieces pouring/settling onto a table at game start
 * - playWoodMove(): Crisp "taq" sound of a wooden chess piece hitting the board
 * - playWoodCapture(): Sharper double-knock for capturing a piece
 * - playClockTick(): Subtle mechanical clock "chiq" tick every second on the player's turn
 */
object SoundEffects {
    private const val SAMPLE_RATE = 22050

    private val pourSamples: ShortArray by lazy { generatePiecesPour() }
    private val moveSamples: ShortArray by lazy { generateWoodKnock(195.0, 460.0, 0.055, 0.85) }
    private val captureSamples: ShortArray by lazy { generateWoodCapture() }
    private val tickSamples: ShortArray by lazy { generateClockTick() }

    fun playPiecesPour() = playAsync(pourSamples)
    fun playWoodMove() = playAsync(moveSamples)
    fun playWoodCapture() = playAsync(captureSamples)
    fun playClockTick() = playAsync(tickSamples)

    private fun playAsync(samples: ShortArray) {
        thread(isDaemon = true) {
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
                            .setSampleRate(SAMPLE_RATE)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(samples.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(samples, 0, samples.size)
                track.play()
                Thread.sleep((samples.size * 1000L / SAMPLE_RATE) + 60)
                track.stop()
                track.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun generateWoodKnock(f1: Double, f2: Double, durationSec: Double, amp: Double): ShortArray {
        val n = (SAMPLE_RATE * durationSec).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * 85.0)
            val clickEnv = exp(-t * 320.0)
            val body = 0.65 * sin(2.0 * PI * f1 * t) + 0.35 * sin(2.0 * PI * f2 * t)
            val noise = (Random.nextDouble() * 2.0 - 1.0) * 0.45 * clickEnv
            val sample = ((body * env + noise) * amp).coerceIn(-1.0, 1.0)
            out[i] = (sample * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun generateWoodCapture(): ShortArray {
        val first = generateWoodKnock(240.0, 560.0, 0.045, 0.9)
        val second = generateWoodKnock(170.0, 390.0, 0.055, 0.7)
        val gap = (SAMPLE_RATE * 0.028).toInt()
        val out = ShortArray(gap + second.size)
        for (i in first.indices) {
            if (i < out.size) out[i] = first[i]
        }
        for (i in second.indices) {
            val idx = gap + i
            val mixed = (out[idx].toInt() + second[i].toInt()).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[idx] = mixed.toShort()
        }
        return out
    }

    private fun generateClockTick(): ShortArray {
        val n = (SAMPLE_RATE * 0.022).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * 240.0)
            val tone = 0.55 * sin(2.0 * PI * 1850.0 * t) + 0.45 * sin(2.0 * PI * 3200.0 * t)
            val click = (Random.nextDouble() * 2.0 - 1.0) * 0.35
            val sample = ((tone + click) * env * 0.42).coerceIn(-1.0, 1.0)
            out[i] = (sample * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun generatePiecesPour(): ShortArray {
        val totalSamples = (SAMPLE_RATE * 0.95).toInt()
        val mix = DoubleArray(totalSamples)
        val rng = Random(42)

        // 20 cascading wooden impacts settling onto a table
        for (k in 0 until 20) {
            val startSec = 0.02 + k * 0.036 + rng.nextDouble() * 0.025
            val startIdx = (startSec * SAMPLE_RATE).toInt()
            val f1 = 190.0 + rng.nextDouble() * 230.0
            val f2 = f1 * 2.2 + rng.nextDouble() * 140.0
            val amp = (0.55 - k * 0.018).coerceAtLeast(0.18)
            val knock = generateWoodKnock(f1, f2, 0.048, amp)
            for (i in knock.indices) {
                val idx = startIdx + i
                if (idx < totalSamples) {
                    mix[idx] += knock[i].toDouble() / Short.MAX_VALUE
                }
            }
        }

        val out = ShortArray(totalSamples)
        for (i in 0 until totalSamples) {
            out[i] = (mix[i].coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }
}
