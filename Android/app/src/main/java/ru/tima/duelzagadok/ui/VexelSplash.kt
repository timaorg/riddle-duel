package ru.tima.duelzagadok.ui

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import kotlinx.coroutines.delay

/**
 * Заставка VeXeL на чёрном фоне.
 *
 * Сценарий (мс от старта):
 *  0–800    плавное появление белых V, X, L с белым свечением (outer glow);
 *  800–1400 X чуть увеличивается;
 * 1100–1600 края X начинают светиться;
 * 1500–2200 из четырёх углов X одновременно идут красные светящиеся линии
 *           к уровням V и L и останавливаются;
 * 2200–2900 медленно проявляются белые E между V–X и X–L → «VeXeL»;
 * 2900–3800 буквы наполняются белым, свечение утихает, остаётся фоновое
 *           осветление; 3900 — заставка завершается (или по тапу).
 */
@Composable
fun VexelSplash(onDone: () -> Unit) {
    var elapsed by remember { mutableStateOf(0L) }

    LaunchedEffect(Unit) {
        val start = System.currentTimeMillis()
        while (true) {
            elapsed = System.currentTimeMillis() - start
            if (elapsed >= TOTAL_MS) break
            delay(16)
        }
        onDone()
    }

    val appear = smooth(clamp01(elapsed / 800f))
    val xGrow = smooth(clamp01((elapsed - 800f) / 600f))
    val xGlow = smooth(clamp01((elapsed - 1100f) / 500f))
    val linesProgress = smooth(clamp01((elapsed - 1500f) / 700f))
    val linesAlpha = smooth(clamp01((elapsed - 1500f) / 350f))
    val eAppear = smooth(clamp01((elapsed - 2200f) / 700f))
    val fill = smooth(clamp01((elapsed - 2900f) / 900f))
    val glowLevel = 1f - 0.55f * fill
    val bgLight = fill

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onDone() }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val unit = minOf(w, h) / 1000f
            val cx = w / 2f
            val cy = h / 2f

            fun vx(x: Float) = cx + (x - 500f) * unit
            fun vy(y: Float) = cy + (y - 500f) * unit

            val vPos = Offset(vx(170f), cy)
            val e1Pos = Offset(vx(330f), cy)
            val xPos = Offset(vx(500f), cy)
            val e2Pos = Offset(vx(670f), cy)
            val lPos = Offset(vx(830f), cy)

            val xScale = 1f + 0.12f * xGrow
            // Белый → красный (фаза свечения), затем красный → белый (наполнение в финале).
            val xRed = lerpColor(Color.White, Color(0xFFFF2B2B), xGlow)
            val xColor = lerpColor(xRed, Color.White, fill * 0.85f)

            /** Рисует букву: свечение (outer glow) + ядро, с центрированием по метрикам шрифта. */
            fun drawLetter(
                text: String,
                center: Offset,
                coreAlpha: Float,
                glowAlpha: Float,
                color: Color,
                scale: Float = 1f
            ) {
                if (coreAlpha <= 0.001f && glowAlpha <= 0.001f) return
                val sizePx = 205f * unit * scale
                drawIntoCanvas { canvas ->
                    val native = canvas.nativeCanvas
                    val fm = Paint().apply {
                        textSize = sizePx
                        typeface = Typeface.DEFAULT_BOLD
                    }.fontMetrics
                    val baseline = center.y - (fm.ascent + fm.descent) / 2f
                    val argb = color.toArgbInt()

                    if (glowAlpha > 0.01f) {
                        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            this.color = withAlpha(argb, coreAlpha * glowAlpha)
                            textSize = sizePx
                            typeface = Typeface.DEFAULT_BOLD
                            textAlign = Paint.Align.CENTER
                            maskFilter = BlurMaskFilter(30f * unit * scale, BlurMaskFilter.Blur.OUTER)
                        }
                        native.drawText(text, center.x, baseline, glow)
                    }
                    val core = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        this.color = withAlpha(argb, coreAlpha)
                        textSize = sizePx
                        typeface = Typeface.DEFAULT_BOLD
                        textAlign = Paint.Align.CENTER
                    }
                    native.drawText(text, center.x, baseline, core)
                }
            }

            // --- Фоновое осветление в финале ---
            if (bgLight > 0.001f) {
                drawIntoCanvas { canvas ->
                    val native = canvas.nativeCanvas
                    val r = 640f * unit
                    val shader = RadialGradient(
                        cx, cy, r,
                        intArrayOf(
                            android.graphics.Color.argb((150 * bgLight).toInt(), 235, 240, 255),
                            android.graphics.Color.argb((70 * bgLight).toInt(), 200, 215, 255),
                            android.graphics.Color.argb(0, 0, 0, 0)
                        ),
                        floatArrayOf(0f, 0.55f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    native.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader })
                }
            }

            // --- V, L: белые, с outer glow ---
            drawLetter("V", vPos, appear, 0.95f * glowLevel, Color.White)
            drawLetter("L", lPos, appear, 0.95f * glowLevel, Color.White)

            // --- X ---
            val xGlowStrength = (0.95f + 1.2f * xGlow * (1f - 0.5f * fill)) * glowLevel
            drawLetter("X", xPos, appear, xGlowStrength, xColor, xScale)

            // --- Четыре красные светящиеся линии из углов X ---
            val linesVisible = linesAlpha * (1f - 0.55f * fill)
            if (linesVisible > 0.001f) {
                val halfW = 72f * unit * xScale
                val halfH = 92f * unit * xScale
                val corners = listOf(
                    Offset(xPos.x - halfW, xPos.y - halfH) to Offset(vx(165f), vy(350f)),
                    Offset(xPos.x + halfW, xPos.y - halfH) to Offset(vx(835f), vy(350f)),
                    Offset(xPos.x - halfW, xPos.y + halfH) to Offset(vx(165f), vy(650f)),
                    Offset(xPos.x + halfW, xPos.y + halfH) to Offset(vx(835f), vy(650f))
                )
                drawIntoCanvas { canvas ->
                    val native = canvas.nativeCanvas
                    val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.argb((linesVisible * 220f).toInt().coerceIn(0, 255), 255, 45, 45)
                        strokeWidth = 10f * unit
                        strokeCap = Paint.Cap.ROUND
                        maskFilter = BlurMaskFilter(18f * unit, BlurMaskFilter.Blur.NORMAL)
                    }
                    val core = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.argb((linesVisible * 255f).toInt().coerceIn(0, 255), 255, 130, 130)
                        strokeWidth = 3.5f * unit
                        strokeCap = Paint.Cap.ROUND
                    }
                    for ((from, to) in corners) {
                        val ex = from.x + (to.x - from.x) * linesProgress
                        val ey = from.y + (to.y - from.y) * linesProgress
                        native.drawLine(from.x, from.y, ex, ey, halo)
                        native.drawLine(from.x, from.y, ex, ey, core)
                    }
                }
            }

            // --- E между V–X и X–L: медленно, белые ---
            if (eAppear > 0.001f) {
                val leftAlpha = smooth(clamp01(eAppear / 0.85f))
                val rightAlpha = smooth(clamp01((eAppear - 0.2f) / 0.8f))
                drawLetter("E", e1Pos, leftAlpha, 0.8f * glowLevel, Color.White)
                drawLetter("E", e2Pos, rightAlpha, 0.8f * glowLevel, Color.White)
            }

            // --- Финальное наполнение белым: лёгкое белое свечение поверх букв ---
            if (fill > 0.001f) {
                val count = 6
                for (i in 1..count) {
                    val layer = i / count.toFloat()
                    drawIntoCanvas { canvas ->
                        val native = canvas.nativeCanvas
                        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = android.graphics.Color.argb(
                                (28 * fill * (1f - layer * 0.6f)).toInt().coerceIn(0, 255),
                                255, 255, 255
                            )
                            textSize = 205f * unit
                            typeface = Typeface.DEFAULT_BOLD
                            textAlign = Paint.Align.CENTER
                            maskFilter = BlurMaskFilter((12f + 8f * layer) * unit, BlurMaskFilter.Blur.NORMAL)
                        }
                        val fm = Paint().apply { textSize = 205f * unit; typeface = Typeface.DEFAULT_BOLD }.fontMetrics
                        val baselineOffset = -(fm.ascent + fm.descent) / 2f
                        native.drawText("V", vPos.x, vPos.y + baselineOffset, p)
                        native.drawText("X", xPos.x, xPos.y + baselineOffset, p)
                        native.drawText("L", lPos.x, lPos.y + baselineOffset, p)
                        native.drawText("E", e1Pos.x, e1Pos.y + baselineOffset, p)
                        native.drawText("E", e2Pos.x, e2Pos.y + baselineOffset, p)
                    }
                }
            }
        }
    }
}

private const val TOTAL_MS = 3900L

private fun clamp01(v: Float): Float = v.coerceIn(0f, 1f)

private fun smooth(t: Float): Float = t * t * (3f - 2f * t)

private fun Color.toArgbInt(): Int =
    android.graphics.Color.argb(
        (alpha * 255f).toInt().coerceIn(0, 255),
        (red * 255f).toInt().coerceIn(0, 255),
        (green * 255f).toInt().coerceIn(0, 255),
        (blue * 255f).toInt().coerceIn(0, 255)
    )

private fun withAlpha(argb: Int, alpha: Float): Int =
    (argb and 0x00FFFFFF) or (android.graphics.Color.argb((alpha * 255f).toInt().coerceIn(0, 255), 0, 0, 0) and 0xFF000000.toInt())

private fun lerpColor(a: Color, b: Color, t: Float): Color {
    val k = clamp01(t)
    return Color(
        red = a.red + (b.red - a.red) * k,
        green = a.green + (b.green - a.green) * k,
        blue = a.blue + (b.blue - a.blue) * k,
        alpha = a.alpha + (b.alpha - a.alpha) * k
    )
}
