package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.HudGlass
import com.example.ui.theme.HudGlassBorder
import com.example.ui.theme.SunsetAmber
import com.example.ui.theme.TextPrimary
import kotlin.math.hypot

/**
 * Responsive virtual analog joystick supporting multitouch while aiming or firing.
 */
@Composable
fun VirtualJoystick(
    modifier: Modifier = Modifier,
    size: Dp = 132.dp,
    onMove: (x: Float, y: Float) -> Unit,
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var active by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .size(size)
            .testTag("virtual_joystick")
            .pointerInput(Unit) {
                val radius = this.size.width * 0.42f
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    active = true
                    val center = Offset(this.size.width / 2f, this.size.height / 2f)
                    fun updatePos(pos: Offset) {
                        val dx = pos.x - center.x
                        val dy = pos.y - center.y
                        val dist = hypot(dx, dy)
                        val clamped = if (dist > radius) dist / radius else 1f
                        val cx = dx / clamped
                        val cy = dy / clamped
                        knobOffset = Offset(cx, cy)
                        onMove((cx / radius).coerceIn(-1f, 1f), (-cy / radius).coerceIn(-1f, 1f))
                    }
                    updatePos(down.position)
                    var pointerId = down.id
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (!change.pressed) {
                            break
                        }
                        change.consume()
                        updatePos(change.position)
                    }
                    active = false
                    knobOffset = Offset.Zero
                    onMove(0f, 0f)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val c = Offset(this.size.width / 2f, this.size.height / 2f)
            val r = this.size.width * 0.46f
            // Outer glass disc
            drawCircle(
                color = if (active) Color(0x66101B29) else Color(0x440D1520),
                radius = r,
                center = c,
            )
            drawCircle(
                color = if (active) SunsetAmber.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.28f),
                radius = r,
                center = c,
                style = Stroke(width = if (active) 3.dp.toPx() else 1.5.dp.toPx()),
            )
            // Subtle directional ticks
            val tickR = r * 0.78f
            val tickCol = Color.White.copy(alpha = 0.35f)
            drawCircle(tickCol, radius = 2.5.dp.toPx(), center = Offset(c.x, c.y - tickR))
            drawCircle(tickCol, radius = 2.5.dp.toPx(), center = Offset(c.x, c.y + tickR))
            drawCircle(tickCol, radius = 2.5.dp.toPx(), center = Offset(c.x - tickR, c.y))
            drawCircle(tickCol, radius = 2.5.dp.toPx(), center = Offset(c.x + tickR, c.y))

            // Thumb knob
            val knobPos = c + knobOffset
            drawCircle(
                brush = Brush.radialGradient(
                    colors = if (active) listOf(SunsetAmber, Color(0xFFCC5803)) else listOf(Color(0xEEFFFFFF), Color(0x99B0BEC5)),
                    center = knobPos,
                    radius = r * 0.40f,
                ),
                radius = r * 0.36f,
                center = knobPos,
            )
            drawCircle(
                color = Color.White.copy(alpha = if (active) 0.85f else 0.45f),
                radius = r * 0.36f,
                center = knobPos,
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }
    }
}

/**
 * Low-latency press-and-hold tactical button for Fire, Aim, Sprint, Gas, Brake, Drift.
 */
@Composable
fun HoldActionButton(
    label: String,
    icon: ImageVector,
    contentDesc: String,
    testTag: String,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    accentColor: Color = SunsetAmber,
    active: Boolean = false,
    onPressedChange: (Boolean) -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    val isLit = pressed || active

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                if (isLit) accentColor.copy(alpha = 0.88f) else HudGlass
            )
            .border(
                width = if (isLit) 2.5.dp else 1.25.dp,
                color = if (isLit) Color.White else accentColor.copy(alpha = 0.65f),
                shape = CircleShape,
            )
            .testTag(testTag)
            .semantics { contentDescription = contentDesc }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    pressed = true
                    onPressedChange(true)
                    waitForUpOrCancellation()
                    pressed = false
                    onPressedChange(false)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isLit) Color(0xFF0E131B) else TextPrimary,
                modifier = Modifier.size(if (size >= 72.dp) 28.dp else 22.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (size >= 72.dp) 9.sp else 8.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = if (isLit) Color(0xFF0E131B) else TextPrimary,
                maxLines = 1,
            )
        }
    }
}

/**
 * Wide pedal button for Gas / Brake in vehicles.
 */
@Composable
fun PedalButton(
    label: String,
    icon: ImageVector,
    contentDesc: String,
    testTag: String,
    modifier: Modifier = Modifier,
    width: Dp = 76.dp,
    height: Dp = 66.dp,
    accentColor: Color = SunsetAmber,
    onPressedChange: (Boolean) -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .size(width = width, height = height)
            .clip(RoundedCornerShape(18.dp))
            .background(if (pressed) accentColor.copy(alpha = 0.9f) else HudGlass)
            .border(
                width = if (pressed) 2.5.dp else 1.25.dp,
                color = if (pressed) Color.White else HudGlassBorder,
                shape = RoundedCornerShape(18.dp),
            )
            .testTag(testTag)
            .semantics { contentDescription = contentDesc }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    pressed = true
                    onPressedChange(true)
                    waitForUpOrCancellation()
                    pressed = false
                    onPressedChange(false)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (pressed) Color(0xFF0E131B) else TextPrimary,
                modifier = Modifier.size(24.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (pressed) Color(0xFF0E131B) else TextPrimary,
            )
        }
    }
}
