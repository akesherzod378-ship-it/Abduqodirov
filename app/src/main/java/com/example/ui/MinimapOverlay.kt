package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.GameUiState
import com.example.ui.theme.ArmorBlue
import com.example.ui.theme.DangerRed
import com.example.ui.theme.HealthGreen
import com.example.ui.theme.HudGlass
import com.example.ui.theme.HudGlassBorder
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.SunsetAmber
import com.example.ui.theme.TashkentTeal
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.world.BuiltWorld
import com.example.world.LandmarkTeleport

/**
 * GTA-style circular rotating radar minimap + Health & Armor bars.
 */
@Composable
fun RadarMinimap(
    uiState: GameUiState,
    world: BuiltWorld?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cdMinimap = stringResource(R.string.cd_minimap)
    Column(modifier = modifier, horizontalAlignment = Alignment.Start) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(Color(0xD00D1724))
                .border(2.dp, Color.White.copy(alpha = 0.65f), CircleShape)
                .clickable(onClick = onClick)
                .testTag("radar_minimap")
                .semantics { contentDescription = cdMinimap },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radarRange = 165f
                val pxPerMeter = (size.width * 0.48f) / radarRange
                val rotDeg = -(uiState.cameraYaw * 180f / Math.PI.toFloat())

                rotate(degrees = rotDeg, pivot = center) {
                    fun toMap(wx: Float, wz: Float): Offset = Offset(
                        center.x + (wx - uiState.playerX) * pxPerMeter,
                        center.y + (wz - uiState.playerZ) * pxPerMeter,
                    )

                    // Canal stripe
                    val c0 = toMap(-470f, BuiltWorld.CANAL_Z)
                    val c1 = toMap(470f, BuiltWorld.CANAL_Z)
                    drawLine(Color(0xFF1E88B5), c0, c1, strokeWidth = 8.dp.toPx())

                    // Roads
                    world?.roadLines?.forEach { r ->
                        drawLine(
                            color = Color(0xFF6B7280),
                            start = toMap(r.x0, r.z0),
                            end = toMap(r.x1, r.z1),
                            strokeWidth = (r.width * pxPerMeter).coerceAtLeast(2.dp.toPx()),
                        )
                    }

                    // Amir Temur roundabout
                    drawCircle(
                        color = Color(0xFF6B7280),
                        radius = 37f * pxPerMeter,
                        center = toMap(0f, 0f),
                        style = Stroke(width = 3.5.dp.toPx()),
                    )

                    // Building footprints
                    world?.footprints?.forEach { b ->
                        val tl = toMap(b.minX, b.minZ)
                        val br = toMap(b.maxX, b.maxZ)
                        drawRect(
                            color = Color(0xFF94A3B8).copy(alpha = 0.55f),
                            topLeft = tl,
                            size = Size((br.x - tl.x).coerceAtLeast(2f), (br.y - tl.y).coerceAtLeast(2f)),
                        )
                    }

                    // Venues markers (Cafe orange, PC cyan, Clothing pink)
                    world?.venues?.forEach { v ->
                        drawCircle(
                            color = Color(v.type.colorHex),
                            radius = 3.2.dp.toPx(),
                            center = toMap(v.x, v.z),
                        )
                    }

                    // Landmarks markers
                    world?.landmarks?.forEach { lm ->
                        drawCircle(
                            color = Color(lm.colorHex),
                            radius = 2.6.dp.toPx(),
                            center = toMap(lm.x, lm.z),
                        )
                    }

                    // NPCs, Police, Hostiles & Uzbek cars dots
                    uiState.minimapDots.forEach { d ->
                        val pt = toMap(d.x, d.z)
                        when {
                            d.isCar && d.isPolice -> drawCircle(Color(0xFF38BDF8), radius = 3.0.dp.toPx(), center = pt)
                            d.isCar -> drawCircle(Color(0xFFFACC15), radius = 2.3.dp.toPx(), center = pt)
                            d.isDead -> drawCircle(DangerRed.copy(alpha = 0.45f), radius = 1.4.dp.toPx(), center = pt)
                            d.isPolice -> drawCircle(Color(0xFF3B82F6), radius = 2.6.dp.toPx(), center = pt)
                            d.isHostile -> drawCircle(DangerRed, radius = 2.3.dp.toPx(), center = pt)
                            else -> drawCircle(Color.White.copy(alpha = 0.85f), radius = 1.5.dp.toPx(), center = pt)
                        }
                    }
                }

                // Player directional arrow fixed at center pointing UP
                val arrow = Path().apply {
                    moveTo(center.x, center.y - 6.dp.toPx())
                    lineTo(center.x - 4.5.dp.toPx(), center.y + 4.5.dp.toPx())
                    lineTo(center.x, center.y + 1.8.dp.toPx())
                    lineTo(center.x + 4.5.dp.toPx(), center.y + 4.5.dp.toPx())
                    close()
                }
                drawPath(arrow, color = SunsetAmber)
                drawPath(arrow, color = Color.White, style = Stroke(width = 1.dp.toPx()))

                drawCircle(
                    color = if (uiState.wantedLevel > 0) DangerRed.copy(alpha = 0.75f) else SunsetAmber.copy(alpha = 0.35f),
                    radius = size.width * 0.49f,
                    center = center,
                    style = Stroke(width = if (uiState.wantedLevel > 0) 2.2.dp.toPx() else 1.dp.toPx()),
                )
            }

            Text(
                text = uiState.district.titleResName.take(12),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.5.sp),
                color = TextPrimary,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.dp)
                    .background(Color(0xBB0B1622), RoundedCornerShape(4.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
                maxLines = 1,
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.width(96.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            StatusBar(fraction = (uiState.health / 100f).coerceIn(0f, 1f), color = HealthGreen, modifier = Modifier.weight(1f))
            StatusBar(fraction = (uiState.armor / 100f).coerceIn(0f, 1f), color = ArmorBlue, modifier = Modifier.weight(1f))
            StatusBar(fraction = (uiState.hunger / 100f).coerceIn(0f, 1f), color = Color(0xFFF97316), modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatusBar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(Color(0xAA0B1622)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .height(6.dp)
                .background(color),
        )
    }
}

/**
 * Full-screen interactive Tashkent map overlay allowing fast-travel to iconic landmarks.
 */
@Composable
fun FullMapDialog(
    uiState: GameUiState,
    world: BuiltWorld?,
    onTeleport: (LandmarkTeleport) -> Unit,
    onClose: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xCC071019))
            .clickable(enabled = true, onClick = onClose)
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .height(320.dp)
                .clickable(enabled = false, onClick = {}),
            shape = RoundedCornerShape(22.dp),
            color = MidnightNavy.copy(alpha = 0.96f),
            tonalElevation = 8.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, HudGlassBorder),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.map_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = SunsetAmber,
                        )
                        Text(
                            text = stringResource(R.string.map_teleport_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                        )
                    }
                    IconButton(onClick = onClose, modifier = Modifier.testTag("close_map_button")) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.map_close), tint = TextPrimary)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1.3f)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF10202F))
                            .border(1.dp, HudGlassBorder, RoundedCornerShape(14.dp)),
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val half = 420f
                            val scale = minOf(size.width, size.height) / (half * 2f)
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            fun p(wx: Float, wz: Float) = Offset(cx + wx * scale, cy + wz * scale)

                            drawLine(Color(0xFF1E88B5), p(-420f, BuiltWorld.CANAL_Z), p(420f, BuiltWorld.CANAL_Z), strokeWidth = 8.dp.toPx())
                            world?.roadLines?.forEach { r ->
                                drawLine(Color(0xFF64748B), p(r.x0, r.z0), p(r.x1, r.z1), strokeWidth = 2.5.dp.toPx())
                            }
                            drawCircle(Color(0xFF64748B), radius = 37f * scale, center = p(0f, 0f), style = Stroke(width = 3.5.dp.toPx()))
                            world?.footprints?.forEach { b ->
                                val tl = p(b.minX, b.minZ)
                                val br = p(b.maxX, b.maxZ)
                                drawRect(Color(b.colorHex).copy(alpha = 0.72f), tl, Size((br.x - tl.x).coerceAtLeast(3f), (br.y - tl.y).coerceAtLeast(3f)))
                            }
                            world?.landmarks?.forEach { lm ->
                                drawCircle(Color(lm.colorHex), radius = 5.5.dp.toPx(), center = p(lm.x, lm.z))
                            }
                            drawCircle(SunsetAmber, radius = 6.dp.toPx(), center = p(uiState.playerX, uiState.playerZ))
                            drawCircle(Color.White, radius = 6.dp.toPx(), center = p(uiState.playerX, uiState.playerZ), style = Stroke(width = 2.dp.toPx()))
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        world?.landmarks?.forEach { lm ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(HudGlass)
                                    .border(1.dp, Color(lm.colorHex).copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                    .clickable {
                                        onTeleport(lm)
                                        onClose()
                                    }
                                    .testTag("teleport_${lm.id}")
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(lm.colorHex)),
                                )
                                Text(
                                    text = lm.label,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(Icons.Default.MyLocation, contentDescription = null, tint = TashkentTeal, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
