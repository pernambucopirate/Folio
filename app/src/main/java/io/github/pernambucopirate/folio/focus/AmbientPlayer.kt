package io.github.pernambucopirate.folio.focus

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import io.github.pernambucopirate.folio.data.AmbientSound
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Sons ambientes gerados na hora (sem arquivos de áudio): chuva, lareira e ruídos.
 * Toca em uma thread própria com AudioTrack em modo streaming.
 */
class AmbientPlayer {

    @Volatile private var running = false
    @Volatile private var volume = 0.6f
    @Volatile var sound: AmbientSound = AmbientSound.NONE
        private set
    private var thread: Thread? = null
    private var track: AudioTrack? = null

    val isPlaying: Boolean get() = running

    fun play(newSound: AmbientSound, vol: Float) {
        setVolume(vol)
        if (newSound == AmbientSound.NONE) { stop(); return }
        if (running && newSound == sound) return
        stop()
        sound = newSound
        running = true
        thread = Thread({ loop(newSound) }, "folio-sound").apply { isDaemon = true; start() }
    }

    fun setVolume(v: Float) {
        volume = v.coerceIn(0f, 1f)
        runCatching { track?.setVolume(volume) }
    }

    fun stop() {
        running = false
        thread?.let { runCatching { it.join(500) } }
        thread = null
        sound = AmbientSound.NONE
    }

    private fun loop(kind: AmbientSound) {
        val rate = 44_100
        val minBuf = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
        val t = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(rate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(maxOf(minBuf * 2, 16_384))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (e: Exception) {
            running = false
            return
        }
        track = t
        val frames = 2048
        val buf = ShortArray(frames * 2)
        val left = Synth(kind, rate, Random(1))
        val right = Synth(kind, rate, Random(2))
        var fade = 0f
        try {
            t.setVolume(volume)
            t.play()
            while (running) {
                for (i in 0 until frames) {
                    if (fade < 1f) fade = (fade + 1f / (rate * 2f)).coerceAtMost(1f) // entra em 2 s
                    buf[i * 2] = toShort(left.next() * fade)
                    buf[i * 2 + 1] = toShort(right.next() * fade)
                }
                if (t.write(buf, 0, buf.size) < 0) break
            }
            // Sai suavemente
            for (step in 0 until 8) {
                val g = 1f - (step + 1) / 8f
                for (i in 0 until frames) {
                    buf[i * 2] = toShort(left.next() * g)
                    buf[i * 2 + 1] = toShort(right.next() * g)
                }
                t.write(buf, 0, buf.size)
            }
        } catch (_: Exception) {
        } finally {
            runCatching { t.stop() }
            runCatching { t.release() }
            if (track === t) track = null
        }
    }

    private fun toShort(x: Float): Short = (x.coerceIn(-1f, 1f) * 32_000f).toInt().toShort()

    /** Um canal de som. Cada canal tem seu próprio ruído para soar "aberto". */
    private class Synth(val kind: AmbientSound, val rate: Int, val rnd: Random) {
        // pink (Paul Kellet)
        var b0 = 0f; var b1 = 0f; var b2 = 0f
        // brown
        var brown = 0f
        // eventos (gotas / estalos)
        var evAmp = 0f; var evDecay = 0f; var evLp = 0f; var hpPrev = 0f; var hpOut = 0f
        var pop = 0f; var popDecay = 0f
        var lfo = rnd.nextFloat() * 6.28f
        var low = 0f

        fun white() = rnd.nextFloat() * 2f - 1f

        fun pink(): Float {
            val w = white()
            b0 = 0.99765f * b0 + w * 0.0990460f
            b1 = 0.96300f * b1 + w * 0.2965164f
            b2 = 0.57000f * b2 + w * 1.0526913f
            return (b0 + b1 + b2 + w * 0.1848f) * 0.11f
        }

        fun brownNoise(): Float {
            brown = (brown + 0.02f * white()) / 1.02f
            return brown * 3.2f
        }

        fun highPass(x: Float): Float {
            hpOut = 0.97f * (hpOut + x - hpPrev)
            hpPrev = x
            return hpOut
        }

        fun next(): Float = when (kind) {
            AmbientSound.PINK -> pink() * 0.8f
            AmbientSound.BROWN -> brownNoise() * 0.9f
            AmbientSound.RAIN -> rain()
            AmbientSound.FIRE -> fire()
            AmbientSound.NONE -> 0f
        }

        private fun rain(): Float {
            lfo += (0.08f * 6.28f) / rate
            val gust = 0.75f + 0.25f * sin(lfo)
            val bed = pink() * 0.55f * gust
            // gotas: ~30 por segundo, curtas e agudas
            if (rnd.nextFloat() < 30f / rate) {
                evAmp = 0.15f + rnd.nextFloat() * 0.45f
                evDecay = exp(-1f / (rate * (0.004f + rnd.nextFloat() * 0.01f)))
            }
            val drop = highPass(white()) * evAmp
            evAmp *= evDecay
            low = 0.995f * low + 0.005f * brownNoise()
            return bed + drop + low * 0.4f
        }

        private fun fire(): Float {
            val rumble = brownNoise() * 0.55f
            // estalos: ~7 por segundo, bem curtos
            if (rnd.nextFloat() < 7f / rate) {
                evAmp = 0.25f + rnd.nextFloat() * 0.7f
                evDecay = exp(-1f / (rate * (0.0008f + rnd.nextFloat() * 0.003f)))
            }
            // estouros mais graves de vez em quando
            if (rnd.nextFloat() < 0.6f / rate) {
                pop = 0.5f + rnd.nextFloat() * 0.4f
                popDecay = exp(-1f / (rate * 0.02f))
            }
            val crackle = highPass(white()) * evAmp
            evAmp *= evDecay
            evLp = 0.8f * evLp + 0.2f * white()
            val popSound = evLp * pop
            pop *= popDecay
            val hiss = pink() * 0.08f
            return rumble + crackle + popSound + hiss
        }
    }
}
