package com.lifeassistance.app.ui

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class PickerMode(val label: String) {
    PALETTE("色板"), WHEEL("色盘"), RGB("RGB 滑块"),
}

private enum class RgbChannel(val label: String, val shift: Int) {
    RED("红色", 16), GREEN("绿色", 8), BLUE("蓝色", 0);

    fun valueOf(argb: Int): Int = (argb ushr shift) and 255

    fun replace(argb: Int, value: Int): Int = (argb and (255 shl shift).inv()) or (value shl shift)
}

private val hueColors = (0..6).map { Color.hsv((it * 60f) % 360f, 1f, 1f) }
private val paletteHues = listOf(0f, 28f, 54f, 79f, 108f, 145f, 173f, 200f, 225f, 250f, 281f, 320f)
private val paletteRows = listOf(
    listOf(255, 234, 212, 189, 166, 143, 120, 96, 72, 48, 24, 0).map { AndroidColor.rgb(it, it, it) },
) + listOf(
    0.19f to 1f, 0.39f to 0.99f, 0.58f to 0.96f, 0.78f to 0.88f,
    0.93f to 0.84f, 0.96f to 0.64f, 0.98f to 0.43f, 1f to 0.23f,
).map { (brightness, saturation) ->
    paletteHues.map { hue -> Color.hsv(hue, saturation, brightness).toArgb() }
}
private val hexPattern = Regex("[0-9A-F]{6}")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AccentColorDialog(
    initialColor: Color,
    onDismiss: () -> Unit,
    onConfirm: (Color) -> Unit,
) {
    val startingHsv = remember { FloatArray(3).also { AndroidColor.colorToHSV(initialColor.toArgb(), it) } }
    var hue by rememberSaveable { mutableFloatStateOf(startingHsv[0]) }
    var saturation by rememberSaveable { mutableFloatStateOf(startingHsv[1]) }
    var brightness by rememberSaveable { mutableFloatStateOf(startingHsv[2]) }
    var mode by rememberSaveable { mutableStateOf(PickerMode.PALETTE) }
    val color = Color.hsv(hue, saturation, brightness)
    val argb = color.toArgb()

    fun selectArgb(value: Int) {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(value, hsv)
        if (hsv[1] > 0f) hue = hsv[0]
        if (hsv[2] > 0f) saturation = hsv[1]
        brightness = hsv[2]
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("自定义主题色", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "关闭") }
            }

            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                PickerMode.entries.forEach { item ->
                    val selected = item == mode
                    Box(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                            .background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
                            .selectable(selected, role = Role.Tab) { mode = item }.padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            item.label,
                            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }

            when (mode) {
                PickerMode.PALETTE -> PaletteGrid(argb, ::selectArgb)
                PickerMode.WHEEL -> {
                    HueWheel(hue, saturation, brightness, color, Modifier.align(Alignment.CenterHorizontally)) { angle, distance ->
                        hue = angle
                        saturation = distance
                    }
                    ColorSlider(
                        label = "亮度",
                        value = brightness,
                        range = 0f..1f,
                        colors = listOf(Color.Black, Color.hsv(hue, saturation, 1f)),
                        marker = color,
                        valueText = "${(brightness * 100).roundToInt()}%",
                        onValueChanged = { brightness = it },
                    )
                }
                PickerMode.RGB -> RgbSliders(argb, ::selectArgb)
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(42.dp).background(color, RoundedCornerShape(12.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)))
                Text("Hex 色值", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                ColorValueField(
                    value = hexColor(argb).drop(1),
                    label = "Hex 色值",
                    acceptableText = { text -> text.length <= 6 && text.all { it in '0'..'9' || it in 'A'..'F' } },
                    onValidText = { text -> if (hexPattern.matches(text)) selectArgb(text.toInt(16) or 0xFF000000.toInt()) },
                    modifier = Modifier.width(104.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    normalize = { it.removePrefix("#").uppercase(Locale.ROOT) },
                )
            }

            Row(
                Modifier.fillMaxWidth().padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                TextButton(onClick = onDismiss) { Text("取消") }
                Button(onClick = { onConfirm(color) }) { Text("应用") }
            }
        }
    }
}

@Composable
private fun PaletteGrid(argb: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(14.dp)).selectableGroup()) {
        paletteRows.forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { swatch ->
                    val selected = swatch == argb
                    Box(
                        modifier = Modifier.weight(1f).aspectRatio(1f).background(Color(swatch))
                            .selectable(selected, role = Role.RadioButton) { onSelect(swatch) }
                            .semantics { contentDescription = hexColor(swatch) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Box(Modifier.fillMaxSize().padding(2.dp)
                                .border(1.dp, Color.Black.copy(alpha = 0.7f), RoundedCornerShape(5.dp))
                                .padding(1.dp).border(2.dp, Color.White, RoundedCornerShape(4.dp)))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HueWheel(
    hue: Float,
    saturation: Float,
    brightness: Float,
    color: Color,
    modifier: Modifier = Modifier,
    onColorChanged: (Float, Float) -> Unit,
) {
    val positionUpdate = rememberUpdatedState<(Offset) -> Unit> { position ->
        val vector = (position - Offset(0.5f, 0.5f)) * 2f
        val degrees = atan2(vector.y, vector.x) * 180f / PI.toFloat()
        onColorChanged((degrees + 360f) % 360f, vector.getDistance().coerceIn(0f, 1f))
    }
    Canvas(
        modifier.widthIn(max = 220.dp).fillMaxWidth().aspectRatio(1f)
            .trackColorPosition(positionUpdate, horizontalInset = 10.dp, verticalInset = 10.dp)
            .semantics { contentDescription = "连续色盘" },
    ) {
        val radius = size.minDimension / 2f - 10.dp.toPx()
        drawCircle(Brush.sweepGradient(hueColors, center), radius)
        drawCircle(Brush.radialGradient(listOf(Color.White, Color.White.copy(alpha = 0f)), center, radius), radius)
        drawCircle(Color.Black.copy(alpha = 1f - brightness), radius)
        val angle = hue * PI.toFloat() / 180f
        val offset = Offset(cos(angle), sin(angle)) * (radius * saturation)
        drawPickerMarker(center + offset, color, 8.dp.toPx())
    }
}

@Composable
private fun RgbSliders(argb: Int, onSelect: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        RgbChannel.entries.forEach { channel ->
            val current = channel.valueOf(argb)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ColorSlider(
                    label = channel.label,
                    value = current.toFloat(),
                    range = 0f..255f,
                    colors = listOf(Color(channel.replace(argb, 0)), Color(channel.replace(argb, 255))),
                    marker = Color(argb),
                    modifier = Modifier.weight(1f),
                    onValueChanged = { onSelect(channel.replace(argb, it.roundToInt())) },
                )
                ColorValueField(
                    value = current.toString(),
                    label = "${channel.label}数值",
                    acceptableText = { text ->
                        text.isEmpty() || (text.length <= 3 && text.all { it in '0'..'9' } &&
                            text.toIntOrNull()?.let { it in 0..255 } == true)
                    },
                    onValidText = { text -> text.toIntOrNull()?.takeIf { it in 0..255 }?.let { onSelect(channel.replace(argb, it)) } },
                    modifier = Modifier.width(58.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
        }
    }
}

@Composable
private fun ColorSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    colors: List<Color>,
    marker: Color,
    modifier: Modifier = Modifier,
    valueText: String? = null,
    onValueChanged: (Float) -> Unit,
) {
    val update = rememberUpdatedState<(Offset) -> Unit> { position ->
        onValueChanged(range.start + (range.endInclusive - range.start) * position.x)
    }
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            if (valueText != null) Text(valueText, style = MaterialTheme.typography.labelLarge)
        }
        Canvas(
            Modifier.fillMaxWidth().height(40.dp).trackColorPosition(update, horizontalInset = 10.dp).semantics {
                contentDescription = "$label 滑块"
                progressBarRangeInfo = ProgressBarRangeInfo(value, range)
                setProgress { onValueChanged(it.coerceIn(range)); true }
            },
        ) {
            val radius = 10.dp.toPx()
            val height = 22.dp.toPx()
            val trackWidth = size.width - radius * 2f
            drawRoundRect(
                brush = Brush.horizontalGradient(colors, startX = radius, endX = size.width - radius),
                topLeft = Offset(radius, center.y - height / 2f),
                size = Size(trackWidth, height),
                cornerRadius = CornerRadius(height / 2f),
            )
            val fraction = (value - range.start) / (range.endInclusive - range.start)
            drawPickerMarker(Offset(radius + trackWidth * fraction, center.y), marker, radius)
        }
    }
}

@Composable
private fun ColorValueField(
    value: String,
    label: String,
    acceptableText: (String) -> Boolean,
    onValidText: (String) -> Unit,
    modifier: Modifier,
    keyboardOptions: KeyboardOptions,
    normalize: (String) -> String = { it },
) {
    var focused by remember { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf(value) }
    LaunchedEffect(value) { draft = value }
    BasicTextField(
        value = if (focused) draft else value,
        onValueChange = { raw ->
            val text = normalize(raw)
            if (acceptableText(text)) {
                draft = text
                onValidText(text)
            }
        },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = keyboardOptions,
        modifier = modifier.height(40.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
            .onFocusChanged {
                if (it.isFocused && !focused) draft = value
                focused = it.isFocused
            }.semantics { contentDescription = label },
        decorationBox = { field -> Box(Modifier.fillMaxSize().padding(horizontal = 6.dp), contentAlignment = Alignment.Center) { field() } },
    )
}

private fun hexColor(argb: Int): String = String.format(Locale.ROOT, "#%06X", argb and 0xFFFFFF)

private fun Modifier.trackColorPosition(
    callback: State<(Offset) -> Unit>,
    horizontalInset: Dp = 0.dp,
    verticalInset: Dp = 0.dp,
) = pointerInput(horizontalInset, verticalInset) {
    awaitEachGesture {
        val down = awaitFirstDown()
        val xInset = horizontalInset.toPx()
        val yInset = verticalInset.toPx()
        fun update(position: Offset) = callback.value(Offset(
            ((position.x - xInset) / (size.width - 2f * xInset).coerceAtLeast(1f)).coerceIn(0f, 1f),
            ((position.y - yInset) / (size.height - 2f * yInset).coerceAtLeast(1f)).coerceIn(0f, 1f),
        ))
        down.consume()
        update(down.position)
        drag(down.id) { change -> change.consume(); update(change.position) }
    }
}

private fun DrawScope.drawPickerMarker(center: Offset, color: Color, radius: Float) {
    drawCircle(Color.Black.copy(alpha = 0.65f), radius + 1.dp.toPx(), center)
    drawCircle(color, radius, center)
    drawCircle(Color.White, radius, center, style = Stroke(2.dp.toPx()))
}
