package com.example.world

import com.example.engine.MeshBuilder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedurally constructs a massive, detailed Tashkent open world:
 * - Amir Temur xiyoboni & bronze equestrian Amir Temur statue
 * - Hotel Uzbekistan inspired curved modernist landmark
 * - O'zbekiston teleminorasi (Tashkent TV Tower) with tripod legs, observation deck, and red beacons
 * - Anhor Canal with bridges
 * - Chorsu turquoise ribbed dome bazaar
 * - Domlar (high-rise Soviet/modern apartment blocks with glowing night windows)
 * - Villalar (luxury gated villas with swimming pools & pitched roofs)
 * - Dachalar (countryside cottages, orchards, gravel lanes)
 * - Distant Chimgan mountain range surrounding the horizon
 */
object TashkentWorldBuilder {

    fun build(): BuiltWorld = buildCpuData().uploadToGpu()

    fun buildCpuData(): WorldCpuData {
        val mesh = MeshBuilder(16500)
        val water = MeshBuilder(384)
        val beacon = MeshBuilder(128)
        val colliders = ArrayList<Aabb>(320)
        val roads = ArrayList<MapRoadLine>(40)
        val footprints = ArrayList<MapBuildingFootprint>(240)
        val npcSpawns = ArrayList<Pair<Float, Float>>(110)
        val carSpawns = ArrayList<Triple<Float, Float, Float>>(64)
        val rng = Random(42)

        // 1. Massive terrain ground (warm Central Asian grass & urban earth)
        buildTerrain(mesh, water)

        // 2. Road network: Grand avenues + ring roads + roundabout + canal bridges
        buildRoadNetwork(mesh, roads)

        // 3. Amir Temur xiyoboni + Bronze Equestrian Statue + Fountains + Lamps
        buildAmirTemurSquare(mesh, water, colliders, npcSpawns)

        // 4. Hotel Uzbekistan landmark overlooking the East side of Amir Temur Square
        buildHotelUzbekistan(mesh, colliders, footprints)

        // 5. O'zbekiston Teleminorasi (Tashkent TV Tower) to the North
        buildTvTower(mesh, beacon, colliders, footprints, npcSpawns)

        // 6. Chorsu-inspired Blue Dome Bazaar to the Northwest
        buildChorsuBazaar(mesh, colliders, footprints, npcSpawns)

        // 7. Domlar Massivi (High-rise apartment blocks) to the West
        buildDomlarDistrict(mesh, colliders, footprints, npcSpawns, carSpawns, rng)

        // 8. Villalar Kvartali (Luxury gated villas with pools) to the South
        buildVillalarDistrict(mesh, water, colliders, footprints, npcSpawns, carSpawns, rng)

        // 9. Dachalar Hududi (Countryside cottages & orchards) to the East
        buildDachalarDistrict(mesh, colliders, footprints, npcSpawns, carSpawns, rng)

        // 10. Additional downtown Tashkent mid-rise commercial buildings filling quadrants
        buildDowntownBlocks(mesh, colliders, footprints, npcSpawns, rng)

        // 10b. Interactive Cafes (Oshxona/Choyxona), Kompyuterxona, and Kiyim Do'koni
        val venues = buildInteractiveVenues(mesh, colliders, footprints, npcSpawns)

        // 10c. Extra Tashkent houses, high-rise domlar & cottages (uylar soni ko'p!)
        buildExtraHouses(mesh, colliders, footprints, npcSpawns, carSpawns, rng)

        // 10d. YANGI YIL: Giant Amir Temur Archa + dozens of decorated pine trees & snow!
        buildNewYearDecorations(mesh, colliders, npcSpawns)

        // 11. Distant Chimgan / Tian Shan mountains framing the horizon
        buildChimganMountains(mesh)

        // 12. Extra roadside car spawns (Uzbek traffic fleet parked nicely near landmarks)
        carSpawns += listOf(
            Triple(34f, 18f, 0.45f),
            Triple(-35f, 16f, -0.5f),
            Triple(33f, -20f, 2.5f),
            Triple(-32f, -21f, -2.5f),
            Triple(10f, 68f, 0f),
            Triple(-10f, 92f, PI.toFloat()),
            Triple(60f, 4f, -PI.toFloat() * 0.5f),
            Triple(-65f, -4f, PI.toFloat() * 0.5f),
            Triple(10f, -88f, 0f),
            Triple(-10f, -218f, PI.toFloat()),
            Triple(22f, -230f, -0.7f),
            Triple(-155f, -72f, 0f),
            // Extra festive parked Uzbek cars across the city!
            Triple(12f, 118f, 0f),
            Triple(-12f, 128f, PI.toFloat()),
            Triple(48f, 66f, 0.3f),
            Triple(-48f, 68f, -0.3f),
            Triple(82f, 14f, -PI.toFloat() * 0.5f),
            Triple(-82f, -14f, PI.toFloat() * 0.5f),
            Triple(122f, 12f, -PI.toFloat() * 0.5f),
            Triple(-122f, -12f, PI.toFloat() * 0.5f),
            Triple(165f, 40f, 0f),
            Triple(-165f, 40f, PI.toFloat()),
            Triple(165f, -65f, 0f),
            Triple(-165f, -110f, PI.toFloat()),
            Triple(32f, -125f, -PI.toFloat() * 0.5f),
            Triple(-32f, -125f, PI.toFloat() * 0.5f),
        )

        // 13. AI Traffic routes forming smooth loops across the boulevards
        val trafficRoutes = listOf(
            // Inner Ring Road CW
            TrafficRoute(listOf(
                Pair(-146f, -135f), Pair(146f, -135f), Pair(146f, 135f), Pair(-146f, 135f)
            )),
            // Inner Ring Road CCW
            TrafficRoute(listOf(
                Pair(-154f, 145f), Pair(154f, 145f), Pair(154f, -145f), Pair(-154f, -145f)
            )),
            // Grand Amir Temur North-South Loop
            TrafficRoute(listOf(
                Pair(6f, 142f), Pair(6f, 345f), Pair(150f, 345f), Pair(150f, 142f)
            )),
            // East-West Domlar to Dachalar avenue
            TrafficRoute(listOf(
                Pair(-335f, 6f), Pair(-52f, 6f), Pair(-48f, -38f), Pair(-6f, -48f),
                Pair(48f, -38f), Pair(52f, -6f), Pair(340f, -6f), Pair(340f, 6f),
            )),
            // TV Tower scenic loop
            TrafficRoute(listOf(
                Pair(-145f, -145f), Pair(-145f, -235f), Pair(145f, -235f), Pair(145f, -145f)
            )),
            // Outer West Domlar Avenue
            TrafficRoute(listOf(
                Pair(-302f, -110f), Pair(-302f, 250f), Pair(-156f, 250f), Pair(-156f, -110f)
            )),
        )

        val landmarks = listOf(
            LandmarkTeleport("square", "Amir Temur xiyoboni", District.AMIR_TEMUR_SQUARE, 0f, 52f, 0f, 0xFFFFB703),
            LandmarkTeleport("cafe_osh", "Milliy Osh Kafesi", District.AMIR_TEMUR_SQUARE, -34f, 67f, 0f, 0xFFF97316),
            LandmarkTeleport("pc_club", "Cyber Kompyuterxona", District.AMIR_TEMUR_SQUARE, 34f, 67f, 0f, 0xFF06B6D4),
            LandmarkTeleport("clothing", "Toshkent Moda (Kiyim)", District.CENTER, -60f, 35f, 0f, 0xFFEC4899),
            LandmarkTeleport("tower", "Teleminora", District.TV_TOWER, 0f, -214f, 0f, 0xFF38BDF8),
            LandmarkTeleport("chorsu", "Chorsu bozori & Choyxona", District.CHORSU, -190f, -35f, 0f, 0xFF14B8A6),
            LandmarkTeleport("domlar", "Domlar massivi", District.DOMLAR, -210f, 75f, PI.toFloat() * 0.5f, 0xFFF97316),
            LandmarkTeleport("villalar", "Villa kvartali", District.VILLALAR, 18f, 210f, 0f, 0xFF2ECC71),
            LandmarkTeleport("dachalar", "Dachalar hududi", District.DACHALAR, 235f, 12f, -PI.toFloat() * 0.5f, 0xFFA855F7),
        )

        return WorldCpuData(
            staticRaw = mesh.toRawFloatArray(),
            staticVerts = mesh.vertexCount,
            waterRaw = water.toRawFloatArray(),
            waterVerts = water.vertexCount,
            beaconRaw = beacon.toRawFloatArray(),
            beaconVerts = beacon.vertexCount,
            colliders = colliders,
            roadLines = roads,
            footprints = footprints,
            trafficRoutes = trafficRoutes,
            landmarks = landmarks,
            venues = venues,
            npcSpawns = npcSpawns,
            carSpawns = carSpawns,
        )
    }

    private fun buildTerrain(mesh: MeshBuilder, water: MeshBuilder) {
        // Vast base terrain patches for natural color variation
        mesh.flatQuadY(-580f, -580f, 580f, 580f, -0.05f, 0.36f, 0.48f, 0.28f)
        // Lush city center park grass
        mesh.flatQuadY(-150f, -150f, 150f, 150f, -0.02f, 0.27f, 0.49f, 0.24f)
        // Warm urban earth/paving under Domlar district (West)
        mesh.flatQuadY(-400f, 12f, -158f, 285f, -0.015f, 0.52f, 0.50f, 0.46f)
        // Sun-warmed green lawns for Villalar (South)
        mesh.flatQuadY(-148f, 152f, 152f, 390f, -0.015f, 0.31f, 0.53f, 0.26f)
        // Golden orchard ground for Dachalar (East)
        mesh.flatQuadY(158f, -155f, 415f, 165f, -0.015f, 0.42f, 0.50f, 0.25f)
        // TV Tower parkland
        mesh.flatQuadY(-145f, -365f, 145f, -184f, -0.015f, 0.25f, 0.47f, 0.25f)

        // Anhor Canal running east-west at z = -172
        val cz = BuiltWorld.CANAL_Z
        val cw = BuiltWorld.CANAL_HALF_W
        // Canal concrete embankments
        mesh.box(0f, 0.15f, cz - cw - 0.8f, 940f, 0.7f, 1.8f, 0xFFB0ACA2.toInt())
        mesh.box(0f, 0.15f, cz + cw + 0.8f, 940f, 0.7f, 1.8f, 0xFFB0ACA2.toInt())
        // Dark canal bed
        mesh.flatQuadY(-470f, cz - cw, 470f, cz + cw, -0.9f, 0.10f, 0.22f, 0.26f)
        // Shimmering turquoise-blue water surface
        water.flatQuadY(-470f, cz - cw, 470f, cz + cw, -0.18f, 0.10f, 0.52f, 0.68f, emissive = 0.08f)
    }

    private fun buildRoadNetwork(mesh: MeshBuilder, roads: MutableList<MapRoadLine>) {
        fun roadStripX(x0: Float, x1: Float, z: Float, width: Float, dashed: Boolean = true) {
            val minX = minOf(x0, x1)
            val maxX = maxOf(x0, x1)
            val hw = width * 0.5f
            // Sidewalk base
            mesh.flatQuadY(minX, z - hw - 3.2f, maxX, z + hw + 3.2f, 0.04f, 0.68f, 0.66f, 0.62f)
            // Asphalt
            mesh.flatQuadY(minX, z - hw, maxX, z + hw, 0.06f, 0.18f, 0.19f, 0.22f)
            // White edge lines
            mesh.flatQuadY(minX, z - hw + 0.55f, maxX, z - hw + 0.82f, 0.075f, 0.88f, 0.88f, 0.84f)
            mesh.flatQuadY(minX, z + hw - 0.82f, maxX, z + hw - 0.55f, 0.075f, 0.88f, 0.88f, 0.84f)
            // Dashed center divider
            if (dashed) {
                var sx = minX + 4f
                while (sx < maxX - 5f) {
                    mesh.flatQuadY(sx, z - 0.18f, sx + 4.8f, z + 0.18f, 0.078f, 0.94f, 0.84f, 0.36f)
                    sx += 10.5f
                }
            }
            roads.add(MapRoadLine(minX, z, maxX, z, width))
        }

        fun roadStripZ(z0: Float, z1: Float, x: Float, width: Float, dashed: Boolean = true) {
            val minZ = minOf(z0, z1)
            val maxZ = maxOf(z0, z1)
            val hw = width * 0.5f
            mesh.flatQuadY(x - hw - 3.2f, minZ, x + hw + 3.2f, maxZ, 0.04f, 0.68f, 0.66f, 0.62f)
            mesh.flatQuadY(x - hw, minZ, x + hw, maxZ, 0.06f, 0.18f, 0.19f, 0.22f)
            mesh.flatQuadY(x - hw + 0.55f, minZ, x - hw + 0.82f, maxZ, 0.075f, 0.88f, 0.88f, 0.84f)
            mesh.flatQuadY(x + hw - 0.82f, minZ, x + hw - 0.55f, maxZ, 0.075f, 0.88f, 0.88f, 0.84f)
            if (dashed) {
                var sz = minZ + 4f
                while (sz < maxZ - 5f) {
                    mesh.flatQuadY(x - 0.18f, sz, x + 0.18f, sz + 4.8f, 0.078f, 0.94f, 0.84f, 0.36f)
                    sz += 10.5f
                }
            }
            roads.add(MapRoadLine(x, minZ, x, maxZ, width))
        }

        // Grand East-West Avenue (breaks cleanly at roundabout)
        roadStripX(-410f, -44f, 0f, 18f)
        roadStripX(44f, 395f, 0f, 18f)

        // Grand North-South Amir Temur Avenue
        roadStripZ(44f, 375f, 0f, 18f)
        roadStripZ(-235f, -44f, 0f, 18f)

        // Inner Ring Roads
        roadStripX(-340f, 340f, -146f, 16f)
        roadStripX(-340f, 340f, 146f, 16f)
        roadStripZ(-240f, 360f, -150f, 16f)
        roadStripZ(-240f, 360f, 150f, 16f)

        // Outer avenues for districts
        roadStripX(-340f, 160f, 255f, 14f)
        roadStripX(-160f, 160f, 352f, 14f)
        roadStripX(-160f, 160f, -238f, 14f)
        roadStripZ(-150f, 260f, -300f, 14f)
        roadStripZ(-146f, 146f, 298f, 13f)

        // Concrete bridge decks & parapets over Anhor Canal
        val cz = BuiltWorld.CANAL_Z
        for (bx in listOf(-150f, 0f, 150f)) {
            val bw = if (bx == 0f) 24f else 22f
            mesh.box(bx, 0.02f, cz, bw, 0.55f, BuiltWorld.CANAL_HALF_W * 2f + 6f, 0xFFB8B2A6.toInt())
            mesh.flatQuadY(bx - bw * 0.5f + 2f, cz - BuiltWorld.CANAL_HALF_W - 3f, bx + bw * 0.5f - 2f, cz + BuiltWorld.CANAL_HALF_W + 3f, 0.30f, 0.20f, 0.21f, 0.24f)
            // Bridge stone railings
            mesh.box(bx - bw * 0.5f + 0.5f, 1.0f, cz, 1.0f, 1.5f, BuiltWorld.CANAL_HALF_W * 2f + 6f, 0xFFD9D2C5.toInt())
            mesh.box(bx + bw * 0.5f - 0.5f, 1.0f, cz, 1.0f, 1.5f, BuiltWorld.CANAL_HALF_W * 2f + 6f, 0xFFD9D2C5.toInt())
            // Decorative bridge globe lamps
            for (lz in listOf(cz - 10f, cz, cz + 10f)) {
                addStreetLamp(mesh, bx - bw * 0.5f + 0.5f, 1.8f, lz, 3.6f)
                addStreetLamp(mesh, bx + bw * 0.5f - 0.5f, 1.8f, lz, 3.6f)
            }
        }

        // Roundabout asphalt ring around Amir Temur Square
        mesh.ringY(0f, 0f, 0.055f, 28f, 47f, 40, 0xFF2E3136.toInt())
        mesh.ringY(0f, 0f, 0.072f, 37.1f, 37.6f, 40, 0xFFF2DA63.toInt())
        mesh.ringY(0f, 0f, 0.068f, 46.2f, 47.0f, 40, 0xFFE6E4DE.toInt())
        mesh.ringY(0f, 0f, 0.068f, 27.5f, 28.4f, 40, 0xFFE6E4DE.toInt())

        // Crosswalk stripes near main square entrances
        for (i in -3..3) {
            mesh.flatQuadY(i * 2.2f - 0.55f, 51f, i * 2.2f + 0.55f, 55.5f, 0.08f, 0.92f, 0.92f, 0.90f)
            mesh.flatQuadY(i * 2.2f - 0.55f, -55.5f, i * 2.2f + 0.55f, -51f, 0.08f, 0.92f, 0.92f, 0.90f)
            mesh.flatQuadY(51f, i * 2.2f - 0.55f, 55.5f, i * 2.2f + 0.55f, 0.08f, 0.92f, 0.92f, 0.90f)
            mesh.flatQuadY(-55.5f, i * 2.2f - 0.55f, -51f, i * 2.2f + 0.55f, 0.08f, 0.92f, 0.92f, 0.90f)
        }

        // Street lamps lining main boulevards
        var p = -320f
        while (p <= 320f) {
            if (kotlin.math.abs(p) > 58f && kotlin.math.abs(p - BuiltWorld.CANAL_Z) > 20f) {
                addStreetLamp(mesh, -11.5f, 0f, p, 7.2f)
                addStreetLamp(mesh, 11.5f, 0f, p, 7.2f)
                if (kotlin.math.abs(p) < 280f) {
                    addStreetLamp(mesh, p, 0f, -11.5f, 7.2f)
                    addStreetLamp(mesh, p, 0f, 11.5f, 7.2f)
                }
            }
            p += 38f
        }
    }

    private fun buildAmirTemurSquare(
        mesh: MeshBuilder,
        water: MeshBuilder,
        colliders: MutableList<Aabb>,
        npcSpawns: MutableList<Pair<Float, Float>>,
    ) {
        // Outer granite sidewalk ring & inner landscaped circular park
        mesh.ringY(0f, 0f, 0.09f, 10f, 27.6f, 36, 0xFFDAD2C5.toInt())
        mesh.ringY(0f, 0f, 0.11f, 14f, 24.5f, 32, 0xFF3E783B.toInt())
        mesh.ringY(0f, 0f, 0.13f, 0f, 11.5f, 32, 0xFFE6DED0.toInt())
        mesh.ringY(0f, 0f, 0.15f, 6.2f, 7.2f, 28, 0xFFC7B293.toInt())

        // Cardinal walkway rays
        mesh.flatQuadY(-3.2f, -27.5f, 3.2f, 27.5f, 0.135f, 0.88f, 0.85f, 0.79f)
        mesh.flatQuadY(-27.5f, -3.2f, 27.5f, 3.2f, 0.135f, 0.88f, 0.85f, 0.79f)

        // 4 Fountains around the monument diagonal
        val fPos = listOf(Pair(15f, 15f), Pair(-15f, 15f), Pair(15f, -15f), Pair(-15f, -15f))
        for ((fx, fz) in fPos) {
            mesh.frustum(fx, 0.05f, fz, 3.6f, 3.8f, 0.65f, 14, 0xFFD4CFC4.toInt(), capTop = false)
            mesh.ringY(fx, fz, 0.72f, 2.8f, 3.85f, 14, 0xFFE5DFD4.toInt())
            water.frustum(fx, 0.10f, fz, 2.85f, 2.85f, 0.45f, 14, 0xFF2CB5D4.toInt(), emissive = 0.25f)
            // Center water jet plume
            water.frustum(fx, 0.55f, fz, 0.45f, 0.12f, 2.1f, 8, 0xFFC4F1FF.toInt(), emissive = 0.35f)
            water.dome(fx, 2.65f, fz, 0.65f, 0.35f, 0.65f, 4, 8, 0xFFD9F7FF.toInt(), emissive = 0.3f)
            colliders.add(Aabb(fx - 3.6f, 0f, fz - 3.6f, fx + 3.6f, 1.5f, fz + 3.6f))
        }

        // === AMIR TEMUR STATUE (Iconic Bronze Equestrian Monument) ===
        val bronze = 0xFF6B5335.toInt()
        val bronzeHi = 0xFF8C6D46.toInt()
        // Stepped granite plinth
        mesh.box(0f, 0.65f, 0f, 7.6f, 1.3f, 7.6f, 0xFF666468.toInt())
        mesh.box(0f, 1.9f, 0f, 5.4f, 1.6f, 6.2f, 0xFF4F4B4D.toInt())
        mesh.box(0f, 4.1f, 0f, 3.6f, 3.2f, 4.8f, 0xFF3E3B3E.toInt())
        // Gold emblem plaque on front (+Z)
        mesh.box(0f, 3.8f, 2.43f, 1.8f, 0.7f, 0.12f, 0xFFD6A844.toInt(), emissive = 0.15f)
        // Top slab
        mesh.box(0f, 5.85f, 0f, 4.2f, 0.38f, 5.4f, 0xFF7D7872.toInt())

        // Sculpted Bronze Rearing Horse facing South (+Z)
        val by = 6.05f
        // Hind legs anchored on plinth
        mesh.beam(-0.7f, by, -1.2f, -0.65f, by + 2.4f, -0.9f, 0.55f, bronze)
        mesh.beam(0.7f, by, -1.2f, 0.65f, by + 2.4f, -0.9f, 0.55f, bronze)
        // Barrel torso angled upward (rearing pose)
        mesh.beam(0f, by + 2.2f, -1.0f, 0f, by + 3.4f, 1.2f, 1.55f, bronzeHi)
        // Raised dynamic forelegs
        mesh.beam(-0.65f, by + 3.2f, 1.0f, -0.8f, by + 2.8f, 2.35f, 0.42f, bronze)
        mesh.beam(0.65f, by + 3.2f, 1.0f, 0.75f, by + 4.0f, 2.2f, 0.42f, bronze)
        // Arched muscular neck & sculpted head
        mesh.beam(0f, by + 3.5f, 1.1f, 0f, by + 5.2f, 1.9f, 0.85f, bronzeHi)
        mesh.beam(0f, by + 5.2f, 1.9f, 0f, by + 4.8f, 2.95f, 0.62f, bronze)
        // Flowing horse tail
        mesh.beam(0f, by + 2.5f, -1.4f, 0f, by + 0.9f, -2.5f, 0.50f, bronze)

        // Mounted Amir Temur figure
        mesh.box(0f, by + 4.5f, 0.1f, 1.25f, 1.9f, 0.95f, bronzeHi) // armored torso
        // Flowing imperial cloak behind
        mesh.beam(0f, by + 5.2f, -0.35f, 0f, by + 2.9f, -1.55f, 1.15f, bronze)
        // Head & pointed Timurid helmet/crown
        mesh.dome(0f, by + 5.9f, 0.18f, 0.46f, 0.52f, 0.46f, 5, 8, bronzeHi)
        mesh.frustum(0f, by + 6.25f, 0.18f, 0.34f, 0.06f, 0.52f, 8, 0xFF9C7B48.toInt())
        // Raised commanding right arm
        mesh.beam(0.75f, by + 5.2f, 0.2f, 1.55f, by + 6.1f, 1.0f, 0.36f, bronzeHi)
        // Left arm gripping reins
        mesh.beam(-0.75f, by + 5.1f, 0.2f, -0.35f, by + 4.8f, 1.3f, 0.34f, bronze)
        colliders.add(Aabb(-3.9f, 0f, -3.9f, 3.9f, 13f, 3.9f))

        // Classic Tashkent Plane Trees (Chinor) circling the square & outer park
        for (i in 0 until 12) {
            val a = (i / 12f) * (2f * PI.toFloat()) + 0.13f
            val r = 21.5f
            addChinorTree(mesh, cos(a) * r, sin(a) * r, 1.05f + (i % 3) * 0.12f)
        }
        // Ornamental lamps right on the square
        for (i in 0 until 8) {
            val a = (i / 8f) * (2f * PI.toFloat())
            addStreetLamp(mesh, cos(a) * 11.2f, 0.12f, sin(a) * 11.2f, 5.2f)
        }

        // Benches around the plaza
        for (i in 0 until 4) {
            val a = i * (PI.toFloat() * 0.5f) + 0.35f
            mesh.boxYaw(cos(a) * 25.5f, 0.55f, sin(a) * 25.5f, 2.6f, 0.45f, 0.8f, a, 0xFF7B4E2D.toInt())
        }

        // Pedestrians strolling in Amir Temur Square
        for (i in 0 until 14) {
            val a = (i / 14f) * (2f * PI.toFloat())
            val r = 10f + (i % 3) * 6.5f
            npcSpawns.add(Pair(cos(a) * r, sin(a) * r))
        }
    }

    private fun buildHotelUzbekistan(
        mesh: MeshBuilder,
        colliders: MutableList<Aabb>,
        footprints: MutableList<MapBuildingFootprint>,
    ) {
        // Grand modernist curved concrete hotel East of the square
        val cx = 92f
        val cz = -2f
        val height = 46f
        val concrete = 0xFFE3DAC9.toInt()
        val glass = 0xFF284359.toInt()
        val winGlow = 0xFFFFD180.toInt()

        // Ground podium lobby
        mesh.box(cx, 3.2f, cz, 26f, 6.4f, 62f, 0xFFC7BFAF.toInt())
        // Three angled curved wings forming iconic open-book silhouette facing the square
        mesh.boxYaw(cx, height * 0.5f + 5f, cz, 18f, height, 34f, 0f, concrete)
        mesh.boxYaw(cx + 8f, height * 0.5f + 5f, cz - 24f, 16f, height, 26f, 0.42f, concrete)
        mesh.boxYaw(cx + 8f, height * 0.5f + 5f, cz + 24f, 16f, height, 26f, -0.42f, concrete)
        // Roof parapet trim
        mesh.box(cx, height + 5.8f, cz, 19.5f, 2.0f, 35.5f, 0xFFB8A994.toInt())
        // Characteristic glowing lattice window bands facing West toward Amir Temur Square
        for (floor in 0 until 12) {
            val wy = 8.5f + floor * 3.5f
            val em = if (floor % 2 == 0) 0.85f else 0.35f
            mesh.box(cx - 9.15f, wy, cz, 0.4f, 1.8f, 30f, if (floor % 2 == 0) winGlow else glass, emissive = em)
            if (floor % 3 == 0) {
                mesh.box(cx - 9.35f, wy - 1.15f, cz, 0.75f, 0.42f, 33f, 0xFFD4C6B0.toInt())
            }
        }
        // Subtle "UZBEKISTAN" rooftop illuminated sign bar
        mesh.box(cx - 7.5f, height + 8.5f, cz, 1.2f, 2.8f, 18f, 0xFF38BDF8.toInt(), emissive = 1.0f)

        colliders.add(Aabb(cx - 12f, 0f, cz - 32f, cx + 18f, 52f, cz + 32f))
        footprints.add(MapBuildingFootprint(cx - 12f, cz - 32f, cx + 18f, cz + 32f, 0xFFE3DAC9))
    }

    private fun buildTvTower(
        mesh: MeshBuilder,
        beacon: MeshBuilder,
        colliders: MutableList<Aabb>,
        footprints: MutableList<MapBuildingFootprint>,
        npcSpawns: MutableList<Pair<Float, Float>>,
    ) {
        val tx = 0f
        val tz = -268f
        val steelLight = 0xFFD9DEE3.toInt()
        val steelMid = 0xFF9AA7B5.toInt()
        val accentBlue = 0xFF1F7FA6.toInt()
        val goldGlass = 0xFFFFCA68.toInt()
        val redBand = 0xFFD93829.toInt()

        // Grand concrete base plaza
        mesh.ringY(tx, tz, 0.14f, 0f, 38f, 28, 0xFFD2CCC0.toInt())
        mesh.ringY(tx, tz, 0.16f, 22f, 24.5f, 28, 0xFF1F7FA6.toInt())

        // Base pavilion drum
        mesh.frustum(tx, 0f, tz, 11.5f, 9.8f, 8f, 14, 0xFFE8E3D9.toInt())
        mesh.frustum(tx, 8f, tz, 10.2f, 8.2f, 3f, 14, accentBlue)

        // Central cylindrical core rising to 118m
        mesh.frustum(tx, 0f, tz, 5.2f, 3.8f, 54f, 14, steelLight)
        mesh.frustum(tx, 54f, tz, 3.8f, 3.1f, 54f, 14, steelLight)

        // Iconic 3 angled tripod steel support legs (120 degrees apart)
        for (i in 0 until 3) {
            val a = i * (2f * PI.toFloat() / 3f) + 0.52f
            val bx = tx + cos(a) * 28f
            val bz = tz + sin(a) * 28f
            val mx = tx + cos(a) * 4.4f
            val mz = tz + sin(a) * 4.4f
            // Main leg strut + foundation anchor
            mesh.beam(bx, 0f, bz, mx, 50f, mz, 2.3f, steelLight)
            mesh.box(bx, 1.4f, bz, 5.6f, 2.8f, 5.6f, 0xFF8C8984.toInt())
            // Diagonal lattice braces linking legs to core
            for (h in 1..4) {
                val frac = h / 5f
                val lx = bx + (mx - bx) * frac
                val lz = bz + (mz - bz) * frac
                val ly = frac * 50f
                mesh.beam(lx, ly, lz, tx, ly + 4f, tz, 0.9f, steelMid)
                mesh.beam(lx, ly, lz, tx, ly - 4f, tz, 0.9f, steelMid)
            }
        }

        // Flared Koinot Restaurant & Observation Deck (the signature glowing rings!)
        mesh.frustum(tx, 52f, tz, 4.2f, 11.4f, 7f, 20, steelLight)
        mesh.frustum(tx, 59f, tz, 11.4f, 11.8f, 6.2f, 20, goldGlass, emissive = 1.0f) // Panoramic lit deck!
        mesh.frustum(tx, 65.2f, tz, 11.8f, 7.6f, 3.6f, 20, accentBlue, emissive = 0.2f)
        mesh.frustum(tx, 68.8f, tz, 7.6f, 8.8f, 4.0f, 20, 0xFFFFE082.toInt(), emissive = 0.95f)
        mesh.frustum(tx, 72.8f, tz, 8.8f, 4.6f, 4.0f, 20, steelMid)

        // Upper secondary technical dish pod
        mesh.frustum(tx, 90f, tz, 3.4f, 6.8f, 3.5f, 16, steelLight)
        mesh.frustum(tx, 93.5f, tz, 6.8f, 3.6f, 3.5f, 16, accentBlue)

        // Tall iconic red-and-white striped antenna spire reaching y = 166!
        var sy = 108f
        val bands = 10
        for (b in 0 until bands) {
            val h = 5.8f
            val r0 = 2.6f * (1f - b / 12f)
            val r1 = 2.6f * (1f - (b + 1) / 12f)
            val col = if (b % 2 == 0) redBand else steelLight
            mesh.frustum(tx, sy, tz, r0.coerceAtLeast(0.28f), r1.coerceAtLeast(0.18f), h, 10, col, emissive = if (b % 2 == 0) 0.2f else 0f)
            sy += h
        }

        // Blinking aviation red warning beacons (rendered via beaconMesh)
        beacon.dome(tx, sy + 0.8f, tz, 1.8f, 1.8f, 1.8f, 5, 8, 0xFFFF2A1F.toInt(), emissive = 1.0f)
        beacon.ringY(tx, tz, 65.5f, 11.4f, 12.1f, 20, 0xFFFF4D2E.toInt(), emissive = 1.0f)
        beacon.ringY(tx, tz, 93.8f, 6.5f, 7.2f, 16, 0xFFFF4D2E.toInt(), emissive = 1.0f)

        // Trees around TV tower park
        for (i in 0 until 16) {
            val a = (i / 16f) * (2f * PI.toFloat())
            val r = 46f + (i % 2) * 14f
            addChinorTree(mesh, tx + cos(a) * r, tz + sin(a) * r, 1.25f)
        }
        npcSpawns.add(Pair(tx + 18f, tz + 30f))
        npcSpawns.add(Pair(tx - 16f, tz + 32f))
        npcSpawns.add(Pair(tx + 4f, tz + 44f))

        colliders.add(Aabb(tx - 9.5f, 0f, tz - 9.5f, tx + 9.5f, 15f, tz + 9.5f))
        footprints.add(MapBuildingFootprint(tx - 18f, tz - 18f, tx + 18f, tz + 18f, 0xFF38BDF8))
    }

    private fun buildChorsuBazaar(
        mesh: MeshBuilder,
        colliders: MutableList<Aabb>,
        footprints: MutableList<MapBuildingFootprint>,
        npcSpawns: MutableList<Pair<Float, Float>>,
    ) {
        val bx = -225f
        val bz = -82f
        val cream = 0xFFEDE0C8.toInt()
        val turquoise = 0xFF15A8B8.toInt()
        val gold = 0xFFE5B54F.toInt()

        // Tiled bazaar courtyard
        mesh.ringY(bx, bz, 0.10f, 0f, 38f, 24, 0xFFD9C3A3.toInt())
        // Arched drum base
        mesh.frustum(bx, 0f, bz, 25f, 24f, 13f, 20, cream)
        mesh.frustum(bx, 12f, bz, 25.5f, 25.5f, 2.2f, 20, 0xFF0E7490.toInt())
        // Illuminated arched windows around drum
        for (i in 0 until 12) {
            val a = i * (2f * PI.toFloat() / 12f)
            mesh.boxYaw(bx + cos(a) * 24.4f, 7f, bz + sin(a) * 24.4f, 3.2f, 5.2f, 0.7f, -a + PI.toFloat() * 0.5f, 0xFFFFD07A.toInt(), emissive = 0.85f)
        }
        // Signature ribbed turquoise dome!
        mesh.dome(bx, 14f, bz, 23f, 18f, 23f, 9, 20, turquoise, halfOnly = true, ribbed = true, emissive = 0.12f)
        mesh.frustum(bx, 31.8f, bz, 1.5f, 0.3f, 4.5f, 8, gold, emissive = 0.25f)

        // Smaller surrounding market canopies
        for (k in 0 until 4) {
            val sx = bx + if (k % 2 == 0) -30f else 30f
            val sz = bz + if (k < 2) -24f else 24f
            mesh.box(sx, 2.8f, sz, 14f, 5.6f, 10f, 0xFFD8B88C.toInt())
            mesh.dome(sx, 5.6f, sz, 5.2f, 3.4f, 5.2f, 5, 10, turquoise, halfOnly = true)
        }
        npcSpawns.add(Pair(bx + 2f, bz + 34f))
        npcSpawns.add(Pair(bx - 16f, bz + 30f))
        npcSpawns.add(Pair(bx + 18f, bz + 28f))

        colliders.add(Aabb(bx - 24f, 0f, bz - 24f, bx + 24f, 28f, bz + 24f))
        footprints.add(MapBuildingFootprint(bx - 25f, bz - 25f, bx + 25f, bz + 25f, 0xFF14B8A6))
    }

    private fun buildDomlarDistrict(
        mesh: MeshBuilder,
        colliders: MutableList<Aabb>,
        footprints: MutableList<MapBuildingFootprint>,
        npcSpawns: MutableList<Pair<Float, Float>>,
        carSpawns: MutableList<Triple<Float, Float, Float>>,
        rng: Random,
    ) {
        // Classic Tashkent 9-14 story apartment blocks ("Domlar")
        val domPalette = intArrayOf(
            0xFFE2D7C3.toInt(), // warm cream
            0xFFD0DCE3.toInt(), // pale sky gray
            0xFFDCE3D5.toInt(), // sage concrete
            0xFFE5C8B8.toInt(), // terracotta pastel
            0xFFD9D5CF.toInt(), // panel concrete
        )
        val trimPalette = intArrayOf(
            0xFF9FB0BA.toInt(),
            0xFFC29B7B.toInt(),
            0xFF8AA39B.toInt(),
            0xFFB87F6B.toInt(),
        )

        val positions = listOf(
            Triple(-195f, 45f, 0f),
            Triple(-250f, 45f, 0f),
            Triple(-195f, 102f, PI.toFloat() * 0.5f),
            Triple(-255f, 112f, 0f),
            Triple(-198f, 185f, 0f),
            Triple(-252f, 185f, 0f),
            Triple(-345f, 48f, PI.toFloat() * 0.5f),
            Triple(-345f, 115f, PI.toFloat() * 0.5f),
            Triple(-345f, 195f, 0f),
            Triple(-250f, 225f, 0f),
        )

        positions.forEachIndexed { idx, (dx, dz, yaw) ->
            val floors = 8 + (idx % 5) * 2
            val h = floors * 3.1f
            val w = if (yaw == 0f) 34f else 13f
            val d = if (yaw == 0f) 13f else 34f
            val bodyCol = domPalette[idx % domPalette.size]
            val accentCol = trimPalette[idx % trimPalette.size]

            // Main block
            mesh.box(dx, h * 0.5f, dz, w, h, d, bodyCol)
            // Roof parapet & elevator penthouse box
            mesh.box(dx, h + 0.8f, dz, w + 0.6f, 1.6f, d + 0.6f, accentCol)
            mesh.box(dx + 3f, h + 2.8f, dz, 5.5f, 3.2f, 4.5f, 0xFF918E8A.toInt())

            // Balcony/window grid bands on both long sides
            val longX = w > d
            for (fl in 1 until floors) {
                val wy = fl * 3.1f - 0.6f
                val isLit = rng.nextFloat() < 0.45f
                val winCol = if (isLit) 0xFFFFD98A.toInt() else 0xFF33475B.toInt()
                val em = if (isLit) 0.92f else 0f
                if (longX) {
                    mesh.box(dx, wy, dz + d * 0.5f + 0.25f, w - 3f, 1.3f, 0.5f, winCol, emissive = em)
                    mesh.box(dx, wy, dz - d * 0.5f - 0.25f, w - 3f, 1.3f, 0.5f, winCol, emissive = em)
                    if (fl % 2 == 0) {
                        mesh.box(dx, wy - 0.9f, dz + d * 0.5f + 0.6f, w - 5f, 0.45f, 0.9f, accentCol)
                    }
                } else {
                    mesh.box(dx + w * 0.5f + 0.25f, wy, dz, 0.5f, 1.3f, d - 3f, winCol, emissive = em)
                    mesh.box(dx - w * 0.5f - 0.25f, wy, dz, 0.5f, 1.3f, d - 3f, winCol, emissive = em)
                    if (fl % 2 == 0) {
                        mesh.box(dx + w * 0.5f + 0.6f, wy - 0.9f, dz, 0.9f, 0.45f, d - 5f, accentCol)
                    }
                }
            }

            // Courtyard chinor trees + parked Uzbek car
            addChinorTree(mesh, dx + if (longX) 0f else 13f, dz + if (longX) 13f else 0f, 0.95f)
            if (idx % 2 == 0) {
                carSpawns.add(Triple(dx + if (longX) -8f else 11f, dz + if (longX) 12f else -8f, if (longX) PI.toFloat() * 0.5f else 0f))
            }
            npcSpawns.add(Pair(dx + 8f, dz + (if (longX) 11f else 19f)))

            colliders.add(Aabb(dx - w * 0.5f, 0f, dz - d * 0.5f, dx + w * 0.5f, h + 3f, dz + d * 0.5f))
            footprints.add(MapBuildingFootprint(dx - w * 0.5f, dz - d * 0.5f, dx + w * 0.5f, dz + d * 0.5f, 0xFFE5C8B8))
        }
    }

    private fun buildVillalarDistrict(
        mesh: MeshBuilder,
        water: MeshBuilder,
        colliders: MutableList<Aabb>,
        footprints: MutableList<MapBuildingFootprint>,
        npcSpawns: MutableList<Pair<Float, Float>>,
        carSpawns: MutableList<Triple<Float, Float, Float>>,
        rng: Random,
    ) {
        val stuccoCols = intArrayOf(0xFFF6F1E7.toInt(), 0xFFEDE2CC.toInt(), 0xFFEAE6DF.toInt(), 0xFFF2E6D8.toInt())
        val roofCols = intArrayOf(0xFF3E4C59.toInt(), 0xFF9C4B3B.toInt(), 0xFF4F5D52.toInt())

        val villaCenters = listOf(
            Pair(-105f, 195f), Pair(-48f, 195f), Pair(48f, 195f), Pair(105f, 195f),
            Pair(-105f, 305f), Pair(-48f, 305f), Pair(48f, 305f), Pair(105f, 305f),
        )

        villaCenters.forEachIndexed { idx, (vx, vz) ->
            val wallCol = stuccoCols[idx % stuccoCols.size]
            val roofCol = roofCols[idx % roofCols.size]

            // Paved villa courtyard & low perimeter wall
            mesh.flatQuadY(vx - 20f, vz - 18f, vx + 20f, vz + 18f, 0.03f, 0.80f, 0.77f, 0.72f)
            mesh.box(vx, 1.1f, vz - 18f, 40f, 2.2f, 0.8f, 0xFFD9D1C2.toInt())
            mesh.box(vx - 20f, 1.1f, vz, 0.8f, 2.2f, 36f, 0xFFD9D1C2.toInt())
            mesh.box(vx + 20f, 1.1f, vz, 0.8f, 2.2f, 36f, 0xFFD9D1C2.toInt())
            // Gate pillars at front (+Z)
            mesh.box(vx - 12f, 1.1f, vz + 18f, 16f, 2.2f, 0.8f, 0xFFD9D1C2.toInt())
            mesh.box(vx + 12f, 1.1f, vz + 18f, 16f, 2.2f, 0.8f, 0xFFD9D1C2.toInt())
            mesh.box(vx - 4.2f, 1.8f, vz + 18f, 1.4f, 3.6f, 1.4f, 0xFFBFB4A2.toInt())
            mesh.box(vx + 4.2f, 1.8f, vz + 18f, 1.4f, 3.6f, 1.4f, 0xFFBFB4A2.toInt())

            // Two-story luxury main villa residence
            mesh.box(vx, 3.8f, vz - 3f, 18f, 7.6f, 12f, wallCol)
            mesh.box(vx, 9.2f, vz - 4f, 14f, 3.8f, 10f, wallCol)
            mesh.gableRoof(vx, 11.1f, vz - 4f, 16.4f, 3.8f, 12.2f, roofCol)
            // Classic entrance portico columns
            mesh.box(vx - 3f, 2.6f, vz + 4.2f, 0.7f, 5.2f, 0.7f, 0xFFFFFFFF.toInt())
            mesh.box(vx + 3f, 2.6f, vz + 4.2f, 0.7f, 5.2f, 0.7f, 0xFFFFFFFF.toInt())
            mesh.box(vx, 5.4f, vz + 4.2f, 8.2f, 0.7f, 3.2f, roofCol)

            // Large panoramic villa windows glowing warm at night
            val winLit = rng.nextFloat() < 0.7f
            val wCol = if (winLit) 0xFFFFD885.toInt() else 0xFF334E68.toInt()
            val em = if (winLit) 0.9f else 0f
            mesh.box(vx - 5.8f, 3.8f, vz + 3.1f, 3.8f, 4.2f, 0.35f, wCol, emissive = em)
            mesh.box(vx + 5.8f, 3.8f, vz + 3.1f, 3.8f, 4.2f, 0.35f, wCol, emissive = em)
            mesh.box(vx, 9.2f, vz + 1.15f, 8.2f, 2.4f, 0.35f, wCol, emissive = em)

            // Backyard turquoise swimming pool!
            water.flatQuadY(vx + 7f, vz + 6f, vx + 16f, vz + 13.5f, 0.12f, 0.14f, 0.76f, 0.92f, emissive = 0.25f)
            mesh.ringY(vx + 11.5f, vz + 9.75f, 0.1f, 4.0f, 4.5f, 4, 0xFFECEAE6.toInt())

            // Cypress trees framing the luxury courtyard
            addCypressTree(mesh, vx - 15f, vz + 10f)
            addCypressTree(mesh, vx - 15f, vz - 10f)
            addCypressTree(mesh, vx + 15f, vz - 11f)

            // Parked Malibu/Gentra style car outside/in driveway
            carSpawns.add(Triple(vx, vz + 22f, PI.toFloat() * 0.5f))
            npcSpawns.add(Pair(vx - 6f, vz + 14f))

            colliders.add(Aabb(vx - 9.2f, 0f, vz - 9.2f, vx + 9.2f, 13f, vz + 3.5f))
            footprints.add(MapBuildingFootprint(vx - 19f, vz - 17f, vx + 19f, vz + 17f, 0xFFF2E6D8))
        }
    }

    private fun buildDachalarDistrict(
        mesh: MeshBuilder,
        colliders: MutableList<Aabb>,
        footprints: MutableList<MapBuildingFootprint>,
        npcSpawns: MutableList<Pair<Float, Float>>,
        carSpawns: MutableList<Triple<Float, Float, Float>>,
        rng: Random,
    ) {
        // Cozy wooden/brick countryside cottages ("Dachalar") with orchards and sloped roofs
        val roofCols = intArrayOf(0xFF2D6A4F.toInt(), 0xFF9B2226.toInt(), 0xFF3F6A8A.toInt(), 0xFFB45309.toInt())
        val wallCols = intArrayOf(0xFFDAB49D.toInt(), 0xFFF1E3D3.toInt(), 0xFFCDB49C.toInt(), 0xFFE9DCC9.toInt())

        val spots = listOf(
            Pair(205f, -92f), Pair(255f, -92f), Pair(345f, -92f),
            Pair(205f, -40f), Pair(255f, -40f), Pair(345f, -40f),
            Pair(205f, 44f), Pair(255f, 44f), Pair(345f, 44f),
            Pair(205f, 96f), Pair(255f, 96f), Pair(345f, 96f),
        )

        spots.forEachIndexed { idx, (dx, dz) ->
            val wall = wallCols[idx % wallCols.size]
            val roof = roofCols[idx % roofCols.size]

            // Wooden garden fence perimeter (low)
            mesh.box(dx, 0.7f, dz - 13f, 26f, 1.4f, 0.45f, 0xFF7F5539.toInt())
            mesh.box(dx - 13f, 0.7f, dz, 0.45f, 1.4f, 26f, 0xFF7F5539.toInt())
            mesh.box(dx + 13f, 0.7f, dz, 0.45f, 1.4f, 26f, 0xFF7F5539.toInt())

            // Cozy cottage body + porch veranda
            mesh.box(dx - 2f, 2.5f, dz - 2f, 11f, 5.0f, 8.5f, wall)
            mesh.gableRoof(dx - 2f, 5.0f, dz - 2f, 12.6f, 3.2f, 10.2f, roof)
            // Wooden veranda deck & posts
            mesh.box(dx - 2f, 0.25f, dz + 3.8f, 11f, 0.5f, 3.6f, 0xFF9C6644.toInt())
            mesh.box(dx - 6.8f, 1.8f, dz + 5.2f, 0.35f, 3.4f, 0.35f, 0xFF6B4226.toInt())
            mesh.box(dx + 2.8f, 1.8f, dz + 5.2f, 0.35f, 3.4f, 0.35f, 0xFF6B4226.toInt())
            mesh.box(dx - 2f, 3.6f, dz + 3.8f, 11.4f, 0.35f, 3.8f, roof)

            // Warm cottage window glow
            val em = if (rng.nextFloat() < 0.75f) 0.9f else 0.2f
            mesh.box(dx - 2f, 2.8f, dz + 2.35f, 3.2f, 1.8f, 0.25f, 0xFFFFD166.toInt(), emissive = em)

            // Lush fruit orchard trees
            addChinorTree(mesh, dx + 7.5f, dz - 5f, 0.72f)
            addChinorTree(mesh, dx + 7.5f, dz + 5f, 0.68f)
            addChinorTree(mesh, dx - 9.5f, dz + 6f, 0.70f)

            if (idx % 3 == 0) {
                carSpawns.add(Triple(dx + 6f, dz + 15f, 0f))
            }
            if (idx % 2 == 0) npcSpawns.add(Pair(dx - 1f, dz + 11f))

            colliders.add(Aabb(dx - 7.8f, 0f, dz - 6.4f, dx + 3.8f, 8f, dz + 3.2f))
            footprints.add(MapBuildingFootprint(dx - 11f, dz - 11f, dx + 11f, dz + 11f, 0xFFA8C686))
        }
    }

    private fun buildDowntownBlocks(
        mesh: MeshBuilder,
        colliders: MutableList<Aabb>,
        footprints: MutableList<MapBuildingFootprint>,
        npcSpawns: MutableList<Pair<Float, Float>>,
        rng: Random,
    ) {
        // Stylish modern mid-rise Tashkent offices/banks filling inner corners around Amir Temur Square
        val blocks = listOf(
            // NW quadrant
            Triple(-92f, -86f, 26f),
            Triple(-116f, -52f, 20f),
            // NE quadrant
            Triple(96f, -88f, 32f),
            Triple(64f, -96f, 18f),
            // SW quadrant
            Triple(-94f, 86f, 28f),
            Triple(-62f, 102f, 16f),
            // SE quadrant
            Triple(98f, 88f, 36f),
            Triple(64f, 96f, 22f),
            // Near TV tower avenues
            Triple(-90f, -295f, 24f),
            Triple(90f, -295f, 26f),
        )
        val facadeCols = intArrayOf(0xFFCAD4DE.toInt(), 0xFFDAD2C6.toInt(), 0xFF334E68.toInt(), 0xFFE6DEC8.toInt())

        blocks.forEachIndexed { idx, (bx, bz, bh) ->
            val w = 24f + (idx % 2) * 6f
            val d = 22f
            val col = facadeCols[idx % facadeCols.size]
            mesh.box(bx, bh * 0.5f, bz, w, bh, d, col)
            // Rooftop trim & accent glass curtain bands
            mesh.box(bx, bh + 0.9f, bz, w + 1f, 1.8f, d + 1f, 0xFF1F364D.toInt())
            val floors = (bh / 4f).toInt()
            for (f in 1 until floors) {
                val wy = f * 3.8f
                val lit = rng.nextFloat() < 0.55f
                val wc = if (lit) 0xFFFFDF94.toInt() else 0xFF243B53.toInt()
                val em = if (lit) 0.9f else 0f
                mesh.box(bx, wy, bz + d * 0.5f + 0.2f, w - 2.4f, 1.5f, 0.4f, wc, emissive = em)
                mesh.box(bx, wy, bz - d * 0.5f - 0.2f, w - 2.4f, 1.5f, 0.4f, wc, emissive = em)
                mesh.box(bx + w * 0.5f + 0.2f, wy, bz, 0.4f, 1.5f, d - 2.4f, wc, emissive = em)
                mesh.box(bx - w * 0.5f - 0.2f, wy, bz, 0.4f, 1.5f, d - 2.4f, wc, emissive = em)
            }
            addChinorTree(mesh, bx + w * 0.5f + 5f, bz + d * 0.5f + 5f, 0.95f)
            npcSpawns.add(Pair(bx, bz + d * 0.5f + 7f))

            colliders.add(Aabb(bx - w * 0.5f, 0f, bz - d * 0.5f, bx + w * 0.5f, bh + 2f, bz + d * 0.5f))
            footprints.add(MapBuildingFootprint(bx - w * 0.5f, bz - d * 0.5f, bx + w * 0.5f, bz + d * 0.5f, 0xFF8FA3B8))
        }
    }

    private fun buildChimganMountains(mesh: MeshBuilder) {
        // Dramatic Tian Shan / Chimgan mountain ring on the distant horizon (iconic view from Tashkent!)
        val count = 36
        val baseR = 520f
        for (i in 0 until count) {
            val a = (i.toFloat() / count) * (2f * PI.toFloat())
            val mx = cos(a) * (baseR + (i % 3) * 28f)
            val mz = sin(a) * (baseR + (i % 3) * 28f)
            val isEast = mx > 120f // Taller snow-capped peaks to the East like real Chimgan!
            val h = if (isEast) 120f + (i % 4) * 32f else 58f + (i % 3) * 24f
            val rBase = 75f + (i % 2) * 28f
            mesh.frustum(mx, -2f, mz, rBase, rBase * 0.26f, h * 0.72f, 5, 0xFF4F5A6E.toInt())
            // Snow-capped upper cone catching sunrise/sunset glow!
            mesh.frustum(mx, h * 0.70f - 2f, mz, rBase * 0.27f, 1.5f, h * 0.30f, 5, 0xFFECF2F8.toInt())
        }
    }

    private fun addChinorTree(mesh: MeshBuilder, x: Float, z: Float, scale: Float) {
        val trunkH = 4.6f * scale
        mesh.frustum(x, 0f, z, 0.45f * scale, 0.28f * scale, trunkH, 5, 0xFF6B4F37.toInt())
        // Crisp stylized multi-tier plane tree canopy (low-poly fast draw)
        mesh.dome(x, trunkH + 2.2f * scale, z, 3.2f * scale, 2.7f * scale, 3.2f * scale, 3, 6, 0xFF3E7232.toInt())
        mesh.dome(x + 1.4f * scale, trunkH + 1.3f * scale, z + 0.9f * scale, 2.1f * scale, 1.8f * scale, 2.1f * scale, 2, 5, 0xFF4C8638.toInt())
    }

    private fun addCypressTree(mesh: MeshBuilder, x: Float, z: Float) {
        mesh.frustum(x, 0f, z, 0.28f, 0.18f, 1.8f, 4, 0xFF5D4037.toInt())
        mesh.frustum(x, 1.6f, z, 1.45f, 0.25f, 7.6f, 5, 0xFF28593A.toInt())
    }

    private fun addStreetLamp(mesh: MeshBuilder, x: Float, baseY: Float, z: Float, height: Float) {
        mesh.box(x, baseY + height * 0.5f, z, 0.22f, height, 0.22f, 0xFF2E343B.toInt())
        mesh.box(x, baseY + height, z, 0.65f, 0.22f, 0.65f, 0xFF3A414A.toInt())
        // Warm glowing globe lamp (brightens dramatically at sunset/night!)
        mesh.box(x, baseY + height + 0.36f, z, 0.62f, 0.62f, 0.62f, 0xFFFFE599.toInt(), emissive = 1.0f)
    }

    private fun buildInteractiveVenues(
        mesh: MeshBuilder,
        colliders: MutableList<Aabb>,
        footprints: MutableList<MapBuildingFootprint>,
        npcSpawns: MutableList<Pair<Float, Float>>,
    ): List<VenueSpot> {
        val list = ArrayList<VenueSpot>(5)

        fun buildShop(
            id: String,
            name: String,
            type: VenueType,
            bx: Float,
            bz: Float,
            wallCol: Int,
            accentCol: Int,
            awningCol: Int,
            ringCol: Int,
            hasTables: Boolean = false,
        ) {
            val w = 13f
            val d = 10f
            val h = 6.2f
            // Paved front terrace
            mesh.flatQuadY(bx - 8.5f, bz - 6.5f, bx + 8.5f, bz + 9.5f, 0.05f, 0.72f, 0.68f, 0.62f)
            // Building body + roof parapet
            mesh.box(bx, h * 0.5f, bz - 1f, w, h, d, wallCol)
            mesh.box(bx, h + 0.45f, bz - 1f, w + 0.8f, 0.9f, d + 0.8f, accentCol)
            // Large glowing storefront windows (+Z facing street/player!)
            mesh.box(bx - 3.6f, 2.3f, bz + 4.1f, 3.8f, 3.2f, 0.25f, 0xFFFFE3A3.toInt(), emissive = 0.85f)
            mesh.box(bx + 3.6f, 2.3f, bz + 4.1f, 3.8f, 3.2f, 0.25f, 0xFFFFE3A3.toInt(), emissive = 0.85f)
            // Entry doorway recessed glow
            mesh.box(bx, 1.9f, bz + 4.08f, 2.4f, 3.6f, 0.22f, 0xFF1A222D.toInt())
            mesh.box(bx, 3.9f, bz + 4.25f, 2.8f, 0.45f, 0.35f, accentCol, emissive = 0.95f)
            // Striped / solid awning over entrance
            mesh.box(bx, 4.15f, bz + 5.6f, w + 0.4f, 0.45f, 3.2f, awningCol)
            // Bright neon rooftop sign bar
            mesh.box(bx, h + 1.85f, bz + 3.8f, 8.8f, 1.6f, 0.6f, accentCol, emissive = 1.0f)

            // Outdoor cafe tables & chairs (low-poly!)
            if (hasTables) {
                for (tx in listOf(-4.2f, 4.2f)) {
                    mesh.box(bx + tx, 0.85f, bz + 7.2f, 1.4f, 0.14f, 1.4f, 0xFF9C6644.toInt())
                    mesh.box(bx + tx, 0.42f, bz + 7.2f, 0.25f, 0.82f, 0.25f, 0xFF2B2D42.toInt())
                    mesh.box(bx + tx - 1.0f, 0.50f, bz + 7.2f, 0.45f, 0.45f, 0.45f, awningCol)
                    mesh.box(bx + tx + 1.0f, 0.50f, bz + 7.2f, 0.45f, 0.45f, 0.45f, awningCol)
                }
            }

            // Glowing interactive entrance ring right in front of the door
            val entryZ = bz + 7.4f
            mesh.ringY(bx, entryZ, 0.11f, 1.55f, 2.15f, 16, ringCol, emissive = 1.0f)
            mesh.ringY(bx, entryZ, 0.12f, 0.0f, 0.95f, 12, ringCol, emissive = 0.55f)

            colliders.add(Aabb(bx - w * 0.5f, 0f, bz - 6.1f, bx + w * 0.5f, h + 1.5f, bz + 4.3f))
            footprints.add(MapBuildingFootprint(bx - w * 0.5f, bz - 6.1f, bx + w * 0.5f, bz + 4.3f, type.colorHex))
            // Keep patrons strolling right outside!
            npcSpawns.add(Pair(bx + 5.2f, bz + 8.8f))
            npcSpawns.add(Pair(bx - 5.2f, bz + 8.5f))

            list.add(VenueSpot(id, name, type, bx, entryZ, 0f))
        }

        // 1. Milliy Osh Kafesi (right across Amir Temur SW walkway — player sees it right away!)
        buildShop(
            id = "cafe_osh",
            name = "Milliy Osh Kafesi",
            type = VenueType.CAFE,
            bx = -34f, bz = 59f,
            wallCol = 0xFFF2E2CA.toInt(),
            accentCol = 0xFFF97316.toInt(),
            awningCol = 0xFFC2410C.toInt(),
            ringCol = 0xFFFF9800.toInt(),
            hasTables = true,
        )

        // 2. Cyber Arena Kompyuterxona (SE across Amir Temur walkway!)
        buildShop(
            id = "pc_club",
            name = "Cyber Kompyuterxona",
            type = VenueType.PC_CLUB,
            bx = 34f, bz = 59f,
            wallCol = 0xFF1F2937.toInt(),
            accentCol = 0xFF06B6D4.toInt(),
            awningCol = 0xFF0E7490.toInt(),
            ringCol = 0xFF22D3EE.toInt(),
            hasTables = false,
        )

        // 3. Toshkent Moda — Kiyim Do'koni (West boulevard near square!)
        buildShop(
            id = "clothing_shop",
            name = "Toshkent Moda (Kiyim)",
            type = VenueType.CLOTHING_SHOP,
            bx = -60f, bz = 27f,
            wallCol = 0xFFF7F2F5.toInt(),
            accentCol = 0xFFEC4899.toInt(),
            awningCol = 0xFFBE185D.toInt(),
            ringCol = 0xFFF472B6.toInt(),
            hasTables = false,
        )

        // 4. Chorsu Somsa & Choyxona (near Chorsu Bazaar)
        buildShop(
            id = "cafe_chorsu",
            name = "Chorsu Choyxonasi",
            type = VenueType.CAFE,
            bx = -190f, bz = -43f,
            wallCol = 0xFFEDE0C8.toInt(),
            accentCol = 0xFF14B8A6.toInt(),
            awningCol = 0xFF0F766E.toInt(),
            ringCol = 0xFFF97316.toInt(),
            hasTables = true,
        )

            // 5. Teleminora Bistro Cafe (near TV Tower park)
        buildShop(
            id = "cafe_tower",
            name = "Teleminora Bistro",
            type = VenueType.CAFE,
            bx = 34f, bz = -224f,
            wallCol = 0xFFEAE3D7.toInt(),
            accentCol = 0xFFF59E0B.toInt(),
            awningCol = 0xFFB45309.toInt(),
            ringCol = 0xFFFFB703.toInt(),
            hasTables = true,
        )

        return list
    }

    private fun buildExtraHouses(
        mesh: MeshBuilder,
        colliders: MutableList<Aabb>,
        footprints: MutableList<MapBuildingFootprint>,
        npcSpawns: MutableList<Pair<Float, Float>>,
        carSpawns: MutableList<Triple<Float, Float, Float>>,
        rng: Random,
    ) {
        // Dense Tashkent residential neighborhoods & mid-rise buildings filling outer blocks
        val domCols = intArrayOf(
            0xFFEAE2D3.toInt(), 0xFFD4E0E8.toInt(), 0xFFE5D2C4.toInt(),
            0xFFD9E3D8.toInt(), 0xFFCBD5E1.toInt(), 0xFFF1E6D6.toInt(),
        )
        val extraBlocks = listOf(
            // North-Central near TV Tower
            Triple(-72f, -215f, 22f), Triple(72f, -215f, 24f),
            Triple(-118f, -268f, 28f), Triple(118f, -268f, 26f),
            Triple(-188f, -215f, 20f), Triple(188f, -215f, 18f),
            Triple(245f, -215f, 16f), Triple(-245f, -215f, 22f),
            // Inner avenues residential fill
            Triple(-118f, 122f, 20f), Triple(118f, 122f, 22f),
            Triple(-118f, -118f, 18f), Triple(118f, -118f, 24f),
            Triple(62f, 52f, 15f), Triple(-62f, -52f, 16f),
            // West Domlar expansion
            Triple(-295f, 18f, 26f), Triple(-345f, -55f, 24f),
            Triple(-345f, -110f, 22f), Triple(-195f, 245f, 28f),
            // South-East & East expansion
            Triple(205f, 195f, 14f), Triple(260f, 195f, 16f),
            Triple(205f, 255f, 18f), Triple(260f, 255f, 14f),
        )
        extraBlocks.forEachIndexed { i, (bx, bz, bh) ->
            val w = 19f + (i % 3) * 4f
            val d = 16f + ((i + 1) % 2) * 4f
            val col = domCols[i % domCols.size]
            mesh.box(bx, bh * 0.5f, bz, w, bh, d, col)
            // Snowy white rooftop blanket!
            mesh.box(bx, bh + 0.55f, bz, w + 0.7f, 1.1f, d + 0.7f, 0xFFF1F5F9.toInt())
            // Warm glowing apartment windows
            val winY = bh * 0.55f
            val winCol = if (rng.nextFloat() < 0.72f) 0xFFFFDF94.toInt() else 0xFF334E68.toInt()
            mesh.box(bx, winY, bz + d * 0.5f + 0.2f, w - 3f, bh * 0.52f, 0.35f, winCol, emissive = 0.72f)
            mesh.box(bx, winY, bz - d * 0.5f - 0.2f, w - 3f, bh * 0.52f, 0.35f, winCol, emissive = 0.72f)
            if (i % 3 == 0) {
                carSpawns.add(Triple(bx, bz + d * 0.5f + 4.5f, PI.toFloat() * 0.5f))
            }
            npcSpawns.add(Pair(bx + 4f, bz + d * 0.5f + 4.5f))
            colliders.add(Aabb(bx - w * 0.5f, 0f, bz - d * 0.5f, bx + w * 0.5f, bh + 1.5f, bz + d * 0.5f))
            footprints.add(MapBuildingFootprint(bx - w * 0.5f, bz - d * 0.5f, bx + w * 0.5f, bz + d * 0.5f, 0xFF94A3B8))
        }
    }

    private fun buildNewYearDecorations(
        mesh: MeshBuilder,
        colliders: MutableList<Aabb>,
        npcSpawns: MutableList<Pair<Float, Float>>,
    ) {
        // Light snowy winter dusting across central park & plaza edges (low vertex count!)
        mesh.ringY(0f, 0f, 0.125f, 14.5f, 24.0f, 24, 0xFFEAF2F8.toInt())

        // 1. GIANT ICONIC NEW YEAR TREE (Toshkent Archasi) at Amir Temur Square entrance!
        addDecoratedArcha(mesh, -16f, 49f, scale = 2.65f, isGrand = true)
        colliders.add(Aabb(-19.5f, 0f, 45.5f, -12.5f, 16f, 52.5f))
        // Crowd celebrating right around the Grand Archa!
        for (i in 0 until 8) {
            val a = i * (2f * PI.toFloat() / 8f)
            npcSpawns.add(Pair(-16f + cos(a) * 6.8f, 49f + sin(a) * 6.8f))
        }

        // Second tall festive tree symmetrically across the walkway
        addDecoratedArcha(mesh, 16f, 49f, scale = 2.0f, isGrand = true)
        colliders.add(Aabb(13.2f, 0f, 46.2f, 18.8f, 12f, 51.8f))
        for (i in 0 until 5) {
            val a = i * (2f * PI.toFloat() / 5f)
            npcSpawns.add(Pair(16f + cos(a) * 5.8f, 49f + sin(a) * 5.8f))
        }

        // 2. Dozens of decorated Archalar (pine trees) lining Amir Temur Square, avenues & venues!
        val archaSpots = listOf(
            // Around Amir Temur roundabout inner ring
            Pair(-20f, 18f), Pair(20f, 18f), Pair(-20f, -18f), Pair(20f, -18f),
            Pair(0f, -24f), Pair(-24f, 0f), Pair(24f, 0f),
            // Right outside Cafes, Kompyuterxona, Kiyim Do'koni
            Pair(-42f, 65f), Pair(-26f, 65f),
            Pair(26f, 65f), Pair(42f, 65f),
            Pair(-68f, 34f), Pair(-52f, 34f),
            Pair(-198f, -38f), Pair(-182f, -38f),
            Pair(26f, -218f), Pair(42f, -218f),
            // Along Grand Amir Temur Boulevard
            Pair(-14f, 82f), Pair(14f, 82f), Pair(-14f, 118f), Pair(14f, 118f),
            Pair(-14f, -72f), Pair(14f, -72f), Pair(-14f, -110f), Pair(14f, -110f),
            // Along East-West avenue
            Pair(68f, 14f), Pair(68f, -14f), Pair(-82f, 14f), Pair(-82f, -14f),
            // TV Tower park festive ring
            Pair(-22f, -238f), Pair(22f, -238f), Pair(-30f, -268f), Pair(30f, -268f),
            // Chorsu Bazaar & Domlar & Villalar & Dachalar
            Pair(-200f, -68f), Pair(-250f, -68f),
            Pair(-178f, 65f), Pair(-232f, 65f),
            Pair(-18f, 185f), Pair(18f, 185f),
            Pair(182f, 22f), Pair(230f, 22f),
        )
        archaSpots.forEachIndexed { idx, (ax, az) ->
            addDecoratedArcha(mesh, ax, az, scale = 0.95f + (idx % 3) * 0.18f, isGrand = false)
            if (idx % 3 == 0) {
                npcSpawns.add(Pair(ax + 3.2f, az + 2.8f))
            }
        }
    }

    private fun addDecoratedArcha(mesh: MeshBuilder, x: Float, z: Float, scale: Float, isGrand: Boolean) {
        val trunkH = 1.6f * scale
        mesh.frustum(x, 0f, z, 0.35f * scale, 0.25f * scale, trunkH, 5, 0xFF5D4037.toInt())
        val tiers = if (isGrand) 5 else 3
        val greenDark = 0xFF14532D.toInt()
        val greenMid = 0xFF166534.toInt()
        var y = trunkH * 0.7f
        for (t in 0 until tiers) {
            val frac = 1f - t.toFloat() / (tiers + 0.5f)
            val r0 = 2.0f * scale * frac
            val r1 = 0.35f * scale * frac
            val h = 1.85f * scale
            mesh.frustum(x, y, z, r0, r1, h, 6, if (t % 2 == 0) greenDark else greenMid)
            // Snowy frosted rim ring
            mesh.ringY(x, z, y + 0.06f, r0 * 0.85f, r0 * 1.04f, 6, 0xFFF1F5F9.toInt())
            // Glowing festive New Year ornaments (red, gold, cyan lights!)
            val bulbCols = intArrayOf(0xFFEF4444.toInt(), 0xFFFACC15.toInt(), 0xFF38BDF8.toInt(), 0xFFEC4899.toInt())
            val bCount = if (isGrand) 6 else 4
            for (b in 0 until bCount) {
                val a = b * (2f * PI.toFloat() / bCount) + t * 0.55f
                val bx = x + cos(a) * (r0 * 0.82f)
                val bz = z + sin(a) * (r0 * 0.82f)
                val bs = if (isGrand) 0.28f * scale * 0.55f else 0.26f
                mesh.box(bx, y + 0.38f * scale, bz, bs, bs, bs, bulbCols[(b + t) % bulbCols.size], emissive = 1.0f)
            }
            y += h * 0.72f
        }
        // Bright golden star topper on top of the Archa!
        val starSz = (if (isGrand) 0.85f else 0.48f) * scale * 0.5f
        mesh.box(x, y + starSz * 1.1f, z, starSz * 1.1f, starSz * 1.1f, starSz * 0.45f, 0xFFFDE047.toInt(), emissive = 1.0f)
        mesh.box(x, y + starSz * 1.1f, z, starSz * 0.45f, starSz * 1.1f, starSz * 1.1f, 0xFFFACC15.toInt(), emissive = 1.0f)

        // Colorful wrapped gift boxes under the Grand Archalar!
        if (isGrand) {
            mesh.box(x - 1.6f, 0.55f, z + 1.5f, 1.0f, 1.1f, 1.0f, 0xFFDC2626.toInt(), emissive = 0.25f)
            mesh.box(x + 1.4f, 0.45f, z + 1.6f, 0.9f, 0.9f, 0.9f, 0xFF2563EB.toInt(), emissive = 0.25f)
            mesh.box(x + 0.2f, 0.40f, z + 2.1f, 0.8f, 0.8f, 0.8f, 0xFFFACC15.toInt(), emissive = 0.25f)
        }
    }
}
