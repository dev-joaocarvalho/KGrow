package com.kgrow.app.data

import java.time.LocalDate

/**
 * Semana atual do mesociclo.
 *
 * Para naturais, o que mais funciona é um bloco de algumas semanas em que o esforço e o volume sobem aos poucos,
 * seguido de uma semana de deload para dissipar a fadiga e consolidar os ganhos:
 * - semana 1: entra com mais repetições de reserva (o corpo se adapta ao volume);
 * - semanas do meio: reserva normal; na segunda metade, +1 série nos músculos prioritários;
 * - última semana: mais perto da falha;
 * - deload: metade das séries, mesma carga, 3–4 repetições de reserva.
 */
data class CycleWeek(
    /** Semana do ciclo, começando em 1. */
    val week: Int,
    /** Semanas de treino antes do deload. */
    val accumulation: Int,
    val deload: Boolean,
    /** Somado à reserva (RIR) prescrita: +1 = mais longe da falha, −1 = mais perto. */
    val rirOffset: Int,
    /** Séries a mais no primeiro exercício de cada músculo prioritário. */
    val extraSets: Int,
) {
    val length get() = accumulation + 1
    val label get() = if (deload) "Deload" else "Semana $week de $length"

    val phase: String
        get() = when {
            deload -> "Deload planejado"
            week == 1 -> "Adaptação"
            week == accumulation -> "Pico do ciclo"
            extraSets > 0 -> "Volume subindo"
            else -> "Construção"
        }

    val detail: String
        get() = when {
            deload -> "Metade das séries, mesma carga e 3–4 repetições de reserva. A fadiga baixa e a força aparece na semana seguinte."
            week == 1 -> "Começo do ciclo: pare com uma repetição a mais de reserva para o corpo se acostumar ao volume."
            week == accumulation -> "Última semana antes do deload: chegue bem perto da falha e tente bater recordes."
            extraSets > 0 -> "Uma série a mais nos músculos prioritários. É a fase que mais gera estímulo no ciclo."
            else -> "Reserva normal e progressão de carga ou repetições a cada treino."
        }

    /** Reserva alvo resumida para mostrar no app. */
    val rirTarget: String
        get() = when {
            deload -> "3–4"
            rirOffset > 0 -> "2–3"
            rirOffset < 0 -> "0–1"
            else -> "1–2"
        }
}

object Periodization {

    /** Semanas de acúmulo antes do deload: quem treina há mais tempo acumula fadiga mais rápido. */
    fun accumulationWeeks(e: Experience) = when (e) {
        Experience.BEGINNER -> 6
        Experience.INTERMEDIATE -> 5
        Experience.ADVANCED -> 4
    }

    /**
     * Calcula a semana do ciclo pelo histórico: conta as semanas de treino seguidas antes da atual.
     * Uma semana fraca (menos de 2 treinos ou de 25 séries) ou de deload reinicia o ciclo,
     * então férias, doença ou um deload feito por conta própria já contam como pausa.
     */
    fun current(workouts: List<Workout>, s: Settings, now: Long = System.currentTimeMillis()): CycleWeek {
        val acc = accumulationWeeks(s.experience)
        val thisWeek = s.startOfWeek(now.toLocalDate())
        var completed = 0
        var start: LocalDate = thisWeek.minusWeeks(1)
        while (completed < 52) {
            val end = start.plusWeeks(1)
            val inWeek = workouts.filter { val d = it.startedAt.toLocalDate(); !d.isBefore(start) && d.isBefore(end) }
            val sets = inWeek.sumOf { w -> w.exercises.sumOf { e -> e.sets.count { it.done && it.type != SetType.WARMUP } } }
            val deloads = inWeek.count { it.name.contains("deload", ignoreCase = true) }
            if (inWeek.size < 2 || sets < 25 || deloads * 2 >= inWeek.size) break
            completed++
            start = start.minusWeeks(1)
        }
        // Quem pulou o deload começa um ciclo novo em vez de ficar preso nele
        val week = completed % (acc + 1) + 1
        val deload = week > acc
        return CycleWeek(
            week = week,
            accumulation = acc,
            deload = deload,
            rirOffset = when {
                deload -> 0
                week == 1 -> 1
                week == acc -> -1
                else -> 0
            },
            extraSets = if (!deload && s.experience != Experience.BEGINNER && week > (acc + 1) / 2) 1 else 0,
        )
    }

    /** Desloca uma faixa de reserva como "1–2" ou "0–2"; textos livres ficam como estão. */
    fun shiftRir(rir: String, offset: Int): String {
        if (offset == 0) return rir
        val nums = Regex("\\d+").findAll(rir).map { it.value.toInt() }.toList()
        if (nums.isEmpty()) return rir
        val shifted = nums.map { (it + offset).coerceAtLeast(0) }.distinct()
        return shifted.joinToString("–")
    }
}
