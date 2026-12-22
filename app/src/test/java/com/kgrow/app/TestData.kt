package com.kgrow.app

import com.kgrow.app.data.*
import kotlin.math.roundToInt
import kotlin.random.Random

/** Dados de demonstração usados nas imagens e nos testes de tela. */
object TestData {
    private const val DAY = 24L * 3600 * 1000

    /** Doze semanas de treino em V com progressão realista, água de hoje e medidas corporais. */
    fun demoData(now: Long): AppData {
        val rnd = Random(7)
        val pull = listOf("lat_pulldown" to 55.0, "chest_supported_row" to 50.0, "pullover_cable" to 25.0, "reverse_pec_deck" to 30.0, "lateral_raise_cable" to 7.5, "incline_curl" to 12.0)
        val push = listOf("incline_bench_db" to 26.0, "chest_press_machine" to 60.0, "lateral_raise_cable" to 7.5, "cable_crossover" to 15.0, "overhead_ext_cable" to 22.5, "triceps_pushdown" to 30.0)
        val legs = listOf("hack_squat" to 80.0, "rdl" to 70.0, "leg_curl_seated" to 45.0, "calf_standing" to 60.0, "cable_crunch" to 35.0)
        val arms = listOf("lateral_raise" to 10.0, "shoulder_press_machine" to 40.0, "reverse_pec_deck" to 30.0, "preacher_curl" to 25.0, "overhead_ext_cable" to 22.5, "hammer_curl" to 14.0)
        val days = listOf("V · Costas e bíceps" to pull, "V · Peito, ombros e tríceps" to push, "V · Pernas e abdômen" to legs, "V · Ombros e braços" to arms)
        val workouts = mutableListOf<Workout>()
        // Treinos em seg, ter, qui e sex das últimas 6 semanas, terminando ontem
        var t = now - 84 * DAY
        var i = 0
        while (t < now - DAY) {
            val dow = ((t / DAY) + 3) % 7 // 0 = segunda
            if (dow in listOf(0L, 1L, 3L, 4L)) {
                val week = ((t - (now - 84 * DAY)) / (7 * DAY)).toInt()
                // Semana 6 foi de deload: só dois treinos leves
                val deloadWeek = week == 6
                if (deloadWeek && dow >= 3L) { t += DAY; continue }
                val (name, list) = days[i % days.size]
                val start = t + 18L * 3600 * 1000 + rnd.nextLong(0, 3600_000)
                val exercises = list.map { (id, base) ->
                    // Ombros e costas evoluem bem; supino travado para o coach ter o que ajustar
                    val gain = if (id == "chest_press_machine") 0.0 else 0.016 * week
                    val w = (base * (1 + gain) / 2.5).roundToInt() * 2.5
                    val sets = List(if (deloadWeek) 1 else if (id.contains("lateral") || id == "lat_pulldown") 4 else 3) { s ->
                        WorkoutSet(weight = w, reps = (11 - s + rnd.nextInt(-1, 2)).coerceAtLeast(6), done = true, rpe = 8.0 + s * 0.5)
                    }
                    WorkoutExercise(exerciseId = id, sets = listOf(WorkoutSet(type = SetType.WARMUP, weight = (w * 0.5 / 2.5).roundToInt() * 2.5, reps = 10, done = true)) + sets, restSeconds = 90)
                }
                workouts += Workout(name = if (deloadWeek) "$name · Deload" else name, startedAt = start, endedAt = start + 62L * 60 * 1000 + rnd.nextLong(0, 900_000), exercises = exercises)
                i++
            }
            t += DAY
        }
        val body = (0..12).map { w ->
            BodyEntry(date = now - (84 - w * 7) * DAY, weightKg = 77.0 + w * 0.2, bodyFat = 16.0 - w * 0.15, waistCm = 83.0 - w * 0.1)
        }
        val water = listOf(500, 300, 500, 250, 400).mapIndexed { k, ml -> WaterEntry(time = now - (5 - k) * 3600_000L, ml = ml) }
        // O último treino terminou ontem: parte do corpo ainda está recuperando
        val shift = now - 20 * 3600_000L - workouts.maxOf { it.endedAt!! }
        val shifted = workouts.map { it.copy(startedAt = it.startedAt + shift, endedAt = it.endedAt!! + shift) }
        return AppData(
            routines = DailyPlanner.starterRoutines(),
            folders = listOf("Shape em V"),
            workouts = shifted.sortedByDescending { it.startedAt },
            body = body,
            water = water,
            favoriteExercises = setOf("lateral_raise_cable", "lat_pulldown", "incline_bench_db"),
            food = listOf(QuickFoods[2], QuickFoods[2], QuickFoods[7], QuickFoods[0], QuickFoods[1], QuickFoods[3], QuickFoods[4]).mapIndexed { k, f -> f.copy(date = now - (7 - k) * 1800_000L) },
        )
    }
}
