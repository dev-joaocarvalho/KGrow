package com.kgrow.app.ui.art

import com.kgrow.app.data.MuscleGroup

/** Mão descansando na cintura, para exercícios de um braço só. */
private val onHip: Limb = To(41f, 52f, 0.9f, 0.9f)

/** Elevação com o tronco inclinado para a frente, visto de frente: o tronco aparece encurtado. */
private fun bentFly(sit: Boolean): ExerciseArt {
    val y = if (sit) 70f else 58f
    val leg = if (sit) SIT else To(58f, ANKLE, 0.95f, 0.95f)
    return art(
        front(y, An(4f, 2f), leg, torso = 0.5f), front(y, An(92f, 96f), leg, torso = 0.5f),
        back = if (sit) listOf(seatFront(false, 78f)) else emptyList(), front = listOf(dbHands), still = 1f, muscles = listOf(MuscleGroup.SHOULDERS),
    )
}

/** Cabo que sobe do chão até as duas mãos. */
private val lowCable: Prop = { line(P(50f, 90f), mix(s.hand, s.hand2, 0.5f), 0.9f, c.weight); pulley(P(50f, 91f)) }

internal val shoulderArt: Arts = mapOf(
    "ohp" to { overhead(false, 14f, listOf(barHands(38f))) },
    "ohp_seated" to { overhead(true, 14f, listOf(barHands(38f))) },
    "smith_ohp" to { overhead(true, 14f, listOf(barHands(34f)), listOf(rail(12f), rail(88f))) },
    "ohp_db" to { overhead(true, 17f, listOf(dbHands)) },
    "ohp_db_standing" to { overhead(false, 17f, listOf(dbHands)) },
    "arnold_press" to {
        val turn: Prop = { dumbbell(s.hand, 90f, 0.7f + 0.3f * t); dumbbell(s.hand2, 90f, 0.7f + 0.3f * t) }
        overhead(true, 12f, listOf(turn), start = To(56f, 38f, 0.6f, 0.9f))
    },
    "shoulder_press_machine" to {
        val arms: Prop = {
            for ((h, x) in listOf(s.hand to 82f, s.hand2 to 18f)) {
                poly(P(x, 78f), P(x, h.y), h, w = 2.4f, color = c.gear)
                line(h - P(4f, 0f), h + P(4f, 0f), 3.2f, c.weight)
            }
        }
        overhead(true, 17f, emptyList(), listOf(arms))
    },
    "one_arm_db_press" to { overhead(false, 17f, listOf({ dumbbell(s.hand, 90f) }), arm2 = onHip) },
    "push_press" to {
        art(
            front(58f, To(64f, 30f, 0.95f, 0.95f), To(60f, ANKLE, 0.94f, 0.94f)), front(51f, To(63f, 1.5f), An(7f, 2f)),
            front = listOf(barHands(38f)), zoom = 0.84f,
        )
    },
    "handstand_push_up" to {
        art(
            hang(54f, 68f, 180f, To(56f, 92f), An(180f, 180f), toe = 180f), hang(54f, 79f, 180f, To(56f, 92f), An(180f, 180f), toe = 180f), zoom = 0.94f,
            back = listOf({ line(68f, 4f, 68f, FLOOR, 3f, c.soft) }),
        )
    },
    "lateral_raise" to { raiseFront(An(8f, 6f), An(88f, 84f)) },
    "seated_lateral_raise" to { raiseFront(An(10f, 6f), An(88f, 84f), sit = true) },
    "lateral_raise_cable" to {
        art(
            front(arm = An(-14f, -26f), arm2 = onHip), front(arm = An(86f, 82f), arm2 = onHip),
            back = listOf(towerAt(8f), cableFrom(12f, 88f)), front = listOf({ dot(s.hand, 2.8f, c.weight) }), still = 1f,
        )
    },
    "incline_lateral" to {
        val hang = An(30f, 60f)
        val leg = An(12f, 4f)
        art(
            front(51f, An(4f, 2f), leg, hang, lean = -30f, x = 58f), front(51f, An(92f, 88f), leg, hang, lean = -30f, x = 58f),
            back = listOf({ pad(P(47f, 60f), P(28f, 28f), 6f); post(44f, 56f); post(33f, 38f) }), front = listOf({ dumbbell(s.hand, 90f) }), still = 0.8f,
        )
    },
    "lying_lateral" to {
        val leg = An(90f, 90f)
        val under = An(102f, 96f)
        art(
            front(80f, An(88f, 90f), leg, under, An(-90f, -90f), lean = -88f, x = 54f), front(80f, An(176f, 180f), leg, under, An(-90f, -90f), lean = -88f, x = 54f),
            front = listOf({ dumbbell(s.hand, 90f) }), still = 0.8f,
        )
    },
    "front_raise" to {
        art(side(48f, 51f, 0f, An(4f, 6f), To(48f, ANKLE)), side(48f, 51f, 0f, An(88f, 90f), To(48f, ANKLE)), front = listOf(dbNeutral), still = 0.9f)
    },
    "plate_front_raise" to {
        art(
            side(48f, 51f, 0f, An(6f, 8f), To(48f, ANKLE)), side(48f, 51f, 0f, An(92f, 94f), To(48f, ANKLE)),
            front = listOf({ plate(s.hand + P(3f, 0f), 7.5f) }), still = 0.9f,
        )
    },
    "cable_front_raise" to {
        art(
            side(54f, 51f, 0f, An(-4f, 0f), To(54f, ANKLE)), side(54f, 51f, 0f, An(88f, 90f), To(54f, ANKLE)),
            back = listOf(towerAt(12f), cableFrom(16f, 88f)), front = listOf({ line(s.hand - P(0f, 3f), s.hand + P(0f, 3f), 2.6f, c.weight) }), still = 0.8f,
        )
    },
    "lateral_to_front" to { raiseFront(An(88f, 84f), An(20f, 4f), To(58f, 27f, 0.35f, 0.35f), still = 0f) },
    "scaption" to { raiseFront(An(10f, 6f), An(132f, 134f)) },
    "rear_delt_fly" to { bentFly(sit = false) },
    "seated_rear_delt" to { bentFly(sit = true) },
    "reverse_pec_deck" to {
        val bars: Prop = { for (h in listOf(s.hand, s.hand2)) line(P(h.x, 9f), h + P(0f, 3f), 2.2f, c.gear) }
        art(
            sitFront(An(88f, 92f, -0.2f, -0.2f), view = View.BACK), sitFront(An(90f, 92f), view = View.BACK),
            back = listOf(flyMachine, seatFront(true), bars), still = 1f,
        )
    },
    "cable_rear_delt_fly" to {
        art(
            behind(arm = An(80f, 100f, -0.5f, -0.7f)), behind(arm = An(94f, 96f)),
            back = listOf(
                towerAt(6f), towerAt(94f),
                { cable(P(10f, 14f), s.hand); cable(P(90f, 14f), s.hand2); pulley(P(10f, 14f)); pulley(P(90f, 14f)) },
            ),
            still = 1f,
        )
    },
    "face_pull" to {
        art(
            side(38f, 51f, -2f, To(64f, 25f), To(42f, ANKLE)), side(36f, 51f, -6f, To(44f, 15f, 0.8f, 0.9f, -1f), To(42f, ANKLE)),
            back = listOf(towerAt(90f), cableFrom(88f, 22f)), front = listOf({ line(s.hand, s.hand + P(5f, 0f), 2f, c.weight) }), still = 0.85f,
        )
    },
    "rope_rear_delt_row" to { cableRow(handY = 42f, endX = 40f, pull = 46f, bend = -1f) { line(s.hand, s.hand + P(5f, 0f), 2f, c.weight) } },
    "upright_row" to { uprightRow(listOf(barHands(32f))) },
    "band_pull_apart" to {
        art(front(arm = To(56f, 28f, 0.5f, 0.45f)), front(arm = An(90f, 90f)), front = listOf({ line(s.hand2, s.hand, 2f, c.weight) }), still = 0.9f)
    },
    "cuban_press" to { raiseFront(An(88f, 4f), An(92f, 178f), An(168f, 180f), zoom = 0.84f, still = 0.5f) },
    "external_rotation_cable" to {
        art(
            front(arm = An(4f, -84f, 1f, 0.95f), arm2 = onHip), front(arm = An(4f, 84f, 1f, 0.95f), arm2 = onHip),
            back = listOf(towerAt(8f), cableFrom(12f, 41f)), front = listOf({ line(s.hand - P(0f, 3f), s.hand + P(0f, 3f), 2.6f, c.weight) }), still = 0.9f,
        )
    },
    "kb_halo" to {
        art(
            front(arm = To(56f, 34f, 0.8f, 0.9f), arm2 = To(44f, 34f, 0.8f, 0.9f)), front(arm = To(68f, 18f), arm2 = To(60f, 15f)), front(arm = To(40f, 15f), arm2 = To(32f, 18f)),
            front = listOf({ kettlebell(mix(s.hand, s.hand2, 0.5f) + P(0f, -2f), 180f) }), still = 0.5f,
        )
    },
    "shrug" to { shrug(listOf(dbHands)) },
    "shrug_bb" to { shrug(listOf(barHands(36f))) },
    "behind_back_shrug" to { shrug(listOf(barHands(36f)), view = View.BACK) },
    "cable_shrug" to { shrug(listOf(barHands(18f, plates = false)), listOf(lowCable), An(2f, -2f)) },
    "machine_shrug" to {
        val arms: Prop = {
            for ((h, x) in listOf(s.hand to 88f, s.hand2 to 12f)) {
                line(P(x, 80f), h, 2.6f, c.gear); line(h - P(3.6f, 0f), h + P(3.6f, 0f), 3.2f, c.weight); post(x, 80f)
            }
        }
        shrug(listOf(arms))
    },
    "db_upright_row" to { uprightRow(listOf(dbHands)) },
    "cable_upright_row" to { uprightRow(listOf(barHands(16f, plates = false)), listOf(lowCable)) },
)
