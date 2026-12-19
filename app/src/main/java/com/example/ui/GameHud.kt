package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Brightness2
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.engine.TimePreset
import com.example.game.GameEngine
import com.example.game.GameUiState
import com.example.ui.theme.AsphaltDark
import com.example.ui.theme.DangerRed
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
import com.example.ui.theme.WantedGold

@Composable
fun GameHud(
    uiState: GameUiState,
    engine: GameEngine,
    isHdQuality: Boolean = true,
    qualityLabel: String = "HD",
    onToggleQuality: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showMap by remember { mutableStateOf(false) }
    var showTimeMenu by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Live Full-Screen Camera Orbit / Drag Gesture Surface (behind HUD buttons!)
        if (uiState.started && !uiState.isDead) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            engine.onCameraDrag(dragAmount.x, dragAmount.y)
                        }
                    },
            )
        }

        // 2. Red Damage Vignette Flash
        if (uiState.damageVignette > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DangerRed.copy(alpha = uiState.damageVignette * 0.35f)),
            )
        }

        // 3. Portrait Title Overlay (floats cleanly over live sunset orbital camera!)
        AnimatedVisibility(
            visible = !uiState.started,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            TitleOverlay(
                onStart = { engine.startGame() },
                selectedTimePreset = uiState.selectedTimePreset,
                onSelectTime = { engine.requestTimePreset(it) },
            )
        }

        // 4. Active Portrait In-Game HUD
        if (uiState.started) {
            // Dynamic GTA Crosshair in exact center (on foot only)
            if (!uiState.inCar && !uiState.isDead && !showMap) {
                GtaCrosshair(
                    isAiming = uiState.isAiming,
                    spread = uiState.reticleSpread,
                    hitMarker = uiState.hitMarkerActive,
                    modifier = Modifier.align(Alignment.Center),
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                // TOP-LEFT: Compact Circular Minimap + Health / Armor
                RadarMinimap(
                    uiState = uiState,
                    world = engine.world,
                    onClick = { showMap = true },
                    modifier = Modifier.align(Alignment.TopStart),
                )

                // TOP-RIGHT: Time-of-Day, Mute, Wanted Stars, Weapon/Speed Card
                Column(
                    modifier = Modifier.align(Alignment.TopEnd),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        // Crisp ECO / FAST / HD Quality + FPS toggle chip (48dp touch height!)
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isHdQuality) TashkentTeal.copy(alpha = 0.25f) else HudGlass)
                                .border(1.dp, if (isHdQuality) TashkentTeal.copy(alpha = 0.7f) else HudGlassBorder, RoundedCornerShape(14.dp))
                                .clickable { onToggleQuality() }
                                .testTag("quality_toggle_button")
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "$qualityLabel • ${uiState.fps}",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                color = if (isHdQuality) TashkentTeal else SunsetGold,
                            )
                        }

                        // One-tap 12:00 YANGI YIL / Qorbobo trigger button!
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (uiState.santaFlying) Color(0xCCDC2626) else HudGlass)
                                .border(1.dp, if (uiState.santaFlying) SunsetGold else Color(0x99DC2626), RoundedCornerShape(14.dp))
                                .clickable { engine.triggerNewYearShow() }
                                .testTag("new_year_santa_button")
                                .padding(horizontal = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "12:00",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                color = if (uiState.santaFlying) SunsetGold else Color(0xFFFCA5A5),
                            )
                        }

                        Row(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(HudGlass)
                                .border(1.dp, HudGlassBorder, RoundedCornerShape(14.dp))
                                .clickable { showTimeMenu = !showTimeMenu }
                                .testTag("time_picker_button")
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = when {
                                    uiState.timeHour < 7.5f || (uiState.timeHour >= 17.0f && uiState.timeHour < 19.5f) -> Icons.Default.WbTwilight
                                    uiState.timeHour >= 19.5f || uiState.timeHour < 5.5f -> Icons.Default.Brightness2
                                    else -> Icons.Default.WbSunny
                                },
                                contentDescription = stringResource(R.string.cd_time),
                                tint = SunsetGold,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = uiState.clockText,
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                                color = TextPrimary,
                            )
                        }

                        IconButton(
                            onClick = { engine.toggleMute() },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(HudGlass)
                                .border(1.dp, HudGlassBorder, CircleShape)
                                .testTag("mute_button"),
                        ) {
                            Icon(
                                imageVector = if (uiState.muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = stringResource(R.string.cd_mute),
                                tint = TextPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    // Cash counter in Uzbek so'm (classic GTA green!)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = HudGlass,
                        border = androidx.compose.foundation.BorderStroke(1.dp, HealthGreen.copy(alpha = 0.55f)),
                    ) {
                        Text(
                            text = "${formatSom(uiState.cash)} so'm",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                            color = HealthGreen,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        )
                    }

                    if (uiState.wantedLevel > 0) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier
                                .background(Color(0xCC2A0B14), RoundedCornerShape(10.dp))
                                .border(1.dp, DangerRed.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                        ) {
                            for (i in 1..5) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    tint = if (i <= uiState.wantedLevel) WantedGold else Color.White.copy(alpha = 0.22f),
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }

                    if (uiState.inCar) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = HudGlass,
                            border = androidx.compose.foundation.BorderStroke(1.dp, SunsetAmber.copy(alpha = 0.6f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                horizontalAlignment = Alignment.End,
                            ) {
                                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = "${uiState.speedKmh}",
                                        style = MaterialTheme.typography.headlineLarge.copy(fontSize = 22.sp),
                                        color = SunsetAmber,
                                    )
                                    Text(
                                        text = stringResource(R.string.hud_unit_kmh),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                        color = TextMuted,
                                        modifier = Modifier.padding(bottom = 3.dp),
                                    )
                                }
                                Text(
                                    text = "${uiState.currentCarName} • ${uiState.currentCarHealth.toInt()}%",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = if (uiState.currentCarHealth > 40f) HealthGreen else DangerRed,
                                )
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = HudGlass,
                            border = androidx.compose.foundation.BorderStroke(1.dp, HudGlassBorder),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                horizontalAlignment = Alignment.End,
                            ) {
                                Text(
                                    text = uiState.weapon.displayName,
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                    color = SunsetGold,
                                )
                                Text(
                                    text = if (uiState.isReloading) "..." else "${uiState.ammoInMag} / ∞",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
                                    color = TextPrimary,
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = showTimeMenu) {
                        TimePickerPanel(
                            uiState = uiState,
                            onSelectPreset = { engine.requestTimePreset(it) },
                            onHourChange = { engine.requestManualHour(it) },
                        )
                    }
                }

                // Festive New Year Banner while Qorbobo is flying over Amir Temur Square!
                AnimatedVisibility(
                    visible = uiState.santaFlying && uiState.bannerDistrict == null && uiState.toastMessage == null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xCC7F1D1D),
                        border = androidx.compose.foundation.BorderStroke(1.5.dp, SunsetGold),
                    ) {
                        Text(
                            text = "YANGI YILINGIZ BILAN! • QORBOBO UCHMOQDA",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp, letterSpacing = 1.sp),
                            color = SunsetGold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                        )
                    }
                }

                // District Name GTA Banner cleanly centered at top in landscape
                AnimatedVisibility(
                    visible = uiState.bannerDistrict != null,
                    enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp),
                ) {
                    uiState.bannerDistrict?.let { d ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xC80B1622),
                            border = androidx.compose.foundation.BorderStroke(1.dp, SunsetAmber.copy(alpha = 0.7f)),
                        ) {
                            Text(
                                text = d.titleResName.uppercase(),
                                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.4.sp),
                                color = SunsetGold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                            )
                        }
                    }
                }

                // Action toast banner (food eaten, cash won, outfit equipped!)
                AnimatedVisibility(
                    visible = uiState.toastMessage != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 48.dp),
                ) {
                    uiState.toastMessage?.let { msg ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xDD0F1E2E),
                            border = androidx.compose.foundation.BorderStroke(1.dp, HealthGreen.copy(alpha = 0.7f)),
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp),
                                color = HealthGreen,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                // Contextual Enter Car OR Enter Cafe/PC Club/Clothing Shop Pill near bottom-center
                AnimatedVisibility(
                    visible = !uiState.inCar && (uiState.nearbyVenue != null || uiState.nearbyCarName != null),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 18.dp),
                ) {
                    val venue = uiState.nearbyVenue
                    if (venue != null) {
                        Row(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(Color(venue.type.colorHex))
                                .border(2.dp, Color.White, RoundedCornerShape(24.dp))
                                .clickable { engine.enterNearestVenue() }
                                .testTag("enter_venue_button")
                                .padding(horizontal = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Default.Storefront, contentDescription = null, tint = AsphaltDark, modifier = Modifier.size(20.dp))
                            Text(
                                text = "${venue.name} • ${stringResource(R.string.btn_enter_venue)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = AsphaltDark,
                            )
                        }
                    } else if (uiState.nearbyCarName != null) {
                        Row(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(SunsetAmber)
                                .border(2.dp, Color.White, RoundedCornerShape(24.dp))
                                .clickable { engine.requestEnterExitCar() }
                                .testTag("enter_car_button")
                                .padding(horizontal = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Default.DirectionsCar, contentDescription = null, tint = AsphaltDark, modifier = Modifier.size(20.dp))
                            Text(
                                text = "${uiState.nearbyCarName} • ${stringResource(R.string.btn_enter_car)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = AsphaltDark,
                            )
                        }
                    }
                }

                // BOTTOM-LEFT: Thumb-Friendly Virtual Analog Joystick
                VirtualJoystick(
                    size = 122.dp,
                    onMove = { x, y ->
                        engine.moveInputX = x
                        engine.moveInputY = y
                    },
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 2.dp, bottom = 12.dp),
                )

                // BOTTOM-RIGHT: Ergonomic Vertical Two-Thumb Action Cluster
                if (uiState.inCar) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 2.dp, bottom = 12.dp),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HoldActionButton(
                                label = stringResource(R.string.btn_lights),
                                icon = Icons.Default.Highlight,
                                contentDesc = stringResource(R.string.cd_lights),
                                testTag = "car_lights_button",
                                size = 50.dp,
                                accentColor = SunsetGold,
                                active = uiState.lightsOn,
                                onPressedChange = { if (it) engine.requestToggleLights() },
                            )
                            HoldActionButton(
                                label = stringResource(R.string.btn_horn),
                                icon = Icons.Default.Campaign,
                                contentDesc = stringResource(R.string.cd_horn),
                                testTag = "car_horn_button",
                                size = 50.dp,
                                accentColor = TashkentTeal,
                                onPressedChange = { if (it) engine.requestHorn() },
                            )
                            HoldActionButton(
                                label = stringResource(R.string.btn_exit_car),
                                icon = Icons.Default.ExitToApp,
                                contentDesc = stringResource(R.string.cd_enter_exit),
                                testTag = "exit_car_button",
                                size = 50.dp,
                                accentColor = DangerRed,
                                onPressedChange = { if (it) engine.requestEnterExitCar() },
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                            HoldActionButton(
                                label = stringResource(R.string.btn_drift),
                                icon = Icons.Default.Speed,
                                contentDesc = stringResource(R.string.btn_drift),
                                testTag = "car_drift_button",
                                size = 52.dp,
                                accentColor = SunsetCoral,
                                onPressedChange = { engine.driftHeld = it },
                            )
                            PedalButton(
                                label = stringResource(R.string.btn_brake),
                                icon = Icons.Default.ArrowDownward,
                                contentDesc = stringResource(R.string.btn_brake),
                                testTag = "car_brake_button",
                                width = 62.dp,
                                height = 62.dp,
                                accentColor = DangerRed,
                                onPressedChange = { engine.brakeHeld = it },
                            )
                            PedalButton(
                                label = stringResource(R.string.btn_gas),
                                icon = Icons.Default.ArrowUpward,
                                contentDesc = stringResource(R.string.btn_gas),
                                testTag = "car_gas_button",
                                width = 70.dp,
                                height = 74.dp,
                                accentColor = HealthGreen,
                                onPressedChange = { engine.gasHeld = it },
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 2.dp, bottom = 12.dp),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            HoldActionButton(
                                label = stringResource(R.string.btn_weapon),
                                icon = Icons.Default.SwapHoriz,
                                contentDesc = stringResource(R.string.cd_switch_weapon),
                                testTag = "switch_weapon_button",
                                size = 50.dp,
                                accentColor = TashkentTeal,
                                onPressedChange = { if (it) engine.requestCycleWeapon() },
                            )
                            HoldActionButton(
                                label = stringResource(R.string.btn_aim),
                                icon = Icons.Default.CenterFocusStrong,
                                contentDesc = stringResource(R.string.cd_aim),
                                testTag = "aim_button",
                                size = 56.dp,
                                accentColor = SunsetGold,
                                active = uiState.isAiming,
                                onPressedChange = { engine.aimHeld = it },
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                            HoldActionButton(
                                label = stringResource(R.string.btn_sprint),
                                icon = Icons.Default.DirectionsRun,
                                contentDesc = stringResource(R.string.cd_sprint),
                                testTag = "sprint_button",
                                size = 50.dp,
                                accentColor = TashkentTeal,
                                onPressedChange = { engine.sprintHeld = it },
                            )
                            HoldActionButton(
                                label = stringResource(R.string.btn_jump),
                                icon = Icons.Default.ArrowUpward,
                                contentDesc = stringResource(R.string.cd_jump),
                                testTag = "jump_button",
                                size = 52.dp,
                                accentColor = SunsetGold,
                                onPressedChange = { if (it) engine.requestJump() },
                            )
                            HoldActionButton(
                                label = stringResource(R.string.btn_fire),
                                icon = Icons.Default.FlashOn,
                                contentDesc = stringResource(R.string.cd_fire),
                                testTag = "fire_button",
                                size = 76.dp,
                                accentColor = SunsetCoral,
                                onPressedChange = { engine.fireHeld = it },
                            )
                        }
                    }
                }
            }
        }

        // 5. Full Interactive Map Overlay
        if (showMap) {
            FullMapDialog(
                uiState = uiState,
                world = engine.world,
                onTeleport = { lm -> engine.requestTeleport(lm.x, lm.z, lm.yaw) },
                onClose = { showMap = false },
            )
        }

        // 5b. Active Cafe / Kompyuterxona / Kiyim Do'koni Overlay
        uiState.activeVenue?.let { venue ->
            VenueOverlayHost(
                venue = venue,
                uiState = uiState,
                onBuyFood = { engine.buyFood(it) },
                onSelectOutfit = { engine.selectOutfit(it) },
                onFinishPcGame = { engine.completePcSession(it) },
                onClose = { engine.exitVenue() },
            )
        }

        // 6. Iconic GTA-style WASTED Overlay with auto-respawn countdown!
        if (uiState.isDead) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xDD111111), Color(0xBB3A0808), Color(0xEE111111))
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xAA000000))
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.wasted_title),
                            style = MaterialTheme.typography.displayLarge.copy(fontSize = 54.sp, letterSpacing = 8.sp),
                            color = DangerRed,
                            textAlign = TextAlign.Center,
                        )
                    }
                    val secs = uiState.wastedTimer.toInt().coerceAtLeast(0) + 1
                    Text(
                        text = "${stringResource(R.string.wasted_subtitle)} (${secs}s)",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Button(
                        onClick = { engine.requestRespawn() },
                        colors = ButtonDefaults.buttonColors(containerColor = SunsetAmber, contentColor = AsphaltDark),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("respawn_button"),
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.btn_respawn), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun TitleOverlay(
    onStart: () -> Unit,
    selectedTimePreset: TimePreset,
    onSelectTime: (TimePreset) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0x38000000), Color(0x14000000), Color(0xC207101A))
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 28.dp, vertical = 22.dp),
    ) {
        // Bold GTA-inspired title anchored bottom-left over live 3D Tashkent sunset orbit!
        Column(
            modifier = Modifier.align(Alignment.BottomStart),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "TOSHKENT",
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 46.sp, letterSpacing = 3.sp),
                    color = TextPrimary,
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(SunsetAmber)
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "V",
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 40.sp),
                        color = AsphaltDark,
                    )
                }
            }
            Text(
                text = stringResource(R.string.game_subtitle),
                style = MaterialTheme.typography.titleMedium,
                color = SunsetGold,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onStart,
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SunsetAmber, contentColor = AsphaltDark),
                modifier = Modifier
                    .height(54.dp)
                    .testTag("start_game_button"),
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.btn_play),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp),
                )
            }
        }

        // Quick lighting mood selector on bottom-right in landscape
        Row(
            modifier = Modifier.align(Alignment.BottomEnd),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                TimePreset.DAWN to stringResource(R.string.time_dawn),
                TimePreset.DAY to stringResource(R.string.time_day),
                TimePreset.SUNSET to stringResource(R.string.time_sunset),
                TimePreset.NIGHT to stringResource(R.string.time_night),
            ).forEach { (preset, label) ->
                val active = selectedTimePreset == preset
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (active) SunsetAmber else HudGlass)
                        .border(1.dp, if (active) Color.White else HudGlassBorder, RoundedCornerShape(14.dp))
                        .clickable { onSelectTime(preset) }
                        .testTag("title_time_${preset.name.lowercase()}")
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (active) AsphaltDark else TextPrimary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun TimePickerPanel(
    uiState: GameUiState,
    onSelectPreset: (TimePreset) -> Unit,
    onHourChange: (Float) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MidnightNavy.copy(alpha = 0.94f),
        border = androidx.compose.foundation.BorderStroke(1.dp, HudGlassBorder),
        modifier = Modifier.width(248.dp),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(
                    TimePreset.DAWN to stringResource(R.string.time_dawn),
                    TimePreset.DAY to stringResource(R.string.time_day),
                    TimePreset.SUNSET to stringResource(R.string.time_sunset),
                    TimePreset.MIDNIGHT_NY to "00:00",
                    TimePreset.AUTO to stringResource(R.string.time_auto),
                ).forEach { (preset, label) ->
                    val selected = if (preset == TimePreset.AUTO) uiState.autoTimeCycle else (!uiState.autoTimeCycle && uiState.selectedTimePreset == preset)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) SunsetAmber else Color(0x55223344))
                            .clickable { onSelectPreset(preset) }
                            .testTag("preset_${preset.name.lowercase()}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                            color = if (selected) AsphaltDark else TextPrimary,
                            maxLines = 1,
                        )
                    }
                }
            }
            Slider(
                value = uiState.timeHour,
                onValueChange = onHourChange,
                valueRange = 0f..23.95f,
                colors = SliderDefaults.colors(
                    thumbColor = SunsetAmber,
                    activeTrackColor = SunsetAmber,
                    inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                ),
            )
        }
    }
}

@Composable
private fun GtaCrosshair(
    isAiming: Boolean,
    spread: Float,
    hitMarker: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(48.dp)) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val dotCol = if (hitMarker) DangerRed else if (isAiming) SunsetGold else Color.White.copy(alpha = 0.9f)
        drawCircle(color = dotCol, radius = if (isAiming) 2.6.dp.toPx() else 2.2.dp.toPx(), center = c)

        val gap = (if (isAiming) 6f else 8f + spread * 0.4f).dp.toPx()
        val len = 5.5.dp.toPx()
        val lineCol = if (hitMarker) DangerRed else Color.White.copy(alpha = if (isAiming) 0.9f else 0.55f)
        val w = 1.6.dp.toPx()

        drawLine(lineCol, Offset(c.x - gap - len, c.y), Offset(c.x - gap, c.y), strokeWidth = w)
        drawLine(lineCol, Offset(c.x + gap, c.y), Offset(c.x + gap + len, c.y), strokeWidth = w)
        drawLine(lineCol, Offset(c.x, c.y - gap - len), Offset(c.x, c.y - gap), strokeWidth = w)
        drawLine(lineCol, Offset(c.x, c.y + gap), Offset(c.x, c.y + gap + len), strokeWidth = w)

        if (hitMarker) {
            val hm = 9.dp.toPx()
            drawLine(DangerRed, Offset(c.x - hm, c.y - hm), Offset(c.x - 3.dp.toPx(), c.y - 3.dp.toPx()), strokeWidth = 2.2.dp.toPx())
            drawLine(DangerRed, Offset(c.x + hm, c.y - hm), Offset(c.x + 3.dp.toPx(), c.y - 3.dp.toPx()), strokeWidth = 2.2.dp.toPx())
            drawLine(DangerRed, Offset(c.x - hm, c.y + hm), Offset(c.x - 3.dp.toPx(), c.y + 3.dp.toPx()), strokeWidth = 2.2.dp.toPx())
            drawLine(DangerRed, Offset(c.x + hm, c.y + hm), Offset(c.x + 3.dp.toPx(), c.y + 3.dp.toPx()), strokeWidth = 2.2.dp.toPx())
        }
    }
}
