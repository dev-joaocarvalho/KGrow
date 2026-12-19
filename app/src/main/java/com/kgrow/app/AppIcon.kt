package com.kgrow.app

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.kgrow.app.data.Settings
import kotlin.math.abs
import kotlin.math.min

/**
 * Troca o ícone do app para acompanhar a cor de destaque. Cada cor tem um
 * activity-alias no manifesto e só um deles fica ativo por vez.
 */
object AppIcon {

    /** Atalho ligado de fábrica no manifesto (o ícone branco). */
    private const val DEFAULT_ICON = "Prata"

    private val icons = listOf(
        "Lima" to 0xFFB6FF3B,
        "Menta" to 0xFF3BFFB0,
        "Azul" to 0xFF38BDF8,
        "Indigo" to 0xFF818CF8,
        "Roxo" to 0xFFC084FC,
        "Rosa" to 0xFFF472B6,
        "Vermelho" to 0xFFFF5C5C,
        "Laranja" to 0xFFFF8A3D,
        "Amarelo" to 0xFFFFD43B,
        "Prata" to 0xFFE5E5E5,
    )

    private fun hsv(color: Long): FloatArray =
        FloatArray(3).also { android.graphics.Color.colorToHSV(color.toInt(), it) }

    /** Ícone mais próximo da cor: cores sem saturação viram prata, as demais vão pelo matiz. */
    private fun nearest(color: Long): String {
        icons.firstOrNull { it.second == color }?.let { return it.first }
        val (h, s, v) = hsv(color).let { Triple(it[0], it[1], it[2]) }
        if (s < 0.18f || v < 0.2f) return "Prata"
        return icons.filter { it.first != "Prata" }.minBy { (_, c) ->
            val d = abs(hsv(c)[0] - h)
            min(d, 360f - d)
        }.first
    }

    fun accentOf(context: Context, s: Settings): Long =
        if (s.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            context.getColor(android.R.color.system_accent1_200).toLong() and 0xFFFFFFFFL
        else s.accent

    fun apply(context: Context, s: Settings) {
        val target = nearest(accentOf(context, s))
        val pm = context.packageManager
        val enabled = icons.filter { (name, _) ->
            val state = pm.getComponentEnabledSetting(component(context, name))
            state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                (state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && name == DEFAULT_ICON)
        }.map { it.first }
        if (enabled == listOf(target)) return
        // Ativa o novo antes de desligar os outros para o app nunca ficar sem ícone.
        runCatching {
            pm.setComponentEnabledSetting(component(context, target), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
            icons.filter { it.first != target }.forEach { (name, _) ->
                pm.setComponentEnabledSetting(component(context, name), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
            }
        }
    }

    private fun component(context: Context, name: String) = ComponentName(context.packageName, "com.kgrow.app.Launcher$name")
}
