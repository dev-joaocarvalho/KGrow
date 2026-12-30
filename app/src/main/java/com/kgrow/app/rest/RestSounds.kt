package com.kgrow.app.rest

import android.content.ContentResolver
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import androidx.annotation.RawRes
import com.kgrow.app.R
import com.kgrow.app.data.RestSound

/**
 * Sons do descanso, criados para o app. Com fone de ouvido o aviso sai no fone, junto da música, que abaixa por um
 * instante; no alto-falante ele segue o volume e o modo silencioso das notificações.
 */
object RestSounds {
    private var player: MediaPlayer? = null
    private var focus: AudioFocusRequest? = null

    @RawRes
    private fun res(s: RestSound): Int? = when (s) {
        RestSound.MARIMBA -> R.raw.rest_marimba
        RestSound.SINO -> R.raw.rest_sino
        RestSound.CRISTAL -> R.raw.rest_cristal
        RestSound.SUAVE -> R.raw.rest_suave
        RestSound.DIGITAL -> R.raw.rest_digital
        RestSound.BOXE -> R.raw.rest_boxe
        RestSound.GONGO -> R.raw.rest_gongo
        RestSound.SYSTEM, RestSound.NONE -> null
    }

    /** Endereço do som para o canal de notificação. Pelo nome, porque o número do recurso muda a cada versão do app. */
    fun uri(context: Context, s: RestSound): Uri? = when (s) {
        RestSound.NONE -> null
        RestSound.SYSTEM -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        else -> Uri.parse("${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/raw/rest_${s.name.lowercase()}")
    }

    fun play(context: Context, s: RestSound) {
        val source = uri(context, s) ?: return stop()
        start(context, res(s), source, usage(context))
    }

    /** Amostra nos ajustes: toca pelo volume de mídia, para ser ouvida mesmo com o celular no silencioso. */
    fun preview(context: Context, s: RestSound) {
        val source = uri(context, s) ?: return stop()
        start(context, res(s), source, AudioAttributes.USAGE_MEDIA)
    }

    /** Três toques curtos, um por segundo, nos 3 segundos finais. */
    fun playCountdown(context: Context) = start(context, R.raw.rest_contagem, null, usage(context))

    fun stop() {
        val p = player
        player = null
        runCatching { p?.release() }
        focus?.let { f -> focus = null; runCatching { audio?.abandonAudioFocusRequest(f) } }
    }

    private var audio: AudioManager? = null

    private val headphones = setOf(
        AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, 26 /* TYPE_BLE_HEADSET */, 23 /* TYPE_HEARING_AID */,
    )

    private fun usage(context: Context): Int {
        val am = context.getSystemService(AudioManager::class.java)
        val onEar = runCatching { am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in headphones } }.getOrDefault(false)
        return if (onEar) AudioAttributes.USAGE_MEDIA else AudioAttributes.USAGE_NOTIFICATION_EVENT
    }

    /** O som é um extra: se o aparelho recusar, o descanso segue normalmente. */
    private fun start(context: Context, @RawRes raw: Int?, source: Uri?, usage: Int) {
        stop()
        val attrs = AudioAttributes.Builder().setUsage(usage).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        val am = context.getSystemService(AudioManager::class.java)
        audio = am
        runCatching {
            val p = MediaPlayer()
            player = p
            p.setAudioAttributes(attrs)
            if (raw != null) context.resources.openRawResourceFd(raw).use { p.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            else p.setDataSource(context, source!!)
            p.setOnPreparedListener {
                if (player !== p) return@setOnPreparedListener
                val f = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attrs).build()
                focus = f
                runCatching { am.requestAudioFocus(f) }
                runCatching { p.start() }.onFailure { stop() }
            }
            p.setOnCompletionListener { if (player === p) stop() }
            p.setOnErrorListener { _, _, _ -> if (player === p) stop(); true }
            p.prepareAsync()
        }.onFailure { stop() }
    }
}
