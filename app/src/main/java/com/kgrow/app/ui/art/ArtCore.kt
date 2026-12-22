package com.kgrow.app.ui.art

import com.kgrow.app.data.MuscleGroup.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Mãos ao lado da cabeça. */
private val behindHead = On(-0.5f, 8f, 0.85f, 0.85f)
private val kneesUp = To(77f, ANKLE)

/** Deitado de costas no chão. */
private fun supine(lean: Float, arm: Limb, leg: Limb, leg2: Limb? = null, arm2: Limb? = null, bow: Float = 0f, x: Float = 55f, head: Float = 0f, toe: Float? = null, toe2: Float? = null) =
    side(x, 87.5f, lean, arm, leg, arm2, leg2, toe = toe, toe2 = toe2, bow = bow, head = head)

/** Rolar para a frente ajoelhado, com roda ou barra. */
private fun rollout(wheel: Prop): ExerciseArt = art(
    side(28f, 71f, 66f, To(60f, 87f), An(0f, -90f), toe = -90f, bow = 2f), side(45f, 80f, 92f, To(93f, 87f), An(-57f, -95f), toe = -90f),
    mid = listOf(wheel), still = 0.7f, zoom = 0.95f,
)

/** Setas pequenas apontando para a barriga. */
private val pullIn: Prop = {
    val x = mix(70f, 64f, t)
    for (dy in listOf(-5f, 3f)) { val y = 41f + dy; line(x, y, x + 10f, y, 1.6f, c.gear); line(x, y, x + 3.4f, y - 2.8f, 1.6f, c.gear); line(x, y, x + 3.4f, y + 2.8f, 1.6f, c.gear) }
}

internal val coreArt: Arts = mapOf(
    "crunch" to { art(supine(-90f, behindHead, kneesUp), supine(-62f, behindHead, kneesUp, bow = 3f, head = 14f), still = 0.9f) },
    "sit_up" to { art(supine(-90f, behindHead, kneesUp), supine(-14f, behindHead, kneesUp, bow = 2f), still = 0.7f) },
    "oblique_crunch" to {
        art(
            supine(-90f, behindHead, kneesUp), supine(-56f, To(66f, 64f), kneesUp, arm2 = behindHead, bow = 3f, head = 14f), still = 0.95f,
        )
    },
    "heel_touch" to {
        art(
            supine(-70f, An(92f, 96f), To(73f, ANKLE), arm2 = An(76f, 74f), bow = 2f), supine(-70f, An(76f, 74f), To(73f, ANKLE), arm2 = An(92f, 96f), bow = 2f), still = 0f,
        )
    },
    "bicycle_crunch" to {
        art(
            supine(-60f, behindHead, An(146f, 70f), leg2 = An(102f, 100f), bow = 3f, x = 50f), supine(-60f, behindHead, An(102f, 100f), leg2 = An(146f, 70f), bow = 3f, x = 50f),
        )
    },
    "reverse_crunch" to {
        val arm = An(84f, 90f)
        art(hang(26f, 87.5f, -90f, arm, An(176f, 92f)), hang(26f, 87.5f, -114f, arm, An(212f, 128f), bow = 2f), still = 0.9f)
    },
    "decline_crunch" to {
        val leg = To(82f, 66f)
        art(
            side(58f, 58f, -112f, behindHead, leg, toe = 60f), side(58f, 58f, -74f, behindHead, leg, bow = 3f, toe = 60f, head = 12f),
            back = listOf({ pad(P(61f, 66f), P(26f, 80f)); post(56f, 68f); post(32f, 79f); line(61f, 66f, 80f, 74f, 2.4f, c.soft); dot(P(82f, 72f), 3.2f, c.gear); post(80f, 74f) }),
            still = 0.85f,
        )
    },
    "jackknife" to {
        art(supine(-90f, An(-90f, -92f), An(90f, 90f), x = 48f), supine(-42f, An(104f, 106f), An(134f, 134f), x = 48f, bow = 2f), still = 1f)
    },
    "dead_bug" to {
        art(
            supine(-90f, An(180f, 180f), An(178f, 92f), arm2 = An(-104f, -100f), leg2 = An(100f, 96f), x = 52f),
            supine(-90f, An(-104f, -100f), An(100f, 96f), arm2 = An(180f, 180f), leg2 = An(178f, 92f), x = 52f), still = 1f,
        )
    },
    "bench_leg_raise" to {
        art(
            side(50f, 64f, -90f, On(-3f, 6f, 0.8f, 0.8f), An(88f, 86f)), side(50f, 64f, -90f, On(-3f, 6f, 0.8f, 0.8f), An(172f, 174f)),
            back = listOf(flatBench(12f, 56f, 72.5f)), still = 0.8f,
        )
    },
    "flutter_kicks" to {
        art(
            supine(-90f, An(84f, 90f), An(118f, 116f), leg2 = An(98f, 97f), x = 48f), supine(-90f, An(84f, 90f), An(98f, 97f), leg2 = An(118f, 116f), x = 48f),
        )
    },
    "hanging_leg_raise" to {
        art(
            hang(46f, 35f, 0f, To(48f, 10f), An(4f, 0f), toe = 40f), hang(43f, 35f, -10f, To(48f, 10f), An(94f, 92f), bow = 3f, toe = 120f),
            back = listOf({ line(34f, 10f, 62f, 10f, 3f, c.gear); line(36f, 10f, 36f, 2f, 2.6f, c.soft); line(60f, 10f, 60f, 2f, 2.6f, c.soft) }),
            still = 0.9f, floor = false, zoom = 0.94f, cy = 2f,
        )
    },
    "parallel_knee_raise" to {
        val arm = An(8f, 88f)
        art(
            hang(44f, 22f, 0f, arm, An(4f, 0f), toe = 40f), hang(44f, 22f, -4f, arm, An(98f, 10f), bow = 2f),
            back = listOf({ pad(P(35f, 18f), P(35f, 50f)); line(34f, 50f, 34f, 94f, 2.4f, c.soft); line(20f, 94f, 62f, 94f, 2.4f, c.soft) }),
            front = listOf({ line(s.arm.b + P(-2f, 3.6f), s.hand + P(1f, 3.6f), 3f, c.gear); line(s.hand, s.hand + P(0f, -5f), 2.4f, c.weight) }), still = 0.9f,
        )
    },
    "plank" to { art(planche(12f, 89f, 78f, An(0f, 90f))) },
    "side_plank" to {
        val low = An(0f, 90f, 1f, 0.45f)
        art(
            front(76f, low, An(-75f, -75f), An(180f, 180f), An(75f, 75f), lean = 75f, x = 46f),
        )
    },
    "russian_twist" to {
        fun p(g: Float) = front(72f, To(50f + 22f * g + 3f, 64f, 0.95f, 0.95f), An(38f, -10f, 0.6f, 0.6f), To(50f + 22f * g - 3f, 64f, 0.95f, 0.95f), lean = 5f * g)
        art(p(1f), p(-1f), front = listOf({ plate(mix(s.hand, s.hand2, 0.5f), 7f) }))
    },
    "stomach_vacuum" to {
        val hips = On(4f, -21f, 0.9f, 0.9f)
        art(side(46f, 51f, 0f, hips, To(46f, ANKLE), bow = -1.4f), side(46f, 51f, 0f, hips, To(46f, ANKLE), bow = 1.4f), front = listOf(pullIn), still = 1f)
    },
    "ab_wheel" to { rollout { dot(s.hand + P(0f, 1f), 6.4f, c.paper); dot(s.hand + P(0f, 1f), 5.6f, c.gear); dot(s.hand + P(0f, 1f), 1.6f, c.paper) } },
    "barbell_rollout" to { rollout { plate(s.hand + P(0f, -0.5f), 7f) } },
    "cable_crunch" to {
        val hold = On(4.5f, 7f, 0.85f, 0.85f)
        art(
            side(42f, 71f, 12f, hold, An(0f, -90f), toe = -90f), side(40f, 72f, 72f, hold, An(4f, -90f), toe = -90f, bow = 5f, head = 14f),
            back = listOf(towerAt(88f), { line(68f, 7f, 88f, 7f, 2.6f, c.soft) }, cableFrom(70f, 8f)), front = listOf({ line(s.hand, s.hand - s.up * 4f, 2.2f, c.weight) }), still = 0.75f,
        )
    },
    "ab_machine" to {
        val hold = On(6f, 6f, 0.85f, 0.85f)
        art(
            side(38f, 66f, -4f, hold, To(58f, ANKLE)), side(38f, 66f, 40f, hold, To(58f, ANKLE), bow = 4f),
            back = listOf(seatSide(38f, 66f, -4f), towerAt(86f, 40f), { line(38f, 66f, s.hand.x, s.hand.y, 2.2f, c.gear); dot(P(38f, 66f), 2.6f, c.gear) }),
            front = listOf({ line(s.hand - s.front * 3f, s.hand + s.front * 3f, 3f, c.weight) }), still = 0.75f,
        )
    },
    "woodchop" to {
        art(
            front(arm = To(70f, 14f), arm2 = To(65f, 17f), leg = An(12f, 4f), lean = 4f), front(54f, To(36f, 58f), An(16f, 2f), To(31f, 58f), lean = -10f),
            back = listOf(towerAt(94f), cableFrom(90f, 9f)), front = listOf({ line(s.hand2, s.hand, 3f, c.weight) }), still = 0.25f,
        )
    },
    "pallof_press" to {
        art(
            front(54f, To(53f, 40f, 0.75f, 0.8f), An(13f, 3f), To(47f, 40f, 0.75f, 0.8f)), front(54f, To(53f, 35f, 0.5f, 0.55f), An(13f, 3f), To(47f, 35f, 0.5f, 0.55f)),
            back = listOf(towerAt(94f)), front = listOf({ cable(P(90f, 38f), mix(s.hand, s.hand2, 0.5f)); pulley(P(90f, 38f)); line(s.hand2, s.hand, 2.2f + t * 1.8f, c.weight) }), still = 0f,
        )
    },
    "db_side_bend" to {
        val head = On(-5f, 9f, 0.85f, 0.85f)
        art(front(arm = An(6f, 2f), arm2 = head), front(arm = An(10f, 2f), arm2 = head, lean = 24f), front = listOf({ dumbbell(s.hand, 90f) }), still = 0.9f)
    },
    "kb_windmill" to {
        val up = An(180f, 180f)
        art(
            front(54f, An(10f, 6f), To(68f, ANKLE), up), front(57f, To(70f, 78f), To(68f, ANKLE), up, lean = 66f, x = 42f),
            front = listOf({ kettlebell(s.hand2, 160f) }), still = 1f, zoom = 0.86f,
        )
    },
    "mountain_climber" to {
        val arm = To(74f, 91f)
        val knee = An(68f, -62f)
        art(planche(12f, 89f, 67f, arm, leg = knee, leg2 = To(12f, 89f), toe = null), planche(12f, 89f, 67f, arm, leg2 = knee))
    },
)

// ---------- Corpo inteiro ----------

private val rack: Limb = An(84f, 232f, 0.9f, 0.8f)
private val floorPull = side(30f, 67f, 56f, To(49.3f, 79.8f), To(48f, ANKLE), head = -16f)
private val hangPull = side(38f, 54f, 48f, An(4f, 2f), To(48f, ANKLE), head = -14f)
private val tall = side(47.5f, 51f, 0f, An(6f, 8f), To(48f, ANKLE))
private val racked = side(40f, 59f, 12f, rack, To(48f, ANKLE))
private val pressed = side(47.5f, 51f, 0f, An(178f, 180f), To(48f, ANKLE))
private val barNear: Prop = { plate(s.hand, 9f) }

/** Kettlebell seguindo a linha do antebraço. */
private val kbSwing: Prop = {
    val v = s.hand - s.arm.b
    kettlebell(s.hand, Math.toDegrees(kotlin.math.atan2(v.x.toDouble(), v.y.toDouble())).toFloat())
}
private val swingLow = side(37f, 57f, 62f, An(-30f, -34f), To(48f, ANKLE), head = -20f)

internal val fullBodyArt: Arts = mapOf(
    "clean" to { art(floorPull, tall, racked, mid = listOf(barNear)) },
    "hang_clean" to { art(hangPull, tall, racked, mid = listOf(barNear), still = 0f) },
    "clean_and_press" to { art(floorPull, tall, racked, pressed, mid = listOf(barNear), zoom = 0.82f, still = 0.72f) },
    "clean_and_jerk" to {
        art(
            floorPull, tall, racked, side(46f, 58f, 0f, An(178f, 180f), To(64f, ANKLE), leg2 = To(26f, 88f), toe2 = 40f),
            mid = listOf(barNear), zoom = 0.82f, still = 1f,
        )
    },
    "snatch" to {
        art(floorPull, tall, side(36f, 70f, 22f, An(172f, 176f), To(48f, ANKLE), head = -9f), pressed, mid = listOf(barNear), zoom = 0.82f, still = 0.667f)
    },
    "kb_swing" to { art(swingLow, side(47.5f, 51f, -3f, An(86f, 88f), To(48f, ANKLE)), front = listOf(kbSwing), still = 1f) },
    "kb_snatch" to { art(swingLow, side(47.5f, 51f, 0f, An(60f, 110f), To(48f, ANKLE)), pressed, front = listOf(kbSwing), zoom = 0.82f, still = 0.1f) },
    "kb_clean" to {
        art(
            swingLow, side(47.5f, 51f, 0f, An(20f, 168f), To(48f, ANKLE), arm2 = An(-6f, 4f)),
            front = listOf({ val v = s.hand - s.arm.b; kettlebell(s.hand, mix(Math.toDegrees(kotlin.math.atan2(v.x.toDouble(), v.y.toDouble())).toFloat(), 60f, t)) }), still = 1f,
        )
    },
    "kb_thruster" to {
        art(
            side(36f, 70f, 16f, An(30f, 176f), To(48f, ANKLE), head = -8f), pressed,
            front = listOf({ kettlebell(s.hand + P(0f, 1f), 60f + 60f * t) }), zoom = 0.82f, still = 0f,
        )
    },
    "turkish_get_up" to {
        val up = An(180f, 180f)
        art(
            side(54f, 87.5f, -90f, up, To(74f, ANKLE), arm2 = An(-70f, -90f), leg2 = An(90f, 90f)),
            side(54f, 86f, -38f, up, To(74f, ANKLE), arm2 = To(22f, 90f), leg2 = An(90f, 90f)),
            side(50f, 71f, 0f, up, To(68f, ANKLE), arm2 = An(-10f, 0f), leg2 = An(0f, 270f), toe2 = -90f),
            side(50f, 51f, 0f, up, To(50f, ANKLE), arm2 = An(-10f, 0f), leg2 = To(50f, ANKLE)),
            front = listOf({ kettlebell(s.hand, 150f) }), zoom = 0.82f, still = 0.333f,
        )
    },
    "burpee" to {
        val crouch = side(46f, 78f, 62f, To(66f, 91f), To(46f, 89f), toe = 40f, head = -20f)
        art(
            side(47.5f, 51f, 0f, An(4f, 8f), To(48f, ANKLE)), crouch, planche(18f, 89f, 67f, To(80f, 91f)), crouch,
            side(48f, 44f, 0f, An(168f, 174f), To(48f, 83f), toe = 30f), zoom = 0.88f, still = 0.5f,
        )
    },
)

// ---------- Cardio ----------

/** Pontos de uma volta completa, para movimentos que não param. */
private fun around(n: Int, pose: (Float) -> Pose): Array<Pose> = Array(n + 1) { pose(2 * PI.toFloat() * it / n) }

private fun round(c: P, rx: Float, ry: Float, a: Float) = P(c.x + rx * cos(a), c.y + ry * sin(a))
private fun P.limb(bend: Float = 1f) = To(x, y, bend = bend)
private const val HALF = PI.toFloat()

/** Pedais girando em volta de [c]. */
private fun crank(c0: P, r: Float): Prop = {
    ring(c0, r * 0.62f, 1.6f, c.gear)
    line(s.foot2 + P(0f, 2f), s.foot + P(0f, 2f), 2f, c.gear)
}

private fun treadmill(slope: Float): Prop = {
    line(12f, 92f, 84f, 92f - slope, 4.6f, c.gear)
    line(82f, 91f - slope, 78f, 40f, 2.6f, c.soft)
    line(68f, 46f, 80f, 40f, 3.4f, c.gear)
}

internal val cardioArt: Arts = mapOf(
    "treadmill" to {
        art(
            side(44f, 47f, 8f, An(-46f, 44f), An(52f, -14f), arm2 = An(34f, 124f), leg2 = An(-22f, -84f)),
            side(44f, 47f, 8f, An(34f, 124f), An(-22f, -84f), arm2 = An(-46f, 44f), leg2 = An(52f, -14f)),
            back = listOf(treadmill(0f)), floor = false,
        )
    },
    "walking" to {
        art(
            side(42f, 47.5f, 3f, An(-22f, -6f), To(56f, 83.6f), arm2 = An(20f, 34f), leg2 = To(28f, 85f), toe2 = 50f),
            side(42f, 47.5f, 3f, An(20f, 34f), To(28f, 85f), arm2 = An(-22f, -6f), leg2 = To(56f, 83.6f), toe = 50f),
            back = listOf(treadmill(6f)), floor = false,
        )
    },
    "bike" to {
        val k = P(50f, 78f)
        art(
            *around(12) { a -> side(36f, 48f, 24f, To(66f, 42f), round(k, 7f, 7f, a).limb(), leg2 = round(k, 7f, 7f, a + HALF).limb(), toe = 80f, toe2 = 80f) },
            back = listOf({
                line(36f, 57f, 40f, 90f, 2.6f, c.soft); pad(P(29f, 56f), P(42f, 56f), 4.6f); line(66f, 44f, 60f, 90f, 2.6f, c.soft)
                line(62f, 43f, 70f, 41f, 3f, c.gear); line(24f, 92f, 76f, 92f, 3f, c.soft); line(40f, 80f, 60f, 80f, 2.6f, c.soft)
            }, crank(k, 9f)), cycle = true,
        )
    },
    "recumbent_bike" to {
        val k = P(72f, 72f)
        art(
            *around(12) { a -> side(34f, 70f, -16f, To(46f, 72f, 0.95f), round(k, 6.5f, 6.5f, a).limb(), leg2 = round(k, 6.5f, 6.5f, a + HALF).limb(), toe = 130f, toe2 = 130f) },
            back = listOf(seatSide(34f, 70f, -16f), { line(28f, 92f, 86f, 92f, 3f, c.soft); line(72f, 72f, 72f, 92f, 2.8f, c.soft); line(74f, 60f, 70f, 46f, 2.4f, c.soft); line(66f, 47f, 74f, 43f, 3.2f, c.gear) }, crank(k, 9f)), cycle = true,
        )
    },
    "air_bike" to {
        val k = P(48f, 78f)
        art(
            *around(12) { a ->
                val swing = cos(a) * 6f
                side(34f, 48f, 18f, To(58f - swing, 40f), round(k, 7f, 7f, a).limb(), To(58f + swing, 40f), round(k, 7f, 7f, a + HALF).limb(), toe = 80f, toe2 = 80f)
            },
            back = listOf({
                line(34f, 57f, 38f, 90f, 2.6f, c.soft); pad(P(27f, 56f), P(40f, 56f), 4.6f); line(20f, 92f, 88f, 92f, 3f, c.soft)
                dot(P(74f, 74f), 14f, c.soft); ring(P(74f, 74f), 14f, 2f, c.gear)
                for (i in 0..5) line(P(74f, 74f), P(74f, 74f) + dir(i * 60f + t * 360f) * 11f, 1.4f, c.gear)
                line(s.hand2, P(66f, 80f), 2f, c.soft)
            }, crank(k, 9f)),
            front = listOf({ line(s.hand + P(0f, -4f), P(64f, 80f), 2.4f, c.gear) }), cycle = true,
        )
    },
    "elliptical" to {
        val k = P(48f, 84f)
        art(
            *around(12) { a ->
                val swing = cos(a) * 9f
                side(46f, 48f, 4f, To(62f - swing, 36f), round(k, 12f, 4f, a).limb(), To(62f + swing, 36f), round(k, 12f, 4f, a + HALF).limb())
            },
            back = listOf({
                line(14f, 93f, 88f, 93f, 3f, c.soft); ring(P(82f, 80f), 9f, 2.4f, c.soft); line(s.foot2 + P(-6f, 4f), P(82f, 80f), 2f, c.soft); line(s.hand2, P(70f, 78f), 2f, c.soft)
            }),
            front = listOf({ line(s.foot + P(-6f, 4.4f), P(82f, 82f), 2.6f, c.gear); line(s.hand + P(0f, -4f), P(68f, 80f), 2.4f, c.gear) }), cycle = true,
        )
    },
    "rowing_machine" to {
        val feet = To(72f, 82f)
        art(
            side(52f, 77f, 26f, To(79f, 62f), feet, toe = 130f), side(35f, 77f, -20f, To(38f, 58f, 0.95f), feet, toe = 130f),
            back = listOf({
                line(14f, 88f, 88f, 88f, 2.8f, c.soft); line(18f, 88f, 18f, 94f, 2.4f, c.soft); line(82f, 88f, 82f, 94f, 2.4f, c.soft)
                dot(P(87f, 74f), 9f, c.soft); ring(P(87f, 74f), 9f, 2f, c.gear); line(76f, 78f, 72f, 88f, 3f, c.gear)
                line(s.hip + P(-5f, 7.4f), s.hip + P(5f, 7.4f), 4f, c.gear); cable(P(87f, 68f), s.hand)
            }),
            front = listOf({ line(s.hand - P(0f, 3f), s.hand + P(0f, 3f), 2.6f, c.weight) }), still = 0.75f,
        )
    },
    "stairs" to {
        val steps: Prop = {
            for (i in 0..3) box(34f + i * 14f, 82f - i * 12f, 60f - i * 14f, 12f + i * 12f, 1f, if (i % 2 == 0) c.soft else c.soft)
            for (i in 0..3) line(35f + i * 14f, 82f - i * 12f, 47f + i * 14f, 82f - i * 12f, 2.4f, c.gear)
        }
        art(
            side(38f, 42f, 10f, An(-30f, 40f), To(55f, 67f), arm2 = An(36f, 100f), leg2 = To(37f, 80f)), side(46f, 31f, 6f, An(36f, 100f), To(55f, 67f), arm2 = An(-30f, 40f), leg2 = To(60f, 56f)),
            back = listOf(steps),
        )
    },
    "jump_rope" to {
        val arm = An(20f, 62f, 1f, 0.8f)
        val leg = An(3f, 0f)
        art(
            front(50f, arm, leg), front(50f, arm, leg), front(45f, arm, leg), front(50f, arm, leg), front(50f, arm, leg),
            back = listOf({ if (t < 0.25f || t > 0.75f) rope(this) }), front = listOf({ if (t in 0.25f..0.75f) rope(this) }), cycle = true, zoom = 0.94f,
        )
    },
    "jumping_jacks" to { art(front(51f, An(8f, 4f), An(2f, 0f)), front(53f, An(146f, 164f), An(26f, 20f)), zoom = 0.88f, still = 1f) },
    "battle_ropes" to {
        val low = To(60f, 62f)
        val high = To(60f, 36f)
        val leg = To(46f, ANKLE)
        art(
            side(34f, 63f, 30f, high, leg, low, head = -10f), side(34f, 63f, 30f, low, leg, high, head = -10f),
            back = listOf({ wave(this, s.hand2, c.soft) }), front = listOf({ wave(this, s.hand, c.weight) }),
        )
    },
    "sled_push" to {
        val hold = To(70f, 48f)
        art(
            side(34f, 58f, 60f, hold, To(12f, 88f), leg2 = To(42f, ANKLE), toe = 40f, head = -20f), side(34f, 58f, 60f, hold, To(42f, ANKLE), leg2 = To(12f, 88f), toe2 = 40f, head = -20f),
            back = listOf({ line(64f, 91f, 96f, 91f, 4f, c.gear); line(71f, 42f, 71f, 90f, 2.8f, c.gear); line(86f, 60f, 86f, 90f, 2.4f, c.gear); box(78f, 72f, 16f, 5f, 1.6f, c.weight); box(78f, 79f, 16f, 5f, 1.6f, c.weight) }),
        )
    },
)

/** Corda girando em volta do corpo: passa por cima da cabeça e por baixo dos pés. */
private fun rope(a: Art) = with(a) {
    val k = -cos(2 * HALF * t)
    val y = 50f + k * 62f
    curve(s.hand2, P(s.hand2.x - 8f, y), P(s.hand.x + 8f, y), s.hand, 1.4f, c.weight)
}

/** Corda naval ondulando da mão até a parede. */
private fun wave(a: Art, from: P, color: androidx.compose.ui.graphics.Color) = with(a) {
    val end = P(97f, 90f)
    val phase = if (from.y < 49f) 0f else HALF
    val pts = (0..16).map { i ->
        val k = i / 16f
        mix(from, end, k) + P(0f, sin(k * 3 * HALF + phase) * 8f * (1 - k) * k * 3f)
    }
    poly(*pts.toTypedArray(), w = 2.4f, color = color)
}

// ---------- Mobilidade ----------

private fun roller(p: P): Prop = { dot(p, 5.6f, c.gear); dot(p, 2f, c.paper) }

internal val mobilityArt: Arts = mapOf(
    "worlds_greatest" to {
        val lead = To(68f, ANKLE)
        val rear = To(12f, 88f)
        art(
            side(44f, 73f, 62f, To(66f, 86f), rear, To(72f, ANKLE), lead, toe = 30f, head = -10f), side(44f, 73f, 62f, An(170f, 176f), rear, To(72f, ANKLE), lead, toe = 30f, head = -10f), still = 1f,
        )
    },
    "childs_pose" to {
        art(fours(), side(31f, 77f, 103f, An(80f, 90f), An(66f, -78f), toe = -90f, bow = 3f), still = 1f)
    },
    "cat_cow" to {
        art(fours().copy(bow = -4f, head = -22f), fours().copy(bow = 7f, head = 34f), still = 1f)
    },
    "hip_flexor_stretch" to {
        val hips = On(4f, -20f, 0.9f, 0.9f)
        art(
            side(42f, 71f, 0f, hips, An(-4f, -90f), leg2 = To(62f, ANKLE), toe = -90f), side(50f, 75f, -6f, hips, An(-38f, -90f), leg2 = To(66f, ANKLE), toe = -90f), still = 1f,
        )
    },
    "quad_stretch" to {
        art(
            side(48f, 51f, 0f, An(2f, 4f), An(0f, 0f), leg2 = To(50f, ANKLE)), side(48f, 51f, 0f, To(41f, 51f), An(-4f, -168f), An(84f, 88f), To(50f, ANKLE), toe = -120f), still = 1f,
        )
    },
    "hamstring_stretch" to {
        art(
            side(32f, 86.5f, 0f, An(24f, 50f), An(90f, 90f), toe = 180f), side(32f, 86.5f, 48f, An(84f, 82f), An(90f, 90f), toe = 180f, bow = 3f, head = 8f), still = 1f,
        )
    },
    "calf_stretch" to {
        val wall: Prop = { line(82f, 8f, 82f, FLOOR, 4f, c.soft) }
        art(
            side(48f, 53f, 8f, To(78f, 34f), To(28f, ANKLE), leg2 = To(56f, ANKLE)), side(54f, 55f, 14f, To(78f, 36f), To(30f, 90f), leg2 = To(62f, ANKLE)), back = listOf(wall), still = 1f,
        )
    },
    "chest_stretch" to {
        art(
            front(arm = An(90f, 176f), arm2 = An(10f, 4f)), front(arm = An(98f, 184f, 0.95f, 1f), arm2 = An(12f, 4f), lean = -5f, x = 48f),
            back = listOf({ line(78f, 4f, 78f, FLOOR, 5f, c.soft) }), still = 1f,
        )
    },
    "triceps_stretch" to { art(front(arm = An(172f, 326f), arm2 = To(64f, 13f), lean = 0f), front(arm = An(182f, 318f), arm2 = To(59f, 12f), lean = -4f), zoom = 0.88f, still = 1f, armsBehind = true) },
    "shoulder_stretch" to { art(front(arm = An(-64f, -76f), arm2 = To(52f, 30f)), front(arm = An(-80f, -88f), arm2 = To(51f, 27f)), still = 1f) },
    "glute_stretch" to {
        art(
            side(38f, 86.5f, -10f, An(-30f, -10f), To(58f, ANKLE), leg2 = An(90f, 90f), toe2 = 180f), side(38f, 86.5f, 4f, To(54f, 70f), To(56f, ANKLE), leg2 = An(90f, 90f), toe2 = 180f), still = 1f,
        )
    },
    "groin_stretch" to {
        val hands = To(53f, 85f)
        art(front(81f, hands, An(104f, -76f)), front(81f, hands, An(86f, -94f)), still = 1f)
    },
    "inchworm" to {
        art(
            side(47.5f, 51f, 0f, An(4f, 8f), To(48f, ANKLE)), side(36f, 53f, 138f, To(62f, 90f), To(30f, ANKLE), bow = 2f), planche(16f, 89f, 67f, To(78f, 91f)), still = 0.5f,
        )
    },
    "arm_circles" to {
        art(
            *around(12) { a -> front(arm = An(90f + 13f * sin(a), 90f + 13f * sin(a), 0.94f + 0.06f * cos(a), 0.94f + 0.06f * cos(a))) },
            back = listOf({ for (g in listOf(-1f, 1f)) ring(P(50f + 34f * g, 27f), 6f, 1.4f, c.soft) }), cycle = true,
        )
    },
    "lat_foam_roll" to {
        art(
            side(56f, 82f, -84f, An(-110f, -96f), To(76f, ANKLE), leg2 = An(92f, 90f)), side(50f, 82f, -84f, An(-110f, -96f), To(72f, ANKLE), leg2 = An(92f, 90f)), back = listOf(roller(P(36f, 88f))),
        )
    },
    "quad_foam_roll" to {
        val arm = An(4f, 90f)
        art(side(54f, 79f, 84f, arm, An(-90f, -88f), toe = -60f), side(48f, 79f, 84f, arm, An(-90f, -88f), toe = -60f), back = listOf(roller(P(38f, 88.4f))))
    },
    "hamstring_foam_roll" to {
        art(side(40f, 78f, -50f, To(14f, ANKLE), An(88f, 86f)), side(46f, 78f, -56f, To(17f, ANKLE), An(88f, 86f)), back = listOf(roller(P(58f, 88f))))
    },
    "it_band_foam_roll" to {
        val low = An(0f, 90f, 1f, 0.45f)
        fun p(x: Float) = front(74f, low, An(-78f, -80f), An(30f, 60f), An(70f, 20f, 0.7f, 0.7f), lean = 76f, x = x)
        art(p(50f), p(44f), back = listOf(roller(P(36f, 88.4f))))
    },
)
