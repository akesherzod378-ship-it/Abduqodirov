package com.example.game

import com.example.engine.Math3D
import com.example.engine.SoundEngine
import com.example.engine.TimeOfDaySystem
import com.example.engine.TimePreset
import com.example.world.BuiltWorld
import com.example.world.District
import com.example.world.VenueSpot
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Core GTA 5 / 6-style third-person simulation engine for Toshkent V.
 * Holds player, Uzbek traffic & parked cars (with real-time denting), NPCs, FX, camera, and day/night cycle.
 */
class GameEngine(val sound: SoundEngine) {
    val timeOfDay = TimeOfDaySystem()
    val player = PlayerEntity()

    var world: BuiltWorld? = null
    val cars = ArrayList<CarEntity>(40)
    val npcs = ArrayList<NpcEntity>(48)
    val particles = ArrayList<Particle>(256)
    val tracers = ArrayList<BulletTracer>(32)

    // Game & Camera state
    @Volatile var started: Boolean = false
    @Volatile var moveInputX: Float = 0f
    @Volatile var moveInputY: Float = 0f
    @Volatile var sprintHeld: Boolean = false
    @Volatile var aimHeld: Boolean = false
    @Volatile var fireHeld: Boolean = false
    @Volatile var gasHeld: Boolean = false
    @Volatile var brakeHeld: Boolean = false
    @Volatile var driftHeld: Boolean = false

    @Volatile private var jumpRequested: Boolean = false
    @Volatile private var enterExitRequested: Boolean = false
    @Volatile private var cycleWeaponRequested: Boolean = false
    @Volatile private var toggleLightsRequested: Boolean = false
    @Volatile private var hornRequested: Boolean = false
    @Volatile private var respawnRequested: Boolean = false
    @Volatile private var pendingTeleport: Triple<Float, Float, Float>? = null
    @Volatile private var pendingTimePreset: TimePreset? = null
    @Volatile private var pendingManualHour: Float? = null

    var cameraYaw: Float = 0f // 0 looks straight North (-Z) toward Amir Temur Statue & TV Tower!
    var cameraPitch: Float = 0.22f // slightly looking down behind shoulder
    val camPos = floatArrayOf(0f, 18f, 48f)
    val camTarget = floatArrayOf(0f, 10f, -28f)
    private var smoothCamDist: Float = 5.8f
    private var smoothShoulder: Float = 0.65f
    private var cameraShake: Float = 0f
    private var titleOrbitAngle: Float = 0.55f
    var simTime: Float = 0f
    @Volatile var currentFps: Int = 60

    private var hitMarkerTimer: Float = 0f
    private var currentDistrict: District = District.AMIR_TEMUR_SQUARE
    private var bannerDistrict: District? = null
    private var bannerTimer: Float = 0f
    private var selectedTimePreset: TimePreset = TimePreset.AUTO
    private var uiSyncAccum: Float = 0f
    private var rng = Random(2026)

    // Venue & Realism state
    @Volatile private var activeVenue: VenueSpot? = null
    private var toastMessage: String? = null
    private var toastTimer: Float = 0f
    private var sirenCooldown: Float = 0f
    private var policeSpawnCooldown: Float = 0f
    private var nextNpcId: Int = 200

    // New Year Qorbobo (Santa) flying over Amir Temur Square at 12:00 / 00:00!
    @Volatile var santaActive: Boolean = false
    var santaX: Float = 0f
    var santaY: Float = 28f
    var santaZ: Float = 0f
    var santaYaw: Float = 0f
    private var santaAngle: Float = 0f
    private var snowAccum: Float = 0f
    private var fireworkAccum: Float = 0f
    private var lastNYAnnounced: Boolean = false

    // Callback to push throttled HUD snapshot to Compose UI
    var onUiUpdate: ((GameUiState) -> Unit)? = null

    private var initializedEntities = false

    fun attachWorld(built: BuiltWorld) {
        world = built
        if (!initializedEntities) {
            spawnInitialEntities(built)
            initializedEntities = true
        }
    }

    fun startGame() {
        started = true
        cameraYaw = 0f
        cameraPitch = 0.20f
        bannerDistrict = District.AMIR_TEMUR_SQUARE
        bannerTimer = 3.5f
    }

    fun onCameraDrag(dx: Float, dy: Float) {
        if (!started) return
        val sens = if (player.isAiming) 0.0038f else 0.0056f
        // Positive dx (drag right) increases yaw -> turns RIGHT; negative dx (drag left) turns LEFT
        cameraYaw = Math3D.normalizeAngleRad(cameraYaw + dx * sens)
        cameraPitch = Math3D.clamp(cameraPitch + dy * sens, -0.35f, 0.92f)
    }

    fun requestJump() { jumpRequested = true }
    fun requestEnterExitCar() { enterExitRequested = true }
    fun requestCycleWeapon() { cycleWeaponRequested = true }
    fun requestToggleLights() { toggleLightsRequested = true }
    fun requestHorn() { hornRequested = true }
    fun requestRespawn() { respawnRequested = true }
    fun requestTeleport(x: Float, z: Float, yaw: Float) { pendingTeleport = Triple(x, z, yaw) }
    fun requestTimePreset(preset: TimePreset) { pendingTimePreset = preset }
    fun requestManualHour(hour: Float) { pendingManualHour = hour }

    fun toggleMute(): Boolean {
        sound.muted = !sound.muted
        return sound.muted
    }

    fun triggerNewYearShow() {
        pendingTimePreset = TimePreset.MIDNIGHT_NY
        santaActive = true
        santaAngle = -PI.toFloat() * 0.5f
        lastNYAnnounced = true
        sound.playCash()
        showToast("YANGI YILINGIZ BILAN! Qorbobo uchmoqda!")
        spawnFireworkBurst(0f, 38f, -4f)
    }

    private fun showToast(msg: String) {
        toastMessage = msg
        toastTimer = 2.6f
    }

    fun enterNearestVenue() {
        if (!started || player.isDead || player.currentCarId != -1) return
        val venue = findNearestVenue(6.5f) ?: return
        activeVenue = venue
        moveInputX = 0f; moveInputY = 0f
        fireHeld = false; aimHeld = false; sprintHeld = false
        sound.playWeaponSwitch()
    }

    fun exitVenue() {
        activeVenue = null
        sound.playWeaponSwitch()
    }

    fun buyFood(item: FoodItem): Boolean {
        if (player.cash < item.price) {
            showToast("Pul yetarli emas!")
            return false
        }
        player.cash -= item.price
        player.hunger = (player.hunger + item.hungerGain).coerceAtMost(100f)
        player.health = (player.health + item.healthGain).coerceAtMost(100f)
        sound.playEat()
        showToast("${item.name} — Qorin to'ydi! +${item.healthGain.toInt()} JON")
        // Some nearby cafe patrons scatter slightly if player is heavily armed/wanted
        if (player.wantedLevel > 0) {
            for (npc in npcs) {
                if (npc.role == NpcRole.CIVILIAN && npc.state == NpcState.WALKING) {
                    val dx = npc.x - player.x
                    val dz = npc.z - player.z
                    if (dx * dx + dz * dz < 22f * 22f) npc.state = NpcState.FLEEING
                }
            }
        }
        return true
    }

    fun selectOutfit(outfit: PlayerOutfit): Boolean {
        val idx = outfit.ordinal
        if (!player.ownedOutfits[idx]) {
            if (player.cash < outfit.price) {
                showToast("Pul yetarli emas!")
                return false
            }
            player.cash -= outfit.price
            player.ownedOutfits[idx] = true
            sound.playCash()
        } else {
            sound.playWeaponSwitch()
        }
        player.outfit = outfit
        showToast("Kiyim: ${outfit.displayName}")
        return true
    }

    fun completePcSession(score: Int) {
        val reward = (score * 8000).coerceIn(10000, 120000)
        player.cash += reward
        if (player.wantedLevel > 0 && score >= 5) {
            player.wantedLevel = (player.wantedLevel - 1).coerceAtLeast(0)
        }
        sound.playCash()
        showToast("GG! +$reward so'm yutdingiz!")
    }

    private fun findNearestVenue(maxDist: Float): VenueSpot? {
        val w = world ?: return null
        var best: VenueSpot? = null
        var bestD = maxDist * maxDist
        for (v in w.venues) {
            val dx = v.x - player.x
            val dz = v.z - player.z
            val dSq = dx * dx + dz * dz
            if (dSq < bestD) {
                bestD = dSq
                best = v
            }
        }
        return best
    }

    private fun spawnInitialEntities(built: BuiltWorld) {
        cars.clear()
        npcs.clear()
        val types = CarType.entries
        val uzbekColors = intArrayOf(
            0xFFF5F7FA.toInt(), // classic white (most popular in Tashkent!)
            0xFFF5F7FA.toInt(),
            0xFFE2E6EC.toInt(), // silver
            0xFF1A1F26.toInt(), // glossy black
            0xFF2B6CB0.toInt(), // bright blue Spark/Cobalt
            0xFFD93829.toInt(), // red
            0xFFEDC22E.toInt(), // yellow Matiz
            0xFF3E4C59.toInt(), // dark slate gray
        )

        var nextCarId = 1
        // 1. Parked iconic Uzbek cars near landmarks & districts
        built.carSpawns.forEachIndexed { idx, (cx, cz, yaw) ->
            val type = when {
                idx % 7 == 0 -> CarType.DAMAS
                idx % 7 == 1 -> CarType.COBALT
                idx % 7 == 2 -> CarType.MALIBU
                idx % 7 == 3 -> CarType.GENTRA
                idx % 7 == 4 -> CarType.NEXIA
                idx % 7 == 5 -> CarType.SPARK
                else -> CarType.MATIZ
            }
            val color = when (type) {
                CarType.DAMAS -> 0xFFF7F5EE.toInt()
                CarType.MATIZ -> if (idx % 2 == 0) 0xFFF0C419.toInt() else 0xFF38BDF8.toInt()
                CarType.MALIBU -> if (idx % 2 == 0) 0xFF14181E.toInt() else 0xFFF5F7FA.toInt()
                else -> uzbekColors[idx % uzbekColors.size]
            }
            cars.add(CarEntity(nextCarId++, type, color, cx, cz, yaw, isAiDriven = false))
        }

        // 2. Ambient AI Uzbek Traffic cruising all around Tashkent avenues (crowded festive city!)
        built.trafficRoutes.forEachIndexed { rIdx, route ->
            val carsOnRoute = 3
            for (k in 0 until carsOnRoute) {
                val wp = (k * route.points.size / carsOnRoute) % route.points.size
                val pt = route.points[wp]
                val nextPt = route.points[(wp + 1) % route.points.size]
                val yaw = Math3D.angleFromDirXZ(nextPt.first - pt.first, nextPt.second - pt.second)
                val type = types[(nextCarId + rIdx) % types.size]
                val color = if (type == CarType.DAMAS) 0xFFF7F5EE.toInt() else uzbekColors[(nextCarId + k) % uzbekColors.size]
                cars.add(
                    CarEntity(
                        id = nextCarId++,
                        type = type,
                        colorHex = color,
                        x = pt.first,
                        z = pt.second,
                        yaw = yaw,
                        routeIndex = rIdx,
                        routeWaypoint = (wp + 1) % route.points.size,
                        isAiDriven = true,
                    ).apply { speed = 13f }
                )
            }
        }

        // 2b. Two authentic Uzbek Militsiya patrol cars cruising central Toshkent!
        cars.add(
            CarEntity(
                id = nextCarId++, type = CarType.COBALT, colorHex = 0xFFF8FAFC.toInt(),
                x = -62f, z = 0f, yaw = -PI.toFloat() * 0.5f,
                routeIndex = 0, routeWaypoint = 1, isAiDriven = true, isPolice = true,
            ).apply { speed = 15f }
        )
        cars.add(
            CarEntity(
                id = nextCarId++, type = CarType.NEXIA, colorHex = 0xFFF8FAFC.toInt(),
                x = 12f, z = -98f, yaw = 0f,
                routeIndex = 1, routeWaypoint = 2, isAiDriven = true, isPolice = true,
            ).apply { speed = 15f }
        )

        // 3. Diverse pedestrians across Tashkent (civilians, brave knife defenders, armed gangsters & police!)
        val shirts = intArrayOf(
            0xFF2563EB.toInt(), 0xFFDC2626.toInt(), 0xFF059669.toInt(),
            0xFFD97706.toInt(), 0xFFE5E7EB.toInt(), 0xFF7C3AED.toInt(), 0xFF0D9488.toInt(),
            0xFFEC4899.toInt(), 0xFF0284C7.toInt(),
        )
        val pants = intArrayOf(0xFF1F2937.toInt(), 0xFF374151.toInt(), 0xFF1E3A5F.toInt(), 0xFF4B5563.toInt())
        val skins = intArrayOf(0xFFE0B490.toInt(), 0xFFD4A27D.toInt(), 0xFFC99570.toInt())
        val hairs = intArrayOf(0xFF181412.toInt(), 0xFF2D2118.toInt(), 0xFF3B2B1E.toInt())

        built.npcSpawns.forEachIndexed { idx, (nx, nz) ->
            val role = when {
                idx % 12 == 0 -> NpcRole.POLICE
                idx % 5 == 0 -> NpcRole.BRAVE_KNIFE
                idx % 7 == 0 -> NpcRole.GANG_RIFLE
                else -> NpcRole.CIVILIAN
            }
            val shirt = when (role) {
                NpcRole.POLICE -> 0xFF1E3A5F.toInt()
                NpcRole.GANG_RIFLE -> 0xFF7F1D1D.toInt()
                NpcRole.BRAVE_KNIFE -> 0xFF9A3412.toInt()
                else -> shirts[idx % shirts.size]
            }
            val pant = if (role == NpcRole.POLICE) 0xFF0F172A.toInt() else pants[idx % pants.size]
            npcs.add(
                NpcEntity(
                    id = idx + 1,
                    x = nx,
                    z = nz,
                    yaw = rng.nextFloat() * 6.28f,
                    shirtHex = shirt,
                    pantsHex = pant,
                    skinHex = skins[idx % skins.size],
                    hairHex = hairs[idx % hairs.size],
                    homeX = nx,
                    homeZ = nz,
                    role = role,
                )
            )
        }
        nextNpcId = npcs.size + 10
    }

    fun update(rawDt: Float) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        simTime += dt

        // Handle pending time-of-day updates
        pendingTimePreset?.let {
            selectedTimePreset = it
            timeOfDay.applyPreset(it)
            pendingTimePreset = null
        }
        pendingManualHour?.let {
            timeOfDay.autoCycle = false
            timeOfDay.hour = it.coerceIn(0f, 23.99f)
            timeOfDay.recompute()
            selectedTimePreset = when {
                it < 8f -> TimePreset.DAWN
                it < 16.5f -> TimePreset.DAY
                it < 20f -> TimePreset.SUNSET
                else -> TimePreset.NIGHT
            }
            pendingManualHour = null
        }

        timeOfDay.update(dt)

        val w = world ?: return

        if (!started) {
            // Cinematic GTA-style orbital sunset showcase around Amir Temur Square & TV Tower
            titleOrbitAngle += dt * 0.14f
            val r = 46f
            camPos[0] = sin(titleOrbitAngle) * r
            camPos[1] = 17.5f + sin(titleOrbitAngle * 1.4f) * 2.5f
            camPos[2] = cos(titleOrbitAngle) * r + 6f
            camTarget[0] = 0f
            camTarget[1] = 10f
            camTarget[2] = -28f
            updateTrafficAndNpcs(w, dt)
            syncUi(dt)
            return
        }

        // One-shot actions
        pendingTeleport?.let { (tx, tz, tyaw) ->
            pendingTeleport = null
            if (player.currentCarId != -1) {
                cars.firstOrNull { it.id == player.currentCarId }?.let { c ->
                    c.x = tx; c.z = tz; c.yaw = tyaw; c.speed = 0f
                }
            }
            player.x = tx; player.z = tz; player.y = 0f; player.yaw = tyaw
            cameraYaw = tyaw
            cameraPitch = 0.20f
            checkDistrictBanner(force = true)
        }

        if (respawnRequested) {
            respawnRequested = false
            respawnPlayer()
        }

        if (cycleWeaponRequested) {
            cycleWeaponRequested = false
            if (player.currentCarId == -1 && !player.isDead) {
                val vals = WeaponType.entries
                player.weapon = vals[(player.weapon.ordinal + 1) % vals.size]
                player.reloadTimer = 0f
                sound.playWeaponSwitch()
            }
        }

        if (toggleLightsRequested) {
            toggleLightsRequested = false
            cars.firstOrNull { it.id == player.currentCarId }?.let { it.lightsOn = !it.lightsOn }
        }

        if (hornRequested) {
            hornRequested = false
            if (player.currentCarId != -1) sound.playHorn()
        }

        if (enterExitRequested) {
            enterExitRequested = false
            if (!player.isDead) toggleEnterExitCar()
        }

        // Decay timers
        if (hitMarkerTimer > 0f) hitMarkerTimer -= dt
        if (toastTimer > 0f) {
            toastTimer -= dt
            if (toastTimer <= 0f) toastMessage = null
        }
        if (cameraShake > 0f) cameraShake = (cameraShake - dt * 3.8f).coerceAtLeast(0f)
        if (player.hitFlashTimer > 0f) player.hitFlashTimer = (player.hitFlashTimer - dt * 2.5f).coerceAtLeast(0f)
        if (player.muzzleFlashTimer > 0f) player.muzzleFlashTimer = (player.muzzleFlashTimer - dt).coerceAtLeast(0f)
        if (player.recoilAmount > 0f) player.recoilAmount = (player.recoilAmount - dt * 5f).coerceAtLeast(0f)
        if (player.wantedDecayTimer > 0f && activeVenue == null && !player.isDead) {
            player.wantedDecayTimer -= dt
            if (player.wantedDecayTimer <= 0f && player.wantedLevel > 0) {
                player.wantedLevel--
                player.wantedDecayTimer = 18f
            }
        }
        if (bannerTimer > 0f) {
            bannerTimer -= dt
            if (bannerTimer <= 0f) bannerDistrict = null
        }

        // Pause hostile combat while browsing Cafe / PC Club / Clothing Shop safely inside
        if (activeVenue != null) {
            updateParticlesAndTracers(dt)
            updateCamera(w, dt)
            syncUi(dt)
            return
        }

        // WASTED countdown & auto-respawn
        if (player.isDead) {
            player.wastedTimer -= dt
            if (player.wastedTimer <= 0f) {
                respawnPlayer()
            }
            updateParticlesAndTracers(dt)
            updateCamera(w, dt)
            syncUi(dt)
            return
        }

        // Hunger drains gently over time; eat at Toshkent cafes to stay strong!
        val drainRate = if (sprintHeld) 0.55f else 0.28f
        player.hunger = (player.hunger - drainRate * dt).coerceAtLeast(0f)
        if (player.hunger < 5f) {
            player.health = (player.health - 1.2f * dt).coerceAtLeast(5f)
        } else if (player.hunger > 65f && player.health < 100f && player.hitFlashTimer <= 0f) {
            player.health = (player.health + 0.8f * dt).coerceAtMost(100f)
        }

        if (player.currentCarId != -1) {
            updatePlayerDriving(w, dt)
        } else {
            updatePlayerOnFoot(w, dt)
        }

        // Police reinforcement & siren rhythm when wanted!
        updatePoliceSystem(dt)

        // New Year festive snowfall & 12:00 / 00:00 Qorbobo flying over Amir Temur Square!
        updateNewYearMagic(dt)

        updateTrafficAndNpcs(w, dt)
        updateParticlesAndTracers(dt)
        updateCamera(w, dt)
        checkDistrictBanner(force = false)
        syncUi(dt)
    }

    private fun updateNewYearMagic(dt: Float) {
        val h = timeOfDay.hour
        val isTwelve = (h >= 23.72f || h < 1.35f) || (h in 11.72f..13.35f)
        if (isTwelve) {
            if (!santaActive) {
                santaActive = true
                santaAngle = 0f
            }
            if (!lastNYAnnounced) {
                lastNYAnnounced = true
                showToast("YANGI YILINGIZ BILAN! Qorbobo Amir Temur ustida!")
            }
        } else {
            lastNYAnnounced = false
            santaActive = false
        }

        if (santaActive) {
            // Smooth majestic elliptical flight right over Amir Temur xiyoboni!
            santaAngle += dt * 0.42f
            val rx = 38f
            val rz = 32f
            val nx = cos(santaAngle) * rx
            val nz = sin(santaAngle) * rz
            val dx = nx - santaX
            val dz = nz - santaZ
            if (dx * dx + dz * dz > 0.0001f) {
                santaYaw = Math3D.angleFromDirXZ(dx, dz)
            }
            santaX = nx
            santaZ = nz
            santaY = 26f + sin(santaAngle * 2f) * 3.8f

            // Golden stardust trail behind Qorbobo's sleigh!
            if (particles.size < 95 && rng.nextFloat() < dt * 16f) {
                particles.add(
                    Particle(
                        santaX + (rng.nextFloat() - 0.5f) * 2.2f,
                        santaY + (rng.nextFloat() - 0.5f) * 1.2f,
                        santaZ + (rng.nextFloat() - 0.5f) * 2.2f,
                        (rng.nextFloat() - 0.5f) * 1.5f,
                        -1.0f + rng.nextFloat() * 0.8f,
                        (rng.nextFloat() - 0.5f) * 1.5f,
                        0.75f + rng.nextFloat() * 0.5f,
                        1.0f, 0.86f, 0.30f,
                        0.85f, 0.85f, gravity = 0.6f, growRate = 0.3f, additive = true,
                    )
                )
            }

            // Festive New Year fireworks ("salyut") bursting high above the square!
            fireworkAccum += dt
            if (fireworkAccum >= 1.55f) {
                fireworkAccum = 0f
                val fx = (rng.nextFloat() - 0.5f) * 58f
                val fy = 32f + rng.nextFloat() * 18f
                val fz = (rng.nextFloat() - 0.5f) * 52f
                spawnFireworkBurst(fx, fy, fz)
            }
        }

        // Gentle falling snowflakes ("qor yog'ishi") around player (ultra-lightweight cap for zero lag!)
        snowAccum += dt
        if (snowAccum >= 0.11f && particles.size < 80) {
            snowAccum = 0f
            particles.add(
                Particle(
                    player.x + (rng.nextFloat() - 0.5f) * 34f,
                    player.y + 11f + rng.nextFloat() * 6f,
                    player.z + (rng.nextFloat() - 0.5f) * 34f,
                    (rng.nextFloat() - 0.5f) * 1.4f,
                    -2.1f - rng.nextFloat() * 1.0f,
                    (rng.nextFloat() - 0.5f) * 1.4f,
                    0.22f + rng.nextFloat() * 0.12f,
                    0.92f, 0.96f, 1.0f,
                    3.8f, 3.8f, gravity = 0f, growRate = 0f, additive = true,
                )
            )
        }
    }

    private fun spawnFireworkBurst(cx: Float, cy: Float, cz: Float) {
        val allowed = 14.coerceAtMost((110 - particles.size).coerceAtLeast(0))
        if (allowed <= 0) return
        val palette = arrayOf(
            floatArrayOf(1.0f, 0.25f, 0.25f),
            floatArrayOf(1.0f, 0.85f, 0.20f),
            floatArrayOf(0.22f, 0.82f, 1.0f),
            floatArrayOf(0.95f, 0.30f, 0.85f),
            floatArrayOf(0.30f, 1.0f, 0.55f),
        )
        val col = palette[rng.nextInt(palette.size)]
        for (i in 0 until allowed) {
            val a = rng.nextFloat() * 6.28f
            val e = (rng.nextFloat() - 0.5f) * 2.4f
            val sp = 6f + rng.nextFloat() * 9f
            particles.add(
                Particle(
                    cx, cy, cz,
                    cos(a) * sp, sin(e) * sp + 2f, sin(a) * sp,
                    0.95f + rng.nextFloat() * 0.55f,
                    col[0], col[1], col[2],
                    1.0f + rng.nextFloat() * 0.55f, 1.55f,
                    gravity = 4.5f, growRate = 0.5f, additive = true,
                )
            )
        }
    }

    private fun triggerWasted() {
        if (player.isDead) return
        player.isDead = true
        player.health = 0f
        player.wastedTimer = 4.2f
        player.isFiring = false
        player.isAiming = false
        activeVenue = null
        fireHeld = false; aimHeld = false
        sound.playWasted()
        cameraShake = 0.7f
    }

    private fun damagePlayer(amount: Float) {
        if (player.isDead || activeVenue != null) return
        var rem = amount
        if (player.armor > 0f) {
            val absorb = min(player.armor, rem * 0.65f)
            player.armor -= absorb
            rem -= absorb
        }
        player.health = (player.health - rem).coerceAtLeast(0f)
        player.hitFlashTimer = 0.85f
        cameraShake = (cameraShake + 0.24f).coerceAtMost(0.55f)
        if (player.health <= 0f) {
            triggerWasted()
        }
    }

    private fun updatePoliceSystem(dt: Float) {
        if (player.wantedLevel <= 0) return

        // Periodic distant police siren blip
        sirenCooldown -= dt
        if (sirenCooldown <= 0f) {
            sirenCooldown = (4.2f - player.wantedLevel * 0.45f).coerceAtLeast(1.8f)
            sound.playSirenBlip()
        }

        // Spawn Militsiya officers if needed (capped tightly for Samsung J5 performance!)
        val targetPolice = (1 + player.wantedLevel).coerceAtMost(5)
        var alivePolice = 0
        for (n in npcs) {
            if (n.role == NpcRole.POLICE && n.state != NpcState.DEAD) {
                val dx = n.x - player.x
                val dz = n.z - player.z
                if (dx * dx + dz * dz < 110f * 110f) alivePolice++
            }
        }
        policeSpawnCooldown -= dt
        if (alivePolice < targetPolice && policeSpawnCooldown <= 0f && npcs.size < 110) {
            policeSpawnCooldown = 4.5f
            val ang = rng.nextFloat() * 6.28f
            val dist = 28f + rng.nextFloat() * 14f
            val sx = Math3D.clamp(player.x + cos(ang) * dist, -BuiltWorld.WORLD_HALF + 20f, BuiltWorld.WORLD_HALF - 20f)
            val sz = Math3D.clamp(player.z + sin(ang) * dist, -BuiltWorld.WORLD_HALF + 20f, BuiltWorld.WORLD_HALF - 20f)
            npcs.add(
                NpcEntity(
                    id = nextNpcId++,
                    x = sx, z = sz, yaw = 0f,
                    shirtHex = 0xFF1E3A5F.toInt(),
                    pantsHex = 0xFF0F172A.toInt(),
                    skinHex = 0xFFD4A27D.toInt(),
                    hairHex = 0xFF181412.toInt(),
                    homeX = sx, homeZ = sz,
                    role = NpcRole.POLICE,
                ).apply { state = NpcState.SHOOTING_RIFLE }
            )
        }
    }

    private fun respawnPlayer() {
        player.isDead = false
        player.wastedTimer = 0f
        player.health = 100f
        player.armor = 100f
        player.hunger = 85f
        player.cash = (player.cash - 15000).coerceAtLeast(25000)
        player.x = 0f
        player.y = 0f
        player.z = 54f
        player.vx = 0f; player.vy = 0f; player.vz = 0f
        player.yaw = 0f
        player.currentCarId = -1
        player.wantedLevel = 0
        player.aimBlend = 0f
        player.holsterDelayTimer = 0f
        activeVenue = null
        // Calm police & hostiles on respawn
        for (n in npcs) {
            if (n.state == NpcState.CHASING_MELEE || n.state == NpcState.SHOOTING_RIFLE || n.state == NpcState.FLEEING) {
                n.state = NpcState.WALKING
            }
        }
        cameraYaw = 0f
        cameraPitch = 0.20f
        bannerDistrict = District.AMIR_TEMUR_SQUARE
        bannerTimer = 3.0f
        showToast("Shifoxonadan chiqdingiz (-15 000 so'm)")
    }

    private fun toggleEnterExitCar() {
        if (player.currentCarId != -1) {
            val car = cars.firstOrNull { it.id == player.currentCarId }
            if (car != null) {
                // Step out on left driver side
                val exitDist = car.type.width * 0.5f + 1.1f
                player.x = car.x - Math3D.rightX(car.yaw) * exitDist
                player.z = car.z - Math3D.rightZ(car.yaw) * exitDist
                player.y = 0f
                player.yaw = car.yaw
                car.speed *= 0.6f
            }
            player.currentCarId = -1
            player.aimBlend = 0f
        } else {
            val nearest = findNearestCar(6.0f) ?: return
            player.currentCarId = nearest.id
            nearest.isAiDriven = false
            cameraYaw = nearest.yaw
            player.isAiming = false
            player.isFiring = false
        }
    }

    private fun findNearestCar(maxDist: Float): CarEntity? {
        var best: CarEntity? = null
        var bestD = maxDist * maxDist
        for (car in cars) {
            val dx = car.x - player.x
            val dz = car.z - player.z
            val dSq = dx * dx + dz * dz
            if (dSq < bestD) {
                bestD = dSq
                best = car
            }
        }
        return best
    }

    private fun updatePlayerOnFoot(w: BuiltWorld, dt: Float) {
        val fwdX = Math3D.forwardX(cameraYaw)
        val fwdZ = Math3D.forwardZ(cameraYaw)
        val rgtX = Math3D.rightX(cameraYaw)
        val rgtZ = Math3D.rightZ(cameraYaw)

        val rawMoveX = moveInputX
        val rawMoveY = moveInputY // +1 forward
        val inputMag = sqrt(rawMoveX * rawMoveX + rawMoveY * rawMoveY).coerceAtMost(1f)

        val wantsAim = aimHeld || fireHeld
        player.isAiming = wantsAim
        if (wantsAim) {
            player.holsterDelayTimer = 2.0f // keeps rifle ready briefly after releasing fire/aim
        } else if (player.holsterDelayTimer > 0f) {
            player.holsterDelayTimer -= dt
        }

        // Smooth transition: 0 = weapon holstered diagonally on BACK, 1 = raised in two-handed aim stance!
        val targetAimBlend = if (wantsAim || player.holsterDelayTimer > 0f) 1f else 0f
        player.aimBlend = Math3D.lerp(player.aimBlend, targetAimBlend, dt * 11f)

        val hungryMul = if (player.hunger < 18f) 0.78f else 1f
        val isSprinting = sprintHeld && !wantsAim && inputMag > 0.25f
        val moveSpeed = when {
            wantsAim -> 4.3f
            isSprinting -> 12.2f * hungryMul
            else -> 6.8f * hungryMul
        }

        val wishX = rgtX * rawMoveX + fwdX * rawMoveY
        val wishZ = rgtZ * rawMoveX + fwdZ * rawMoveY
        val wishLen = sqrt(wishX * wishX + wishZ * wishZ)
        val dirX = if (wishLen > 0.01f) wishX / wishLen else 0f
        val dirZ = if (wishLen > 0.01f) wishZ / wishLen else 0f

        player.vx = dirX * moveSpeed * inputMag
        player.vz = dirZ * moveSpeed * inputMag

        // Rotation: when aiming/shooting face camera direction; when jogging freely face movement direction!
        if (player.aimBlend > 0.3f) {
            player.yaw = Math3D.lerpAngleRad(player.yaw, cameraYaw, dt * 16f)
        } else if (inputMag > 0.1f) {
            val targetYaw = Math3D.angleFromDirXZ(dirX, dirZ)
            player.yaw = Math3D.lerpAngleRad(player.yaw, targetYaw, dt * 12f)
        }

        // Move & collide with world bounds, canal, buildings, and cars
        val nextX = Math3D.clamp(player.x + player.vx * dt, -BuiltWorld.WORLD_HALF, BuiltWorld.WORLD_HALF)
        val nextZ = Math3D.clamp(player.z + player.vz * dt, -BuiltWorld.WORLD_HALF, BuiltWorld.WORLD_HALF)
        val resolved = resolveCircleWorld(w, player.x, player.z, nextX, nextZ, 0.55f)
        player.x = resolved.first
        player.z = resolved.second

        // Push gently out of parked/moving cars
        for (car in cars) {
            val dx = player.x - car.x
            val dz = player.z - car.z
            val minR = car.collisionRadius() + 0.5f
            val dSq = dx * dx + dz * dz
            if (dSq < minR * minR && dSq > 0.0001f) {
                val d = sqrt(dSq)
                player.x = car.x + (dx / d) * minR
                player.z = car.z + (dz / d) * minR
            }
        }

        // Jump & Gravity
        if (jumpRequested) {
            jumpRequested = false
            if (player.isGrounded) {
                player.vy = 8.4f
                player.isGrounded = false
            }
        }
        player.vy -= 22f * dt
        player.y += player.vy * dt
        if (player.y <= 0f) {
            player.y = 0f
            player.vy = 0f
            player.isGrounded = true
        }

        // Walk cycle animation phase
        player.moveSpeedNorm = inputMag * (if (isSprinting) 1.5f else 1.0f)
        if (inputMag > 0.08f && player.isGrounded) {
            player.walkPhase += dt * (if (isSprinting) 13.5f else 9.0f)
        } else {
            player.walkPhase = Math3D.lerp(player.walkPhase, 0f, dt * 6f)
        }

        // Reload logic
        if (player.reloadTimer > 0f) {
            player.reloadTimer -= dt
            if (player.reloadTimer <= 0f) {
                player.setCurrentAmmo(player.weapon.magSize)
            }
        }

        // Firing logic
        if (player.fireCooldown > 0f) player.fireCooldown -= dt
        player.isFiring = fireHeld
        if (fireHeld && player.reloadTimer <= 0f && player.fireCooldown <= 0f) {
            if (player.currentAmmo() <= 0) {
                player.reloadTimer = 1.25f
                sound.playWeaponSwitch()
            } else {
                fireWeapon(w)
            }
        }
    }

    private fun fireWeapon(w: BuiltWorld) {
        val wp = player.weapon
        player.fireCooldown = wp.fireRateSec
        player.setCurrentAmmo((player.currentAmmo() - 1).coerceAtLeast(0))
        if (player.currentAmmo() == 0) {
            player.reloadTimer = 1.25f
        }
        player.recoilAmount = 1.0f
        player.muzzleFlashTimer = 0.065f
        player.holsterDelayTimer = 2.2f
        cameraShake = (cameraShake + wp.recoilKick * 2.5f).coerceAtMost(0.45f)

        // Slight recoil camera kick upward like GTA 5!
        cameraPitch = (cameraPitch - wp.recoilKick * 0.22f).coerceAtLeast(-0.35f)

        when (wp) {
            WeaponType.AK47 -> sound.playAkShot()
            WeaponType.M4 -> sound.playM4Shot()
            WeaponType.PISTOL -> sound.playPistolShot()
        }

        // Compute weapon muzzle position in world space (slightly to right shoulder)
        val rgtX = Math3D.rightX(player.yaw)
        val rgtZ = Math3D.rightZ(player.yaw)
        val fwdX = Math3D.forwardX(player.yaw)
        val fwdZ = Math3D.forwardZ(player.yaw)
        val mx = player.x + rgtX * 0.36f + fwdX * 1.15f
        val my = player.y + 1.48f
        val mz = player.z + rgtZ * 0.36f + fwdZ * 1.15f
        player.muzzleWorldX = mx
        player.muzzleWorldY = my
        player.muzzleWorldZ = mz

        // Raycast from camera forward crosshair with subtle weapon spread
        val cosP = cos(cameraPitch)
        var rdx = sin(cameraYaw) * cosP + (rng.nextFloat() - 0.5f) * wp.spread
        var rdy = -sin(cameraPitch) + (rng.nextFloat() - 0.5f) * wp.spread
        var rdz = -cos(cameraYaw) * cosP + (rng.nextFloat() - 0.5f) * wp.spread
        val rlen = sqrt(rdx * rdx + rdy * rdy + rdz * rdz)
        rdx /= rlen; rdy /= rlen; rdz /= rlen

        val ox = camPos[0]
        val oy = camPos[1]
        val oz = camPos[2]

        var bestDist = wp.range
        var hitKind = 0 // 0=none, 1=world, 2=npc, 3=car
        var hitNpc: NpcEntity? = null
        var hitCar: CarEntity? = null

        // World buildings raycast
        for (box in w.colliders) {
            val t = Math3D.rayIntersectsAabb(ox, oy, oz, rdx, rdy, rdz, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, bestDist)
            if (t < bestDist && t > 1.5f) {
                bestDist = t
                hitKind = 1
            }
        }
        // Ground plane raycast
        if (rdy < -0.01f) {
            val tGnd = -oy / rdy
            if (tGnd in 1.5f..bestDist) {
                bestDist = tGnd
                hitKind = 1
            }
        }
        // NPC raycast
        for (npc in npcs) {
            if (npc.state == NpcState.DEAD) continue
            val t = Math3D.rayIntersectsSphere(ox, oy, oz, rdx, rdy, rdz, npc.x, 1.05f, npc.z, 0.72f, bestDist)
            if (t < bestDist && t > 1.2f) {
                bestDist = t
                hitKind = 2
                hitNpc = npc
            }
        }
        // Car raycast
        for (car in cars) {
            val t = Math3D.rayIntersectsSphere(ox, oy, oz, rdx, rdy, rdz, car.x, 0.95f, car.z, car.collisionRadius() * 0.95f, bestDist)
            if (t < bestDist && t > 1.2f) {
                bestDist = t
                hitKind = 3
                hitCar = car
            }
        }

        val hx = ox + rdx * bestDist
        val hy = oy + rdy * bestDist
        val hz = oz + rdz * bestDist

        // Glowing bullet tracer from muzzle to impact!
        tracers.add(BulletTracer(mx, my, mz, hx, hy, hz))

        // Fiery muzzle flash spark particles ("qurol yaloqlar")
        spawnMuzzleSparks(mx, my, mz, rdx, rdy, rdz)

        // Nearby crowd ALWAYS flees on gunfire — only the person YOU actually shoot may pull a knife or pistol!
        for (npc in npcs) {
            if (npc.state == NpcState.DEAD || npc === hitNpc) continue
            val dSq = (npc.x - player.x) * (npc.x - player.x) + (npc.z - player.z) * (npc.z - player.z)
            if (dSq > 44f * 44f) continue
            if (npc.role == NpcRole.POLICE && player.wantedLevel > 0) {
                npc.state = NpcState.SHOOTING_RIFLE
            } else if (npc.state == NpcState.WALKING) {
                npc.state = NpcState.FLEEING
            }
        }

        when (hitKind) {
            1 -> spawnImpactSparks(hx, hy, hz, 0.95f, 0.85f, 0.65f, 5)
            2 -> hitNpc?.let { npc ->
                npc.health -= wp.damage
                npc.hitFlashTimer = 0.25f
                hitMarkerTimer = 0.16f
                spawnImpactSparks(hx, hy, hz, 0.88f, 0.12f, 0.10f, 8)
                // Only some shot people fight back with KNIFE or PISTOL; civilians run away!
                when (npc.role) {
                    NpcRole.CIVILIAN -> npc.state = NpcState.FLEEING
                    NpcRole.BRAVE_KNIFE -> npc.state = NpcState.CHASING_MELEE
                    NpcRole.GANG_RIFLE, NpcRole.POLICE -> npc.state = NpcState.SHOOTING_RIFLE
                }
                if (npc.health <= 0f) {
                    npc.state = NpcState.DEAD
                    npc.respawnTimer = if (npc.role == NpcRole.POLICE) 45f else 28f
                    player.kills++
                    val reward = if (npc.role == NpcRole.GANG_RIFLE) 35000 else if (npc.role == NpcRole.POLICE) 25000 else 15000
                    player.cash += reward
                    sound.playCash()
                    raiseWanted(if (npc.role == NpcRole.POLICE) 2 else 1)
                }
            }
            3 -> hitCar?.let { car ->
                hitMarkerTimer = 0.16f
                val dx = hx - car.x
                val dz = hz - car.z
                val cosY = cos(-car.yaw)
                val sinY = sin(-car.yaw)
                val lx = dx * cosY - dz * sinY
                val lz = dx * sinY + dz * cosY
                val justExploded = car.applyDamageAtLocal(lx, lz, wp.damage * 0.42f)
                spawnImpactSparks(hx, hy, hz, 1.0f, 0.72f, 0.20f, 9)
                if (car.isPolice) raiseWanted(1)
                if (justExploded) {
                    triggerCarExplosion(car)
                    raiseWanted(2)
                }
            }
        }
    }

    private fun raiseWanted(delta: Int) {
        player.wantedLevel = (player.wantedLevel + delta).coerceAtMost(5)
        player.wantedDecayTimer = 18f
    }

    private fun updatePlayerDriving(w: BuiltWorld, dt: Float) {
        val car = cars.firstOrNull { it.id == player.currentCarId } ?: run {
            player.currentCarId = -1
            return
        }

        val throttle = (if (gasHeld) 1f else 0f) - (if (brakeHeld) 1f else 0f)
        val steerInput = moveInputX // -1 left, +1 right

        // Smooth front-wheel visual steering (+steerInput = steer RIGHT matching yaw convention)
        car.steerAngle = Math3D.lerp(car.steerAngle, steerInput * 0.48f, dt * 10f)

        // Acceleration & braking
        if (!car.exploded) {
            if (throttle > 0f) {
                car.speed += car.type.accel * throttle * dt
            } else if (throttle < 0f) {
                if (car.speed > 2f) {
                    car.speed -= car.type.accel * 1.9f * dt
                } else {
                    car.speed += car.type.accel * 0.65f * throttle * dt
                }
            } else {
                // Natural rolling drag
                car.speed *= (1f - dt * 1.35f).coerceAtLeast(0f)
            }
            if (driftHeld) {
                car.speed *= (1f - dt * 1.9f).coerceAtLeast(0f)
            }
        } else {
            car.speed *= (1f - dt * 2.8f).coerceAtLeast(0f)
        }

        car.speed = Math3D.clamp(car.speed, -14f, car.type.maxSpeed)
        val speedRatio = (abs(car.speed) / 14f).coerceAtMost(1f)
        val turnRate = (if (driftHeld) 2.9f else 2.15f) * speedRatio * (if (car.speed >= 0f) 1f else -1f)
        // +steerInput (right) increases yaw -> turns RIGHT; -steerInput (left) turns LEFT!
        car.yaw = Math3D.normalizeAngleRad(car.yaw + steerInput * turnRate * dt)

        // Subtle body pitch & roll suspension feel
        car.pitchBounce = Math3D.lerp(car.pitchBounce, -throttle * 0.032f, dt * 6f)
        car.rollLean = Math3D.lerp(car.rollLean, steerInput * speedRatio * 0.055f, dt * 7f)

        val dirX = Math3D.forwardX(car.yaw)
        val dirZ = Math3D.forwardZ(car.yaw)
        car.vx = dirX * car.speed
        car.vz = dirZ * car.speed
        car.wheelSpin += (car.speed / car.type.wheelRadius) * dt

        val nx = Math3D.clamp(car.x + car.vx * dt, -BuiltWorld.WORLD_HALF, BuiltWorld.WORLD_HALF)
        val nz = Math3D.clamp(car.z + car.vz * dt, -BuiltWorld.WORLD_HALF, BuiltWorld.WORLD_HALF)

        val prevSpeed = abs(car.speed)
        val resolved = resolveCircleWorld(w, car.x, car.z, nx, nz, car.collisionRadius())
        val hitWall = abs(resolved.first - nx) > 0.04f || abs(resolved.second - nz) > 0.04f
        car.x = resolved.first
        car.z = resolved.second

        if (hitWall && prevSpeed > 4.5f) {
            // REAL-TIME CAR CRUMPLING on crash ("mashinalar pachoq bo'lishi")!
            val dmg = (prevSpeed * 1.45f).coerceAtMost(38f)
            val localX = (rng.nextFloat() - 0.5f) * car.type.width
            val localZ = if (car.speed >= 0f) -car.type.length * 0.48f else car.type.length * 0.48f
            val exp = car.applyDamageAtLocal(localX, localZ, dmg)
            car.speed *= -0.28f
            cameraShake = (cameraShake + prevSpeed * 0.015f).coerceAtMost(0.6f)
            sound.playCrash(prevSpeed / 30f)
            spawnImpactSparks(car.x + dirX * car.type.length * 0.4f, 0.9f, car.z + dirZ * car.type.length * 0.4f, 1f, 0.7f, 0.2f, 12)
            if (exp) {
                triggerCarExplosion(car)
                damagePlayer(38f)
            }
        }

        // Sync player position to driver seat
        player.x = car.x
        player.z = car.z
        player.y = 0f
        player.yaw = car.yaw
    }

    private fun updateTrafficAndNpcs(w: BuiltWorld, dt: Float) {
        // Update cars (AI traffic, smoke/fire when damaged, car-to-car crashes!)
        for (i in cars.indices) {
            val car = cars[i]
            if (car.isAiDriven && !car.exploded) {
                // Militsiya cars actively pursue the player when wantedLevel >= 1!
                if (car.isPolice && player.wantedLevel > 0 && !player.isDead) {
                    val dx = player.x - car.x
                    val dz = player.z - car.z
                    val dist = sqrt(dx * dx + dz * dz)
                    val wantYaw = Math3D.angleFromDirXZ(dx, dz)
                    car.yaw = Math3D.lerpAngleRad(car.yaw, wantYaw, dt * 3.4f)
                    val wantSpeed = if (dist > 14f) 18f + player.wantedLevel * 2.2f else 0f
                    car.speed = Math3D.lerp(car.speed, wantSpeed, dt * 2.6f)
                    car.vx = Math3D.forwardX(car.yaw) * car.speed
                    car.vz = Math3D.forwardZ(car.yaw) * car.speed
                    car.wheelSpin += (car.speed / car.type.wheelRadius) * dt
                    val nx = car.x + car.vx * dt
                    val nz = car.z + car.vz * dt
                    val res = resolveCircleWorld(w, car.x, car.z, nx, nz, car.collisionRadius())
                    car.x = res.first
                    car.z = res.second
                } else if (car.routeIndex >= 0) {
                    val route = w.trafficRoutes[car.routeIndex]
                    val target = route.points[car.routeWaypoint]
                    val dx = target.first - car.x
                    val dz = target.second - car.z
                    val dist = sqrt(dx * dx + dz * dz)
                    if (dist < 10f) {
                        car.routeWaypoint = (car.routeWaypoint + 1) % route.points.size
                    } else {
                        val wantYaw = Math3D.angleFromDirXZ(dx, dz)
                        car.yaw = Math3D.lerpAngleRad(car.yaw, wantYaw, dt * 3.0f)
                        val wantSpeed = 13.5f
                        car.speed = Math3D.lerp(car.speed, wantSpeed, dt * 2.0f)
                        car.vx = Math3D.forwardX(car.yaw) * car.speed
                        car.vz = Math3D.forwardZ(car.yaw) * car.speed
                        car.wheelSpin += (car.speed / car.type.wheelRadius) * dt
                        val nx = car.x + car.vx * dt
                        val nz = car.z + car.vz * dt
                        val res = resolveCircleWorld(w, car.x, car.z, nx, nz, car.collisionRadius())
                        car.x = res.first
                        car.z = res.second
                    }
                }
            } else if (car.id != player.currentCarId) {
                car.speed *= (1f - dt * 2.2f).coerceAtLeast(0f)
                car.x += Math3D.forwardX(car.yaw) * car.speed * dt
                car.z += Math3D.forwardZ(car.yaw) * car.speed * dt
            }

            // Car smoke & engine fire when heavily damaged (tightly capped for zero lag!)
            if (particles.size < 85 && !car.exploded && car.health < 45f && rng.nextFloat() < dt * 7f) {
                val hx = car.x + Math3D.forwardX(car.yaw) * car.type.length * 0.34f
                val hz = car.z + Math3D.forwardZ(car.yaw) * car.type.length * 0.34f
                particles.add(
                    Particle(
                        hx, 1.1f, hz,
                        (rng.nextFloat() - 0.5f) * 1.2f, 2.5f + rng.nextFloat() * 1.5f, (rng.nextFloat() - 0.5f) * 1.2f,
                        0.45f, 0.22f, 0.22f, 0.24f, 0.75f, 0.75f, gravity = -0.8f, growRate = 1.4f, additive = false,
                    )
                )
                if (car.health < 20f) {
                    particles.add(
                        Particle(
                            hx, 1.0f, hz,
                            (rng.nextFloat() - 0.5f) * 0.8f, 3.0f, (rng.nextFloat() - 0.5f) * 0.8f,
                            0.38f, 1.0f, 0.45f, 0.08f, 0.32f, 0.32f, additive = true,
                        )
                    )
                }
            } else if (particles.size < 85 && car.exploded && rng.nextFloat() < dt * 4f) {
                particles.add(
                    Particle(
                        car.x + (rng.nextFloat() - 0.5f) * 1.2f, 1.0f, car.z + (rng.nextFloat() - 0.5f) * 1.2f,
                        0f, 2.6f, 0f,
                        0.65f, 0.14f, 0.14f, 0.15f, 0.9f, 0.9f, gravity = -0.5f, growRate = 1.2f, additive = false,
                    )
                )
            }

            // Car-to-car collisions with fast Manhattan reject (huge CPU boost!)
            for (j in i + 1 until cars.size) {
                val other = cars[j]
                val dx = other.x - car.x
                if (dx > 9f || dx < -9f) continue
                val dz = other.z - car.z
                if (dz > 9f || dz < -9f) continue
                val minD = car.collisionRadius() + other.collisionRadius()
                val dSq = dx * dx + dz * dz
                if (dSq < minD * minD && dSq > 0.001f) {
                    val d = sqrt(dSq)
                    val nx = dx / d; val nz = dz / d
                    val push = (minD - d) * 0.5f
                    car.x -= nx * push; car.z -= nz * push
                    other.x += nx * push; other.z += nz * push

                    val relSpeed = sqrt((car.vx - other.vx) * (car.vx - other.vx) + (car.vz - other.vz) * (car.vz - other.vz))
                    if (relSpeed > 4.2f) {
                        val impactDmg = (relSpeed * 1.1f).coerceAtMost(28f)
                        val e1 = car.applyDamageAtLocal(nx * 0.8f, -nz * 1.2f, impactDmg)
                        val e2 = other.applyDamageAtLocal(-nx * 0.8f, nz * 1.2f, impactDmg)
                        if (car.id == player.currentCarId || other.id == player.currentCarId) {
                            sound.playCrash(relSpeed / 26f)
                            cameraShake = (cameraShake + relSpeed * 0.012f).coerceAtMost(0.55f)
                        }
                        spawnImpactSparks((car.x + other.x) * 0.5f, 0.9f, (car.z + other.z) * 0.5f, 1f, 0.72f, 0.2f, 8)
                        car.speed *= 0.35f
                        other.speed *= 0.35f
                        if (e1) triggerCarExplosion(car)
                        if (e2) triggerCarExplosion(other)
                    }
                }
            }
        }

        // Update NPCs (Civilians, Brave Knife Attackers, Armed Gangsters, and Militsiya Police!)
        for (npc in npcs) {
            if (npc.hitFlashTimer > 0f) npc.hitFlashTimer = (npc.hitFlashTimer - dt * 2.5f).coerceAtLeast(0f)
            if (npc.muzzleFlashTimer > 0f) npc.muzzleFlashTimer = (npc.muzzleFlashTimer - dt).coerceAtLeast(0f)
            if (npc.swingAnim > 0f) npc.swingAnim = (npc.swingAnim - dt * 4f).coerceAtLeast(0f)
            if (npc.attackCooldown > 0f) npc.attackCooldown -= dt

            if (npc.state == NpcState.DEAD) {
                npc.fallProgress = (npc.fallProgress + dt * 3.8f).coerceAtMost(1f)
                npc.respawnTimer -= dt
                if (npc.respawnTimer <= 0f) {
                    npc.x = npc.homeX
                    npc.z = npc.homeZ
                    npc.health = if (npc.role == NpcRole.POLICE) 115f else 90f
                    npc.state = NpcState.WALKING
                    npc.fallProgress = 0f
                }
                continue
            }

            // Car hitting NPC -> knockback + instant ragdoll death!
            for (car in cars) {
                val spd = abs(car.speed)
                if (spd < 4.5f) continue
                val dx = npc.x - car.x
                val dz = npc.z - car.z
                val minD = car.collisionRadius() + 0.6f
                if (dx * dx + dz * dz < minD * minD) {
                    npc.health = 0f
                    npc.state = NpcState.DEAD
                    npc.respawnTimer = 26f
                    spawnImpactSparks(npc.x, 0.9f, npc.z, 0.9f, 0.14f, 0.12f, 9)
                    if (car.id == player.currentCarId) {
                        sound.playCrash(0.55f)
                        cameraShake = (cameraShake + 0.22f).coerceAtMost(0.5f)
                        player.kills++
                        player.cash += 15000
                        raiseWanted(if (npc.role == NpcRole.POLICE) 2 else 1)
                    }
                    break
                }
            }
            if (npc.state == NpcState.DEAD) continue

            // Skip physics & AI for calm NPCs > 88m away (eliminates ~70% of CPU work for zero lag!)
            val pxDx = npc.x - player.x
            val pxDz = npc.z - player.z
            if (npc.state == NpcState.WALKING && npc.role != NpcRole.POLICE &&
                (pxDx > 88f || pxDx < -88f || pxDz > 88f || pxDz < -88f)
            ) {
                continue
            }

            // Police automatically lock onto wanted players!
            if (npc.role == NpcRole.POLICE && player.wantedLevel > 0 && !player.isDead) {
                npc.state = NpcState.SHOOTING_RIFLE
            } else if (npc.role == NpcRole.POLICE && player.wantedLevel == 0 && npc.state == NpcState.SHOOTING_RIFLE) {
                npc.state = NpcState.WALKING
            }

            val toPx = player.x - npc.x
            val toPz = player.z - npc.z
            val distSq = toPx * toPx + toPz * toPz

            npc.wanderTimer -= dt
            var speed = 1.65f
            when (npc.state) {
                NpcState.FLEEING -> {
                    if (distSq > 65f * 65f) {
                        npc.state = NpcState.WALKING
                    }
                    npc.yaw = Math3D.lerpAngleRad(npc.yaw, Math3D.angleFromDirXZ(-toPx, -toPz), dt * 6f)
                    speed = 5.6f
                }
                NpcState.CHASING_MELEE -> {
                    if (player.isDead || distSq > 58f * 58f) {
                        npc.state = NpcState.WALKING
                    } else {
                        npc.yaw = Math3D.lerpAngleRad(npc.yaw, Math3D.angleFromDirXZ(toPx, toPz), dt * 8f)
                        if (distSq > 1.9f * 1.9f) {
                            speed = 5.9f
                        } else {
                            speed = 0f
                            if (npc.attackCooldown <= 0f) {
                                npc.attackCooldown = 0.95f
                                npc.swingAnim = 1.0f
                                damagePlayer(9f)
                                spawnImpactSparks(player.x, player.y + 1.1f, player.z, 0.95f, 0.12f, 0.12f, 5)
                            }
                        }
                    }
                }
                NpcState.SHOOTING_RIFLE -> {
                    if (player.isDead || distSq > 75f * 75f) {
                        if (npc.role != NpcRole.POLICE || player.wantedLevel == 0) npc.state = NpcState.WALKING
                    }
                    npc.yaw = Math3D.lerpAngleRad(npc.yaw, Math3D.angleFromDirXZ(toPx, toPz), dt * 8f)
                    val wantDist = if (npc.role == NpcRole.POLICE) 15f else 18f
                    speed = when {
                        distSq > (wantDist + 5f) * (wantDist + 5f) -> 4.8f
                        distSq < 9f * 9f -> 0f
                        else -> 1.4f
                    }
                    if (!player.isDead && activeVenue == null && distSq < 46f * 46f && npc.attackCooldown <= 0f) {
                        npc.attackCooldown = if (npc.role == NpcRole.POLICE) (1.25f - player.wantedLevel * 0.14f).coerceAtLeast(0.55f) else 1.1f
                        npc.muzzleFlashTimer = 0.08f
                        sound.playPistolShot()
                        val mx = npc.x + Math3D.forwardX(npc.yaw) * 0.8f
                        val mz = npc.z + Math3D.forwardZ(npc.yaw) * 0.8f
                        val accuracy = if (npc.role == NpcRole.POLICE) 0.42f + player.wantedLevel * 0.08f else 0.35f
                        val hit = rng.nextFloat() < accuracy
                        val tx = if (hit) player.x else player.x + (rng.nextFloat() - 0.5f) * 3.5f
                        val tz = if (hit) player.z else player.z + (rng.nextFloat() - 0.5f) * 3.5f
                        tracers.add(BulletTracer(mx, 1.4f, mz, tx, 1.2f, tz))
                        if (hit) {
                            damagePlayer(if (npc.role == NpcRole.POLICE) 7.5f + player.wantedLevel * 1.4f else 6.5f)
                        }
                    }
                }
                else -> {
                    if (npc.wanderTimer <= 0f) {
                        npc.wanderTimer = 2.5f + rng.nextFloat() * 4.0f
                        val dxHome = npc.homeX - npc.x
                        val dzHome = npc.homeZ - npc.z
                        npc.yaw = if (dxHome * dxHome + dzHome * dzHome > 24f * 24f) {
                            Math3D.angleFromDirXZ(dxHome, dzHome)
                        } else {
                            rng.nextFloat() * 6.28f
                        }
                    }
                    speed = 1.65f
                }
            }

            if (speed > 0.05f) {
                val nx = npc.x + Math3D.forwardX(npc.yaw) * speed * dt
                val nz = npc.z + Math3D.forwardZ(npc.yaw) * speed * dt
                val res = resolveCircleWorld(w, npc.x, npc.z, nx, nz, 0.48f)
                npc.x = res.first
                npc.z = res.second
                npc.walkPhase += dt * speed * 3.1f
            }
        }
    }

    private fun triggerCarExplosion(car: CarEntity) {
        sound.playExplosion()
        cameraShake = 0.85f
        for (i in 0 until 28) {
            val ang = rng.nextFloat() * 6.28f
            val spd = 3f + rng.nextFloat() * 14f
            val vy = 4f + rng.nextFloat() * 14f
            particles.add(
                Particle(
                    car.x, 1.0f, car.z,
                    cos(ang) * spd, vy, sin(ang) * spd,
                    0.95f + rng.nextFloat() * 0.9f,
                    1.0f, 0.35f + rng.nextFloat() * 0.45f, 0.08f,
                    0.7f + rng.nextFloat() * 0.55f, 1.2f,
                    gravity = 9.8f, growRate = 1.6f, additive = true,
                )
            )
        }
        // Blast damage nearby NPCs
        for (npc in npcs) {
            if (npc.state != NpcState.DEAD) {
                val dx = npc.x - car.x
                val dz = npc.z - car.z
                if (dx * dx + dz * dz < 14f * 14f) {
                    npc.health = 0f
                    npc.state = NpcState.DEAD
                    npc.respawnTimer = 28f
                }
            }
        }
    }

    private fun spawnMuzzleSparks(x: Float, y: Float, z: Float, dx: Float, dy: Float, dz: Float) {
        if (particles.size > 110) return
        for (i in 0 until 3) {
            particles.add(
                Particle(
                    x, y, z,
                    dx * (8f + rng.nextFloat() * 6f) + (rng.nextFloat() - 0.5f) * 3f,
                    dy * 8f + (rng.nextFloat() - 0.5f) * 3f,
                    dz * (8f + rng.nextFloat() * 6f) + (rng.nextFloat() - 0.5f) * 3f,
                    0.18f + rng.nextFloat() * 0.14f,
                    1.0f, 0.72f, 0.22f,
                    0.08f, 0.08f, additive = true,
                )
            )
        }
    }

    private fun spawnImpactSparks(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, count: Int) {
        val allowed = count.coerceAtMost((115 - particles.size).coerceAtLeast(0))
        for (i in 0 until allowed) {
            particles.add(
                Particle(
                    x, y, z,
                    (rng.nextFloat() - 0.5f) * 9f,
                    2f + rng.nextFloat() * 6f,
                    (rng.nextFloat() - 0.5f) * 9f,
                    0.16f + rng.nextFloat() * 0.14f,
                    r, g, b,
                    0.28f + rng.nextFloat() * 0.22f, 0.5f,
                    gravity = 16f, additive = true,
                )
            )
        }
    }

    private fun updateParticlesAndTracers(dt: Float) {
        var i = particles.size - 1
        while (i >= 0) {
            val p = particles[i]
            p.life -= dt
            if (p.life <= 0f) {
                particles.removeAt(i)
            } else {
                p.vy -= p.gravity * dt
                p.x += p.vx * dt
                p.y = max(0.05f, p.y + p.vy * dt)
                p.z += p.vz * dt
                p.size += p.growRate * dt * 0.5f
            }
            i--
        }
        var t = tracers.size - 1
        while (t >= 0) {
            tracers[t].life -= dt
            if (tracers[t].life <= 0f) tracers.removeAt(t)
            t--
        }
    }

    private fun resolveCircleWorld(
        w: BuiltWorld,
        oldX: Float, oldZ: Float,
        newX: Float, newZ: Float,
        radius: Float,
    ): Pair<Float, Float> {
        var x = newX
        var z = newZ

        // Block walking into Anhor Canal unless on one of the 3 bridges!
        if (!w.isWalkableOverCanal(x, z)) {
            if (w.isWalkableOverCanal(oldX, oldZ)) {
                z = oldZ
            }
        }

        // Resolve AABB collisions smoothly (sliding along walls!)
        for (box in w.colliders) {
            if (box.overlapsCircleXZ(x, z, radius)) {
                if (!box.overlapsCircleXZ(oldX, z, radius)) {
                    x = oldX
                } else if (!box.overlapsCircleXZ(x, oldZ, radius)) {
                    z = oldZ
                } else {
                    x = oldX
                    z = oldZ
                }
            }
        }
        return Pair(x, z)
    }

    private fun updateCamera(w: BuiltWorld, dt: Float) {
        val inCar = player.currentCarId != -1
        val car = if (inCar) cars.firstOrNull { it.id == player.currentCarId } else null

        val wantDist: Float
        val wantShoulder: Float
        val focusY: Float

        if (car != null) {
            val speedRatio = (abs(car.speed) / car.type.maxSpeed).coerceIn(0f, 1f)
            wantDist = 7.4f + speedRatio * 2.8f
            wantShoulder = 0f
            focusY = 2.0f
            // Gently align camera behind moving car when not manually steering camera
            if (abs(car.speed) > 3f) {
                cameraYaw = Math3D.lerpAngleRad(cameraYaw, car.yaw, dt * 3.0f)
            }
        } else {
            wantDist = if (player.isAiming) 3.45f else 5.65f
            wantShoulder = if (player.isAiming) 0.92f else 0.70f
            focusY = player.y + (if (player.isAiming) 1.66f else 1.56f)
        }

        smoothCamDist = Math3D.lerp(smoothCamDist, wantDist, dt * 8f)
        smoothShoulder = Math3D.lerp(smoothShoulder, wantShoulder, dt * 9f)

        val focusX = player.x + Math3D.rightX(cameraYaw) * smoothShoulder
        val focusZ = player.z + Math3D.rightZ(cameraYaw) * smoothShoulder

        val cosP = cos(cameraPitch)
        val backX = -sin(cameraYaw) * cosP
        val backY = sin(cameraPitch)
        val backZ = cos(cameraYaw) * cosP

        var desiredX = focusX + backX * smoothCamDist
        var desiredY = (focusY + backY * smoothCamDist).coerceAtLeast(0.85f)
        var desiredZ = focusZ + backZ * smoothCamDist

        // Clamp camera slightly inside nearby buildings only (skips distant 95% of city!)
        for (box in w.colliders) {
            if (focusX < box.minX - 12f || focusX > box.maxX + 12f ||
                focusZ < box.minZ - 12f || focusZ > box.maxZ + 12f) continue
            val t = Math3D.rayIntersectsAabb(
                focusX, focusY, focusZ,
                backX, backY, backZ,
                box.minX - 0.3f, box.minY, box.minZ - 0.3f,
                box.maxX + 0.3f, box.maxY, box.maxZ + 0.3f,
                smoothCamDist,
            )
            if (t < smoothCamDist) {
                val safe = (t - 0.45f).coerceAtLeast(1.6f)
                desiredX = focusX + backX * safe
                desiredY = (focusY + backY * safe).coerceAtLeast(0.85f)
                desiredZ = focusZ + backZ * safe
            }
        }

        val shakeX = if (cameraShake > 0.01f) (rng.nextFloat() - 0.5f) * cameraShake * 0.45f else 0f
        val shakeY = if (cameraShake > 0.01f) (rng.nextFloat() - 0.5f) * cameraShake * 0.45f else 0f

        camPos[0] = desiredX + shakeX
        camPos[1] = desiredY + shakeY
        camPos[2] = desiredZ

        // Look slightly past focus point for true GTA 5 over-the-shoulder aim line!
        camTarget[0] = focusX + sin(cameraYaw) * cosP * 14f
        camTarget[1] = focusY - sin(cameraPitch) * 14f
        camTarget[2] = focusZ - cos(cameraYaw) * cosP * 14f
    }

    private fun checkDistrictBanner(force: Boolean) {
        val d = BuiltWorld.detectDistrict(player.x, player.z)
        if (d != currentDistrict || force) {
            currentDistrict = d
            bannerDistrict = d
            bannerTimer = 3.2f
        }
    }

    private fun syncUi(dt: Float) {
        uiSyncAccum += dt
        if (uiSyncAccum < 0.10f) return // 10 Hz HUD sync prevents Compose stutter and keeps 60 FPS!
        uiSyncAccum = 0f

        val currentCar = if (player.currentCarId != -1) cars.firstOrNull { it.id == player.currentCarId } else null
        val nearbyCar = if (currentCar == null) findNearestCar(6.0f) else null
        val nearbyVenue = if (currentCar == null && activeVenue == null) findNearestVenue(6.5f) else null

        val dots = ArrayList<MinimapDot>(cars.size + npcs.size)
        for (c in cars) {
            if (c.id != player.currentCarId && abs(c.x - player.x) < 165f && abs(c.z - player.z) < 165f) {
                dots.add(MinimapDot(c.x, c.z, isCar = true, isPolice = c.isPolice))
            }
        }
        for (n in npcs) {
            if (abs(n.x - player.x) < 110f && abs(n.z - player.z) < 110f) {
                val hostile = n.state == NpcState.CHASING_MELEE || n.state == NpcState.SHOOTING_RIFLE
                dots.add(MinimapDot(n.x, n.z, isCar = false, isDead = n.state == NpcState.DEAD, isPolice = n.role == NpcRole.POLICE, isHostile = hostile))
            }
        }

        onUiUpdate?.invoke(
            GameUiState(
                started = started,
                health = player.health,
                armor = player.armor,
                hunger = player.hunger,
                cash = player.cash,
                kills = player.kills,
                outfit = player.outfit,
                ownedOutfits = player.ownedOutfits.toList(),
                isDead = player.isDead,
                wastedTimer = player.wastedTimer,
                inCar = currentCar != null,
                currentCarName = currentCar?.type?.displayName ?: "",
                currentCarHealth = currentCar?.health ?: 100f,
                speedKmh = currentCar?.let { (abs(it.speed) * 3.1f).toInt() } ?: 0,
                lightsOn = currentCar?.lightsOn ?: true,
                nearbyCarName = nearbyCar?.type?.displayName,
                nearbyVenue = nearbyVenue,
                activeVenue = activeVenue,
                toastMessage = toastMessage,
                weapon = player.weapon,
                ammoInMag = player.currentAmmo(),
                isReloading = player.reloadTimer > 0f,
                isAiming = player.isAiming,
                gunOnBack = player.aimBlend < 0.35f && player.weapon.isRifleOnBack,
                wantedLevel = player.wantedLevel,
                playerX = player.x,
                playerZ = player.z,
                playerYaw = player.yaw,
                cameraYaw = cameraYaw,
                district = currentDistrict,
                bannerDistrict = bannerDistrict,
                clockText = timeOfDay.formattedClock(),
                timeHour = timeOfDay.hour,
                autoTimeCycle = timeOfDay.autoCycle,
                selectedTimePreset = selectedTimePreset,
                hitMarkerActive = hitMarkerTimer > 0f,
                reticleSpread = player.recoilAmount * 14f + player.moveSpeedNorm * 5f,
                damageVignette = player.hitFlashTimer,
                muted = sound.muted,
                fps = currentFps,
                santaFlying = santaActive,
                minimapDots = dots,
            )
        )
    }
}
