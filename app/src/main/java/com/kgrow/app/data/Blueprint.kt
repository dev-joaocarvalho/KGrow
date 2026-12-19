package com.kgrow.app.data

import kotlin.math.abs

/** Uma escolha recomendada e o porquê, em linguagem simples. */
data class Recommended<T>(val value: T, val title: String, val why: String)

/** Uma regra do plano: o que fazer, já com os números da pessoa. */
data class PlanRule(val title: String, val text: String)

/**
 * O melhor plano para a pessoa, pela evidência atual em hipertrofia para naturais.
 * No primeiro acesso deixa marcado o que a ciência indica, com o motivo, para a pessoa só seguir.
 *
 * Bases: frequência de 2× por músculo na semana (Schoenfeld 2016), 10–20 séries semanais (Schoenfeld 2017),
 * descanso de 2–3 min nos compostos (Schoenfeld 2016), parar perto da falha (Refalo 2023),
 * ritmo de peso de 0,25–0,5%/semana no bulking (Iraki 2019) e 0,5–1% no cutting (Helms 2014).
 */
object Blueprint {

    /** IMC com um desconto para quem já treina: em quem tem mais músculo, IMC alto nem sempre é gordura. */
    private fun leanBmi(s: Settings, body: List<BodyEntry>): Double? = s.bmi(body)?.let {
        it - when (s.experience) {
            Experience.BEGINNER -> 0.0
            Experience.INTERMEDIATE -> 1.0
            Experience.ADVANCED -> 2.0
        }
    }

    private fun weeklyKg(s: Settings, body: List<BodyEntry>, goal: BodyGoal): String? {
        val w = Nutrition.currentWeight(s, body) ?: return null
        val kg = w * s.copy(goal = goal).goalRatePct() / 100
        return fmtNum(abs(kg), 2) + " kg"
    }

    fun goal(s: Settings, body: List<BodyEntry>): Recommended<BodyGoal> {
        val b = leanBmi(s, body)
        val imc = s.bmi(body)?.let { "IMC de ${fmtNum(it, 1)}" }
        val beginner = s.experience == Experience.BEGINNER
        val bulk = weeklyKg(s, body, BodyGoal.BULK)?.let { " (cerca de +$it por semana)" } ?: ""
        val cut = weeklyKg(s, body, BodyGoal.CUT)?.let { " (cerca de −$it por semana)" } ?: ""
        fun recomp(start: String) = Recommended(
            BodyGoal.RECOMP, "Recomposição",
            "$start comer na manutenção com proteína alta já faz ganhar músculo e perder gordura ao mesmo tempo. É a fase em que isso mais funciona.",
        )
        return when {
            b == null -> if (beginner) recomp("Começando agora,") else Recommended(
                BodyGoal.BULK, "Bulking limpo",
                "Para quem já treina, um superávit pequeno$bulk é o que mais rende músculo com pouca gordura.",
            )
            b >= 30 -> Recommended(
                BodyGoal.CUT, "Cutting",
                "Com $imc, secar primeiro é o melhor caminho: com treino pesado e proteína alta você perde gordura$cut sem perder músculo, e o shape aparece.",
            )
            b >= 26 -> if (beginner) recomp("Com $imc e começando agora,") else Recommended(
                BodyGoal.CUT, "Cutting",
                "Com $imc, um cutting de 8 a 12 semanas$cut deixa o shape definido e prepara um bulking limpo depois.",
            )
            b >= 23.5 && beginner -> recomp("Com $imc e começando agora,")
            else -> Recommended(
                BodyGoal.BULK, "Bulking limpo",
                "Com $imc você tem espaço para crescer: um superávit pequeno$bulk é o que mais acelera o ganho de músculo para natural, com pouca gordura.",
            )
        }
    }

    fun days(s: Settings): Recommended<Int> {
        val age = s.age ?: 30
        var n = when (s.experience) {
            Experience.BEGINNER -> 3
            Experience.INTERMEDIATE -> 4
            Experience.ADVANCED -> 5
        }
        if (age >= 60) n = n.coerceAtMost(3) else if (age >= 50) n = n.coerceAtMost(4)
        if (s.goal == BodyGoal.CUT) n = n.coerceAtMost(4)
        val why = buildString {
            append(
                when (n) {
                    3 -> "3 treinos já trabalham cada músculo cerca de 2 vezes por semana, o que rende mais do que 1 vez (Schoenfeld, 2016)."
                    4 -> "4 treinos dividem 10 a 20 séries por músculo em 2 estímulos na semana, a faixa que mais faz crescer (Schoenfeld, 2017)."
                    else -> "5 treinos espalham o volume alto que o avançado precisa sem sessões longas e cansativas."
                },
            )
            when {
                s.goal == BodyGoal.CUT -> append(" No cutting, o treino pesado é o sinal para manter o músculo; a dieta e os passos tiram a gordura.")
                age >= 50 -> append(" Com $age anos, os dias livres entre os treinos garantem a recuperação.")
                s.experience == Experience.BEGINNER -> append(" Para quem começa, mais dias só aumentam o cansaço, não o ganho.")
                else -> {}
            }
        }
        return Recommended(n, "$n dias por semana", why)
    }

    fun minutes(s: Settings): Recommended<Int> {
        val short = s.experience == Experience.BEGINNER || (s.age ?: 30) >= 60
        return if (short) Recommended(60, "60 min", "60 min bastam agora: menos exercícios, mais técnica e o volume a que seu corpo responde melhor.")
        else Recommended(75, "75 min", "75 min cabem 5 a 7 exercícios com 2 a 3 min de descanso nos pesados. Descansar o suficiente faz crescer mais do que treinar correndo (Schoenfeld, 2016).")
    }

    fun daysNote(s: Settings, n: Int): String? {
        val rec = days(s).value
        return when {
            n == rec -> null
            n == 2 -> "Com 2 dias cada músculo treina só 1 vez por semana. Funciona, mas cresce menos. O ideal para você é $rec."
            n < rec -> "Dá resultado, mas com menos volume na semana. O ideal para você é $rec."
            s.experience == Experience.BEGINNER && n >= 5 -> "Para iniciante, $n dias passam do ponto: a recuperação vira o limite e o ganho não aumenta."
            else -> "Mais dias não trazem mais músculo sozinhos. O coach distribui o volume e coloca descanso quando precisar."
        }
    }

    fun minutesNote(s: Settings, n: Int): String? {
        val rec = minutes(s).value
        return when {
            n == rec -> null
            n < rec -> "Treino mais curto: o coach corta os exercícios extras para caber. O volume ideal pede $rec min."
            else -> "Passar de $rec min não traz mais músculo. O coach usa só o tempo que o treino pede."
        }
    }

    /** Resultado esperado por mês para natural, para alinhar a expectativa. */
    fun expectedGain(s: Settings, body: List<BodyEntry>): String? {
        val w = Nutrition.currentWeight(s, body) ?: return null
        val g = s.realisticMuscleGainKg(w)
        return "${fmtNum(g.start, 1)} a ${fmtNum(g.endInclusive, 1)} kg de músculo por mês"
    }

    /** As regras do plano, já com os números da pessoa. Seguindo só isso, o resultado vem. */
    fun rules(s: Settings, body: List<BodyEntry>): List<PlanRule> = buildList {
        val prio = s.focus.priority.joinToString(" e ") { it.label.lowercase() }
        val acc = Periodization.accumulationWeeks(s.experience)
        add(PlanRule("Volume", "10 a 20 séries por músculo na semana" + if (prio.isNotEmpty()) ", com mais em $prio, o seu foco." else ", divididas por igual."))
        add(PlanRule("Esforço", "Pare cada série com 0 a 3 repetições de reserva: perto da falha, sem precisar chegar nela. O app mostra a reserva certa."))
        add(PlanRule("Repetições", "6 a 12 nos exercícios pesados e 10 a 20 nos isolados. Todas as faixas fazem crescer quando o esforço é alto."))
        add(PlanRule("Progressão", "Fez o topo das repetições em todas as séries? Suba a carga. O app já sugere o peso de cada série."))
        add(PlanRule("Descanso", "2 a 3 min nos pesados e 1 a 1,5 min nos isolados. O cronômetro já vem no tempo certo."))
        add(PlanRule("Ciclo", "$acc semanas subindo o esforço e 1 semana de deload, tudo automático."))
        Nutrition.targets(s, body)?.let { m ->
            val perMeal = proteinPerMeal(m.proteinG, m.weightKg, s.mealsPerDay)
            val pace = weeklyKg(s, body, s.goal)
            val weight = when (s.goal) {
                BodyGoal.BULK -> " Meta: ganhar cerca de $pace por semana; mais do que isso vira gordura."
                BodyGoal.CUT -> " Meta: perder cerca de $pace por semana, sem sacrificar músculo."
                else -> " Meta: peso estável; a balança muda pouco, o espelho muda."
            }
            add(PlanRule("Dieta", "${String.format(java.util.Locale("pt", "BR"), "%,d", m.kcal)} kcal e ${m.proteinG} g de proteína por dia, cerca de $perMeal g em cada uma das ${s.mealsPerDay} refeições.$weight"))
        }
        add(PlanRule("Passos", if (s.goal == BodyGoal.CUT) "8 a 12 mil por dia: queima gordura sem atrapalhar a recuperação do treino." else "7 a 10 mil por dia, para a saúde e para controlar a gordura."))
        add(PlanRule("Sono", "7 a 9 horas. Dormir pouco reduz o ganho de músculo e aumenta a perda dele na dieta."))
        add(PlanRule("Creatina", "3 a 5 g por dia, todo dia, em qualquer horário. É o suplemento com mais evidência."))
    }
}
