package com.kgrow.app.ui.art

import com.kgrow.app.ui.art.Load.*

/** Desenhos de cada exercício, por id. São criados só quando aparecem na tela. */
internal typealias Arts = Map<String, () -> ExerciseArt>

/** Polias nas duas laterais, na altura [y], ligadas às mãos. */
internal fun crossCables(y: Float): List<Prop> = listOf(
    towerAt(6f), towerAt(94f),
    { cable(P(10f, y), s.hand2); pulley(P(10f, y)); cable(P(90f, y), s.hand); pulley(P(90f, y)) },
)

/** Coluna e braços superiores do voador. */
internal val flyMachine: Prop = { line(50f, 6f, 50f, 40f, 3f, c.soft); line(22f, 9f, 78f, 9f, 3f, c.soft) }

/** Halteres apontando para quem vê a pessoa de frente ou pela cabeça. */
internal val dbUpright: Prop = { dumbbell(s.hand, 0f); dumbbell(s.hand2, 0f) }

/** Encosto inclinado visto de frente. */
internal val tallSeat: Prop = { box(41f, 30f, 18f, 44f, 5f, c.soft) }

internal val chestArt: Arts = mapOf(
    "bench_press" to { benchPress(0f, BAR) },
    "bench_press_db" to { benchPress(0f, DB) },
    "incline_bench" to { benchPress(34f, BAR) },
    "incline_bench_db" to { benchPress(34f, DB) },
    "decline_bench" to { benchPress(-16f, BAR) },
    "decline_bench_db" to { benchPress(-16f, DB) },
    "smith_bench" to { benchPress(0f, SMITH) },
    "smith_incline" to { benchPress(34f, SMITH) },
    "wide_bench" to { headOn(listOf(To(77f, 51f, 1f, 0.95f), To(75f, 38f)), front = listOf(barHands(40f)), still = 0.2f) },
    "neutral_db_press" to { headOn(listOf(To(69f, 55f, 0.8f, 0.9f), To(61f, 38f)), front = listOf(dbUpright), still = 0.4f) },
    "chest_press_machine" to {
        art(
            side(34f, 66f, -6f, To(47f, 47f, 0.7f, 0.95f), To(60f, ANKLE)),
            side(34f, 66f, -6f, To(58f, 45f), To(60f, ANKLE)),
            back = listOf(towerAt(12f, 26f), seatSide(34f, 66f, -6f)), front = listOf(lever(66f, 12f)), still = 0.6f,
        )
    },
    "incline_press_machine" to {
        art(
            side(38f, 68f, -28f, To(44f, 42f, 0.7f, 0.95f), To(64f, ANKLE)),
            side(38f, 68f, -28f, To(46f, 23f), To(64f, ANKLE)),
            back = listOf(towerAt(9f, 40f), seatSide(38f, 68f, -28f, 34f)), front = listOf(lever(78f, 34f, 60f)), still = 0.6f,
        )
    },
    "chest_fly_db" to { headOn(listOf(An(98f, 104f), An(168f, 187f)), front = listOf(dbUpright)) },
    "cable_fly_flat" to { headOn(listOf(An(100f, 104f), An(168f, 187f)), back = crossCables(86f)) },
    "incline_fly_db" to {
        art(sitFront(An(92f, 86f)), sitFront(An(150f, 192f, 0.85f, 0.85f)), back = listOf(seatFront(true), tallSeat), front = listOf(dbUpright))
    },
    "incline_cable_fly" to {
        art(sitFront(An(92f, 86f)), sitFront(An(150f, 192f, 0.85f, 0.85f)), back = listOf(seatFront(true), tallSeat) + crossCables(86f))
    },
    "pec_deck" to {
        val pads: Prop = {
            for (j in listOf(s.arm, s.arm2)) { line(P(j.c.x, 9f), j.c, 2f, c.gear); line(j.b, j.c - P(0f, 2f), 3.4f, c.gear) }
        }
        art(sitFront(An(92f, 180f)), sitFront(An(92f, 180f, -0.35f)), back = listOf(flyMachine, seatFront(true)), mid = listOf(pads))
    },
    "cable_crossover" to { art(front(arm = To(81f, 29f)), front(arm = To(54f, 53f, 0.95f, 0.95f)), back = crossCables(12f), still = 0.35f) },
    "low_cable_crossover" to { art(front(arm = To(76f, 48f)), front(arm = To(54f, 25f, 0.9f, 0.9f)), back = crossCables(86f), still = 0.45f) },
    "db_pullover" to {
        art(
            side(58f, 65f, -90f, An(-108f, -100f), To(79f, ANKLE)),
            side(58f, 65f, -90f, An(-176f, -176f), To(79f, ANKLE)),
            back = listOf(flatBench(18f, 62f, 74f)), front = listOf({ dumbbell(s.hand + P(0f, -1f), 0f) }), still = 0.35f,
        )
    },
    "svend_press" to {
        art(
            side(48f, 51f, 0f, On(10f, -3f), To(48f, ANKLE)), side(48f, 51f, 0f, On(25f, 0f), To(48f, ANKLE)),
            front = listOf({ plate(s.hand + P(2f, 0f), 6.5f) }), still = 0.8f,
        )
    },
    "push_up" to { pushUp() },
    "incline_push_up" to { pushUp(handY = 70f, handX = 72f, props = listOf(flatBench(60f, 92f, 73.5f))) },
    "decline_push_up" to { pushUp(ay = 66f, handX = 79f, props = listOf(flatBench(2f, 26f, 72f))) },
    "wide_push_up" to { pushUpFront(27f) },
    "diamond_push_up" to { pushUpFront(3.5f) },
    "dips_chest" to {
        art(
            hang(50f, 31f, 14f, To(48f, 56f), An(10f, -70f)), hang(58f, 46f, 34f, To(48f, 56f), An(-4f, -84f)),
            back = listOf({ line(28f, 57f, 70f, 57f, 2.8f, c.gear); post(30f, 57f); post(68f, 57f) }), still = 0.8f,
        )
    },
)

/** Barra presa no chão por uma ponta, com a anilha na outra. */
private fun landmine(x: Float, past: Float, r: Float = 8f): Prop = {
    val e = s.hand + (s.hand - P(x, 91f)).unit() * past
    line(P(x, 91f), e, 2.2f, c.weight)
    plate(e, r)
}

internal val backArt: Arts = mapOf(
    "deadlift" to { deadlift(P(30f, 67f), 56f) },
    "deficit_deadlift" to { deadlift(P(30f, 65f), 64f, lift = 6f, props = listOf({ box(28f, 88f, 36f, 6f, 1.5f, c.gear) })) },
    "rack_pull" to {
        deadlift(P(35f, 58f), 40f, r = 10f, props = listOf({
            for (x in listOf(48f, 66f)) line(x, 78f, x, FLOOR, 3f, c.gear)
            line(46f, 78f, 68f, 78f, 3f, c.gear)
        }))
    },
    "trap_bar_deadlift" to {
        deadlift(P(33f, 66f), 40f, load = {
            line(s.hand - P(15f, 0f), s.hand + P(15f, 0f), 2.4f, c.weight)
            plate(s.hand + P(0f, 1f), 10f)
        })
    },
    "sumo_deadlift" to {
        art(front(66f, To(55f, 79f), To(76f, ANKLE), torso = 0.78f), front(56f, To(55f, 59f), To(74f, ANKLE)), front = listOf(barHands(40f)))
    },
    "pull_up" to { pullUp(23f, View.BACK) },
    "chin_up" to { pullUp(8f, View.FRONT) },
    "neutral_pull_up" to {
        art(
            hang(47f, 35f, -4f, To(50f, 10f), An(14f, -50f)), hang(44f, 21f, -12f, To(50f, 10f), An(14f, -50f)),
            back = listOf({ line(36f, 10f, 64f, 10f, 3f, c.gear); line(38f, 10f, 38f, 3f, 2.6f, c.soft); line(62f, 10f, 62f, 3f, 2.6f, c.soft) }), floor = false,
        )
    },
    "assisted_pull_up" to {
        pullUp(20f, View.BACK, listOf({ poly(P(47f, 11f), P(46f, s.foot.y + 4f), P(54f, s.foot.y + 4f), P(53f, 11f), w = 2f, color = c.weight) }))
    },
    "muscle_up" to {
        art(
            front(79f, To(64f, 38f), An(4f, 0f, 0.7f, 0.25f)), front(41f, To(64f, 38f), An(4f, 0f, 1f, 0.6f)),
            back = listOf({ line(12f, 38f, 88f, 38f, 2.6f, c.gear); post(14f, 38f); post(86f, 38f) }),
            front = listOf({ dot(s.hand, 2.6f, c.body); dot(s.hand2, 2.6f, c.body) }), still = 1f,
        )
    },
    "lat_pulldown" to { pulldown(23f) },
    "underhand_pulldown" to { pulldown(8f, View.FRONT, half = 20f, bent = false) },
    "one_arm_pulldown" to {
        val rest = An(14f, -30f)
        art(
            sitFront(To(62f, 19f), rest, 69f), sitFront(To(65f, 44f), rest, 69f),
            back = listOf({ line(46f, 5f, 80f, 5f, 3f, c.soft) }, cableFrom(63f, 6f), seatFront(false, 77f)),
            front = listOf({ line(s.hand - P(3.6f, 0f), s.hand + P(3.6f, 0f), 2.6f, c.weight) }),
        )
    },
    "lat_pulldown_close" to {
        art(
            side(36f, 70f, -4f, To(53f, 22f), To(60f, ANKLE)), side(36f, 70f, -14f, To(45f, 45f), To(60f, ANKLE)),
            back = listOf(
                towerAt(88f), { line(56f, 5f, 88f, 5f, 3f, c.soft); line(P(58f, 6f), s.hand + P(0f, -5f), 0.9f, c.weight); pulley(P(58f, 6f)) },
                seatSide(36f, 70f, tall = 0f), { dot(P(56f, 68f), 4f, c.gear) },
            ),
            front = listOf({ poly(s.hand + P(0f, -5f), s.hand + P(-3f, 0.5f), s.hand + P(3f, 0.5f), s.hand + P(0f, -5f), w = 1.8f, color = c.weight) }),
        )
    },
    "pullover_cable" to {
        art(
            side(38f, 52f, 26f, An(126f, 122f), To(42f, ANKLE)), side(38f, 52f, 16f, An(12f, 14f), To(42f, ANKLE)),
            back = listOf(towerAt(90f), cableFrom(88f, 10f)), front = listOf({ line(s.hand - P(2.4f, 1.6f), s.hand + P(2.4f, 1.6f), 3f, c.weight) }), still = 0.3f,
        )
    },
    "barbell_row" to { bentRow(68f, BAR, still = 0.8f) },
    "reverse_grip_row" to { bentRow(46f, BAR, P(0f, 3f), still = 0.8f) },
    "db_row_two" to { bentRow(68f, DB, still = 0.8f) },
    "smith_row" to { bentRow(68f, SMITH, still = 0.8f) },
    "db_row" to {
        val rest = To(70f, 71f)
        val knee = An(8f, -84f)
        art(
            side(38f, 52f, 78f, To(62f, 74f), To(36f, ANKLE), rest, knee, head = -16f, toe2 = -90f),
            side(38f, 52f, 78f, To(50f, 54f), To(36f, ANKLE), rest, knee, head = -16f, toe2 = -90f),
            back = listOf(flatBench(30f, 86f, 74f)), front = listOf(dbNeutral), still = 0.7f,
        )
    },
    "chest_supported_row" to {
        art(
            side(36f, 66f, 48f, To(58f, 76f), To(18f, 90f), toe = 40f), side(36f, 66f, 48f, To(47f, 58f), To(18f, 90f), toe = 40f),
            back = listOf({ post(50f, 72f); pad(P(38f, 78f), P(64f, 53f)); dumbbell(s.hand2, 90f) }), front = listOf(dbNeutral), still = 0.7f,
        )
    },
    "tbar_row" to {
        art(
            side(36f, 56f, 56f, An(6f, 0f), To(44f, ANKLE), head = -20f), side(36f, 56f, 48f, To(48f, 58f), To(44f, ANKLE), head = -20f),
            back = listOf({ dot(P(6f, 91f), 2.6f, c.gear) }), mid = listOf(landmine(6f, 9f)), still = 0.6f,
        )
    },
    "tbar_lying" to {
        art(
            side(35f, 62f, 50f, To(58f, 74f), To(24f, 90f), toe = 50f), side(35f, 62f, 50f, To(48f, 57f), To(24f, 90f), toe = 50f),
            back = listOf({ post(46f, 72f); pad(P(38f, 74f), P(62f, 52f)) }), mid = listOf(landmine(14f, 10f)), still = 0.6f,
        )
    },
    "machine_row" to {
        art(
            side(32f, 67f, 3f, To(58f, 47f), To(56f, ANKLE)), side(32f, 67f, 0f, To(40f, 52f), To(56f, ANKLE)),
            back = listOf(towerAt(88f, 26f), seatSide(32f, 67f, tall = 0f), { line(44f, 44f, 44f, 58f, 5f, c.gear); line(46f, 58f, 66f, 78f, 2f, c.soft) }),
            front = listOf(lever(74f, 82f)), still = 0.6f,
        )
    },
    "high_row_machine" to {
        art(
            side(32f, 68f, 6f, To(54f, 26f), To(56f, ANKLE)), side(32f, 68f, -4f, To(43f, 44f), To(56f, ANKLE)),
            back = listOf(towerAt(88f, 20f), seatSide(32f, 68f, tall = 0f), { line(45f, 48f, 45f, 62f, 5f, c.gear); line(47f, 62f, 66f, 80f, 2f, c.soft) }),
            front = listOf(lever(78f, 12f, 20f)), still = 0.5f,
        )
    },
    "seated_row" to { cableRow() },
    "one_arm_cable_row" to { cableRow(single = true) { line(s.hand + P(0f, -3.4f), s.hand + P(0f, 3.4f), 3f, c.weight) } },
    "inverted_row" to {
        val feet = To(92f, 90f)
        art(
            side(54f, 82f, -80f, To(31f, 53f), feet, toe = 180f), side(53f, 71f, -72f, To(31f, 53f), feet, toe = 180f),
            back = listOf({ post(31f, 53f); line(18f, 94f, 44f, 94f, 2.4f, c.soft) }), front = listOf({ dot(P(31f, 53f), 3.6f, c.paper); dot(P(31f, 53f), 2.8f, c.weight) }), still = 0.2f,
        )
    },
    "landmine_row" to {
        art(
            side(34f, 56f, 62f, An(4f, 0f), To(48f, ANKLE), To(50f, 66f), To(24f, ANKLE), head = -18f),
            side(34f, 56f, 62f, To(46f, 59f), To(48f, ANKLE), To(50f, 66f), To(24f, ANKLE), head = -18f),
            back = listOf({ dot(P(6f, 91f), 2.6f, c.gear) }), mid = listOf(landmine(6f, 9f)), still = 0.7f,
        )
    },
    "renegade_row" to {
        art(
            planche(10f, 89f, 59f, To(74f, 82f), To(77f, 82f)), planche(10f, 89f, 59f, To(60f, 66f), To(77f, 82f)),
            back = listOf({ kettlebell(s.hand2 + P(0f, -1f)) }), front = listOf({ kettlebell(s.hand) }), still = 0.8f,
        )
    },
    "back_extension" to {
        val legs = To(24f, 84f)
        val arms = On(4f, -3f, 0.9f, 0.9f)
        art(
            side(48f, 52f, 128f, arms, legs, toe = 130f), side(48f, 52f, 42f, arms, legs, toe = 130f),
            back = listOf({
                line(44f, 62f, 30f, 94f, 2f, c.soft); line(54f, 60f, 62f, 94f, 2f, c.soft); pad(P(46f, 63f), P(56f, 55f), 6f)
                dot(P(18f, 80f), 3.4f, c.gear); line(18f, 80f, 30f, 92f, 2f, c.soft)
            }), still = 0.15f,
        )
    },
    "superman" to {
        art(side(46f, 88f, 90f, An(90f, 92f), An(-90f, -90f), toe = -90f), side(46f, 88f, 74f, An(106f, 104f), An(-106f, -104f), toe = -104f), still = 1f)
    },
)
