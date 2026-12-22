package com.kgrow.app.ui.art

import com.kgrow.app.data.MuscleGroup

/*
 * Peças que os desenhos reaproveitam: poses básicas, equipamentos e os movimentos mais comuns
 * (supino, remada, agachamento...). Cada exercício só diz o que tem de diferente.
 */

internal fun side(
    x: Float, y: Float, lean: Float = 0f, arm: Limb = An(4f, 10f), leg: Limb = To(50f, ANKLE),
    arm2: Limb? = null, leg2: Limb? = null, toe: Float? = null, toe2: Float? = null, head: Float = 0f, shrug: Float = 0f, bow: Float = 0f,
) = Pose(View.SIDE, x, y, lean, arm, leg, arm2, leg2, toe, toe2, head, shrug = shrug, bow = bow)

/** Pose de lado presa pelo ombro: para quem está pendurado ou apoiado nos ombros. */
internal fun hang(
    x: Float, y: Float, lean: Float = 0f, arm: Limb = An(4f, 10f), leg: Limb = An(8f, -20f),
    arm2: Limb? = null, leg2: Limb? = null, toe: Float? = null, toe2: Float? = null, head: Float = 0f, bow: Float = 0f,
) = Pose(View.SIDE, x, y, lean, arm, leg, arm2, leg2, toe, toe2, head, byShoulder = true, bow = bow)

internal fun front(
    y: Float = 51f, arm: Limb = An(8f, 4f), leg: Limb = An(6f, 2f), arm2: Limb? = null, leg2: Limb? = null,
    lean: Float = 0f, x: Float = 50f, torso: Float = 1f, shrug: Float = 0f, view: View = View.FRONT, head: Float = 0f,
) = Pose(view, x, y, lean, arm, leg, arm2, leg2, head = head, torso = torso, shrug = shrug)

internal fun behind(y: Float = 51f, arm: Limb = An(8f, 4f), leg: Limb = An(6f, 2f), arm2: Limb? = null, leg2: Limb? = null, x: Float = 50f, torso: Float = 1f, shrug: Float = 0f) =
    front(y, arm, leg, arm2, leg2, x = x, torso = torso, shrug = shrug, view = View.BACK)

/** Sentado de frente: as coxas vêm na direção de quem vê. */
internal val SIT: Limb = An(62f, 2f, 0.5f, 1f)
internal fun sitFront(arm: Limb, arm2: Limb? = null, y: Float = 67f, leg: Limb = SIT, view: View = View.FRONT, shrug: Float = 0f) =
    front(y, arm, leg, arm2, view = view, shrug = shrug)

/** Corpo reto apoiado nos pés, dos tornozelos [ax],[ay] até a altura [sy] do ombro. Cabeça para a direita. */
internal fun planche(ax: Float, ay: Float, sy: Float, arm: Limb, arm2: Limb? = null, leg: Limb? = null, leg2: Limb? = null, sag: Float = 0f, toe: Float? = 10f): Pose {
    val len = THIGH + SHIN + TORSO
    val dy = ay - sy
    val dx = kotlin.math.sqrt((len * len - dy * dy).coerceAtLeast(1f))
    val u = P(dx / len, -dy / len)
    val hip = P(ax, ay) + u * (THIGH + SHIN - 0.1f) + P(0f, sag)
    val lean = Math.toDegrees(kotlin.math.atan2(u.x.toDouble(), -u.y.toDouble())).toFloat()
    return side(hip.x, hip.y, lean, arm, leg ?: To(ax, ay), arm2, leg2, toe = toe, head = -18f)
}

// ---------- Equipamentos ----------

/** O que está nas mãos. */
internal enum class Load { BAR, EZ, DB, DB_END, SMITH, KB, PLATE, NONE }

internal fun prop(p: Prop): Prop = p

internal val barAtHand: Prop = { plate(s.hand) }
internal val smallBar: Prop = { plate(s.hand, 6f) }
internal val farDumbbell: Prop = { dumbbell(s.hand2, 90f) }

internal fun rail(x: Float): Prop = { line(x, 6f, x, FLOOR, 1.8f, c.soft); for (i in 0..6) line(x - 1.8f, 14f + i * 11f, x, 14f + i * 11f, 1.2f, c.soft) }
internal fun railAtHand(): Prop = { val x = s.hand.x; line(x, 5f, x, FLOOR, 2f, c.soft); for (i in 0..7) line(x, 12f + i * 10f, x + 2.4f, 12f + i * 10f, 1.2f, c.soft) }

/** Barra na frente ligando as duas mãos. */
internal fun barHands(half: Float = 36f, ez: Boolean = false, plates: Boolean = true): Prop = { barbell(s.hand2, s.hand, half, plates, ez) }
internal val dbHands: Prop = { dumbbell(s.hand, 90f); dumbbell(s.hand2, 90f) }

/** Halteres cruzados em relação ao antebraço: pegada neutra. */
internal val dbNeutral: Prop = {
    fun ang(j: Joints): Float { val v = j.c - j.b; return Math.toDegrees(kotlin.math.atan2(v.x.toDouble(), v.y.toDouble())).toFloat() + 90f }
    dumbbell(s.hand, ang(s.arm))
}
internal val dbNeutralBoth: Prop = {
    fun ang(j: Joints): Float { val v = j.c - j.b; return Math.toDegrees(kotlin.math.atan2(v.x.toDouble(), v.y.toDouble())).toFloat() + 90f }
    dumbbell(s.hand2, ang(s.arm2)); dumbbell(s.hand, ang(s.arm))
}

internal fun cableFrom(x: Float, y: Float, side2: Boolean = false): Prop = { cable(P(x, y), if (side2) s.hand2 else s.hand); pulley(P(x, y)) }
internal fun towerAt(x: Float, top: Float = 6f): Prop = { tower(x, top) }

/** Banco vazio de lado. */
internal fun flatBench(x1: Float, x2: Float, y: Float): Prop = {
    post(x1 + 5f, y); post(x2 - 5f, y)
    pad(P(x1, y), P(x2, y))
}

/** Assento de frente, com ou sem encosto. */
internal fun seatFront(back: Boolean = true, y: Float = 74f): Prop = {
    post(50f, y)
    if (back) box(42.5f, y - 38f, 15f, 38f, 4f, c.soft)
    box(40f, y - 2.4f, 20f, 5f, 2.4f, c.gear)
}

/** Assento de lado, com encosto atrás. */
internal fun seatSide(x: Float, y: Float, back: Float = -8f, tall: Float = 30f): Prop = {
    post(x + 3f, y + 7f)
    pad(P(x - 7f, y + 8f), P(x + 12f, y + 8f))
    if (tall > 0f) {
        val u = P(kotlin.math.sin(Math.toRadians(back.toDouble())).toFloat(), -kotlin.math.cos(Math.toRadians(back.toDouble())).toFloat())
        pad(P(x - 9.6f, y + 3f), P(x - 9.6f, y + 3f) + u * tall)
    }
}

/** Alavanca de máquina entre um ponto fixo e a mão. */
internal fun lever(px: Float, py: Float, grip: Float = 0f): Prop = {
    line(P(px, py), s.hand, 2.2f, c.gear)
    dot(P(px, py), 2.4f, c.gear)
    line(s.hand - dir(grip) * 4f, s.hand + dir(grip) * 4f, 3f, c.weight)
}

internal fun art(
    vararg poses: Pose, back: List<Prop> = emptyList(), mid: List<Prop> = emptyList(), front: List<Prop> = emptyList(),
    still: Float = 0f, floor: Boolean = true, zoom: Float = 1f, cx: Float = 50f, cy: Float = FLOOR, shiftX: Float = 0f, shiftY: Float = 0f,
    armsBehind: Boolean = false, flip: Boolean = false, muscles: List<MuscleGroup>? = null, cycle: Boolean = false,
) = ExerciseArt(poses.toList(), back, mid, front, still, floor, zoom, cx, cy, shiftX, shiftY, armsBehind, flip, muscles, cycle)

// ---------- Movimentos ----------

/** Supino de lado em banco com inclinação [inc] (graus; negativo = declinado). */
internal fun benchPress(inc: Float, load: Load, tuck: Float = 0f, still: Float = 0.15f): ExerciseArt {
    val lean = -90f + inc
    val u = P(kotlin.math.sin(Math.toRadians(lean.toDouble())).toFloat(), -kotlin.math.cos(Math.toRadians(lean.toDouble())).toFloat())
    val f = P(-u.y, u.x)
    val hip = when { inc > 5f -> P(60f, 70f); inc < -5f -> P(58f, 56f); else -> P(58f, 65f) }
    val sh = hip + u * (TORSO * 0.92f)
    val low = hip + u * (TORSO * 0.74f) + f * 10.5f
    val top = P(sh.x + 1.5f + inc * 0.03f, sh.y - 25.6f)
    val feet = if (inc < -5f) To(86f, 71f) else To(79f, ANKLE)
    val b = f * -8.4f
    val bench: Prop = {
        val a1 = hip + u * (if (inc > 5f) 3f else -3f) + b
        val a2 = hip + u * 38f + b
        post(mix(a1, a2, 0.2f).x, mix(a1, a2, 0.2f).y); post(mix(a1, a2, 0.75f).x, mix(a1, a2, 0.75f).y)
        pad(a1, a2)
        if (inc > 5f) pad(hip + P(-1f, 9.6f), hip + P(12f, 8.6f))
        if (inc < -5f) { line(66f, 62f, 88f, 78f, 2f, c.soft); dot(P(83f, 76f), 3f, c.gear) }
    }
    return art(
        side(hip.x, hip.y, lean, To(low.x + tuck, low.y, 0.62f, 0.95f), feet),
        side(hip.x, hip.y, lean, To(top.x, top.y), feet),
        back = listOfNotNull(bench, railAtHand().takeIf { load == Load.SMITH }, farDumbbell.takeIf { load == Load.DB }),
        mid = listOfNotNull(barAtHand.takeIf { load == Load.BAR || load == Load.SMITH }),
        front = listOfNotNull(prop { dumbbell(s.hand, 90f) }.takeIf { load == Load.DB }),
        still = still,
    )
}

/** Deitado, visto da direção da cabeça: mostra a largura da pegada. */
internal fun headOn(arms: List<Limb>, back: List<Prop> = emptyList(), front: List<Prop> = emptyList(), mid: List<Prop> = emptyList(), still: Float = 0f, ground: Boolean = false, y: Float = 66f): ExerciseArt {
    val sy = if (ground) 85f else y
    val bench: Prop = { if (!ground) { post(50f, sy + 8f); box(40f, sy + 5.5f, 20f, 5f, 2.4f, c.gear) } }
    val leg: Limb = if (ground) To(66f, 91f, 0.55f, 0.6f) else To(67f, ANKLE, 0.75f, 1f)
    return art(
        *arms.map { Pose(View.HEAD_ON, 50f, sy + 3f, arm = it, leg = leg, torso = 0.12f) }.toTypedArray(),
        back = listOf(bench) + back, mid = mid, front = front, still = still,
    )
}

/** Flexão de lado. */
internal fun pushUp(ay: Float = 89f, handY: Float = ANKLE, handX: Float = 78f, low: Float = 9f, props: List<Prop> = emptyList()): ExerciseArt = art(
    planche(12f, ay, handY - 24.6f, To(handX, handY)),
    planche(12f, ay, handY - low, To(handX, handY, 0.85f)),
    back = props,
)

/** Flexão vista de frente, para mostrar a largura das mãos. */
internal fun pushUpFront(w: Float): ExerciseArt = art(
    Pose(View.HEAD_ON, 50f, 71f, arm = To(50f + w, 92f), leg = An(0f, 0f, 0.05f, 0.05f), torso = 0.12f),
    Pose(View.HEAD_ON, 50f, 85f, arm = To(50f + w, 92f, 1f, 1f), leg = An(0f, 0f, 0.05f, 0.05f), torso = 0.12f),
    zoom = 1.12f,
)

/** De pé, quadril para trás e tronco inclinado, puxando a carga do chão até o tronco. */
internal fun bentRow(lean: Float, load: Load, reach: P = P(0f, 0f), still: Float = 0f): ExerciseArt {
    val hip = P(38f, 55f)
    val a = Math.toRadians(lean.toDouble())
    val sh = hip + P(kotlin.math.sin(a).toFloat(), -kotlin.math.cos(a).toFloat()) * (TORSO * 0.92f)
    val down = To(sh.x + 1f + reach.x, sh.y + 26f)
    val up = To(hip.x + 11f, hip.y + 5.5f + reach.y)
    val hold: Prop = if (load == Load.DB) dbNeutral else prop { plate(s.hand, 8f) }
    return art(
        side(hip.x, hip.y, lean, down, To(48f, ANKLE), head = -20f),
        side(hip.x, hip.y, lean, up, To(48f, ANKLE), head = -20f),
        back = listOfNotNull(railAtHand().takeIf { load == Load.SMITH }, prop { dumbbell(s.hand2, 90f) }.takeIf { load == Load.DB }),
        mid = listOfNotNull(hold.takeIf { load != Load.DB }), front = listOfNotNull(hold.takeIf { load == Load.DB }), still = still,
    )
}

/** Sentado no chão ou no banco baixo, puxando o cabo na horizontal. */
internal fun cableRow(handY: Float = 57f, endX: Float = 43f, single: Boolean = false, pull: Float = 56f, bend: Float = 1f, tip: (Art.() -> Unit)? = null): ExerciseArt {
    val rest: Limb? = if (single) To(52f, 68f) else null
    return art(
        side(33f, 71f, 14f, To(64f, handY - 4f), To(70f, 80f), rest, toe = 150f),
        side(33f, 71f, -6f, To(endX, handY, 0.95f, 1f, bend), To(70f, 80f), rest, toe = 150f),
        back = listOf(towerAt(90f, 30f), { post(24f, 80f); post(44f, 80f); pad(P(18f, 80f), P(48f, 80f)) }, { line(74f, 74f, 80f, 90f, 3.6f, c.gear) }, cableFrom(88f, pull)),
        front = listOf(tip ?: { line(s.hand + P(1.5f, -3.6f), s.hand + P(1.5f, 3.6f), 2.4f, c.weight) }),
        still = 0f,
    )
}

/** Puxada alta vista de costas. */
internal fun pulldown(w: Float, view: View = View.BACK, half: Float = 27f, bent: Boolean = true): ExerciseArt = art(
    sitFront(To(50f + w, 17f), y = 69f, view = view),
    sitFront(To(50f + w * 0.96f, 43f), y = 69f, view = view),
    back = listOf({ line(50f, 5f, 50f, mix(s.hand, s.hand2, 0.5f).y, 0.9f, c.weight); line(30f, 5f, 70f, 5f, 3f, c.soft); pulley(P(50f, 6f)) }, seatFront(false, 77f)),
    front = listOf({
        val y = s.hand.y
        if (bent) poly(P(50f - half, y + 4f), P(50f - half + 6f, y), P(50f + half - 6f, y), P(50f + half, y + 4f), w = 2.2f, color = c.weight)
        else line(50f - half, y, 50f + half, y, 2.2f, c.weight)
    }),
)

/** Barra fixa: o corpo sobe até o queixo passar da barra. */
internal fun pullUp(w: Float, view: View, extra: List<Prop> = emptyList()): ExerciseArt = art(
    front(58f, To(50f + w, 11f), An(4f, 0f, 1f, 0.6f), view = view),
    front(43.5f, To(50f + w, 11f), An(4f, 0f, 1f, 0.6f), view = view),
    back = listOf<Prop>({ line(12f, 11f, 88f, 11f, 2.6f, c.gear); line(12f, 11f, 12f, 4f, 2.6f, c.soft); line(88f, 11f, 88f, 4f, 2.6f, c.soft) }) + extra,
    front = listOf({ for (h in listOf(s.hand, s.hand2)) dot(h, 2.6f, c.body) }),
    floor = false,
)

/** Levantamento do chão até ficar de pé. */
internal fun deadlift(hipLow: P, leanLow: Float, r: Float = 11f, lift: Float = 0f, props: List<Prop> = emptyList(), load: Prop = { plate(s.hand, r) }, still: Float = 0f): ExerciseArt {
    val a = Math.toRadians(leanLow.toDouble())
    val sh = hipLow + P(kotlin.math.sin(a).toFloat(), -kotlin.math.cos(a).toFloat()) * (TORSO * 0.92f)
    return art(
        side(hipLow.x, hipLow.y, leanLow, To(sh.x - 0.5f, sh.y + 26.2f), To(48f, ANKLE - lift), head = -16f),
        side(48f, 51f - lift, 0f, An(6f, 8f), To(48f, ANKLE - lift)),
        back = props, mid = listOf(load), still = still,
    )
}

/** Terra romeno e variações: joelho quase parado, o quadril vai para trás. */
internal fun hinge(lean: Float, load: Load, hipX: Float = 37f, props: List<Prop> = emptyList(), still: Float = 1f): ExerciseArt {
    val hip = P(hipX, 53f)
    val a = Math.toRadians(lean.toDouble())
    val sh = hip + P(kotlin.math.sin(a).toFloat(), -kotlin.math.cos(a).toFloat()) * (TORSO * 0.92f)
    return art(
        side(48f, 51f, 0f, An(6f, 8f), To(48f, ANKLE)),
        side(hip.x, hip.y, lean, To(sh.x - 5f, sh.y + 26f), To(48f, ANKLE), head = -16f),
        back = props + listOfNotNull(railAtHand().takeIf { load == Load.SMITH }, prop { dumbbell(s.hand2, 90f) }.takeIf { load == Load.DB }),
        mid = listOfNotNull(prop { plate(s.hand, 8.5f) }.takeIf { load == Load.BAR || load == Load.SMITH }),
        front = listOfNotNull(prop { dumbbell(s.hand, 90f) }.takeIf { load == Load.DB }),
        still = still,
    )
}

/** Agachamento de lado. [arm] é a posição dos braços em pé e agachado. */
internal fun squat(
    armTop: Limb, armLow: Limb = armTop, lean: Float = 36f, hipLow: P = P(34f, 69f), back: List<Prop> = emptyList(), mid: List<Prop> = emptyList(), front: List<Prop> = emptyList(),
    leanTop: Float = 3f, still: Float = 1f, zoom: Float = 1f, foot: Float = 48f,
): ExerciseArt = art(
    side(foot - 1f, 51.2f, leanTop, armTop, To(foot, ANKLE)),
    side(hipLow.x, hipLow.y, lean, armLow, To(foot, ANKLE), head = -lean * 0.4f),
    back = back, mid = mid, front = front, still = still, zoom = zoom,
)

/** Barra apoiada nas costas. */
internal val barOnBack: Prop = { plate(s.spine(0.97f, -5f), 8.5f) }
internal val holdBack: Limb = On(-2.5f, 2f, 0.9f, 0.85f, -1f)

/** Afundos: uma perna na frente e outra atrás. */
internal fun lunge(arm: Limb, mid: List<Prop> = emptyList(), front: List<Prop> = emptyList(), back: List<Prop> = emptyList(), rear: To = To(20f, 88f), lead: To = To(64f, ANKLE), start: Pose? = null, low: P = P(43f, 69f)): ExerciseArt = art(
    start ?: side(44f, 54f, 2f, arm, lead, leg2 = rear, toe2 = 40f),
    side(low.x, low.y, 5f, arm, lead, leg2 = rear, toe2 = 20f),
    back = back, mid = mid, front = front, still = 1f,
)

/** Rosca de pé, de frente, com barra. */
internal fun curlFront(w: Float, ez: Boolean = false, reverse: Boolean = false, half: Float = 34f): ExerciseArt = art(
    front(arm = An(if (w > 14f) 16f else 6f, if (w > 14f) 18f else if (w < 9f) -22f else 2f)),
    front(arm = An(if (w > 14f) 20f else 8f, if (w > 14f) 14f else if (w < 9f) 34f else -4f, 1f, -0.92f)),
    front = listOf(barHands(half, ez)), still = 0.8f,
)

/** Rosca de lado: o cotovelo não sai do lugar. */
internal fun curlSide(load: Prop, start: Pose, end: Pose, back: List<Prop> = emptyList(), mid: Boolean = false, still: Float = 0.7f): ExerciseArt =
    art(start, end, back = back, mid = if (mid) listOf(load) else emptyList(), front = if (mid) emptyList() else listOf(load), still = still)

/** Tríceps no cabo, de lado: só o antebraço se mexe. */
internal fun pushdown(tip: Prop, arm2: Limb? = null): ExerciseArt = art(
    side(40f, 51.5f, 10f, An(2f, 118f), To(40f, ANKLE), arm2),
    side(40f, 51.5f, 10f, An(0f, 6f), To(40f, ANKLE), arm2),
    back = listOf(towerAt(86f), { line(60f, 7f, 86f, 7f, 2.6f, c.soft) }, cableFrom(62f, 8f)),
    front = listOf(tip), still = 0.75f,
)

/** De frente, braços abrindo ou subindo. */
internal fun raiseFront(vararg arms: Limb, front: List<Prop> = listOf(dbHands), back: List<Prop> = emptyList(), still: Float = 1f, zoom: Float = 1f, sit: Boolean = false): ExerciseArt =
    art(*arms.map { if (sit) sitFront(it) else front(arm = it) }.toTypedArray(), back = (if (sit) listOf(seatFront(false)) else emptyList()) + back, front = front, still = still, zoom = zoom)

/** Desenvolvimento de frente, da linha dos ombros até acima da cabeça. */
internal fun overhead(sit: Boolean, w: Float, hold: List<Prop>, back: List<Prop> = emptyList(), start: Limb? = null, arm2: Limb? = null): ExerciseArt {
    val y = if (sit) 67f else 51f
    val sh = y - TORSO * 0.92f
    val lo = start ?: To(50f + w, sh - 5f, 0.95f, 0.95f, 1f)
    val hi = To(50f + w * 0.92f, sh - 25.6f)
    val leg = if (sit) SIT else An(7f, 2f)
    return art(
        front(y, lo, leg, arm2), front(y, hi, leg, arm2),
        back = (if (sit) listOf(seatFront(true)) else emptyList()) + back, front = hold, still = 0.3f, zoom = if (sit) 1f else 0.84f,
    )
}

/** Puxar a barra para cima rente ao corpo, com os cotovelos altos. */
internal fun uprightRow(front: List<Prop>, back: List<Prop> = emptyList()): ExerciseArt = art(
    front(arm = To(56f, 52f)), front(arm = To(56.5f, 31f)), front = front, back = back, still = 1f,
)

internal fun shrug(front: List<Prop> = emptyList(), back: List<Prop> = emptyList(), arm: Limb = An(9f, 4f), view: View = View.FRONT): ExerciseArt = art(
    front(arm = arm, view = view), front(arm = arm, shrug = 4.2f, view = view), front = front, back = back, still = 0.8f, muscles = listOf(MuscleGroup.TRAPS),
)

/** De quatro: mãos sob os ombros e joelhos sob o quadril. */
internal fun fours(lean: Float = 82f, y: Float = 71f, arm: Limb = To(68f, 91f), arm2: Limb? = null, leg: Limb = An(0f, -90f), leg2: Limb? = null, head: Float = 0f) =
    side(42f, y, lean, arm, leg, arm2, leg2, toe = -90f, toe2 = -90f, head = head)
