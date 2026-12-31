package ru.tima.duelzagadok.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.tima.duelzagadok.ui.theme.DuoColors

/**
 * Поля ввода компактны на экранах режимов, которые должны влезть в экран
 * без прокрутки страницы. Выставляется в [ModeScreen].
 */
val LocalCompactFields = androidx.compose.runtime.compositionLocalOf { false }

@Composable
fun LiquidBackground(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "bg")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse),
        label = "phase"
    )
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(brush = Brush.verticalGradient(listOf(Color(0xFF050811), Color(0xFF0D1324), Color(0xFF070B14))))
        drawCircle(Color(0x40FF8A3D), w * 0.55f, Offset(w * (0.18f + 0.08f * phase), h * (0.22f - 0.05f * phase)))
        drawCircle(Color(0x4038BDF8), w * 0.60f, Offset(w * (0.88f - 0.08f * phase), h * (0.26f + 0.06f * phase)))
        drawCircle(Color(0x40A855F7), w * 0.66f, Offset(w * (0.52f + 0.06f * phase), h * (0.90f - 0.06f * phase)))
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(14.dp),
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .duoGlass(shape, DuoGlassStyle)
            .border(1.dp, DuoColors.Border, shape)
            .padding(padding)
    ) { content() }
}

@Composable
fun AccentButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 40.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = DuoColors.Accent,
            contentColor = Color(0xFF1A1006),
            disabledContainerColor = DuoColors.Card,
            disabledContentColor = DuoColors.Muted
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
    ) { Text(text, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
}

@Composable
fun GhostButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    // Кнопка-«призрак» из Haze-стекла: настоящий blur фона за кнопкой.
    Box(
        modifier = modifier
            .heightIn(min = 40.dp)
            .duoGlass(shape, DuoGlassChipStyle)
            .border(1.dp, Color(0x33FFFFFF), shape)
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
            color = if (enabled) DuoColors.Text else DuoColors.Muted)
    }
}

@Composable
fun OkButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick, modifier = modifier.heightIn(min = 40.dp), shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = DuoColors.Ok, contentColor = Color(0xFF06210D)),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
    ) { Text(text, fontWeight = FontWeight.Bold) }
}

@Composable
fun BadButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick, modifier = modifier.heightIn(min = 40.dp), shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = DuoColors.Bad, contentColor = Color.White),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
    ) { Text(text, fontWeight = FontWeight.Bold) }
}

@Composable
fun DuoTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    modifier: Modifier = Modifier,
    password: Boolean = false,
    imeAction: ImeAction = ImeAction.Done,
    onImeAction: () -> Unit = {},
    enabled: Boolean = true,
    singleLine: Boolean = true,
    compact: Boolean = LocalCompactFields.current
): Unit {
    if (compact) {
        // Компактный вариант: настоящий инпут с min-height 40dp (по требованию
        // «жёсткая высота только как min-height для кнопок/инпутов»).
        androidx.compose.foundation.text.BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier.heightIn(min = 40.dp),
            enabled = enabled,
            singleLine = singleLine,
            textStyle = TextStyle(fontSize = 13.sp, color = DuoColors.Text),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(DuoColors.Accent),
            keyboardOptions = KeyboardOptions(imeAction = imeAction),
            keyboardActions = KeyboardActions(onDone = { onImeAction() }, onSend = { onImeAction() }),
            decorationBox = { inner ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(DuoColors.Card)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (value.isEmpty()) {
                        Text(placeholder, color = DuoColors.Muted, fontSize = 12.sp, maxLines = 1)
                    }
                    inner()
                }
            }
        )
        return
    }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        singleLine = singleLine,
        textStyle = TextStyle(fontSize = 16.sp, color = DuoColors.Text),
        placeholder = { Text(placeholder, color = DuoColors.Muted, fontSize = 14.sp) },
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onImeAction() }, onSend = { onImeAction() }),
        shape = RoundedCornerShape(14.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = DuoColors.Card,
            unfocusedContainerColor = DuoColors.Card,
            disabledContainerColor = DuoColors.Card,
            focusedTextColor = DuoColors.Text,
            unfocusedTextColor = DuoColors.Text,
            cursorColor = DuoColors.Accent,
            focusedIndicatorColor = DuoColors.Accent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent
        )
    )
}

@Composable
fun TopBar(title: String, onBack: (() -> Unit)? = null, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                TextButton(onClick = onBack) { Text("← Назад", color = DuoColors.Muted) }
                Spacer(Modifier.width(4.dp))
            }
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = DuoColors.Text)
        }
        Row(verticalAlignment = Alignment.CenterVertically, content = trailing)
    }
}

@Composable
fun Pill(text: String, modifier: Modifier = Modifier, color: Color = DuoColors.Muted) {
    Box(
        modifier = modifier
            .duoGlass(RoundedCornerShape(999.dp), DuoGlassChipStyle)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) { Text(text, fontSize = 12.sp, color = color) }
}

@Composable
fun ErrorText(text: String) {
    if (text.isNotEmpty()) {
        Text(text, color = DuoColors.Bad, fontSize = 13.sp, modifier = Modifier.padding(vertical = 4.dp))
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(text, color = DuoColors.Text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
}

@Composable
fun ChatBubble(name: String, text: String, mine: Boolean = false, kind: String? = null) {
    val bg = when (kind) {
        "sys" -> Color(0x1400E0FF)
        "bad" -> Color(0x28FF3B30)
        "ok" -> Color(0x2034C759)
        else -> if (mine) Color(0x33FF8A3D) else DuoColors.Card
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(name, fontSize = 11.sp, color = DuoColors.Muted, fontWeight = FontWeight.SemiBold)
        Text(text, fontSize = 14.sp, color = DuoColors.Text)
    }
}

@Composable
fun ScoreBoard(name0: String, score0: Int, name1: String, score1: Int, active0: Boolean = false, active1: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ScoreBox(name0, score0, active0, Modifier.weight(1f))
        ScoreBox(name1, score1, active1, Modifier.weight(1f))
    }
}

@Composable
private fun ScoreBox(name: String, score: Int, active: Boolean, modifier: Modifier) {
    Column(
        modifier = modifier
            .duoGlass(RoundedCornerShape(16.dp), if (active) DuoGlassChipStyle else DuoGlassStyle)
            .background(if (active) Color(0x22FF8A3D) else Color.Transparent)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(name, fontSize = 12.sp, color = DuoColors.Muted, maxLines = 1, textAlign = TextAlign.Center)
        Text(score.toString(), fontSize = 24.sp, fontWeight = FontWeight.Black, color = DuoColors.Text)
    }
}

@Composable
fun SelectableRow(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .duoGlass(RoundedCornerShape(14.dp), DuoGlassStyle)
            .background(if (selected) Color(0x33FF8A3D) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) { Text(text, color = DuoColors.Text, fontSize = 14.sp) }
}

@Composable
fun SpacerH(height: Int) { Spacer(Modifier.height(height.dp)) }

/**
 * Шапка экрана режима: название и [status] (ход/сторона/уровень) — в одной
 * строке, кнопка выхода — справа. Информация о комнате не показывается.
 */
@Composable
fun ModeTopBar(
    title: String,
    onExit: () -> Unit,
    status: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            title,
            color = DuoColors.Text,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            maxLines = 1
        )
        if (status != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) { status() }
        } else {
            Spacer(Modifier.weight(1f))
        }
        GhostButton("В главное меню", onClick = onExit)
    }
}

@Composable
fun PillsRow(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        content = content
    )
}

@Composable
fun SelectableChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .duoGlass(RoundedCornerShape(999.dp), DuoGlassChipStyle)
            .background(if (selected) Color(0x33FF8A3D) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) { Text(text, fontSize = 12.sp, color = if (selected) DuoColors.Accent else DuoColors.Text) }
}
