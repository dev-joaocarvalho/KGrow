package com.kgrow.app.data

import java.time.LocalDate
import kotlin.math.roundToInt

fun AppData.waterOn(day: LocalDate): Int = water.filter { it.time.toLocalDate() == day }.sumOf { it.ml }

fun AppData.waterToday(): List<WaterEntry> {
    val today = LocalDate.now()
    return water.filter { it.time.toLocalDate() == today }.sortedByDescending { it.time }
}

/** Total por dia dos últimos [days] dias, do mais antigo para hoje. */
fun AppData.waterByDay(days: Int): List<Pair<LocalDate, Int>> {
    val today = LocalDate.now()
    val totals = water.groupBy { it.time.toLocalDate() }.mapValues { (_, v) -> v.sumOf { it.ml } }
    return (days - 1 downTo 0).map { i -> today.minusDays(i.toLong()).let { it to (totals[it] ?: 0) } }
}

/** Dias seguidos batendo a meta; hoje só entra na conta depois de batida. */
fun AppData.waterStreak(goal: Int): Int {
    if (goal <= 0) return 0
    val totals = water.groupBy { it.time.toLocalDate() }.mapValues { (_, v) -> v.sumOf { it.ml } }
    var day = LocalDate.now()
    if ((totals[day] ?: 0) < goal) day = day.minusDays(1)
    var n = 0
    while ((totals[day] ?: 0) >= goal) { n++; day = day.minusDays(1) }
    return n
}

/** Recomendação usual de 35 ml por kg, arredondada para 50 ml. */
fun suggestedWaterGoal(weightKg: Double): Int = ((weightKg * 35) / 50).roundToInt() * 50

fun fmtWater(ml: Int): String = if (ml >= 1000) "${fmtNum(ml / 1000.0)} L" else "$ml ml"
