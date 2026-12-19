package com.example.game

import com.example.engine.GpuMesh
import com.example.engine.MeshBuilder

/**
 * Articulated 3D character meshes & weapons (AK-47, M4, Pistol).
 * The AK-47 / M4 rifles are visibly slung diagonally on the character's BACK when not aiming/firing,
 * and smoothly brought forward into two-handed firing stance when aiming/shooting!
 */
class CharacterMeshes {
    val head: GpuMesh
    val torso: GpuMesh
    val arm: GpuMesh
    val leg: GpuMesh
    val ak47: GpuMesh
    val m4: GpuMesh
    val pistol: GpuMesh
    val knife: GpuMesh
    val policeCap: GpuMesh
    val santaHat: GpuMesh
    val santaSleigh: GpuMesh

    init {
        head = MeshBuilder(200).apply {
            // Rounded skin head + dark hair cap + sunglasses band (GTA protagonist look!)
            box(0f, 0.14f, 0f, 0.28f, 0.30f, 0.28f, 0xFFE0B490.toInt())
            box(0f, 0.26f, 0.01f, 0.30f, 0.11f, 0.31f, 0xFF1E1B18.toInt())
            box(0f, 0.20f, 0.14f, 0.28f, 0.12f, 0.05f, 0xFF1E1B18.toInt())
            // Shades on face (-Z is forward!)
            box(0f, 0.17f, -0.145f, 0.25f, 0.07f, 0.03f, 0xFF12151C.toInt())
        }.build().also { it.uploadToGpu() }

        torso = MeshBuilder(200).apply {
            // Stylish fitted jacket torso (neutral white/tintable via uniform tint!)
            box(0f, 0f, 0f, 0.48f, 0.64f, 0.28f, 0xFFFFFFFF.toInt())
            // Collar & zipper accent
            box(0f, 0.26f, -0.145f, 0.22f, 0.12f, 0.04f, 0xFF20252C.toInt())
            box(0f, -0.02f, -0.148f, 0.04f, 0.56f, 0.03f, 0xFF1B1F24.toInt())
            // Waist belt
            box(0f, -0.30f, 0f, 0.50f, 0.08f, 0.30f, 0xFF1A1614.toInt())
        }.build().also { it.uploadToGpu() }

        arm = MeshBuilder(120).apply {
            // Pivot at shoulder (0,0,0), extends downward to -0.60
            box(0f, -0.18f, 0f, 0.16f, 0.36f, 0.16f, 0xFFFFFFFF.toInt()) // sleeve
            box(0f, -0.46f, 0f, 0.13f, 0.24f, 0.13f, 0xFFE0B490.toInt()) // forearm/hand
        }.build().also { it.uploadToGpu() }

        leg = MeshBuilder(120).apply {
            // Pivot at hip (0,0,0), extends downward to -0.82
            box(0f, -0.35f, 0f, 0.19f, 0.66f, 0.19f, 0xFFFFFFFF.toInt()) // trousers
            box(0f, -0.74f, -0.05f, 0.20f, 0.15f, 0.29f, 0xFF1E1E22.toInt()) // sneaker/boot
        }.build().also { it.uploadToGpu() }

        // AK-47 rifle: grip at origin, barrel points along -Z!
        ak47 = MeshBuilder(240).apply {
            val metal = 0xFF262A30.toInt()
            val wood = 0xFF8C4E24.toInt()
            // Receiver body
            box(0f, 0.02f, -0.08f, 0.065f, 0.10f, 0.34f, metal)
            // Wooden buttstock (+Z)
            box(0f, 0.00f, 0.23f, 0.055f, 0.095f, 0.28f, wood)
            // Wooden handguard (-Z)
            box(0f, 0.015f, -0.33f, 0.060f, 0.075f, 0.22f, wood)
            // Long steel barrel & gas tube
            box(0f, 0.03f, -0.58f, 0.028f, 0.028f, 0.34f, metal)
            box(0f, 0.06f, -0.44f, 0.026f, 0.026f, 0.20f, metal)
            // Front sight post
            box(0f, 0.065f, -0.71f, 0.018f, 0.065f, 0.022f, metal)
            // Iconic curved banana magazine
            box(0f, -0.11f, -0.14f, 0.042f, 0.19f, 0.075f, 0xFF7B3E1C.toInt())
            // Pistol grip
            box(0f, -0.07f, 0.05f, 0.042f, 0.12f, 0.055f, wood)
        }.build().also { it.uploadToGpu() }

        // M4 Tactical Carbine: sleek matte black rail rifle, barrel along -Z
        m4 = MeshBuilder(240).apply {
            val black = 0xFF1A1D22.toInt()
            val gunmetal = 0xFF3E4652.toInt()
            // Receiver & top rail
            box(0f, 0.02f, -0.06f, 0.065f, 0.10f, 0.32f, black)
            box(0f, 0.085f, -0.06f, 0.045f, 0.045f, 0.14f, gunmetal) // holo optic sight
            // Tactical collapsible stock
            box(0f, 0.015f, 0.23f, 0.050f, 0.10f, 0.24f, gunmetal)
            // Railed barrel shroud
            box(0f, 0.022f, -0.32f, 0.058f, 0.072f, 0.24f, gunmetal)
            // Barrel & suppressor
            box(0f, 0.024f, -0.56f, 0.032f, 0.032f, 0.28f, black)
            // Straight mag & grip
            box(0f, -0.10f, -0.12f, 0.040f, 0.18f, 0.068f, gunmetal)
            box(0f, -0.07f, 0.04f, 0.040f, 0.12f, 0.052f, black)
        }.build().also { it.uploadToGpu() }

        // Compact Pistol
        pistol = MeshBuilder(120).apply {
            val slide = 0xFF363D47.toInt()
            val grip = 0xFF181A1F.toInt()
            box(0f, 0.035f, -0.10f, 0.042f, 0.055f, 0.24f, slide)
            box(0f, -0.045f, -0.01f, 0.038f, 0.12f, 0.052f, grip)
        }.build().also { it.uploadToGpu() }

        // Combat knife ("pichoq") for angry/brave NPCs
        knife = MeshBuilder(72).apply {
            box(0f, 0f, -0.04f, 0.032f, 0.038f, 0.14f, 0xFF3B2F2F.toInt()) // dark handle
            box(0f, 0f, -0.24f, 0.014f, 0.044f, 0.28f, 0xFFE2E8F0.toInt(), emissive = 0.25f) // gleaming blade
        }.build().also { it.uploadToGpu() }

        // Militsiya peaked uniform cap with badge
        policeCap = MeshBuilder(84).apply {
            box(0f, 0.30f, 0f, 0.33f, 0.09f, 0.33f, 0xFF1E3A5F.toInt())
            box(0f, 0.25f, -0.17f, 0.28f, 0.03f, 0.12f, 0xFF0F172A.toInt()) // visor brim
            box(0f, 0.31f, -0.17f, 0.07f, 0.055f, 0.02f, 0xFFFACC15.toInt(), emissive = 0.4f) // gold badge
        }.build().also { it.uploadToGpu() }

        // Festive red-and-white Santa Hat ("qorbobo shapkasi") worn by everyone!
        santaHat = MeshBuilder(96).apply {
            val white = 0xFFF8FAFC.toInt()
            val red = 0xFFDC2626.toInt()
            box(0f, 0.30f, 0f, 0.33f, 0.075f, 0.33f, white) // fluffy white fur brim
            frustum(0f, 0.33f, 0.01f, 0.155f, 0.045f, 0.28f, 6, red) // bright red pointed cone
            box(0f, 0.62f, 0.06f, 0.095f, 0.095f, 0.095f, white, emissive = 0.2f) // white pom-pom
        }.build().also { it.uploadToGpu() }

        // Magical flying Qorbobo (Santa) + Red/Gold Sleigh + Gift Sack + 2 Reindeer (facing -Z!)
        santaSleigh = MeshBuilder(420).apply {
            val red = 0xFFDC2626.toInt()
            val gold = 0xFFFACC15.toInt()
            val wood = 0xFF78350F.toInt()
            val white = 0xFFF8FAFC.toInt()
            val brown = 0xFF92400E.toInt()
            // Curved golden sleigh runners
            box(-0.9f, -0.45f, 0f, 0.16f, 0.14f, 4.2f, gold, emissive = 0.65f)
            box(0.9f, -0.45f, 0f, 0.16f, 0.14f, 4.2f, gold, emissive = 0.65f)
            // Sleigh body (bright red & gold trim!)
            box(0f, 0.2f, 0.2f, 1.9f, 0.95f, 3.0f, red, emissive = 0.35f)
            box(0f, 0.72f, 1.45f, 1.95f, 0.6f, 0.5f, gold, emissive = 0.5f)
            box(0f, 0.48f, -1.25f, 1.95f, 0.45f, 0.35f, gold, emissive = 0.5f)
            // Big gift sack in the back
            dome(0f, 0.95f, 0.95f, 0.75f, 0.65f, 0.75f, 3, 6, 0xFF16A34A.toInt(), emissive = 0.25f)
            box(-0.45f, 0.95f, 0.45f, 0.45f, 0.45f, 0.45f, 0xFF3B82F6.toInt(), emissive = 0.3f)
            box(0.45f, 0.95f, 0.45f, 0.45f, 0.45f, 0.45f, 0xFFF59E0B.toInt(), emissive = 0.3f)
            // Qorbobo himself sitting inside waving!
            box(0f, 1.15f, -0.25f, 0.9f, 1.0f, 0.7f, red, emissive = 0.3f)
            box(0f, 1.85f, -0.25f, 0.52f, 0.52f, 0.52f, 0xFFFED7AA.toInt())
            box(0f, 1.65f, -0.52f, 0.48f, 0.42f, 0.18f, white, emissive = 0.3f) // fluffy white beard
            box(0f, 2.15f, -0.25f, 0.56f, 0.15f, 0.56f, white)
            frustum(0f, 2.22f, -0.22f, 0.26f, 0.06f, 0.45f, 6, red)
            // Harness reins leading forward to reindeer
            beam(-0.6f, 0.35f, -1.2f, -0.95f, 0.45f, -3.5f, 0.10f, gold)
            beam(0.6f, 0.35f, -1.2f, 0.95f, 0.45f, -3.5f, 0.10f, gold)
            // 2 Flying Reindeer (Bug'ular)
            for (side in listOf(-1.05f, 1.05f)) {
                val rz = -4.2f
                box(side, 0.55f, rz, 0.65f, 0.72f, 1.65f, brown)
                box(side, 1.05f, rz - 0.85f, 0.42f, 0.62f, 0.45f, brown) // neck/head
                box(side, 1.32f, rz - 1.12f, 0.20f, 0.20f, 0.20f, 0xFFEF4444.toInt(), emissive = 1.0f) // Rudolph glowing nose!
                // Antlers
                beam(side - 0.12f, 1.38f, rz - 0.75f, side - 0.45f, 1.92f, rz - 0.65f, 0.08f, wood)
                beam(side + 0.12f, 1.38f, rz - 0.75f, side + 0.45f, 1.92f, rz - 0.65f, 0.08f, wood)
                // Extended flying legs
                box(side - 0.22f, 0.12f, rz - 0.85f, 0.18f, 0.18f, 0.85f, brown)
                box(side + 0.22f, 0.12f, rz - 0.85f, 0.18f, 0.18f, 0.85f, brown)
                box(side - 0.22f, 0.12f, rz + 0.85f, 0.18f, 0.18f, 0.85f, brown)
                box(side + 0.22f, 0.12f, rz + 0.85f, 0.18f, 0.18f, 0.85f, brown)
            }
        }.build().also { it.uploadToGpu() }
    }

    fun weaponMesh(type: WeaponType): GpuMesh = when (type) {
        WeaponType.AK47 -> ak47
        WeaponType.M4 -> m4
        WeaponType.PISTOL -> pistol
    }

    fun release() {
        head.release()
        torso.release()
        arm.release()
        leg.release()
        ak47.release()
        m4.release()
        pistol.release()
        knife.release()
        policeCap.release()
        santaHat.release()
        santaSleigh.release()
    }
}
