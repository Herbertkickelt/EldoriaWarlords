package com.eldoria.warlords.ui

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Endlose Ambient-Musik ohne Assets: ein 4-Akkord-Loop (Am–F–C–G) wird
 * zur Laufzeit synthetisiert (Sägezahn-arme Sinus-Stimmen mit Hüllkurve)
 * und per AudioTrack im LOOP_MODE_STATIC endlos abgespielt.
 */
object Music {

    private var track: AudioTrack? = null
    var enabled: Boolean = true

    private val CHORDS = listOf(
        doubleArrayOf(220.0, 261.63, 329.63),          // Am
        doubleArrayOf(174.61, 220.0, 261.63),          // F
        doubleArrayOf(130.81, 164.81, 196.0),          // C
        doubleArrayOf(196.0, 246.94, 293.66)           // G
    )

    fun start() {
        if (!enabled || track != null) return
        runCatching {
            val sr = 22050
            val chordDur = 2.4
            val samples = (sr * chordDur * CHORDS.size).toInt()
            val buf = ShortArray(samples)
            var i = 0
            for (chord in CHORDS) {
                val n = (sr * chordDur).toInt()
                for (j in 0 until n) {
                    val t = j.toDouble() / sr
                    val env = min(1.0, min(t / 0.4, (chordDur - t) / 0.5))
                    var v = 0.0
                    chord.forEachIndexed { k, f ->
                        // Grundton + Oktave, leichte Verzögerung je Stimme
                        val tt = t + k * 0.06
                        v += (sin(2 * PI * f * tt) + 0.5 * sin(2 * PI * f * 2 * tt)) / (3 + k)
                    }
                    buf[i] = (v * env * 5200).toInt().toShort()
                    i++
                }
            }
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sr)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(buf.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(buf, 0, buf.size)
            track.setLoopPoints(0, buf.size, -1)
            track.play()
            this.track = track
        }
    }

    fun stop() {
        runCatching {
            track?.stop()
            track?.release()
        }
        track = null
    }
}
