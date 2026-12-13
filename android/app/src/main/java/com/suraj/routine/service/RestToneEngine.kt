package com.suraj.routine.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.net.Uri
import com.suraj.routine.R
import com.suraj.routine.data.RoutineRepository
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

data class SoundPresetMeta(
    val id: String,
    val title: String,
    val subtitle: String
)

/**
 * Port of openGym's RestTone.java + rest-sounds.js alongside Suraj's original R.raw.timer_chime (default)
 * and user-uploaded custom audio files. Plays cleanly over USAGE_ALARM even with screen locked.
 */
object RestToneEngine {

    private const val RATE = 22050
    private const val TAIL_SEC = 0.45

    private val BRIGHT = doubleArrayOf(1.0, 0.6, 0.35, 0.2)
    private val BELL = doubleArrayOf(1.0, 0.25, 0.5, 0.1, 0.3)
    private val SINE = doubleArrayOf(1.0)

    private val CHIME_NOTES = arrayOf(
        doubleArrayOf(1319.0, 0.16, 0.0),
        doubleArrayOf(988.0, 0.16, 0.22),
        doubleArrayOf(1319.0, 0.5, 0.44)
    )
    private val BELL_NOTES = arrayOf(
        doubleArrayOf(1319.0, 0.9, 0.0),
        doubleArrayOf(1047.0, 1.3, 0.4)
    )
    private val BEEP_NOTES = arrayOf(
        doubleArrayOf(1760.0, 0.08, 0.0),
        doubleArrayOf(1760.0, 0.08, 0.13),
        doubleArrayOf(1760.0, 0.08, 0.40),
        doubleArrayOf(1760.0, 0.08, 0.53)
    )
    private val WHISTLE_NOTES = arrayOf(
        doubleArrayOf(1300.0, 0.16, 0.0, 2100.0),
        doubleArrayOf(1500.0, 0.42, 0.22, 2500.0)
    )
    private val SOFT_NOTES = arrayOf(
        doubleArrayOf(659.0, 0.4, 0.0),
        doubleArrayOf(784.0, 0.4, 0.2),
        doubleArrayOf(988.0, 0.8, 0.4)
    )

    val BUILTIN_SOUNDS = listOf(
        SoundPresetMeta("suraj_default", "Suraj Original (Default)", "Signature 3s warning + gym chime"),
        SoundPresetMeta("chime", "Chime", "openGym high-low-high harmonic triad"),
        SoundPresetMeta("classic", "Classic Beeps", "Traditional triple tone (880 / 1320 Hz)"),
        SoundPresetMeta("bell", "Gym Bell", "Two bright metallic strikes"),
        SoundPresetMeta("beep", "Watch Beep", "Crisp double sports-watch beeps"),
        SoundPresetMeta("whistle", "Coach Whistle", "Rising two-note referee whistle"),
        SoundPresetMeta("soft", "Soft Rise", "Gentle sine tones for headphones")
    )

    private var activeMediaPlayer: MediaPlayer? = null

    fun playEndSound(context: Context, repository: RoutineRepository, soundId: String, includeWarningPreview: Boolean = false) {
        stopAny()
        if (soundId == "suraj_default") {
            playSurajDefault(context, includeWarningPreview)
            return
        }

        // Check custom uploaded sound file
        val customFile = repository.getCustomSoundFile(soundId)
        if (customFile != null) {
            playCustomFile(context, customFile)
            return
        }

        // Otherwise synthesize openGym built-in PCM sound on background thread
        Thread {
            playPcmSamples(renderBuiltIn(soundId))
        }.start()
    }

    private fun playSurajDefault(context: Context, previewWarningFirst: Boolean) {
        try {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            if (previewWarningFirst) {
                val warn = MediaPlayer.create(context, R.raw.countdown_warning)
                warn?.setAudioAttributes(attrs)
                warn?.setOnCompletionListener {
                    it.release()
                    val chime = MediaPlayer.create(context, R.raw.timer_chime)
                    chime?.setAudioAttributes(attrs)
                    chime?.setOnCompletionListener { c -> c.release() }
                    activeMediaPlayer = chime
                    chime?.start()
                }
                activeMediaPlayer = warn
                warn?.start()
            } else {
                val chime = MediaPlayer.create(context, R.raw.timer_chime)
                chime?.setAudioAttributes(attrs)
                chime?.setOnCompletionListener { it.release() }
                activeMediaPlayer = chime
                chime?.start()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun playCustomFile(context: Context, file: java.io.File) {
        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(context, Uri.fromFile(file))
                prepare()
                setOnCompletionListener { it.release() }
                start()
            }
            activeMediaPlayer = player
        } catch (_: Exception) {
            Thread { playPcmSamples(renderBuiltIn("chime")) }.start()
        }
    }

    fun stopAny() {
        try {
            activeMediaPlayer?.stop()
            activeMediaPlayer?.release()
            activeMediaPlayer = null
        } catch (_: Exception) {
        }
    }

    private fun renderBuiltIn(kind: String): ShortArray {
        val raw = when (kind) {
            "classic" -> renderBeeps()
            "bell" -> renderNotes(BELL_NOTES, 0.55, 0.0, BELL)
            "beep" -> renderNotes(BEEP_NOTES, 0.80, 0.80, BRIGHT)
            "whistle" -> renderNotes(WHISTLE_NOTES, 0.70, 0.55, SINE)
            "soft" -> renderNotes(SOFT_NOTES, 0.35, 0.0, SINE)
            else -> renderNotes(CHIME_NOTES, 0.90, 0.60, BRIGHT)
        }
        val tailSamples = (TAIL_SEC * RATE).toInt()
        val out = ShortArray(raw.size + tailSamples)
        raw.copyInto(out)
        return out
    }

    private fun playPcmSamples(samples: ShortArray) {
        var track: AudioTrack? = null
        try {
            val byteSize = samples.size * 2
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val fmt = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(RATE)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            track = AudioTrack(attrs, fmt, byteSize, AudioTrack.MODE_STATIC, AudioManager.AUDIO_SESSION_ID_GENERATE)
            track.write(samples, 0, samples.size)
            track.play()
            val sleepMs = (samples.size * 1000L) / RATE + 150L
            Thread.sleep(sleepMs)
        } catch (_: Exception) {
        } finally {
            runCatching { track?.stop(); track?.release() }
        }
    }

    private fun renderNotes(notes: Array<DoubleArray>, peak: Double, hold: Double, harmonics: DoubleArray): ShortArray {
        var end = 0.0
        for (n in notes) end = max(end, n[2] + n[1])
        val mix = DoubleArray(ceil(end * RATE).toInt())
        val norm = wavePeak(harmonics)
        for (n in notes) {
            val freq = n[0]
            val dur = n[1]
            val to = if (n.size > 3) n[3] else freq
            val start = (n[2] * RATE).roundToInt()
            val len = (dur * RATE).toInt()
            for (s in 0 until len) {
                val idx = start + s
                if (idx >= mix.size) break
                val t = s.toDouble() / RATE
                val cycles = freq * t + (to - freq) * t * t / (2.0 * dur)
                var wave = 0.0
                for (k in harmonics.indices) {
                    wave += harmonics[k] * sin(2.0 * PI * cycles * (k + 1))
                }
                mix[idx] += wave / norm * envelope(t, dur, peak, hold)
            }
        }
        return ShortArray(mix.size) { i ->
            max(-32767.0, min(32767.0, (mix[i] * 32767.0))).roundToInt().toShort()
        }
    }

    private fun envelope(t: Double, dur: Double, peak: Double, hold: Double): Double {
        val floor = 0.001
        val attack = 0.02
        val holdEnd = max(attack, dur * hold)
        return when {
            t < 0 -> 0.0
            t < attack -> floor * (peak / floor).pow(t / attack)
            t < holdEnd -> peak
            t < dur -> peak * (floor / peak).pow((t - holdEnd) / max(0.001, dur - holdEnd))
            else -> 0.0
        }
    }

    private fun wavePeak(harmonics: DoubleArray): Double {
        var peakVal = 0.0
        for (i in 0 until 4096) {
            val x = 2.0 * PI * i / 4096.0
            var v = 0.0
            for (k in harmonics.indices) v += harmonics[k] * sin((k + 1) * x)
            peakVal = max(peakVal, abs(v))
        }
        return peakVal.coerceAtLeast(1e-6)
    }

    private fun renderBeeps(): ShortArray {
        val freqs = intArrayOf(880, 880, 1320)
        val durs = doubleArrayOf(0.15, 0.15, 0.40)
        val gaps = doubleArrayOf(0.10, 0.10, 0.0)
        var total = 0
        for (i in freqs.indices) total += (RATE * (durs[i] + gaps[i])).toInt()
        val out = ShortArray(total)
        var pos = 0
        for (i in freqs.indices) {
            val n = (RATE * durs[i]).toInt()
            val g = (RATE * gaps[i]).toInt()
            val fade = max(1, RATE / 200)
            for (s in 0 until n) {
                val env = when {
                    s < fade -> s.toDouble() / fade
                    s > n - fade -> (n - s).toDouble() / fade
                    else -> 1.0
                }
                val wave = sin(2.0 * PI * freqs[i] * s / RATE)
                out[pos++] = max(-32767.0, min(32767.0, wave * env * 0.85 * 32767.0)).roundToInt().toShort()
            }
            pos += g
        }
        return out
    }
}

