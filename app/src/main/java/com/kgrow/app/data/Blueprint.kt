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
 * Bases: 10 séries ou mais por semana, com retorno decrescente (ACSM 2026; Pelland 2026), até ~11 por músculo em cada
 * treino (Remmert 2026), o que pede 2 ou mais dias por músculo; descanso acima de 60–90 s (Singer 2024); parar perto
 * da falha (Robinson 2024; Refalo 2024); carga livre entre 5 e 30 repetições (Lopez 2021);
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
                    3 -> "3 treinos de corpo inteiro trabalham cada músculo 3 vezes na semana, com poucas séries por dia e cada uma rendendo mais."
                    4 -> "4 treinos, superior e inferior, dividem 10 a 20 séries por músculo em 2 dias. Num dia só, o que passa de 11 séries quase não rende (Remmert, 2026)."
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
        else Recommended(75, "75 min", "75 min cabem 5 a 7 exercícios com 2 a 3 min de descanso nos pesados. Treinar correndo, com menos de 1 min, rende menos (Singer, 2024).")
    }

    fun daysNote(s: Settings, n: Int): String? {
        val rec = days(s).value
        return when {
            n == rec -> null
            n == 2 -> "Com 2 dias o app faz corpo inteiro e cada músculo treina 2 vezes. Funciona bem, só com menos volume. O ideal para você é $rec."
            n == 3 -> "Com 3 dias o app faz corpo inteiro e cada músculo treina 3 vezes. Dá ótimo resultado, só com menos volume. O ideal para você é $rec."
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

    /** Séries por exercício em cada opção: a média que o plano da pessoa dá, conferida nos testes. */
    fun setsLabel(s: Settings, style: SetStyle): String {
        val full = s.split == Split.FULL_BODY
        // De 6 a 8 repetições o descanso é maior, e no treino mais curto do iniciante cabem menos séries
        val short = s.repStyle == RepStyle.HEAVY
        val n = if (s.experience == Experience.BEGINNER) if (full) (if (short) listOf("2", "2 a 3", "3 a 4") else listOf("2", "3", "4")) else listOf("2", "2 a 3", "3")
        else if (full) listOf("2 a 3", "3 a 4", "4 a 5") else listOf("2 a 3", "3", "3 a 4")
        return n[style.ordinal]
    }

    fun setsNote(s: Settings): String? = when (s.setStyle) {
        SetStyle.IDEAL -> null
        SetStyle.FEW -> "Treino mais curto, mas com menos volume na semana, então cresce um pouco menos. O ideal para você é ${setsLabel(s, SetStyle.IDEAL)}."
        SetStyle.MANY -> "Mais séries em menos exercícios: o total do treino fica parecido, só com menos variedade. O ideal para você é ${setsLabel(s, SetStyle.IDEAL)}."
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
        val vol = if (s.experience == Experience.BEGINNER) "7 a 15 séries por músculo na semana, o bastante para quem começa" else "10 a 20 séries por músculo na semana"
        val how = when (s.split) {
            Split.FULL_BODY -> "corpo inteiro a cada treino"
            Split.UPPER_LOWER -> "superior e inferior, 2 vezes cada"
            Split.PUSH_PULL_LEGS -> if (s.weeklyGoal == 5) "puxar, empurrar, pernas e um superior completo" else "puxar, empurrar e pernas"
        }
        add(PlanRule("Divisão", "Com ${s.weeklyGoal} dias: $how. Assim cada músculo treina ${if (s.weeklyGoal == 3) "3 vezes" else "cerca de 2 vezes"} na semana, sem passar do que rende num dia só."))
        val less = if (s.setStyle == SetStyle.FEW) " Com menos séries por exercício, como você escolheu, fica um pouco abaixo disso." else ""
        add(PlanRule("Volume", vol + (if (prio.isNotEmpty()) ", com mais em $prio, o seu foco." else ", divididas por igual.") + less))
        add(PlanRule("Esforço", "Pare cada série com 0 a 3 repetições de reserva: perto da falha, sem precisar chegar nela. O app mostra a reserva certa."))
        add(PlanRule("Repetições", if (s.repStyle == RepStyle.VARIED)
            "6 a 12 nos exercícios pesados e 10 a 20 nos isolados. De 5 a 30 o músculo cresce igual quando o esforço é alto; essa faixa só cansa menos."
            else "${s.repStyle.label}, como você escolheu. ${s.repStyle.detail}"))
        add(PlanRule("Progressão", "O app diz o peso de cada série. No fim dela, marque quantas repetições ainda dava: ele acerta o peso da próxima na hora."))
        add(PlanRule("Descanso", "2 a 2,5 min nos pesados e 1,5 min nos isolados. O cronômetro já vem no tempo certo e avisa com som."))
        add(PlanRule("Ciclo", "$acc semanas subindo o esforço e 1 semana leve para baixar o cansaço sem perder músculo, tudo automático."))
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
