package com.example.world

import com.example.engine.GpuMesh
import com.example.engine.MeshBuilder
import java.nio.ByteBuffer
import java.nio.ByteOrder

enum class District(val titleResName: String) {
    AMIR_TEMUR_SQUARE("Amir Temur xiyoboni"),
    TV_TOWER("O'zbekiston teleminorasi"),
    DOMLAR("Domlar massivi"),
    VILLALAR("Villa kvartali"),
    DACHALAR("Dachalar hududi"),
    CHORSU("Chorsu bozori"),
    CENTER("Toshkent markazi"),
}

data class Aabb(
    val minX: Float,
    val minY: Float,
    val minZ: Float,
    val maxX: Float,
    val maxY: Float,
    val maxZ: Float,
) {
    fun overlapsCircleXZ(cx: Float, cz: Float, r: Float): Boolean {
        val closestX = cx.coerceIn(minX, maxX)
        val closestZ = cz.coerceIn(minZ, maxZ)
        val dx = cx - closestX
        val dz = cz - closestZ
        return dx * dx + dz * dz < r * r
    }
}

enum class VenueType(val label: String, val colorHex: Long) {
    CAFE("Kafe", 0xFFF97316),
    PC_CLUB("Kompyuterxona", 0xFF06B6D4),
    CLOTHING_SHOP("Kiyim do'koni", 0xFFEC4899),
}

data class VenueSpot(
    val id: String,
    val name: String,
    val type: VenueType,
    val x: Float,
    val z: Float,
    val entryYaw: Float,
    val interactRadius: Float = 6.2f,
)

data class LandmarkTeleport(
    val id: String,
    val label: String,
    val district: District,
    val x: Float,
    val z: Float,
    val yaw: Float,
    val colorHex: Long,
)

data class TrafficRoute(
    val points: List<Pair<Float, Float>>,
)

data class MapRoadLine(
    val x0: Float,
    val z0: Float,
    val x1: Float,
    val z1: Float,
    val width: Float,
)

data class MapBuildingFootprint(
    val minX: Float,
    val minZ: Float,
    val maxX: Float,
    val maxZ: Float,
    val colorHex: Long,
)

/**
 * Pure CPU-built world data created on a background thread so the first OpenGL frame renders
 * immediately without blocking Android's SurfaceSyncGroup.
 */
class WorldCpuData(
    private val staticRaw: FloatArray,
    private val staticVerts: Int,
    private val waterRaw: FloatArray,
    private val waterVerts: Int,
    private val beaconRaw: FloatArray,
    private val beaconVerts: Int,
    val colliders: List<Aabb>,
    val roadLines: List<MapRoadLine>,
    val footprints: List<MapBuildingFootprint>,
    val trafficRoutes: List<TrafficRoute>,
    val landmarks: List<LandmarkTeleport>,
    val venues: List<VenueSpot>,
    val npcSpawns: List<Pair<Float, Float>>,
    val carSpawns: List<Triple<Float, Float, Float>>,
) {
    fun uploadToGpu(): BuiltWorld {
        val sMesh = createAndUpload(staticRaw, staticVerts)
        val wMesh = createAndUpload(waterRaw, waterVerts)
        val bMesh = createAndUpload(beaconRaw, beaconVerts)
        return BuiltWorld(
            staticMesh = sMesh,
            waterMesh = wMesh,
            beaconMesh = bMesh,
            colliders = colliders,
            roadLines = roadLines,
            footprints = footprints,
            trafficRoutes = trafficRoutes,
            landmarks = landmarks,
            venues = venues,
            npcSpawns = npcSpawns,
            carSpawns = carSpawns,
        )
    }

    private fun createAndUpload(raw: FloatArray, count: Int): GpuMesh {
        val used = count * MeshBuilder.FLOATS_PER_VERTEX
        val bb = ByteBuffer.allocateDirect(used * 4).order(ByteOrder.nativeOrder())
        val fb = bb.asFloatBuffer()
        fb.put(raw, 0, used)
        fb.position(0)
        return GpuMesh(count, fb).also { it.uploadToGpu() }
    }
}

class BuiltWorld(
    val staticMesh: GpuMesh,
    val waterMesh: GpuMesh,
    val beaconMesh: GpuMesh,
    val colliders: List<Aabb>,
    val roadLines: List<MapRoadLine>,
    val footprints: List<MapBuildingFootprint>,
    val trafficRoutes: List<TrafficRoute>,
    val landmarks: List<LandmarkTeleport>,
    val venues: List<VenueSpot>,
    val npcSpawns: List<Pair<Float, Float>>,
    val carSpawns: List<Triple<Float, Float, Float>>,
) {
    companion object {
        const val WORLD_HALF = 470f
        const val CANAL_Z = -172f
        const val CANAL_HALF_W = 12f
        const val ROUNDABOUT_INNER_R = 26f
        const val ROUNDABOUT_OUTER_R = 46f

        fun detectDistrict(x: Float, z: Float): District {
            val dCenterSq = x * x + z * z
            if (dCenterSq < 66f * 66f) return District.AMIR_TEMUR_SQUARE
            val dTowerSq = x * x + (z + 265f) * (z + 265f)
            if (dTowerSq < 88f * 88f) return District.TV_TOWER
            val dChorsuSq = (x + 225f) * (x + 225f) + (z + 82f) * (z + 82f)
            if (dChorsuSq < 70f * 70f) return District.CHORSU
            if (x < -158f && z > 10f && z < 285f) return District.DOMLAR
            if (x > 165f && z > -155f && z < 165f) return District.DACHALAR
            if (z > 150f && x > -150f && x < 160f) return District.VILLALAR
            return District.CENTER
        }
    }

    fun isWalkableOverCanal(x: Float, z: Float): Boolean {
        if (z < CANAL_Z - CANAL_HALF_W || z > CANAL_Z + CANAL_HALF_W) return true
        return kotlin.math.abs(x) < 12f ||
            kotlin.math.abs(x + 150f) < 11f ||
            kotlin.math.abs(x - 150f) < 11f
    }

    fun release() {
        staticMesh.release()
        waterMesh.release()
        beaconMesh.release()
    }
}
