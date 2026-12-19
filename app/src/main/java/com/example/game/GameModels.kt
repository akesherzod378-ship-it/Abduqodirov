package com.example.game

import com.example.engine.GpuMesh
import com.example.engine.TimePreset
import com.example.world.District
import com.example.world.VenueSpot

enum class PlayerOutfit(
    val displayName: String,
    val jacketHex: Int,
    val pantsHex: Int,
    val price: Int,
) {
    CLASSIC("Klassik qora", 0xFF283747.toInt(), 0xFF1F2B38.toInt(), 0),
    STREET_RED("Street qizil", 0xFFB91C1C.toInt(), 0xFF18181B.toInt(), 35000),
    CHAPAN_UZ("Zarhal chopon", 0xFF1D4ED8.toInt(), 0xFFF59E0B.toInt(), 60000),
    TACTICAL("Harbiy yashil", 0xFF365314.toInt(), 0xFF292524.toInt(), 45000),
    LUXURY_WHITE("Oq kostyum", 0xFFF1F5F9.toInt(), 0xFF334155.toInt(), 85000),
    CYBER_TEAL("Neon sport", 0xFF0891B2.toInt(), 0xFF0F172A.toInt(), 50000),
}

data class FoodItem(
    val id: String,
    val name: String,
    val price: Int,
    val hungerGain: Float,
    val healthGain: Float,
)

val UZBEK_CAFE_MENU = listOf(
    FoodItem("osh", "Toshkent Osh (Palov)", 32000, 55f, 35f),
    FoodItem("somsa", "Tandir Somsa (2 ta)", 18000, 32f, 18f),
    FoodItem("shashlik", "Jaz Shashlik (2 six)", 42000, 62f, 48f),
    FoodItem("lagmon", "Uyg'ur Lag'mon", 30000, 48f, 30f),
    FoodItem("choy", "Issiq Non va Ko'k choy", 10000, 22f, 14f),
)

enum class WeaponType(
    val displayName: String,
    val damage: Float,
    val fireRateSec: Float,
    val range: Float,
    val magSize: Int,
    val isRifleOnBack: Boolean,
    val spread: Float,
    val recoilKick: Float,
) {
    AK47("AK-47", 36f, 0.115f, 115f, 30, true, 0.018f, 0.045f),
    M4("M4 KARBIN", 30f, 0.088f, 130f, 32, true, 0.011f, 0.032f),
    PISTOL("PISTOLET", 26f, 0.24f, 70f, 15, false, 0.015f, 0.025f),
}

enum class CarType(
    val displayName: String,
    val length: Float,
    val width: Float,
    val bodyHeight: Float,
    val cabinHeight: Float,
    val wheelRadius: Float,
    val maxSpeed: Float,
    val accel: Float,
    val defaultHex: Int,
    val isVan: Boolean = false,
    val isHatch: Boolean = false,
) {
    COBALT("COBALT", 4.55f, 1.88f, 0.72f, 0.64f, 0.36f, 44f, 24f, 0xFFF2F4F7.toInt()),
    NEXIA("NEXIA 3", 4.35f, 1.82f, 0.68f, 0.62f, 0.35f, 40f, 22f, 0xFFD6DCE2.toInt()),
    GENTRA("GENTRA", 4.58f, 1.86f, 0.68f, 0.60f, 0.36f, 46f, 25f, 0xFF1C2026.toInt()),
    MALIBU("MALIBU", 4.92f, 1.98f, 0.66f, 0.56f, 0.38f, 54f, 30f, 0xFF161A20.toInt()),
    DAMAS("DAMAS", 3.55f, 1.62f, 0.88f, 0.96f, 0.32f, 32f, 17f, 0xFFF7F5EE.toInt(), isVan = true),
    SPARK("SPARK", 3.68f, 1.72f, 0.66f, 0.62f, 0.32f, 38f, 23f, 0xFF2B7CE9.toInt(), isHatch = true),
    MATIZ("MATIZ", 3.48f, 1.64f, 0.62f, 0.62f, 0.30f, 35f, 21f, 0xFFF0C419.toInt(), isHatch = true),
}

class CarEntity(
    val id: Int,
    val type: CarType,
    var colorHex: Int,
    var x: Float,
    var z: Float,
    var yaw: Float,
    val routeIndex: Int = -1,
    var routeWaypoint: Int = 0,
    var isAiDriven: Boolean = false,
    var isPolice: Boolean = false,
) {
    var speed: Float = 0f
    var steerAngle: Float = 0f
    var wheelSpin: Float = 0f
    var health: Float = 100f
    var exploded: Boolean = false
    var explodeTimer: Float = 0f
    var lightsOn: Boolean = true
    var pitchBounce: Float = 0f
    var rollLean: Float = 0f
    var vx: Float = 0f
    var vz: Float = 0f

    // 6-zone real-time physical crumpling deformation (0f = pristine, 1f = heavily crumpled!)
    var dentFL: Float = 0f
    var dentFR: Float = 0f
    var dentRL: Float = 0f
    var dentRR: Float = 0f
    var dentHood: Float = 0f
    var dentRoof: Float = 0f
    var deformDirty: Boolean = true

    // GPU dynamic body mesh owned by renderer thread
    var bodyMesh: GpuMesh? = null
    var baseVertices: FloatArray? = null
    var workVertices: FloatArray? = null

    fun applyDamageAtLocal(localX: Float, localZ: Float, amount: Float): Boolean {
        if (exploded) return false
        health = (health - amount).coerceAtLeast(0f)
        val dentAdd = (amount / 55f).coerceIn(0.05f, 0.55f)
        val isFront = localZ < 0f
        val isLeft = localX < 0f
        if (isFront) {
            if (isLeft) dentFL = (dentFL + dentAdd).coerceAtMost(1f)
            else dentFR = (dentFR + dentAdd).coerceAtMost(1f)
            dentHood = (dentHood + dentAdd * 0.7f).coerceAtMost(1f)
        } else {
            if (isLeft) dentRL = (dentRL + dentAdd).coerceAtMost(1f)
            else dentRR = (dentRR + dentAdd).coerceAtMost(1f)
            if (kotlin.math.abs(localZ) < type.length * 0.35f) {
                dentRoof = (dentRoof + dentAdd * 0.35f).coerceAtMost(1f)
            }
        }
        deformDirty = true
        if (health <= 0f) {
            exploded = true
            explodeTimer = 0.01f
            dentFL = (dentFL + 0.45f).coerceAtMost(1f)
            dentFR = (dentFR + 0.45f).coerceAtMost(1f)
            dentRL = (dentRL + 0.45f).coerceAtMost(1f)
            dentRR = (dentRR + 0.45f).coerceAtMost(1f)
            dentHood = 1f
            dentRoof = (dentRoof + 0.55f).coerceAtMost(1f)
            deformDirty = true
            return true
        }
        return false
    }

    fun collisionRadius(): Float = type.length * 0.44f
}

enum class NpcRole {
    CIVILIAN,
    BRAVE_KNIFE,
    GANG_RIFLE,
    POLICE,
}

enum class NpcState {
    WALKING,
    FLEEING,
    CHASING_MELEE,
    SHOOTING_RIFLE,
    DEAD,
}

class NpcEntity(
    val id: Int,
    var x: Float,
    var z: Float,
    var yaw: Float,
    val shirtHex: Int,
    val pantsHex: Int,
    val skinHex: Int,
    val hairHex: Int,
    val homeX: Float,
    val homeZ: Float,
    var role: NpcRole = NpcRole.CIVILIAN,
) {
    var vx: Float = 0f
    var vz: Float = 0f
    var health: Float = if (role == NpcRole.POLICE) 115f else 90f
    var state: NpcState = NpcState.WALKING
    var walkPhase: Float = (id * 1.37f) % 6.28f
    var wanderTimer: Float = (id % 5) * 0.7f
    var fallProgress: Float = 0f // 0 standing -> 1 lying flat dead
    var fallSide: Float = if (id % 2 == 0) 1f else -1f
    var hitFlashTimer: Float = 0f
    var respawnTimer: Float = 0f
    var attackCooldown: Float = 0.8f
    var muzzleFlashTimer: Float = 0f
    var swingAnim: Float = 0f
}

class PlayerEntity {
    var x: Float = 0f
    var y: Float = 0f
    var z: Float = 54f
    var vx: Float = 0f
    var vy: Float = 0f
    var vz: Float = 0f
    var yaw: Float = 0f
    var walkPhase: Float = 0f
    var moveSpeedNorm: Float = 0f
    var isGrounded: Boolean = true
    var health: Float = 100f
    var armor: Float = 100f
    var hunger: Float = 92f // 0 = starving, 100 = full!
    var cash: Int = 250000 // Uzbek so'm
    var outfit: PlayerOutfit = PlayerOutfit.CLASSIC
    val ownedOutfits = BooleanArray(PlayerOutfit.entries.size) { it == 0 }
    var weapon: WeaponType = WeaponType.AK47
    val magAmmo = IntArray(WeaponType.entries.size) { WeaponType.entries[it].magSize }
    var isAiming: Boolean = false
    var isFiring: Boolean = false
    var aimBlend: Float = 0f // 0 = rifle holstered diagonally on back, 1 = raised in hands aiming!
    var holsterDelayTimer: Float = 0f
    var fireCooldown: Float = 0f
    var reloadTimer: Float = 0f
    var recoilAmount: Float = 0f
    var muzzleFlashTimer: Float = 0f
    var muzzleWorldX: Float = 0f
    var muzzleWorldY: Float = 1.4f
    var muzzleWorldZ: Float = 54f
    var currentCarId: Int = -1
    var wantedLevel: Int = 0
    var wantedDecayTimer: Float = 0f
    var isDead: Boolean = false
    var wastedTimer: Float = 0f
    var hitFlashTimer: Float = 0f
    var kills: Int = 0

    fun currentAmmo(): Int = magAmmo[weapon.ordinal]
    fun setCurrentAmmo(v: Int) { magAmmo[weapon.ordinal] = v }
}

class Particle(
    var x: Float, var y: Float, var z: Float,
    var vx: Float, var vy: Float, var vz: Float,
    var size: Float,
    var r: Float, var g: Float, var b: Float,
    var life: Float,
    var maxLife: Float,
    var gravity: Float = 0f,
    var growRate: Float = 0.8f,
    var additive: Boolean = true,
)

class BulletTracer(
    var x0: Float, var y0: Float, var z0: Float,
    var x1: Float, var y1: Float, var z1: Float,
    var life: Float = 0.085f,
    var maxLife: Float = 0.085f,
)

data class MinimapDot(
    val x: Float,
    val z: Float,
    val isCar: Boolean,
    val isDead: Boolean = false,
    val isPolice: Boolean = false,
    val isHostile: Boolean = false,
)

data class GameUiState(
    val started: Boolean = false,
    val health: Float = 100f,
    val armor: Float = 100f,
    val hunger: Float = 92f,
    val cash: Int = 250000,
    val kills: Int = 0,
    val outfit: PlayerOutfit = PlayerOutfit.CLASSIC,
    val ownedOutfits: List<Boolean> = List(PlayerOutfit.entries.size) { it == 0 },
    val isDead: Boolean = false,
    val wastedTimer: Float = 0f,
    val inCar: Boolean = false,
    val currentCarName: String = "",
    val currentCarHealth: Float = 100f,
    val speedKmh: Int = 0,
    val lightsOn: Boolean = true,
    val nearbyCarName: String? = null,
    val nearbyVenue: VenueSpot? = null,
    val activeVenue: VenueSpot? = null,
    val toastMessage: String? = null,
    val weapon: WeaponType = WeaponType.AK47,
    val ammoInMag: Int = 30,
    val isReloading: Boolean = false,
    val isAiming: Boolean = false,
    val gunOnBack: Boolean = true,
    val wantedLevel: Int = 0,
    val playerX: Float = 0f,
    val playerZ: Float = 54f,
    val playerYaw: Float = 0f,
    val cameraYaw: Float = 0f,
    val district: District = District.AMIR_TEMUR_SQUARE,
    val bannerDistrict: District? = null,
    val clockText: String = "17:51",
    val timeHour: Float = 17.85f,
    val autoTimeCycle: Boolean = true,
    val selectedTimePreset: TimePreset = TimePreset.AUTO,
    val hitMarkerActive: Boolean = false,
    val reticleSpread: Float = 0f,
    val damageVignette: Float = 0f,
    val muted: Boolean = false,
    val fps: Int = 60,
    val santaFlying: Boolean = false,
    val minimapDots: List<MinimapDot> = emptyList(),
)
