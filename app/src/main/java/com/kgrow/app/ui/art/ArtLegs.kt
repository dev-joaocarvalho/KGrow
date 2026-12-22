package com.kgrow.app.ui.art

import com.kgrow.app.ui.art.Load.*

private val down: Limb = An(2f, 4f)
private val dbNear: Prop = { dumbbell(s.hand, 90f) }

/** Trilho do Smith passando pela barra nas costas. */
private val railOnBack: Prop = {
    val x = s.spine(0.97f, -5f).x
    line(x, 5f, x, FLOOR, 2f, c.soft)
    for (i in 0..7) line(x - 2.4f, 12f + i * 10f, x, 12f + i * 10f, 1.2f, c.soft)
}

/** Hack: as costas deslizam no trilho inclinado. */
private fun hack(extra: List<Prop> = emptyList()): ExerciseArt {
    val hold = On(4f, 5f, 0.8f, 0.9f)
    val sled: Prop = {
        val b = s.front * -8.4f
        pad(s.spine(-0.1f) + b, s.spine(1.1f) + b, 5f)
        dot(s.spine(1.02f, 3f) + s.up * 3.4f, 3f, c.gear)
    }
    return art(
        side(43f, 51f, -30f, hold, To(66f, 80f), toe = 60f), side(50f, 65f, -30f, hold, To(66f, 80f), toe = 60f),
        back = listOf({ line(10f, 22f, 52f, 94f, 2.2f, c.soft); line(P(58f, 90f), P(80f, 78f), 4.4f, c.gear); line(70f, 85f, 70f, 94f, 2.2f, c.soft) }, sled),
        front = extra, still = 0.85f,
    )
}

/** Leg press a 45 graus; com [calf], só o tornozelo se mexe. */
internal fun legPress(calf: Boolean = false, extra: List<Prop> = emptyList()): ExerciseArt {
    val sled: Prop = {
        val u = P(0.707f, -0.707f)
        val n = P(0.707f, 0.707f)
        val m = s.foot + u * 3.6f - n
        line(m - n * 11f, m + n * 9f, 4.4f, c.gear)
        line(m, m + u * 11f, 2.4f, c.gear)
        plate(m + u * 11f, 7f)
    }
    val seat: Prop = { line(52f, 94f, 92f, 54f, 2.2f, c.soft); post(28f, 74f); pad(P(40f, 84f), P(14f, 62f), 5f); pad(P(40f, 84f), P(48f, 78f), 5f) }
    val hold = An(20f, 40f)
    val far = side(40f, 75f, -52f, hold, To(67f, 47f), toe = if (calf) -160f else -135f)
    val near = if (calf) far.copy(toe = -195f) else far.copy(leg = To(56f, 58f))
    return art(far, near, back = listOf(seat, sled), front = extra, still = if (calf) 1f else 0.8f)
}

/** Detalhe no canto: posição dos pés vista de cima. */
private fun feet(gap: Float): Prop = {
    box(78f, 6f, 18f, 18f, 5f, c.soft)
    for (g in listOf(-1f, 1f)) shape(capsule(P(87f + gap * g, 11.5f), 2f, P(87f + gap * g, 18.5f), 1.6f), c.body)
}

/** Rolo de uma máquina, preso a um eixo e encostado perto do tornozelo. */
private fun ankleRoll(px: Float, py: Float, k: Float): Prop = {
    val d0 = (s.foot - s.leg.b).unit()
    val r = s.foot - d0 * 3f + d0.turn * k
    line(P(px, py), r, 2.2f, c.gear); dot(P(px, py), 2.6f, c.gear); dot(r, 3.6f, c.gear)
}

/** Cadeira extensora e flexora. */
private fun legMachine(from: Limb, to: Limb, roller: Float, rest: Limb? = null, extra: List<Prop> = emptyList()): ExerciseArt {
    val hold = To(42f, 64f)
    return art(
        side(41f, 61f, -10f, hold, from, leg2 = rest), side(41f, 61f, -10f, hold, to, leg2 = rest),
        back = listOf(
            seatSide(41f, 61f, -10f, 30f), { line(28f, 94f, 62f, 94f, 2.4f, c.soft); line(58f, 70f, 58f, 94f, 2f, c.soft) },
            ankleRoll(62f, 62f, roller),
        ) + extra,
        still = 0.9f,
    )
}

internal val quadArt: Arts = mapOf(
    "squat" to { squat(holdBack, mid = listOf(barOnBack)) },
    "wide_squat" to {
        art(
            front(55f, To(67f, 32f, 0.8f, 0.8f), To(72f, ANKLE)), front(70f, To(67f, 48f, 0.8f, 0.8f), To(74f, ANKLE), torso = 0.95f),
            back = listOf({ barbell(s.spine(0.98f, -10f), s.spine(0.98f, 10f), 38f) }), still = 1f,
        )
    },
    "box_squat" to { squat(holdBack, lean = 30f, hipLow = P(32f, 68f), mid = listOf(barOnBack), back = listOf({ box(14f, 74f, 22f, 20f, 2f, c.gear) })) },
    "smith_squat" to { squat(holdBack, lean = 16f, hipLow = P(39f, 70f), mid = listOf(barOnBack), back = listOf(railOnBack), foot = 54f) },
    "front_squat" to { squat(An(84f, 232f, 0.9f, 0.8f), lean = 20f, hipLow = P(36f, 70f), front = listOf({ plate(s.spine(0.98f, 7f), 7.5f) })) },
    "goblet_squat" to { squat(On(9f, -5f, 0.8f, 0.9f), lean = 18f, hipLow = P(36f, 70f), front = listOf({ dumbbell(s.hand + P(1.5f, 0f), 0f) })) },
    "zercher_squat" to { squat(An(20f, 128f), lean = 24f, hipLow = P(36f, 70f), front = listOf({ plate(s.arm.b + P(4f, -1.6f), 7.5f) })) },
    "overhead_squat" to { squat(An(176f, 178f), An(172f, 176f), lean = 22f, hipLow = P(36f, 70f), mid = listOf({ plate(s.hand + P(0f, -1f), 8.5f) }), zoom = 0.82f) },
    "bb_hack_squat" to { squat(An(-14f, -6f), An(-30f, -8f), lean = 26f, hipLow = P(37f, 68f), back = listOf({ plate(s.hand, 9f) })) },
    "db_squat" to { squat(down, lean = 28f, back = listOf(farDumbbell), front = listOf(dbNear)) },
    "sumo_squat_db" to {
        art(
            front(56f, To(52f, 60f), To(74f, ANKLE)), front(70f, To(52f, 75f), To(76f, ANKLE)),
            front = listOf({ dumbbell(mix(s.hand, s.hand2, 0.5f) + P(0f, 4.5f), 0f) }), still = 0.8f,
        )
    },
    "bw_squat" to { squat(An(10f, 14f), An(84f, 90f), lean = 34f) },
    "jump_squat" to {
        art(
            side(36f, 68f, 38f, An(-34f, -20f), To(48f, ANKLE), head = -14f), side(48f, 41f, 0f, An(150f, 164f), To(47f, 80f), toe = 30f),
            back = listOf({ if (t > 0.3f) for (x in listOf(40f, 48f, 56f)) line(x, 90f, x, 86f, 1f, c.soft) }), still = 0.9f, zoom = 0.94f,
        )
    },
    "pistol_squat" to {
        art(
            side(47f, 51f, 2f, An(60f, 80f), To(48f, ANKLE), leg2 = An(30f, 20f)), side(37f, 72f, 34f, An(76f, 86f), To(48f, ANKLE), leg2 = An(88f, 92f), head = -10f),
            front = listOf({ kettlebell(s.hand) }), still = 1f,
        )
    },
    "sissy_squat" to {
        art(
            side(48f, 51f, 0f, To(66f, 40f, 0.95f), An(0f, 0f)), side(42f, 66f, -32f, To(66f, 40f), An(62f, -44f), toe = 60f),
            back = listOf({ post(66f, 34f); line(62f, 40f, 70f, 40f, 2.6f, c.gear) }), still = 1f,
        )
    },
    "hack_squat" to { hack() },
    "narrow_hack" to { hack(listOf(feet(2.6f))) },
    "leg_press" to { legPress() },
    "narrow_leg_press" to { legPress(extra = listOf(feet(2.6f))) },
    "leg_extension" to { legMachine(An(90f, -8f), An(90f, 84f), -3.4f) },
    "single_leg_extension" to { legMachine(An(90f, -8f), An(90f, 84f), -3.4f, rest = An(90f, -8f)) },
    "bulgarian_split" to {
        val lead = To(62f, ANKLE)
        val rear = To(16f, 70f)
        art(
            side(46f, 53f, 4f, down, lead, leg2 = rear, toe2 = -60f), side(43f, 69f, 5f, down, lead, leg2 = rear, toe2 = -60f),
            back = listOf(flatBench(2f, 26f, 75f), farDumbbell), front = listOf(dbNear), still = 1f,
        )
    },
    "lunge" to { lunge(down, front = listOf(dbNear), back = listOf(farDumbbell)) },
    "bb_lunge" to { lunge(holdBack, mid = listOf(barOnBack)) },
    "walking_lunge" to { walkLunge(holdBack, listOf(barOnBack)) },
    "bw_walking_lunge" to { walkLunge(On(5f, -20f, 0.9f, 0.9f)) },
    "db_rear_lunge" to {
        lunge(
            down, front = listOf(dbNear), back = listOf(farDumbbell), rear = To(18f, 88f), lead = To(58f, ANKLE),
            start = side(56f, 51f, 0f, down, To(58f, ANKLE), leg2 = To(56f, ANKLE)), low = P(40f, 69f),
        )
    },
    "db_step_up" to {
        art(
            side(38f, 53f, 14f, down, To(62f, 72f), leg2 = To(34f, ANKLE)), side(60f, 32f, 2f, down, To(62f, 72f), leg2 = To(62f, 70f)),
            back = listOf({ box(50f, 75f, 34f, 19f, 2f, c.gear) }, farDumbbell), front = listOf(dbNear), still = 0.1f, zoom = 0.92f,
        )
    },
    "smith_split_squat" to { lunge(holdBack, mid = listOf(barOnBack), back = listOf(railOnBack)) },
    "box_jump" to {
        art(
            side(26f, 68f, 38f, An(-40f, -30f), To(34f, ANKLE), head = -14f), side(46f, 40f, 20f, An(120f, 140f), An(80f, -30f), toe = 60f),
            side(60f, 44f, 22f, An(70f, 84f), To(68f, 67f), head = -10f),
            back = listOf({ box(54f, 70f, 34f, 24f, 2f, c.gear) }), still = 1f,
        )
    },
)

/** Afundo andando: a perna de trás passa para a frente. */
private fun walkLunge(arm: Limb, mid: List<Prop> = emptyList()): ExerciseArt = art(
    side(43f, 69f, 5f, arm, To(64f, ANKLE), leg2 = To(20f, 88f), toe2 = 20f),
    side(48f, 52f, 2f, arm, To(48f, ANKLE), leg2 = To(46f, ANKLE)),
    side(43f, 69f, 5f, arm, To(20f, 88f), leg2 = To(64f, ANKLE), toe = 20f),
    mid = mid,
)

internal val hamArt: Arts = mapOf(
    "rdl" to { hinge(72f, BAR) },
    "rdl_db" to { hinge(72f, DB) },
    "stiff_bb" to { hinge(88f, BAR, hipX = 38f) },
    "smith_stiff" to { hinge(74f, SMITH) },
    "single_leg_rdl" to {
        art(
            side(48f, 51f, 0f, down, To(48f, ANKLE), leg2 = An(-2f, -4f)), side(46f, 53f, 80f, An(0f, 0f), To(48f, ANKLE), leg2 = An(-84f, -86f), head = -12f, toe2 = -10f),
            front = listOf({ kettlebell(s.hand) }), still = 1f,
        )
    },
    "good_morning" to {
        art(side(48f, 51f, 2f, holdBack, To(48f, ANKLE)), side(36f, 53f, 70f, holdBack, To(48f, ANKLE), head = -16f), mid = listOf(barOnBack), still = 1f)
    },
    "leg_curl_lying" to {
        val hold = An(60f, 130f, 0.8f, 0.8f)
        art(
            side(48f, 62f, 90f, hold, An(-90f, -88f), toe = 0f), side(48f, 62f, 90f, hold, An(-90f, -196f), toe = -106f),
            back = listOf({ pad(P(34f, 70f), P(80f, 70f)); post(42f, 72f); post(74f, 72f); line(34f, 94f, 84f, 94f, 2.4f, c.soft) }, ankleRoll(28f, 66f, 3.6f)), still = 0.8f,
        )
    },
    "leg_curl_seated" to {
        legMachine(An(90f, 80f), An(90f, -24f), 3.6f, extra = listOf({ line(52f, 52f, 64f, 52f, 4f, c.gear); line(64f, 52f, 68f, 62f, 2f, c.soft) }))
    },
    "standing_leg_curl" to {
        val hold = To(70f, 46f)
        val base = To(54f, ANKLE)
        art(
            side(50f, 52f, 14f, hold, An(0f, -4f), leg2 = base), side(50f, 52f, 14f, hold, An(0f, -100f), leg2 = base),
            back = listOf({ post(70f, 40f); line(66f, 46f, 74f, 46f, 2.8f, c.gear); pad(P(57f, 58f), P(57f, 68f), 4f) }, ankleRoll(50f, 72f, 3.4f)), still = 0.85f,
        )
    },
    "glute_ham_raise" to {
        val arms = On(5f, -4f, 0.9f, 0.9f)
        art(
            side(58f, 58f, 90f, arms, An(-90f, -90f), toe = 0f), side(41f, 40f, 4f, arms, An(-6f, -90f), toe = 0f),
            back = listOf({
                pad(P(38f, 67f), P(46f, 67f), 7f); post(42f, 68f); line(P(17f, 50f), P(17f, 70f), 4f, c.gear); post(17f, 68f); line(14f, 94f, 60f, 94f, 2.4f, c.soft)
            }), still = 0.45f,
        )
    },
    "nordic_curl" to {
        art(
            side(48f, 69f, 0f, On(6f, -8f, 0.9f, 0.9f), An(0f, -90f), toe = 0f), side(64f, 78f, 58f, On(12f, -6f, 0.9f, 0.9f), An(-58f, -90f), toe = 0f),
            back = listOf({ box(24f, 80f, 7f, 7f, 2f, c.gear) }), still = 0.8f,
        )
    },
    "ball_leg_curl" to {
        val ball: Prop = { val p = P(s.foot.x + 0.5f, 85f); dot(p, 9f, c.gear); ring(p, 5f, 1f, c.soft) }
        art(
            hang(22f, 87f, -103f, An(80f, 88f), To(82f, 74f), toe = 170f), hang(22f, 87f, -118f, An(80f, 88f), To(64f, 74f), toe = 130f),
            back = listOf(ball), still = 0.8f,
        )
    },
)

/** Abdutora e adutora, de frente. */
private fun openLegs(from: Limb, to: Limb, out: Boolean): ExerciseArt {
    val pads: Prop = {
        val k = if (out) 4.4f else -4.4f
        for ((l, g) in listOf(s.leg to 1f, s.leg2 to -1f)) line(l.b + P(k * g, -3.5f), l.b + P(k * g, 4.5f), 3.6f, c.gear)
    }
    val arm = An(16f, -10f)
    return art(front(66f, arm, from), front(66f, arm, to), back = listOf(seatFront(true, 73f)), front = listOf(pads), still = 0.85f)
}

/** Quadril subindo com os ombros apoiados no banco ou no chão. */
private fun thrust(bench: Boolean, bar: Boolean, one: Boolean = false): ExerciseArt {
    val x = if (bench) 30f else 24f
    val y = if (bench) 60f else 87.5f
    val foot = if (bench) To(74f, ANKLE) else To(66f, ANKLE)
    val free: Limb? = if (one) An(118f, 118f) else null
    val arm: Limb = if (bar) On(4f, -22f) else An(84f, 90f)
    return art(
        hang(x, y, if (bench) -44f else -90f, arm, foot, leg2 = free), hang(x, y, if (bench) -90f else -116f, arm, foot, leg2 = free),
        back = if (bench) listOf(flatBench(8f, 32f, 70f)) else emptyList(), front = if (bar) listOf({ plate(s.spine(0.02f, 8.5f), 8.5f) }) else emptyList(), still = 1f,
    )
}

internal val gluteArt: Arts = mapOf(
    "hip_thrust" to { thrust(bench = true, bar = true) },
    "glute_bridge_bb" to { thrust(bench = false, bar = true) },
    "glute_bridge" to { thrust(bench = false, bar = false) },
    "single_leg_bridge" to { thrust(bench = false, bar = false, one = true) },
    "glute_kickback" to {
        val hold = To(70f, 44f)
        val base = To(54f, ANKLE)
        art(
            side(50f, 52f, 22f, hold, An(6f, -4f), leg2 = base), side(50f, 52f, 26f, hold, An(-48f, -52f), leg2 = base, toe = 20f),
            back = listOf(towerAt(88f), { line(70f, 44f, 88f, 44f, 2.4f, c.soft); cable(P(84f, 90f), s.foot); pulley(P(84f, 90f)) }), still = 0.9f,
        )
    },
    "floor_kickback" to { art(fours(leg2 = An(0f, -90f)), fours(leg = An(-100f, -184f), leg2 = An(0f, -90f)), still = 1f) },
    "reverse_hyper" to {
        val hold = To(66f, 64f)
        art(
            side(48f, 52f, 90f, hold, An(2f, 4f)), side(48f, 52f, 90f, hold, An(-86f, -88f), toe = -88f),
            back = listOf({ pad(P(46f, 61f), P(82f, 61f), 6f); post(54f, 62f); post(78f, 62f); line(50f, 94f, 84f, 94f, 2.4f, c.soft) }), still = 0.85f,
        )
    },
    "cable_pull_through" to {
        art(
            side(40f, 55f, 66f, To(40f, 68f), To(50f, ANKLE), head = -14f), side(52f, 51f, 0f, An(8f, 6f), To(50f, ANKLE)),
            back = listOf(towerAt(8f), cableFrom(12f, 88f)), front = listOf({ dot(s.hand, 2.8f, c.weight) }), still = 0.2f,
        )
    },
    "abductor" to { openLegs(An(40f, -6f, 0.5f), An(84f, 14f, 1f, 0.95f), out = true) },
    "adductor" to { openLegs(An(84f, 14f, 1f, 0.95f), An(40f, -6f, 0.5f), out = false) },
    "monster_walk" to {
        val hands = To(54f, 38f, 0.8f, 0.8f)
        art(
            front(60f, hands, To(60f, ANKLE, 0.9f, 0.9f)), front(61f, hands, To(74f, ANKLE), leg2 = To(36f, ANKLE), x = 53f),
            front = listOf({ line(s.foot2 + P(0f, -4f), s.foot + P(0f, -4f), 2.2f, c.weight) }), still = 0.9f,
        )
    },
    "cable_hip_adduction" to {
        val hold = An(58f, 66f)
        art(
            front(arm = An(20f, -20f), arm2 = hold, leg = An(32f, 30f), leg2 = An(4f, 0f)), front(arm = An(20f, -20f), arm2 = hold, leg = An(-8f, -12f), leg2 = An(4f, 0f)),
            back = listOf(towerAt(92f), { cable(P(88f, 88f), s.foot); pulley(P(88f, 88f)); post(16f, 40f) }), still = 0.4f,
        )
    },
)

/** Panturrilha em pé: o calcanhar sobe com a ponta do pé apoiada no degrau. */
private fun calfStand(arm: Limb, back: List<Prop> = emptyList(), mid: List<Prop> = emptyList(), front: List<Prop> = emptyList(), lean: Float = 0f): ExerciseArt = art(
    side(48f, 48f, lean, arm, To(48f, 87.6f), toe = 100f), side(49.5f, 41.5f, lean, arm, To(50f, 81.2f), toe = 42f),
    back = listOf(prop { box(49f, 89f, 16f, 5f, 1.4f, c.gear) }) + back, mid = mid, front = front, still = 1f, zoom = 0.96f,
)

/** Panturrilha sentada, com a carga sobre o joelho. */
private fun calfSit(rest: Limb?, back: List<Prop>, load: Prop): ExerciseArt = art(
    side(36f, 66f, 4f, To(55f, 56f), To(56f, 87.6f), leg2 = rest, toe = 102f), side(36f, 66f, 4f, To(55f, 52f), To(57f, 82f), leg2 = rest, toe = 48f),
    back = back + prop { box(56f, 89f, 16f, 5f, 1.4f, c.gear) }, mid = listOf(load), still = 1f,
)

internal val calfArt: Arts = mapOf(
    "calf_standing" to {
        calfStand(On(8f, 3f, 0.9f, 0.9f), listOf(towerAt(86f, 10f)), front = listOf({
            val p = s.spine(1.02f) + P(1f, -3f)
            line(p - P(4f, 0f), p + P(5f, 0f), 5f, c.gear); line(p + P(5f, 0f), P(86f, p.y), 2.4f, c.gear)
        }))
    },
    "smith_calf" to { calfStand(holdBack, listOf(railOnBack), listOf(barOnBack)) },
    "standing_db_calf" to { calfStand(down, listOf(farDumbbell), front = listOf(dbNear)) },
    "calf_leg_press" to { legPress(calf = true) },
    "calf_seated" to {
        calfSit(null, listOf(seatSide(36f, 66f, tall = 0f))) {
            val k = s.leg.b
            line(k + P(-5f, -6f), k + P(3f, -5f), 5f, c.gear); line(k + P(3f, -5f), P(82f, 74f), 2.4f, c.gear); plate(k + P(14f, -4f), 6.5f)
        }
    },
    "single_calf_db" to { calfSit(To(48f, ANKLE), listOf(flatBench(18f, 50f, 75f))) { dumbbell(s.leg.b + P(-2f, -7.4f), 90f) } },
    "donkey_calf" to { calfStand(To(80f, 58f), listOf({ post(82f, 56f); line(76f, 60f, 88f, 60f, 3f, c.gear) }), lean = 84f) },
)
