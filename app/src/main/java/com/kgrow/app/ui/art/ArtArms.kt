package com.kgrow.app.ui.art

import com.kgrow.app.ui.art.Load.*

private fun stand(arm: Limb, lean: Float = 0f, arm2: Limb? = null) = side(48f, 51f, lean, arm, To(48f, ANKLE), arm2)
private fun sit(arm: Limb, lean: Float = 0f, arm2: Limb? = null) = side(40f, 67f, lean, arm, To(62f, ANKLE), arm2)

private val dbEnd: Prop = { dumbbellEnd(s.hand) }
private val rope: Prop = { line(s.hand, s.hand + (s.hand - s.arm.b).unit() * 5f, 2.4f, c.weight) }
private val grip: Prop = { line(s.hand - P(3.2f, 0f), s.hand + P(3.2f, 0f), 2.8f, c.weight) }
private val dbSide: Prop = { dumbbell(s.hand, 90f) }

/** Rosca Scott: o braço fica apoiado no estofado inclinado. */
private fun preacher(load: Prop, back: List<Prop> = emptyList(), arm2: Limb? = null): ExerciseArt = art(
    side(34f, 67f, 14f, An(48f, 52f), To(56f, ANKLE), arm2), side(34f, 67f, 14f, An(48f, 168f), To(56f, ANKLE), arm2),
    back = listOf(seatSide(34f, 67f, tall = 0f), { pad(P(46f, 48f), P(62f, 63f), 6f); line(58f, 62f, 58f, 94f, 2.2f, c.soft) }) + back,
    front = listOf(load), still = 0.55f,
)

/** Rosca no banco inclinado: o braço fica atrás do corpo. */
private fun inclineCurl(load: Prop): ExerciseArt = art(
    side(48f, 69f, -34f, An(-2f, 4f), To(70f, ANKLE)), side(48f, 69f, -34f, An(-2f, 142f), To(70f, ANKLE)),
    back = listOf(seatSide(48f, 69f, -34f, 36f)), front = listOf(load), still = 0.6f,
)

private fun cableCurl(tip: Prop, arm2: Limb? = null): ExerciseArt = art(
    side(38f, 51f, 0f, An(6f, 28f), To(38f, ANKLE), arm2), side(38f, 51f, 0f, An(6f, 142f), To(38f, ANKLE), arm2),
    back = listOf(towerAt(88f), cableFrom(84f, 89f)), front = listOf(tip), still = 0.65f,
)

internal val bicepsArt: Arts = mapOf(
    "barbell_curl" to { curlFront(11f) },
    "wide_bb_curl" to { curlFront(18f, half = 40f) },
    "ez_curl" to { curlFront(11f, ez = true) },
    "close_ez_curl" to { curlFront(6f, ez = true) },
    "drag_curl" to { art(stand(An(4f, 8f)), stand(To(54.5f, 38f)), mid = listOf({ plate(s.hand, 6.5f) }), still = 0.8f) },
    "db_curl" to {
        art(
            stand(An(2f, 8f), arm2 = An(2f, 140f)), stand(An(6f, 142f), arm2 = An(2f, 8f)),
            back = listOf({ dumbbellEnd(s.hand2) }), front = listOf(dbEnd), still = 0.8f,
        )
    },
    "seated_db_curl" to { art(sit(An(2f, 8f)), sit(An(6f, 142f)), back = listOf(seatSide(40f, 67f, 0f)), front = listOf(dbEnd), still = 0.8f) },
    "hammer_curl" to { art(stand(An(2f, 8f)), stand(An(6f, 138f)), front = listOf(dbNeutral), still = 0.75f) },
    "cross_body_hammer" to {
        art(
            front(arm = An(6f, 4f), arm2 = An(8f, 4f)), front(arm = An(6f, -24f, 1f, -0.95f), arm2 = An(8f, 4f)),
            front = listOf({ dumbbell(s.hand2, 90f); dumbbell(s.hand, 60f) }), still = 0.9f,
        )
    },
    "incline_curl" to { inclineCurl(dbEnd) },
    "incline_hammer" to { inclineCurl(dbNeutral) },
    "zottman_curl" to {
        art(
            stand(An(2f, 8f)), stand(An(6f, 142f)), stand(An(2f, 60f)),
            front = listOf({ if (t < 0.5f) dumbbellEnd(s.hand) else dumbbell(s.hand, 60f) }), still = 0.8f,
        )
    },
    "preacher_curl" to { preacher({ plate(s.hand, 6f) }) },
    "db_preacher" to { preacher(dbEnd, arm2 = To(50f, 56f)) },
    "cable_preacher" to { preacher(grip, listOf(towerAt(92f, 40f), cableFrom(88f, 89f))) },
    "machine_curl" to { preacher(lever(56f, 57f, 0f), listOf(towerAt(86f, 36f))) },
    "spider_curl" to {
        art(
            side(32f, 62f, 46f, An(0f, 6f), To(22f, 90f), toe = 50f), side(32f, 62f, 46f, An(0f, 128f), To(22f, 90f), toe = 50f),
            back = listOf({ pad(P(36f, 74f), P(60f, 50f)); post(48f, 66f) }), front = listOf({ plate(s.hand, 6f) }), still = 0.6f,
        )
    },
    "concentration_curl" to {
        art(
            side(32f, 68f, 38f, An(14f, 10f), To(56f, ANKLE), To(50f, 66f)), side(32f, 68f, 38f, An(14f, 150f), To(56f, ANKLE), To(50f, 66f)),
            back = listOf(flatBench(14f, 46f, 77f)), front = listOf(dbEnd), still = 0.7f,
        )
    },
    "cable_curl" to { cableCurl({ dot(s.hand, 2.8f, c.weight) }) },
    "one_arm_cable_curl" to { cableCurl(grip, An(-10f, 60f)) },
    "cable_hammer" to { cableCurl(rope) },
    "high_cable_curl" to {
        art(front(arm = An(94f, 98f)), front(arm = An(94f, 236f)), back = crossCables(22f), still = 0.8f)
    },
)

/** Deitado, só o antebraço se mexe. */
private fun skull(load: Prop, back: List<Prop> = emptyList()): ExerciseArt = art(
    side(60f, 65f, -90f, An(190f, 242f), To(80f, ANKLE)), side(60f, 65f, -90f, An(186f, 184f), To(80f, ANKLE)),
    back = listOf(flatBench(18f, 64f, 74f)) + back, front = listOf(load), still = 0.1f,
)

/** Supino deitado no chão. */
private fun floorPress(load: Load): ExerciseArt = art(
    side(56f, 87f, -90f, An(96f, 180f, 0.62f), To(78f, ANKLE)), side(56f, 87f, -90f, An(176f, 180f), To(78f, ANKLE)),
    back = listOfNotNull(farDumbbell.takeIf { load == DB }),
    mid = listOfNotNull(barAtHand.takeIf { load == BAR }), front = listOfNotNull(dbSide.takeIf { load == DB }), still = 0.6f,
)

private fun closePress(back: List<Prop> = emptyList(), half: Float = 38f): ExerciseArt =
    headOn(listOf(To(58f, 54f, 0.72f, 0.95f), To(58f, 38f)), front = listOf(barHands(half)), back = back, still = 0.35f)

private val closeDumbbells: Prop = { dumbbell(s.hand, 0f, 0.9f); dumbbell(s.hand2, 0f, 0.9f) }

internal val tricepsArt: Arts = mapOf(
    "triceps_pushdown" to { pushdown(grip) },
    "vbar_pushdown" to { pushdown({ poly(s.hand + P(-3.4f, 2f), s.hand + P(0f, -2f), s.hand + P(3.4f, 2f), w = 2.6f, color = c.weight) }) },
    "reverse_pushdown" to { pushdown({ plate(s.hand + P(0f, 1f), 3f) }) },
    "triceps_rope" to {
        pushdown({ line(s.hand + P(1f, -4f), s.hand + P(-2.4f, 3.4f), 2.2f, c.weight); line(s.hand + P(1f, -4f), s.hand + P(4f, 3f), 2.2f, c.weight) })
    },
    "one_arm_pushdown" to { pushdown({ line(s.hand - P(0f, 3.2f), s.hand + P(0f, 2.4f), 3f, c.weight) }, An(-14f, 70f)) },
    "skull_crusher" to { skull({ plate(s.hand, 6f) }) },
    "lying_db_ext" to { skull(dbNeutral) },
    "cable_lying_ext" to { skull(grip, listOf(towerAt(8f, 40f), cableFrom(12f, 86f))) },
    "overhead_ext" to {
        art(
            sit(An(176f, 320f)), sit(An(178f, 180f)),
            back = listOf(seatSide(40f, 67f, 0f, 24f)), front = listOf({ dumbbell(s.hand, 0f) }), still = 0.25f,
        )
    },
    "one_arm_overhead_db" to {
        val rest = To(41f, 52f, 0.9f, 0.9f)
        art(
            front(arm = An(172f, 330f), arm2 = rest), front(arm = An(172f, 180f), arm2 = rest),
            front = listOf(dbSide), still = 0.2f, zoom = 0.84f,
        )
    },
    "overhead_ext_cable" to {
        art(
            side(48f, 54f, 30f, An(150f, 290f), To(58f, ANKLE), leg2 = To(34f, ANKLE)), side(48f, 54f, 30f, An(136f, 122f), To(58f, ANKLE), leg2 = To(34f, ANKLE)),
            back = listOf(towerAt(10f), cableFrom(14f, 16f)), front = listOf(rope), still = 0.6f,
        )
    },
    "kickback" to {
        art(
            side(38f, 54f, 72f, An(-78f, 4f), To(46f, ANKLE), head = -16f), side(38f, 54f, 72f, An(-82f, -84f), To(46f, ANKLE), head = -16f),
            front = listOf(dbNeutral), still = 0.75f,
        )
    },
    "machine_triceps" to {
        art(
            side(38f, 67f, 6f, An(42f, 128f), To(60f, ANKLE)), side(38f, 67f, 6f, An(38f, 34f), To(60f, ANKLE)),
            back = listOf(seatSide(38f, 67f, 6f), towerAt(88f, 34f), { pad(P(48f, 52f), P(60f, 62f), 5f) }), front = listOf(lever(60f, 58f, 90f)), still = 0.6f,
        )
    },
    "dip_machine" to {
        val arm: Prop = {
            line(P(84f, 56f), s.hand, 2.4f, c.gear); post(84f, 56f); dot(P(84f, 56f), 2.6f, c.gear)
            line(s.hand - P(3.6f, 0f), s.hand + P(3.6f, 0f), 3.2f, c.weight)
        }
        art(
            side(42f, 67f, 6f, To(46f, 48f), To(64f, ANKLE)), side(42f, 67f, 6f, To(48f, 68f), To(64f, ANKLE)),
            back = listOf(seatSide(42f, 67f, 6f), towerAt(12f, 36f)), front = listOf(arm), still = 0.8f,
        )
    },
    "dips_triceps" to {
        art(
            side(44f, 60f, -2f, To(33f, 58f), To(82f, 90f), toe = 150f), side(43f, 77f, -2f, To(33f, 58f), To(82f, 90f), toe = 150f),
            back = listOf(flatBench(8f, 36f, 61f)), still = 0.8f,
        )
    },
    "close_grip_bench" to { closePress() },
    "smith_close_grip" to { closePress(listOf(rail(9f), rail(91f)), 34f) },
    "close_db_press" to { headOn(listOf(To(55f, 54f, 0.75f, 0.95f), To(55.4f, 38f)), front = listOf(closeDumbbells), still = 0.35f) },
    "tate_press" to { headOn(listOf(An(122f, 262f), An(168f, 184f)), front = listOf(closeDumbbells)) },
    "jm_press" to {
        art(
            side(58f, 65f, -90f, An(158f, 210f), To(79f, ANKLE)), side(58f, 65f, -90f, An(178f, 180f), To(79f, ANKLE)),
            back = listOf(flatBench(18f, 62f, 74f)), mid = listOf(barAtHand), still = 0.1f,
        )
    },
    "floor_press" to { floorPress(BAR) },
    "db_floor_press" to { floorPress(DB) },
)

/** Antebraço apoiado na coxa, mais de perto: só o punho sobe e desce. */
private fun wrist(back: List<Prop> = emptyList(), load: Art.(P) -> Unit): ExerciseArt {
    val pose = side(34f, 67f, 32f, To(59f, 66f, 0.95f, 1f), To(58f, ANKLE))
    return art(
        pose, pose, back = listOf(flatBench(16f, 48f, 76f)) + back,
        front = listOf({ val e = s.hand + dir(mix(56f, 126f, t)) * 5.4f; shape(capsule(s.hand, 2f, e, 1.8f), c.body); load(e) }),
        still = 0.9f, zoom = 1.25f, cx = 58f, cy = 84f, shiftX = -4f,
    )
}

internal val forearmArt: Arts = mapOf(
    "wrist_curl" to { wrist { plate(it, 6.5f) } },
    "reverse_wrist_curl" to { wrist { plate(it + P(0f, 1.6f), 6.5f) } },
    "db_wrist_curl" to { wrist { dumbbellEnd(it, 4.6f) } },
    "cable_wrist_curl" to { wrist { line(P(84f, 91f), it, 0.9f, c.weight); pulley(P(84f, 91f)); line(it - P(2.4f, 0f), it + P(2.4f, 0f), 3f, c.weight) } },
    "reverse_curl" to { curlFront(11f, ez = true) },
    "db_reverse_curl" to { art(front(arm = An(6f, 2f)), front(arm = An(8f, 4f, 1f, -0.92f)), front = listOf(dbHands), still = 0.8f) },
    "farmer_walk" to {
        art(
            side(48f, 52f, 2f, An(0f, 2f), To(62f, 90f), leg2 = To(36f, 88f), toe2 = 45f), side(48f, 52f, 2f, An(0f, 2f), To(36f, 88f), leg2 = To(62f, 90f), toe = 45f),
            back = listOf({ dumbbell(s.hand2 + P(0f, 1f), 90f) }), front = listOf({ dumbbell(s.hand + P(0f, 1f), 90f, 1.25f) }),
        )
    },
    "wrist_roller" to {
        val pose = front(arm = To(60f, 32f, 0.45f, 0.45f))
        art(
            pose, pose, still = 0.4f,
            front = listOf({
                val y = mix(80f, 48f, t)
                line(P(50f, s.hand.y), P(50f, y), 0.9f, c.weight); line(s.hand2 - P(5f, 0f), s.hand + P(5f, 0f), 3f, c.gear); box(44f, y, 12f, 4f, 1.4f, c.weight)
            }),
        )
    },
    "plate_pinch" to { art(front(arm = An(10f, 4f)), front(arm = An(11f, 5f)), mid = listOf({ for (h in listOf(s.hand, s.hand2)) plate(h + P(0f, 7f), 7f) })) },
)
