package com.kgrow.app.ui.art

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Esqueleto dos desenhos de exercício. Tudo é medido num quadro de 100 x 100, com o chão em y = 94.
 * Uma pose diz onde está o quadril, a inclinação do tronco e como estão braços e pernas; daqui saem
 * as articulações, e o movimento é a passagem suave de uma pose para a outra.
 */

internal data class P(val x: Float, val y: Float) {
    operator fun plus(o: P) = P(x + o.x, y + o.y)
    operator fun minus(o: P) = P(x - o.x, y - o.y)
    operator fun times(k: Float) = P(x * k, y * k)
    val len get() = hypot(x, y)
    /** Um quarto de volta: para um braço caído, aponta para as costas. */
    val turn get() = P(-y, x)
    fun unit(): P = len.let { if (it < 1e-4f) P(0f, 1f) else P(x / it, y / it) }
}

internal fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t
internal fun mix(a: P, b: P, t: Float) = P(mix(a.x, b.x, t), mix(a.y, b.y, t))

private fun rad(deg: Float) = (deg * PI / 180).toFloat()

/** Direção de um membro: 0 = para baixo, 90 = para a frente (ou para fora), 180 = para cima. */
internal fun dir(deg: Float) = P(sin(rad(deg)), cos(rad(deg)))

internal const val TORSO = 26f
internal const val UPPER_ARM = 13.5f
internal const val FOREARM = 12.5f
internal const val THIGH = 20f
internal const val SHIN = 20f
internal const val FLOOR = 94f
internal const val ANKLE = 91f

/** Como um braço ou perna está. [su] e [sf] encurtam cada parte quando ela aponta para quem vê. */
internal sealed interface Limb {
    val su: Float
    val sf: Float
}

/** Mão ou pé num ponto do quadro; o cotovelo ou o joelho sai da conta. */
internal data class To(val x: Float, val y: Float, override val su: Float = 1f, override val sf: Float = 1f, val bend: Float = 1f) : Limb

/** Ângulo de cada parte. */
internal data class An(val a: Float, val b: Float, override val su: Float = 1f, override val sf: Float = 1f) : Limb

/** Mão num ponto preso ao tronco: [f] para a frente e [u] para cima, a partir do ombro. */
internal data class On(val f: Float, val u: Float, override val su: Float = 1f, override val sf: Float = 1f, val bend: Float = 1f) : Limb

internal enum class View {
    SIDE, FRONT, BACK,
    /** Pessoa deitada (ou em flexão) vista de frente para a cabeça. */
    HEAD_ON,
}

/**
 * @param x quadril (ou ombro, com [byShoulder])
 * @param lean inclinação do tronco: 0 = em pé, 90 = de bruços, -90 = de costas
 * @param arm braço de perto (de lado) ou da direita do quadro (de frente); [arm2] é o outro
 * @param toe direção do pé; sem valor, o pé fica apoiado no chão
 */
internal data class Pose(
    val view: View,
    val x: Float,
    val y: Float,
    val lean: Float = 0f,
    val arm: Limb = An(4f, 8f),
    val leg: Limb = To(50f, ANKLE),
    val arm2: Limb? = null,
    val leg2: Limb? = null,
    val toe: Float? = null,
    val toe2: Float? = null,
    val head: Float = 0f,
    val byShoulder: Boolean = false,
    val torso: Float = 1f,
    val shrug: Float = 0f,
    /** Curva das costas: positiva arredonda (abdominal), negativa arqueia. */
    val bow: Float = 0f,
)

internal class Joints(val a: P, val b: P, val c: P)

/** Articulações prontas para desenhar. */
internal class Skeleton(
    val view: View,
    val hip: P,
    val top: P,
    val head: P,
    /** Sentido da cabeça e sentido da frente do corpo. */
    val up: P,
    val front: P,
    val arm: Joints,
    val arm2: Joints,
    val leg: Joints,
    val leg2: Joints,
    val toe: P,
    val toe2: P,
    private val bow: Float,
) {
    val hand get() = arm.c
    val hand2 get() = arm2.c
    val foot get() = leg.c
    val foot2 get() = leg2.c

    /** Ponto do tronco: [k] de 0 (quadril) a 1 (ombros) e [f] para a frente. */
    fun spine(k: Float, f: Float = 0f) = mix(hip, top, k) + front * (f - bow * 4 * k * (1 - k).coerceAtLeast(0f))
}

private val FAR = P(2.4f, -1f)

/** Dobra uma articulação para a ponta do membro chegar em [target]. [side] diz para que lado ela dobra. */
private fun bendTo(o: P, target: P, l1: Float, l2: Float, side: (P) -> P): Joints {
    val v = target - o
    val d = v.len
    val u = v.unit()
    if (d >= l1 + l2 - 0.01f) return Joints(o, o + u * l1, o + u * (l1 + l2))
    val along = if (d < 1e-3f) 0f else ((l1 * l1 - l2 * l2 + d * d) / (2 * d)).coerceIn(-l1, l1)
    val h = sqrt((l1 * l1 - along * along).coerceAtLeast(0f))
    val mid = o + u * along + side(u) * h
    // Quando as duas partes não têm tamanho para chegar, a ponta segue a direção pedida
    val w = target - mid
    return Joints(o, mid, if (w.len < 1e-3f) mid + u * l2 else mid + w.unit() * l2)
}

private class Body(val hip: P, val top: P, val up: P, val front: P)

private fun mirror(l: Limb, cx: Float): Limb = when (l) {
    is To -> l.copy(x = 2 * cx - l.x)
    is An -> l
    is On -> l
}

/** Junta duas descrições do mesmo tipo; tipos diferentes são misturados já nas articulações. */
private fun mixLimb(a: Limb, b: Limb, t: Float): Limb? = when {
    a is To && b is To -> To(mix(a.x, b.x, t), mix(a.y, b.y, t), mix(a.su, b.su, t), mix(a.sf, b.sf, t), if (t < 0.5f) a.bend else b.bend)
    a is An && b is An -> An(mix(a.a, b.a, t), mix(a.b, b.b, t), mix(a.su, b.su, t), mix(a.sf, b.sf, t))
    a is On && b is On -> On(mix(a.f, b.f, t), mix(a.u, b.u, t), mix(a.su, b.su, t), mix(a.sf, b.sf, t), if (t < 0.5f) a.bend else b.bend)
    else -> null
}

private fun solve(l: Limb, o: P, body: Body, view: View, sign: Float, arm: Boolean, far: Boolean): Joints {
    val l1 = (if (arm) UPPER_ARM else THIGH) * l.su
    val l2 = (if (arm) FOREARM else SHIN) * l.sf
    val side = view == View.SIDE
    fun bent(target: P, bend: Float) = bendTo(o, target, l1, l2) { u ->
        val t = u.turn
        when {
            // De lado, o cotovelo dobra para trás e o joelho para a frente
            side -> t * (if (arm) bend else -bend)
            // De frente, os dois abrem para fora
            else -> t * ((if (t.x * sign >= 0f) 1f else -1f) * bend)
        }
    }
    val shift = if (side && far) FAR else P(0f, 0f)
    return when (l) {
        is To -> bent(P(l.x, l.y) + shift, l.bend)
        is On -> bent(o + body.front * (if (side) l.f else l.f * sign) + body.up * l.u, l.bend)
        is An -> {
            val u1 = dir(l.a).let { if (side) it else P(it.x * sign, it.y) }
            val u2 = dir(l.b).let { if (side) it else P(it.x * sign, it.y) }
            val m = o + u1 * l1
            Joints(o, m, m + u2 * l2)
        }
    }
}

private fun mixJoints(a: Joints, b: Joints, t: Float) = Joints(mix(a.a, b.a, t), mix(a.b, b.b, t), mix(a.c, b.c, t))

private const val SHOULDER_HALF = 9.2f
private const val HIP_HALF = 4.4f

internal fun skeleton(a: Pose, b: Pose, t: Float): Skeleton {
    val view = a.view
    val side = view == View.SIDE
    val lean = mix(a.lean, b.lean, t)
    val up = P(sin(rad(lean)), -cos(rad(lean)))
    val front = P(cos(rad(lean)), sin(rad(lean)))
    val len = TORSO * mix(a.torso, b.torso, t)
    fun hipOf(p: Pose): P {
        if (!p.byShoulder) return P(p.x, p.y)
        val u = P(sin(rad(p.lean)), -cos(rad(p.lean)))
        return P(p.x, p.y) - u * (TORSO * p.torso)
    }
    // Preso pelo ombro nas duas poses, o ombro anda reto e o quadril acompanha
    val hip = if (a.byShoulder && b.byShoulder) P(mix(a.x, b.x, t), mix(a.y, b.y, t)) - up * len
    else mix(hipOf(a), hipOf(b), t)
    val top = hip + up * len
    val shrug = mix(a.shrug, b.shrug, t)
    val body = Body(hip, top, up, front)

    val neck = lean + mix(a.head, b.head, t)
    val headUp = P(sin(rad(neck)), -cos(rad(neck)))
    val head = if (view == View.HEAD_ON) top + P(0f, -1.5f) else top + headUp * 9.6f

    val chest = mix(hip, top, 0.92f) + up * shrug
    fun limb(la: Limb, lb: Limb, o: P, sign: Float, arm: Boolean, far: Boolean): Joints {
        val one = mixLimb(la, lb, t)
        return if (one != null) solve(one, o, body, view, sign, arm, far)
        else mixJoints(solve(la, o, body, view, sign, arm, far), solve(lb, o, body, view, sign, arm, far), t)
    }

    val armO: P; val armO2: P; val legO: P; val legO2: P
    if (side) {
        armO = chest; armO2 = chest + FAR; legO = hip; legO2 = hip + FAR
    } else {
        armO = chest + front * SHOULDER_HALF; armO2 = chest - front * SHOULDER_HALF
        legO = hip + front * HIP_HALF; legO2 = hip - front * HIP_HALF
    }
    fun other(own: Limb?, near: Limb, cx: Float) = own ?: if (side) near else mirror(near, cx)
    val arm = limb(a.arm, b.arm, armO, 1f, arm = true, far = false)
    val arm2 = limb(other(a.arm2, a.arm, a.x), other(b.arm2, b.arm, b.x), armO2, -1f, arm = true, far = a.arm2 == null)
    val leg = limb(a.leg, b.leg, legO, 1f, arm = false, far = false)
    val leg2 = limb(other(a.leg2, a.leg, a.x), other(b.leg2, b.leg, b.x), legO2, -1f, arm = false, far = a.leg2 == null)

    fun toeOf(j: Joints, pa: Float?, pb: Float?, la: Limb, lb: Limb, sign: Float): P {
        if (!side) return j.c + P(1.8f * sign, 2.6f)
        fun angle(p: Float?, l: Limb) = p ?: if (l is An) l.b + 90f else 90f
        return j.c + dir(mix(angle(pa, la), angle(pb, lb), t)) * 6.4f
    }
    return Skeleton(
        view, hip, top, head, up, front, arm, arm2, leg, leg2,
        toe = toeOf(leg, a.toe, b.toe, a.leg, b.leg, 1f),
        toe2 = toeOf(leg2, a.toe2 ?: a.toe.takeIf { a.leg2 == null }, b.toe2 ?: b.toe.takeIf { b.leg2 == null }, a.leg2 ?: a.leg, b.leg2 ?: b.leg, -1f),
        bow = mix(a.bow, b.bow, t),
    )
}
