package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.FoodItem
import com.example.game.GameUiState
import com.example.game.PlayerOutfit
import com.example.game.UZBEK_CAFE_MENU
import com.example.ui.theme.AsphaltDark
import com.example.ui.theme.HealthGreen
import com.example.ui.theme.HudGlass
import com.example.ui.theme.HudGlassBorder
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.SunsetAmber
import com.example.ui.theme.SunsetCoral
import com.example.ui.theme.SunsetGold
import com.example.ui.theme.TashkentTeal
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.world.VenueSpot
import com.example.world.VenueType
import kotlinx.coroutines.delay
import kotlin.random.Random

@Composable
fun VenueOverlayHost(
    venue: VenueSpot,
    uiState: GameUiState,
    onBuyFood: (FoodItem) -> Unit,
    onSelectOutfit: (PlayerOutfit) -> Unit,
    onFinishPcGame: (Int) -> Unit,
    onClose: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD2060D16))
            .clickable(enabled = true, onClick = onClose)
            .padding(18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .height(312.dp)
                .clickable(enabled = false, onClick = {}),
            shape = RoundedCornerShape(22.dp),
            color = MidnightNavy.copy(alpha = 0.96f),
            tonalElevation = 10.dp,
            border = BorderStroke(1.5.dp, Color(venue.type.colorHex).copy(alpha = 0.7f)),
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                // Shared sleek header bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(venue.type.colorHex).copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = when (venue.type) {
                                    VenueType.CAFE -> Icons.Default.Restaurant
                                    VenueType.PC_CLUB -> Icons.Default.Computer
                                    VenueType.CLOTHING_SHOP -> Icons.Default.Checkroom
                                },
                                contentDescription = null,
                                tint = Color(venue.type.colorHex),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column {
                            Text(
                                text = venue.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary,
                            )
                            Text(
                                text = "${formatSom(uiState.cash)} so'm",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                color = HealthGreen,
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (venue.type == VenueType.CAFE) {
                            Text(
                                text = "QORIN: ${uiState.hunger.toInt()}%",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                color = SunsetAmber,
                                modifier = Modifier
                                    .background(Color(0x44F97316), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                        IconButton(onClick = onClose, modifier = Modifier.testTag("close_venue_button")) {
                            Icon(Icons.Default.Close, contentDescription = "Chiqish", tint = TextPrimary)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                when (venue.type) {
                    VenueType.CAFE -> CafeMenuContent(uiState, onBuyFood)
                    VenueType.PC_CLUB -> PcClubMiniGame(onFinishPcGame)
                    VenueType.CLOTHING_SHOP -> ClothingShopContent(uiState, onSelectOutfit)
                }
            }
        }
    }
}

@Composable
private fun CafeMenuContent(
    uiState: GameUiState,
    onBuyFood: (FoodItem) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        UZBEK_CAFE_MENU.forEach { item ->
            val canAfford = uiState.cash >= item.price
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(HudGlass)
                    .border(1.dp, HudGlassBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary,
                    )
                    Text(
                        text = "+${item.hungerGain.toInt()}% qorin  •  +${item.healthGain.toInt()}% jon",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = SunsetGold,
                    )
                }
                Button(
                    onClick = { onBuyFood(item) },
                    enabled = canAfford,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SunsetAmber,
                        contentColor = AsphaltDark,
                        disabledContainerColor = Color(0x55475569),
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("buy_food_${item.id}"),
                ) {
                    Text(
                        text = "${formatSom(item.price)} so'm",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ClothingShopContent(
    uiState: GameUiState,
    onSelectOutfit: (PlayerOutfit) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val outfits = PlayerOutfit.entries
        for (i in outfits.indices step 2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (j in 0..1) {
                    val idx = i + j
                    if (idx < outfits.size) {
                        val o = outfits[idx]
                        val owned = uiState.ownedOutfits.getOrElse(idx) { false }
                        val equipped = uiState.outfit == o
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(68.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectOutfit(o) }
                                .testTag("outfit_${o.name.lowercase()}"),
                            color = if (equipped) Color(0x33EC4899) else HudGlass,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                width = if (equipped) 2.dp else 1.dp,
                                color = if (equipped) Color(0xFFEC4899) else HudGlassBorder,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                // Dual-tone outfit preview swatch (jacket + pants)
                                Column(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(8.dp)),
                                ) {
                                    Box(Modifier.fillMaxWidth().weight(1f).background(Color(o.jacketHex)))
                                    Box(Modifier.fillMaxWidth().weight(1f).background(Color(o.pantsHex)))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = o.displayName,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = TextPrimary,
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = when {
                                            equipped -> "KIYILGAN"
                                            owned -> "BOR — KIYISH"
                                            else -> "${formatSom(o.price)} so'm"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = if (equipped) Color(0xFFF472B6) else if (owned) TashkentTeal else SunsetGold,
                                    )
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun PcClubMiniGame(
    onFinishPcGame: (Int) -> Unit,
) {
    var playing by remember { mutableStateOf(false) }
    var score by remember { mutableIntStateOf(0) }
    var timeLeft by remember { mutableIntStateOf(12) }
    var targetX by remember { mutableFloatStateOf(0.5f) }
    var targetY by remember { mutableFloatStateOf(0.5f) }
    var finishedScore by remember { mutableIntStateOf(-1) }

    LaunchedEffect(playing) {
        if (playing) {
            score = 0
            timeLeft = 12
            finishedScore = -1
            while (timeLeft > 0) {
                delay(1000L)
                timeLeft--
            }
            playing = false
            finishedScore = score
            onFinishPcGame(score)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF0A1929), Color(0xFF102A43), Color(0xFF0B1F30))
                )
            )
            .border(1.dp, Color(0xFF06B6D4).copy(alpha = 0.55f), RoundedCornerShape(14.dp)),
    ) {
        if (!playing) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Default.SportsEsports, contentDescription = null, tint = Color(0xFF22D3EE), modifier = Modifier.size(38.dp))
                Text(
                    text = if (finishedScore >= 0) "Natija: $finishedScore ta! +${(finishedScore * 8000).coerceIn(10000, 120000)} so'm"
                    else "CS / AIM ARENA — 12 soniyada nishonlarni bosing!",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Button(
                    onClick = {
                        targetX = 0.25f + Random.nextFloat() * 0.5f
                        targetY = 0.25f + Random.nextFloat() * 0.5f
                        playing = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF06B6D4), contentColor = AsphaltDark),
                    modifier = Modifier.height(48.dp).testTag("start_pc_game_button"),
                ) {
                    Text(
                        text = if (finishedScore >= 0) "YANA O'YNASH" else "O'YINNI BOSHLASH",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                val tx = (maxWidth - 52.dp) * targetX
                val ty = (maxHeight - 52.dp) * targetY

                Row(
                    modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("HISOB: $score", style = MaterialTheme.typography.labelLarge, color = HealthGreen)
                    Text("VAQT: ${timeLeft}s", style = MaterialTheme.typography.labelLarge, color = SunsetGold)
                }

                Box(
                    modifier = Modifier
                        .offset(x = tx, y = ty)
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(SunsetCoral)
                        .border(3.dp, Color.White, CircleShape)
                        .clickable {
                            score++
                            targetX = 0.12f + Random.nextFloat() * 0.76f
                            targetY = 0.18f + Random.nextFloat() * 0.68f
                        }
                        .testTag("pc_aim_target"),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(Color.White))
                }
            }
        }
    }
}

fun formatSom(amount: Int): String {
    val s = amount.toString()
    val out = StringBuilder()
    for (i in s.indices) {
        if (i > 0 && (s.length - i) % 3 == 0) out.append(' ')
        out.append(s[i])
    }
    return out.toString()
}
