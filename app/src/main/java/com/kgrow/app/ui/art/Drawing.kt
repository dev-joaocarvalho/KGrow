package com.kgrow.app.ui.art

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import com.kgrow.app.data.MuscleGroup
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.min

/** Cores do desenho. [paper] é o fundo, usado para separar o braço do tronco com um fio de espaço. */
internal class ArtColors(
    val paper: Color,
    val body: Color,
    val far: Color,
    val gear: Color,
    val soft: Color,
    val weight: Color,
    val muscle: Color,
    val helper: Color,
)

internal typealias Prop = Art.() -> Unit

/**
 * Desenho de um exercício: as poses do movimento e o que aparece em volta.
 * As camadas de equipamento são atrás de tudo, entre o tronco e os braços, e na frente.
 */
internal class ExerciseArt(
    val poses: List<Pose>,
    val back: List<Prop> = emptyList(),
    val mid: List<Prop> = emptyList(),
    val front: List<Prop> = emptyList(),
    /** Momento usado na miniatura, de 0 (primeira pose) a 1 (última). */
    val still: Float = 0f,
    val floor: Boolean = true,
    val zoom: Float = 1f,
    /** Ponto que fica parado quando há [zoom]. */
    val cx: Float = 50f,
    val cy: Float = FLOOR,
    val shiftX: Float = 0f,
    val shiftY: Float = 0f,
    val armsBehind: Boolean = false,
    val flip: Boolean = false,
    /** Músculos a pintar, quando não são os do cadastro. */
    val muscles: List<MuscleGroup>? = null,
    /** Movimento contínuo, como pedalar: a última pose é igual à primeira. */
    val cycle: Boolean = false,
) {
    /** Esqueleto no momento [t], de 0 a 1 ao longo de todas as poses. */
    fun at(t: Float): Skeleton {
        if (poses.size == 1) return skeleton(poses[0], poses[0], 0f)
        val k = t.coerceIn(0f, 1f) * (poses.size - 1)
        val i = min(k.toInt(), poses.size - 2)
        return skeleton(poses[i], poses[i + 1], k - i)
    }

    val moves get() = poses.size > 1

    /** Espaço ocupado pela pessoa e pelo que ela segura, para enquadrar a miniatura. */
    fun bounds(t: Float): Rect {
        val s = at(t)
        val pts = listOf(s.head to 7f, s.hip to 6f, s.hand to 7f, s.hand2 to 7f, s.arm.b to 3f, s.arm2.b to 3f, s.leg.b to 4f, s.leg2.b to 4f, s.toe to 3f, s.toe2 to 3f)
            .map { (p, r) -> P(cx + (p.x - cx) * zoom + shiftX, cy + (p.y - cy) * zoom + shiftY) to r * zoom }
        return Rect(pts.minOf { it.first.x - it.second }, pts.minOf { it.first.y - it.second }, pts.maxOf { it.first.x + it.second }, pts.maxOf { it.first.y + it.second })
    }
}

private fun P.o() = Offset(x, y)
private fun deg(r: Float) = (r * 180 / PI).toFloat()

/** Forma lisa que liga dois círculos: é a base de braços, pernas e tronco. */
internal fun capsule(a: P, ra: Float, b: P, rb: Float): Path {
    val path = Path()
    val v = b - a
    val d = v.len
    if (d <= abs(ra - rb) + 0.01f) {
        val (c, r) = if (ra >= rb) a to ra else b to rb
        path.addOval(Rect(c.x - r, c.y - r, c.x + r, c.y + r))
        return path
    }
    val phi = deg(atan2(v.y, v.x))
    val al = deg(acos(((ra - rb) / d).coerceIn(-1f, 1f)))
    path.arcTo(Rect(a.x - ra, a.y - ra, a.x + ra, a.y + ra), phi + al, 360f - 2 * al, true)
    path.arcTo(Rect(b.x - rb, b.y - rb, b.x + rb, b.y + rb), phi - al, 2 * al, false)
    path.close()
    return path
}

/** Área de desenho de um quadro, já na escala de 100 x 100. */
internal class Art(val d: DrawScope, val c: ArtColors, val s: Skeleton, val t: Float) {

    // ---------- Traços básicos ----------

    fun line(a: P, b: P, w: Float, color: Color = c.gear, cap: StrokeCap = StrokeCap.Round) = d.drawLine(color, a.o(), b.o(), w, cap)
    fun line(x1: Float, y1: Float, x2: Float, y2: Float, w: Float, color: Color = c.gear) = line(P(x1, y1), P(x2, y2), w, color)
    fun dot(p: P, r: Float, color: Color) = d.drawCircle(color, r, p.o())
    fun ring(p: P, r: Float, w: Float, color: Color) = d.drawCircle(color, r, p.o(), style = Stroke(w))
    fun shape(p: Path, color: Color) = d.drawPath(p, color)
    fun outline(p: Path, w: Float = 1.7f) = d.drawPath(p, c.paper, style = Stroke(w * 2, join = StrokeJoin.Round))
    fun poly(vararg pts: P, w: Float, color: Color = c.gear) {
        val p = Path().apply { moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) } }
        d.drawPath(p, color, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    fun curve(a: P, c1: P, c2: P, b: P, w: Float, color: Color = c.weight) =
        d.drawPath(Path().apply { moveTo(a.x, a.y); cubicTo(c1.x, c1.y, c2.x, c2.y, b.x, b.y) }, color, style = Stroke(w, cap = StrokeCap.Round))
    fun box(x: Float, y: Float, w: Float, h: Float, r: Float = 2f, color: Color = c.gear) =
        d.drawRoundRect(color, Offset(x, y), Size(w, h), androidx.compose.ui.geometry.CornerRadius(r, r))

    // ---------- Pesos ----------

    /** Anilha vista de lado: é a barra apontando para quem vê. */
    fun plate(p: P, r: Float = 8.5f) {
        dot(p, r + 1.2f, c.paper)
        dot(p, r, c.weight)
        ring(p, r * 0.62f, 0.9f, c.paper)
        dot(p, 1.5f, c.paper)
    }

    /** Barra vista de frente, passando pelas mãos, com anilhas nas pontas. */
    fun barbell(a: P, b: P, half: Float = 36f, plates: Boolean = true, zig: Boolean = false, k: Float = 1f) {
        val m = mix(a, b, 0.5f)
        val u = (b - a).let { if (it.len < 0.5f) P(1f, 0f) else it.unit() }
        fun at(x: Float) = m + u * x
        val n = u.turn
        if (zig) {
            poly(at(-half), at(-11f), at(-7.5f) + n * 2.2f, at(-4f) - n * 0.6f, at(0f) + n * 1.4f, at(4f) - n * 0.6f, at(7.5f) + n * 2.2f, at(11f), at(half), w = 1.9f, color = c.weight)
        } else line(at(-half), at(half), 1.9f, c.weight)
        if (plates) for (sgn in listOf(-1f, 1f)) {
            val inner = at(sgn * (half - 7f)); val outer = at(sgn * (half - 3.2f))
            line(inner - n * 6.4f * k, inner + n * 6.4f * k, 3.4f * k, c.weight)
            line(outer - n * 4.2f * k, outer + n * 4.2f * k, 2.8f * k, c.weight)
        }
    }

    /** Halter; [angle] é a direção do cabo. */
    fun dumbbell(p: P, angle: Float, k: Float = 1f) {
        val u = dir(angle)
        val n = u.turn
        for (sgn in listOf(-1f, 1f)) {
            val h = p + u * (4.5f * k * sgn)
            line(h - n * 2.5f * k, h + n * 2.5f * k, 6f * k, c.paper)
        }
        line(p - u * 4f * k, p + u * 4f * k, 1.8f * k, c.weight)
        for (sgn in listOf(-1f, 1f)) {
            val h = p + u * (4.5f * k * sgn)
            line(h - n * 2.5f * k, h + n * 2.5f * k, 3.8f * k, c.weight)
        }
    }

    /** Halter visto de ponta. */
    fun dumbbellEnd(p: P, r: Float = 4.4f) {
        dot(p, r + 1f, c.paper)
        dot(p, r, c.weight)
        dot(p, r * 0.36f, c.paper)
    }

    fun kettlebell(p: P, angle: Float = 0f) {
        val u = dir(angle)
        val m = p + u * 6.6f
        dot(m, 5.8f, c.paper)
        d.drawCircle(c.weight, 3.2f, (p + u * 1.6f).o(), style = Stroke(1.8f))
        dot(m, 4.8f, c.weight)
    }

    // ---------- Aparelhos ----------

    fun cable(from: P, to: P) = line(from, to, 0.9f, c.weight)

    fun pulley(p: P) {
        dot(p, 2.8f, c.gear)
        dot(p, 1f, c.paper)
    }

    /** Coluna de polia com a pilha de pesos. */
    fun tower(x: Float, top: Float = 6f, bottom: Float = FLOOR) {
        line(x, top, x, bottom, 2.6f, c.soft)
        box(x - 4f, bottom - 22f, 8f, 20f, 1.4f, c.soft)
        for (i in 1..4) line(x - 2.6f, bottom - 22f + i * 4f, x + 2.6f, bottom - 22f + i * 4f, 0.7f, c.paper)
    }

    /** Estofado entre dois pontos. */
    fun pad(a: P, b: P, w: Float = 5f) = line(a, b, w, c.gear)
    fun post(x: Float, y: Float, to: Float = FLOOR) = line(x, y, x, to, 2f, c.soft)

    // ---------- Corpo ----------

    private fun limb(paths: List<Path>, color: Color, gap: Boolean) {
        if (gap) paths.forEach { outline(it, 1.15f) }
        paths.forEach { shape(it, color) }
    }

    private fun armPaths(j: Joints) = listOf(capsule(j.a, 3.5f, j.b, 2.7f), capsule(j.b, 2.7f, j.c, 2f), capsule(j.c, 2.3f, j.c, 2.3f))

    private fun legPaths(j: Joints, toe: P): List<Path> {
        val heel = if (s.view == View.SIDE) j.c - (toe - j.c).unit() * 1.4f else j.c
        return listOf(capsule(j.a, 5f, j.b, 3.7f), capsule(j.b, 3.7f, j.c, 2.3f), capsule(heel, 2.3f, toe, 1.6f))
    }

    private fun torsoPath(): Path {
        if (s.view == View.HEAD_ON) return capsule(s.top - P(8f, 0f), 5.4f, s.top + P(8f, 0f), 5.4f)
        if (s.view == View.SIDE) return Path().apply {
            op(capsule(s.spine(0.02f), 5f, s.spine(0.45f), 4.6f), capsule(s.spine(0.45f), 4.6f, s.spine(0.86f), 5.9f), androidx.compose.ui.graphics.PathOperation.Union)
        }
        // De frente: ombros largos, cintura fina e quadril
        val len = (s.top - s.hip).len / TORSO
        fun q(k: Float, f: Float) = s.spine(k, f)
        val chest = capsule(q(0.9f, -8f), 3.6f * (0.6f + 0.4f * len), q(0.9f, 8f), 3.6f * (0.6f + 0.4f * len))
        val trunk = Path().apply {
            val pts = listOf(q(0.98f, -9f), q(0.98f, 9f), q(0.35f, 5.8f), q(0.02f, 7f), q(-0.12f, 5f), q(-0.12f, -5f), q(0.02f, -7f), q(0.35f, -5.8f))
            moveTo(pts[0].x, pts[0].y)
            lineTo(pts[1].x, pts[1].y)
            quadraticTo(q(0.62f, 8.6f).x, q(0.62f, 8.6f).y, pts[2].x, pts[2].y)
            quadraticTo(q(0.16f, 5.8f).x, q(0.16f, 5.8f).y, pts[3].x, pts[3].y)
            lineTo(pts[4].x, pts[4].y); lineTo(pts[5].x, pts[5].y); lineTo(pts[6].x, pts[6].y)
            quadraticTo(q(0.16f, -5.8f).x, q(0.16f, -5.8f).y, pts[7].x, pts[7].y)
            quadraticTo(q(0.62f, -8.6f).x, q(0.62f, -8.6f).y, pts[0].x, pts[0].y)
            close()
        }
        return Path().apply { op(chest, trunk, androidx.compose.ui.graphics.PathOperation.Union) }
    }

    private fun clip(p: Path, block: () -> Unit) = d.clipPath(p) { block() }

    /** Pinta uma faixa do membro deslocada para um lado, sem passar do contorno dele. */
    private fun strip(whole: Path, a: P, ra: Float, b: P, rb: Float, from: Float, to: Float, shift: P, color: Color) = clip(whole) {
        val p = mix(a, b, from) + shift * mix(ra, rb, from)
        val q = mix(a, b, to) + shift * mix(ra, rb, to)
        shape(capsule(p, mix(ra, rb, from), q, mix(ra, rb, to)), color)
    }

    private fun torsoMuscles(torso: Path, m: MuscleGroup, color: Color) {
        val v = s.view
        if (v == View.HEAD_ON) {
            if (m == MuscleGroup.CHEST) clip(torso) { shape(capsule(s.top + P(-6.4f, -1.6f), 3.6f, s.top + P(6.4f, -1.6f), 3.6f), color) }
            if (m == MuscleGroup.BACK) clip(torso) { shape(capsule(s.top + P(-6.4f, 1.6f), 3.6f, s.top + P(6.4f, 1.6f), 3.6f), color) }
            return
        }
        if (v == View.SIDE) when (m) {
            MuscleGroup.CHEST -> clip(torso) { shape(capsule(s.spine(0.56f, 4.6f), 3.4f, s.spine(0.94f, 3.6f), 4.8f), color) }
            MuscleGroup.ABS -> clip(torso) { shape(capsule(s.spine(0.1f, 4.8f), 2.9f, s.spine(0.52f, 4.6f), 2.9f), color) }
            MuscleGroup.BACK -> clip(torso) { shape(capsule(s.spine(0.34f, -4.4f), 2.6f, s.spine(0.84f, -4.4f), 4.4f), color) }
            else -> Unit
        } else {
            val behind = v == View.BACK
            fun pair(k1: Float, f1: Float, r1: Float, k2: Float, f2: Float, r2: Float) = clip(torso) {
                for (g in listOf(-1f, 1f)) shape(capsule(s.spine(k1, f1 * g), r1, s.spine(k2, f2 * g), r2), color)
            }
            when (m) {
                MuscleGroup.CHEST -> if (!behind) pair(0.76f, 3.9f, 3.1f, 0.84f, 7.2f, 2.8f)
                MuscleGroup.ABS -> if (!behind) pair(0.08f, 2f, 1.7f, 0.56f, 2.1f, 1.9f)
                MuscleGroup.BACK -> if (behind) pair(0.3f, 3.2f, 1.7f, 0.74f, 6f, 3.8f) else pair(0.42f, 7.2f, 1.6f, 0.68f, 9f, 2.2f)
                MuscleGroup.TRAPS -> if (behind) clip(torso) { shape(capsule(s.spine(0.6f), 0.8f, s.spine(0.98f), 4.6f), color) }
                else -> Unit
            }
        }
    }

    private fun paint(m: MuscleGroup, color: Color, near: Boolean, arms: Boolean) {
        val arm = if (near) s.arm else s.arm2
        val leg = if (near) s.leg else s.leg2
        val side = s.view == View.SIDE
        fun upper(from: Float, to: Float, k: Float) {
            val u = (arm.b - arm.a).unit().turn
            strip(capsule(arm.a, 3.5f, arm.b, 2.7f), arm.a, 3.5f, arm.b, 2.7f, from, to, u * (if (side) k else 0f), color)
        }
        fun thigh(from: Float, to: Float, k: Float) {
            val u = (leg.b - leg.a).unit().turn
            strip(capsule(leg.a, 5f, leg.b, 3.7f), leg.a, 5f, leg.b, 3.7f, from, to, u * k, color)
        }
        if (arms) when (m) {
            MuscleGroup.SHOULDERS -> shape(capsule(arm.a, 3.7f, mix(arm.a, arm.b, 0.34f), 2.9f), color)
            MuscleGroup.BICEPS -> upper(0.34f, 0.92f, -0.55f)
            MuscleGroup.TRICEPS -> upper(0.3f, 0.92f, 0.55f)
            MuscleGroup.FOREARMS -> shape(capsule(mix(arm.b, arm.c, 0.08f), 2.7f, mix(arm.b, arm.c, 0.72f), 2.2f), color)
            else -> Unit
        } else when (m) {
            MuscleGroup.QUADS -> if (side) thigh(0.18f, 0.9f, -0.55f) else thigh(0.2f, 0.86f, 0f)
            MuscleGroup.HAMSTRINGS -> if (side) thigh(0.22f, 0.92f, 0.55f) else thigh(0.3f, 0.92f, 0f)
            MuscleGroup.ADDUCTORS -> {
                val inner = if (side) 0f else (leg.b - leg.a).unit().turn.let { if ((it.x < 0f) == near) 0.8f else -0.8f }
                thigh(0.05f, 0.6f, inner)
            }
            MuscleGroup.CALVES -> {
                val u = (leg.c - leg.b).unit().turn
                strip(capsule(leg.b, 3.7f, leg.c, 2.3f), leg.b, 3.7f, leg.c, 2.3f, 0.14f, 0.66f, u * (if (side) 0.5f else 0f), color)
            }
            MuscleGroup.GLUTES -> if (side) {
                if (near) shape(capsule(s.spine(0.06f, -2.2f), 4.3f, s.spine(-0.05f, -2f), 4.3f), color)
            } else if (s.view == View.FRONT) {
                // De frente só a lateral do quadril aparece
                val outer = (leg.b - leg.a).unit().turn.let { if ((it.x > 0f) == near) 0.75f else -0.75f }
                thigh(-0.05f, 0.5f, outer)
            } else {
                val g = if (near) 1f else -1f
                shape(capsule(s.spine(0.03f, 3.5f * g), 3.6f, s.spine(-0.1f, 4f * g), 3.8f), color)
            }
            else -> Unit
        }
    }

    /** Desenha a pessoa, do que está mais longe para o que está mais perto. */
    fun person(primary: List<MuscleGroup>, second: List<MuscleGroup>, armsBehind: Boolean, mid: () -> Unit) {
        val all = second.map { it to c.helper } + primary.map { it to c.muscle }
        val side = s.view == View.SIDE
        val headR = 5.9f
        if (side) {
            limb(armPaths(s.arm2), c.far, false)
            limb(legPaths(s.leg2, s.toe2), c.far, false)
        } else if (s.view != View.HEAD_ON || (s.foot - s.hip).len > 4f) {
            limb(legPaths(s.leg2, s.toe2), c.body, false)
            limb(legPaths(s.leg, s.toe), c.body, false)
            all.forEach { (m, col) -> if (m != MuscleGroup.GLUTES || s.view == View.FRONT) { paint(m, col, near = false, arms = false); paint(m, col, near = true, arms = false) } }
        }
        val torso = torsoPath()
        fun trunk() {
            // Pescoço
            if (s.view != View.HEAD_ON) shape(capsule(s.spine(0.95f), 2.7f, mix(s.top, s.head, 0.6f), 2.3f), c.body)
            if (side || s.view == View.HEAD_ON) outline(torso, 0.9f)
            shape(torso, c.body)
            all.forEach { (m, col) -> torsoMuscles(torso, m, col) }
            all.firstOrNull { it.first == MuscleGroup.TRAPS && (side || s.view == View.FRONT) }?.let { (_, col) ->
                if (side) shape(capsule(s.spine(0.84f, -3f), 2.4f, mix(s.top, s.head, 0.42f) - s.front * 1f, 1.6f), col)
                else for (g in listOf(-1f, 1f)) shape(capsule(s.spine(0.99f, 6.4f * g), 1.5f, mix(s.top, s.head, 0.34f) + s.front * (1.4f * g), 1.7f), col)
            }
            if (!side) all.forEach { (m, col) -> if (m == MuscleGroup.GLUTES && (s.view == View.BACK)) { paint(m, col, near = false, arms = false); paint(m, col, near = true, arms = false) } }
            outlineHead(headR)
            dot(s.head, headR, c.body)
        }
        fun arms() {
            if (!side) {
                limb(armPaths(s.arm2), c.body, true)
                all.forEach { (m, col) -> paint(m, col, near = false, arms = true) }
            }
            limb(armPaths(s.arm), c.body, true)
            all.forEach { (m, col) -> paint(m, col, near = true, arms = true) }
        }
        if (!side && armsBehind) { arms(); trunk(); mid(); return }
        trunk()
        if (side) {
            limb(legPaths(s.leg, s.toe), c.body, false)
            all.forEach { (m, col) -> paint(m, col, near = true, arms = false) }
        }
        mid()
        arms()
    }

    private fun outlineHead(r: Float) = dot(s.head, r + 1.1f, c.paper)
}

/** Desenha o exercício inteiro no espaço disponível, sempre centralizado. */
internal fun DrawScope.drawExercise(art: ExerciseArt, t: Float, primary: List<MuscleGroup>, second: List<MuscleGroup>, colors: ArtColors, fit: Boolean = false) {
    val k = min(size.width, size.height) / 100f
    val ox = (size.width - 100f * k) / 2
    val oy = (size.height - 100f * k) / 2
    val box = if (fit) art.bounds(t) else null
    withTransform({
        translate(ox, oy)
        scale(k, k, Offset.Zero)
        if (box != null) {
            val f = (90f / maxOf(box.width, box.height)).coerceIn(1f, 1.4f)
            translate(50f - box.center.x * f, 50f - box.center.y * f)
            scale(f, f, Offset.Zero)
        }
        if (art.flip) scale(-1f, 1f, Offset(50f, 50f))
    }) {
        val art0 = Art(this, colors, art.at(t), t)
        if (art.floor) art0.line(-90f, FLOOR + 1.2f, 190f, FLOOR + 1.2f, 1.1f, colors.soft)
        withTransform({
            translate(art.shiftX, art.shiftY)
            scale(art.zoom, art.zoom, Offset(art.cx, art.cy))
        }) {
            val a = Art(this, colors, art0.s, t)
            art.back.forEach { it(a) }
            a.person(primary, second, art.armsBehind) { art.mid.forEach { it(a) } }
            art.front.forEach { it(a) }
        }
    }
}
