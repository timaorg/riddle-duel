package ru.tima.duelzagadok.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class PetKind(val title: String) {
    Panda("Панда"),
    Cat("Кот"),
    Fox("Лис"),
    Robot("Робот")
}

/**
 * Танцующий питомец: рисуется процедурно (Canvas), поэтому не зависит от ассетов.
 * Анимация: пружинящее покачивание в такт, поворот корпуса, «дирижирующие» лапы,
 * плавающие нотки и звёздочки.
 */
@Composable
fun HubPet(kind: PetKind, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "pet")
    val beat by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(620, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "beat"
    )

    val t = beat
    val bounce = (sin(t * 2 * PI).toFloat() + 1f) / 2f          // 0..1 плавный прыжок
    val sway = sin(t * 2 * PI).toFloat()                        // -1..1 покачивание
    val armL = sin(t * 2 * PI + 0.6).toFloat()
    val armR = sin(t * 2 * PI + 2.2).toFloat()
    val tail = sin(t * 2 * PI + 1.1).toFloat()

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val u = minOf(size.width, size.height) / 1000f

        // тень на полу, дышит вместе с прыжком
        drawOval(
            color = Color(0x55000000),
            topLeft = Offset(cx - 190f * u, cy + 320f * u),
            size = Size(380f * u - 60f * u * bounce, 60f * u)
        )

        // ---- светящиеся нотки ----
        drawMusicNote(
            pos = Offset(cx - 250f * u + sin(t * 2 * PI).toFloat() * 18f * u, cy - 180f * u - 60f * u * bounce),
            u = u, alpha = 0.85f, color = Color(0xFFFFD166)
        )
        drawMusicNote(
            pos = Offset(cx + 250f * u - sin(t * 2 * PI).toFloat() * 18f * u, cy - 120f * u - 80f * u * bounce),
            u = u, alpha = 0.7f, color = Color(0xFFFF9AC4)
        )
        drawSparkle(
            pos = Offset(cx + 210f * u, cy - 260f * u - 30f * u * bounce),
            r = 16f * u, alpha = 0.9f
        )
        drawSparkle(
            pos = Offset(cx - 230f * u, cy - 40f * u), r = 11f * u, alpha = 0.6f
        )
        drawSparkle(
            pos = Offset(cx + 300f * u, cy + 60f * u), r = 9f * u, alpha = 0.5f
        )

        val lift = -34f * u * bounce
        val pivotX = cx
        val pivotY = cy + 210f * u

        rotate(degrees = sway * 4.5f, pivot = Offset(pivotX, pivotY)) {
            when (kind) {
                PetKind.Panda -> drawPanda(cx, cy + lift, u, armL, armR, tail, bounce)
                PetKind.Cat -> drawCat(cx, cy + lift, u, armL, armR, tail, bounce)
                PetKind.Fox -> drawFox(cx, cy + lift, u, armL, armR, tail, bounce)
                PetKind.Robot -> drawRobot(cx, cy + lift, u, armL, armR, bounce)
            }
        }
    }
}

// ===== Персонажи =====

private fun DrawScope.drawPanda(cx: Float, cy: Float, u: Float, armL: Float, armR: Float, tail: Float, bounce: Float) {
    val white = Color(0xFFF7F4EE)
    val whiteShade = Color(0xFFDED8CE)
    val black = Color(0xFF1B1A22)
    val scarf = Color(0xFFFFB93B)
    val scarfDark = Color(0xFFE09420)

    // задние лапы
    drawOval(black, Offset(cx - 120f * u, cy + 150f * u), Size(120f * u, 90f * u))
    drawOval(black, Offset(cx + 10f * u, cy + 150f * u), Size(120f * u, 90f * u))

    // тело
    drawOval(white, Offset(cx - 130f * u, cy - 20f * u), Size(260f * u, 250f * u))
    drawOval(whiteShade.copy(alpha = 0.45f), Offset(cx + 40f * u, cy + 40f * u), Size(90f * u, 170f * u))

    // живот-блик
    drawOval(Color(0x55FFFFFF), Offset(cx - 70f * u, cy + 30f * u), Size(120f * u, 120f * u))

    // лапы-руки (дирижируют)
    val lAngle = -38f + armL * 16f
    rotate(degrees = lAngle, pivot = Offset(cx - 105f * u, cy + 10f * u)) {
        drawOval(black, Offset(cx - 190f * u, cy - 60f * u), Size(110f * u, 70f * u))
        drawCircle(white, 22f * u, Offset(cx - 195f * u, cy - 24f * u))
    }
    val rAngle = 38f - armR * 16f
    rotate(degrees = rAngle, pivot = Offset(cx + 105f * u, cy + 10f * u)) {
        drawOval(black, Offset(cx + 80f * u, cy - 60f * u), Size(110f * u, 70f * u))
        drawCircle(white, 22f * u, Offset(cx + 195f * u, cy - 24f * u))
    }

    // шарф
    drawRoundRect(
        brush = Brush.horizontalGradient(listOf(scarf, scarfDark)),
        topLeft = Offset(cx - 120f * u, cy + 40f * u),
        size = Size(240f * u, 46f * u),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(22f * u, 22f * u)
    )
    // хвостик шарфа
    rotate(degrees = 18f + tail * 10f, pivot = Offset(cx + 60f * u, cy + 70f * u)) {
        drawRoundRect(
            color = scarf,
            topLeft = Offset(cx + 40f * u, cy + 60f * u),
            size = Size(60f * u, 80f * u),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(16f * u, 16f * u)
        )
    }

    // голова
    val headY = cy - 150f * u
    drawCircle(black, 62f * u, Offset(cx - 150f * u, headY - 80f * u))
    drawCircle(black, 62f * u, Offset(cx + 150f * u, headY - 80f * u))
    drawCircle(black, 34f * u, Offset(cx - 150f * u, headY - 80f * u)) // глубина уха
    drawCircle(black, 34f * u, Offset(cx + 150f * u, headY - 80f * u))
    drawOval(white, Offset(cx - 180f * u, headY - 130f * u), Size(360f * u, 300f * u))

    // глазницы
    drawOval(black, Offset(cx - 130f * u, headY - 60f * u), Size(88f * u, 110f * u))
    drawOval(black, Offset(cx + 42f * u, headY - 60f * u), Size(88f * u, 110f * u))
    // глаза-блики
    drawCircle(Color.White, 20f * u, Offset(cx - 88f * u, headY - 14f * u))
    drawCircle(Color.White, 20f * u, Offset(cx + 86f * u, headY - 14f * u))
    drawCircle(Color(0xFF1B1A22), 10f * u, Offset(cx - 84f * u, headY - 10f * u))
    drawCircle(Color(0xFF1B1A22), 10f * u, Offset(cx + 90f * u, headY - 10f * u))

    // нос и улыбка
    drawOval(black, Offset(cx - 24f * u, headY + 34f * u), Size(48f * u, 32f * u))
    val smile = Path().apply {
        moveTo(cx - 46f * u, headY + 70f * u)
        quadraticBezierTo(cx, headY + 120f * u, cx + 46f * u, headY + 70f * u)
    }
    drawPath(smile, black, style = Stroke(width = 9f * u, cap = androidx.compose.ui.graphics.StrokeCap.Round))

    // румянец
    drawOval(Color(0x55FF8AA8), Offset(cx - 150f * u, headY + 30f * u), Size(70f * u, 34f * u))
    drawOval(Color(0x55FF8AA8), Offset(cx + 80f * u, headY + 30f * u), Size(70f * u, 34f * u))
}

private fun DrawScope.drawCat(cx: Float, cy: Float, u: Float, armL: Float, armR: Float, tail: Float, bounce: Float) {
    val fur = Color(0xFFF2B66D)
    val furDark = Color(0xFFD18A3C)
    val cream = Color(0xFFFFF4E0)
    val dark = Color(0xFF2A2018)

    // хвост
    rotate(degrees = -25f + tail * 20f, pivot = Offset(cx + 100f * u, cy + 140f * u)) {
        drawRoundRect(
            color = furDark,
            topLeft = Offset(cx + 90f * u, cy + 60f * u),
            size = Size(42f * u, 170f * u),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(21f * u, 21f * u)
        )
    }
    drawOval(fur, Offset(cx - 110f * u, cy + 140f * u), Size(100f * u, 80f * u))
    drawOval(fur, Offset(cx + 10f * u, cy + 140f * u), Size(100f * u, 80f * u))
    drawOval(fur, Offset(cx - 120f * u, cy - 10f * u), Size(240f * u, 230f * u))
    drawOval(cream, Offset(cx - 70f * u, cy + 50f * u), Size(140f * u, 150f * u))

    val lAngle = -35f + armL * 16f
    rotate(degrees = lAngle, pivot = Offset(cx - 100f * u, cy + 20f * u)) {
        drawOval(furDark, Offset(cx - 180f * u, cy - 40f * u), Size(100f * u, 60f * u))
    }
    val rAngle = 35f - armR * 16f
    rotate(degrees = rAngle, pivot = Offset(cx + 100f * u, cy + 20f * u)) {
        drawOval(furDark, Offset(cx + 80f * u, cy - 40f * u), Size(100f * u, 60f * u))
    }

    val headY = cy - 140f * u
    // уши
    val earL = Path().apply {
        moveTo(cx - 170f * u, headY - 40f * u); lineTo(cx - 120f * u, headY - 150f * u); lineTo(cx - 40f * u, headY - 100f * u); close()
    }
    val earR = Path().apply {
        moveTo(cx + 170f * u, headY - 40f * u); lineTo(cx + 120f * u, headY - 150f * u); lineTo(cx + 40f * u, headY - 100f * u); close()
    }
    drawPath(earL, fur); drawPath(earR, fur)
    drawPath(earL, Color(0xFFFFB8C8), style = Stroke(width = 10f * u))
    drawCircle(fur, 150f * u, Offset(cx, headY))
    drawOval(cream, Offset(cx - 90f * u, headY), Size(180f * u, 130f * u))

    // глаза
    drawOval(dark, Offset(cx - 96f * u, headY - 50f * u), Size(50f * u, 60f * u))
    drawOval(dark, Offset(cx + 46f * u, headY - 50f * u), Size(50f * u, 60f * u))
    drawCircle(Color.White, 10f * u, Offset(cx - 82f * u, headY - 30f * u))
    drawCircle(Color.White, 10f * u, Offset(cx + 60f * u, headY - 30f * u))
    // нос
    val nose = Path().apply {
        moveTo(cx - 16f * u, headY + 30f * u); lineTo(cx + 16f * u, headY + 30f * u); lineTo(cx, headY + 50f * u); close()
    }
    drawPath(nose, Color(0xFFFF8FA8))
    // усы
    for (i in 0..1) {
        val off = i * 16f * u
        drawLine(dark, Offset(cx - 70f * u, headY + 60f * u + off), Offset(cx - 150f * u, headY + 50f * u + off * 2), strokeWidth = 4f * u)
        drawLine(dark, Offset(cx + 70f * u, headY + 60f * u + off), Offset(cx + 150f * u, headY + 50f * u + off * 2), strokeWidth = 4f * u)
    }
}

private fun DrawScope.drawFox(cx: Float, cy: Float, u: Float, armL: Float, armR: Float, tail: Float, bounce: Float) {
    val fur = Color(0xFFE8743B)
    val furDark = Color(0xFFB8511F)
    val cream = Color(0xFFFFF1DE)
    val dark = Color(0xFF2A1A12)

    // хвост
    rotate(degrees = -30f + tail * 22f, pivot = Offset(cx + 100f * u, cy + 120f * u)) {
        drawOval(fur, Offset(cx + 100f * u, cy + 30f * u), Size(150f * u, 80f * u))
        drawOval(cream, Offset(cx + 200f * u, cy + 24f * u), Size(70f * u, 70f * u))
    }
    drawOval(furDark, Offset(cx - 110f * u, cy + 150f * u), Size(100f * u, 76f * u))
    drawOval(furDark, Offset(cx + 10f * u, cy + 150f * u), Size(100f * u, 76f * u))
    drawOval(fur, Offset(cx - 110f * u, cy - 10f * u), Size(220f * u, 220f * u))
    drawOval(cream, Offset(cx - 60f * u, cy + 50f * u), Size(120f * u, 140f * u))

    val lAngle = -40f + armL * 16f
    rotate(degrees = lAngle, pivot = Offset(cx - 95f * u, cy + 20f * u)) {
        drawOval(furDark, Offset(cx - 170f * u, cy - 40f * u), Size(95f * u, 58f * u))
    }
    val rAngle = 40f - armR * 16f
    rotate(degrees = rAngle, pivot = Offset(cx + 95f * u, cy + 20f * u)) {
        drawOval(furDark, Offset(cx + 75f * u, cy - 40f * u), Size(95f * u, 58f * u))
    }

    val headY = cy - 140f * u
    val earL = Path().apply {
        moveTo(cx - 180f * u, headY - 20f * u); lineTo(cx - 140f * u, headY - 170f * u); lineTo(cx - 40f * u, headY - 90f * u); close()
    }
    val earR = Path().apply {
        moveTo(cx + 180f * u, headY - 20f * u); lineTo(cx + 140f * u, headY - 170f * u); lineTo(cx + 40f * u, headY - 90f * u); close()
    }
    drawPath(earL, furDark); drawPath(earR, furDark)
    drawCircle(fur, 150f * u, Offset(cx, headY))
    // мордочка
    drawOval(cream, Offset(cx - 110f * u, headY + 10f * u), Size(220f * u, 150f * u))

    drawOval(dark, Offset(cx - 100f * u, headY - 50f * u), Size(46f * u, 56f * u))
    drawOval(dark, Offset(cx + 54f * u, headY - 50f * u), Size(46f * u, 56f * u))
    drawCircle(Color.White, 9f * u, Offset(cx - 86f * u, headY - 32f * u))
    drawCircle(Color.White, 9f * u, Offset(cx + 68f * u, headY - 32f * u))
    val nose = Path().apply {
        moveTo(cx - 16f * u, headY + 30f * u); lineTo(cx + 16f * u, headY + 30f * u); lineTo(cx, headY + 52f * u); close()
    }
    drawPath(nose, dark)
}

private fun DrawScope.drawRobot(cx: Float, cy: Float, u: Float, armL: Float, armR: Float, bounce: Float) {
    val body = Color(0xFF8FA9E8)
    val bodyDark = Color(0xFF4E6CC0)
    val light = Color(0xFFEAF1FF)
    val glow = Color(0xFF5FE0FF)

    drawRoundRect(bodyDark, Offset(cx - 90f * u, cy + 160f * u), Size(70f * u, 70f * u), androidx.compose.ui.geometry.CornerRadius(16f * u, 16f * u))
    drawRoundRect(bodyDark, Offset(cx + 20f * u, cy + 160f * u), Size(70f * u, 70f * u), androidx.compose.ui.geometry.CornerRadius(16f * u, 16f * u))

    drawRoundRect(body, Offset(cx - 110f * u, cy - 10f * u), Size(220f * u, 200f * u), androidx.compose.ui.geometry.CornerRadius(40f * u, 40f * u))
    drawRoundRect(light, Offset(cx - 60f * u, cy + 40f * u), Size(120f * u, 90f * u), androidx.compose.ui.geometry.CornerRadius(20f * u, 20f * u))
    // индикатор
    drawCircle(glow, 16f * u, Offset(cx, cy + 85f * u))

    val lAngle = -35f + armL * 18f
    rotate(degrees = lAngle, pivot = Offset(cx - 100f * u, cy + 20f * u)) {
        drawRoundRect(bodyDark, Offset(cx - 185f * u, cy - 30f * u), Size(90f * u, 54f * u), androidx.compose.ui.geometry.CornerRadius(16f * u, 16f * u))
        drawCircle(glow, 20f * u, Offset(cx - 190f * u, cy - 4f * u))
    }
    val rAngle = 35f - armR * 18f
    rotate(degrees = rAngle, pivot = Offset(cx + 100f * u, cy + 20f * u)) {
        drawRoundRect(bodyDark, Offset(cx + 95f * u, cy - 30f * u), Size(90f * u, 54f * u), androidx.compose.ui.geometry.CornerRadius(16f * u, 16f * u))
        drawCircle(glow, 20f * u, Offset(cx + 190f * u, cy - 4f * u))
    }

    // голова
    val headY = cy - 130f * u
    drawLine(bodyDark, Offset(cx, headY - 70f * u), Offset(cx, headY - 140f * u), strokeWidth = 8f * u, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    drawCircle(glow, 18f * u, Offset(cx, headY - 146f * u))
    drawRoundRect(body, Offset(cx - 130f * u, headY - 80f * u), Size(260f * u, 170f * u), androidx.compose.ui.geometry.CornerRadius(34f * u, 34f * u))
    drawRoundRect(Color(0xFF101728), Offset(cx - 100f * u, headY - 50f * u), Size(200f * u, 110f * u), androidx.compose.ui.geometry.CornerRadius(24f * u, 24f * u))
    // глаза-диоды
    drawCircle(glow, 20f * u, Offset(cx - 48f * u, headY + 6f * u))
    drawCircle(glow, 20f * u, Offset(cx + 48f * u, headY + 6f * u))
    val smile = Path().apply {
        moveTo(cx - 40f * u, headY + 48f * u)
        quadraticBezierTo(cx, headY + 76f * u, cx + 40f * u, headY + 48f * u)
    }
    drawPath(smile, glow, style = Stroke(width = 7f * u, cap = androidx.compose.ui.graphics.StrokeCap.Round))
}

// ===== Декор =====

private fun DrawScope.drawMusicNote(pos: Offset, u: Float, alpha: Float, color: Color) {
    val c = color.copy(alpha = alpha)
    drawOval(c, Offset(pos.x - 22f * u, pos.y + 14f * u), Size(30f * u, 22f * u))
    drawLine(c, Offset(pos.x + 6f * u, pos.y + 22f * u), Offset(pos.x + 6f * u, pos.y - 40f * u), strokeWidth = 7f * u, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    val flag = Path().apply {
        moveTo(pos.x + 6f * u, pos.y - 40f * u)
        quadraticBezierTo(pos.x + 40f * u, pos.y - 26f * u, pos.x + 30f * u, pos.y + 2f * u)
    }
    drawPath(flag, c, style = Stroke(width = 7f * u, cap = androidx.compose.ui.graphics.StrokeCap.Round))
}

private fun DrawScope.drawSparkle(pos: Offset, r: Float, alpha: Float) {
    val c = Color(0xFFFFFFFF).copy(alpha = alpha)
    val path = Path().apply {
        moveTo(pos.x, pos.y - r)
        quadraticBezierTo(pos.x + r * 0.18f, pos.y - r * 0.18f, pos.x + r, pos.y)
        quadraticBezierTo(pos.x + r * 0.18f, pos.y + r * 0.18f, pos.x, pos.y + r)
        quadraticBezierTo(pos.x - r * 0.18f, pos.y + r * 0.18f, pos.x - r, pos.y)
        quadraticBezierTo(pos.x - r * 0.18f, pos.y - r * 0.18f, pos.x, pos.y - r)
        close()
    }
    drawPath(path, c)
}
