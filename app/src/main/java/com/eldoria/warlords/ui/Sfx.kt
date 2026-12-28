package com.eldoria.warlords.ui

import android.media.AudioManager
import android.media.ToneGenerator

/**
 * Mini-Sound-Engine ohne Assets: kurze Systemtöne (ToneGenerator) für
 * Aktionen. Über GameSettings.sound schaltbar.
 */
object Sfx {

    private var tg: ToneGenerator? = null
    var enabled: Boolean = true

    private fun tone(type: Int, ms: Int) {
        if (!enabled) return
        runCatching {
            val generator = tg ?: ToneGenerator(AudioManager.STREAM_MUSIC, 55).also { tg = it }
            generator.startTone(type, ms)
        }
    }

    fun click() = tone(ToneGenerator.TONE_PROP_BEEP, 40)
    fun coin() = tone(ToneGenerator.TONE_PROP_BEEP, 60)
    fun battle() = tone(ToneGenerator.TONE_PROP_BEEP2, 160)
    fun win() = tone(ToneGenerator.TONE_PROP_ACK, 220)
    fun loss() = tone(ToneGenerator.TONE_SUP_ERROR, 220)
    fun build() = tone(ToneGenerator.TONE_CDMA_CONFIRM, 90)

    fun release() {
        runCatching { tg?.release() }
        tg = null
    }
}
