package com.example.game

import com.example.engine.GpuMesh
import com.example.engine.MeshBuilder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

/**
 * Generates authentic Uzbek car silhouettes (Cobalt, Nexia 3, Gentra, Malibu, Damas, Spark, Matiz).
 * - Undamaged cars share 1 GPU template mesh per CarType (near-zero startup time & memory!).
 * - The moment a car takes crash/bullet damage, it lazily allocates a personal deformed mesh
 *   with real-time 6-zone vertex crumpling ("mashinalar pachoq bo'lishi")!
 */
object CarMeshFactory {

    private var _wheelMesh: GpuMesh? = null
    val wheelMesh: GpuMesh
        get() {
            var m = _wheelMesh
            if (m == null) {
                m = MeshBuilder(140).apply {
                    wheelX(0f, 0f, 0f, 1f, 0.28f, 10, 0xFF181A1F.toInt(), 0xFFD0D5DD.toInt())
                }.build().also { it.uploadToGpu() }
                _wheelMesh = m
            }
            return m
        }

    private val templateMeshes = HashMap<Long, GpuMesh>()

    fun resetGpuResources() {
        _wheelMesh?.release()
        _wheelMesh = null
        templateMeshes.values.forEach { it.release() }
        templateMeshes.clear()
    }

    fun hasDamage(car: CarEntity): Boolean =
        car.exploded || car.health < 99.5f ||
            car.dentFL > 0.01f || car.dentFR > 0.01f ||
            car.dentRL > 0.01f || car.dentRR > 0.01f ||
            car.dentHood > 0.01f || car.dentRoof > 0.01f

    /**
     * Returns cached or deformed GpuMesh with zero heap allocations per frame.
     */
    fun getMeshForCar(car: CarEntity): GpuMesh {
        if (!hasDamage(car)) {
            val policeBit = if (car.isPolice) (1L shl 40) else 0L
            val key = (car.type.ordinal.toLong() shl 32) or policeBit or (car.colorHex.toLong() and 0xFFFFFFFFL)
            var shared = templateMeshes[key]
            if (shared == null) {
                val base = buildBaseCarVertices(car.type, car.colorHex, car.isPolice)
                val vCount = base.size / MeshBuilder.FLOATS_PER_VERTEX
                val bb = ByteBuffer.allocateDirect(base.size * 4).order(ByteOrder.nativeOrder())
                val fb = bb.asFloatBuffer()
                fb.put(base)
                fb.position(0)
                shared = GpuMesh(vCount, fb).also { it.uploadToGpu() }
                templateMeshes[key] = shared
            }
            return shared
        }

        if (car.bodyMesh == null) {
            val base = buildBaseCarVertices(car.type, car.colorHex, car.isPolice)
            car.baseVertices = base
            car.workVertices = base.copyOf()
            val vCount = base.size / MeshBuilder.FLOATS_PER_VERTEX
            val bb = ByteBuffer.allocateDirect(base.size * 4).order(ByteOrder.nativeOrder())
            val fb = bb.asFloatBuffer()
            fb.put(base)
            fb.position(0)
            car.bodyMesh = GpuMesh(vCount, fb).also { it.uploadToGpu() }
            car.deformDirty = true
        }
        if (car.deformDirty) {
            applyDeformation(car)
            car.deformDirty = false
        }
        return car.bodyMesh!!
    }

    private fun applyDeformation(car: CarEntity) {
        val base = car.baseVertices ?: return
        val work = car.workVertices ?: return
        val mesh = car.bodyMesh ?: return
        val vCount = base.size / MeshBuilder.FLOATS_PER_VERTEX
        val hl = car.type.length * 0.5f
        val hw = car.type.width * 0.5f

        val scorch = if (car.exploded) 0.16f else (1f - ((100f - car.health) / 150f).coerceIn(0f, 0.45f))

        for (i in 0 until vCount) {
            val o = i * MeshBuilder.FLOATS_PER_VERTEX
            var x = base[o]
            var y = base[o + 1]
            var z = base[o + 2]
            val nx = base[o + 3]
            val ny = base[o + 4]
            val nz = base[o + 5]
            var r = base[o + 6]
            var g = base[o + 7]
            var b = base[o + 8]
            var em = base[o + 9]

            val zNorm = (z / hl).coerceIn(-1f, 1f)
            val xNorm = (x / hw).coerceIn(-1f, 1f)
            val ripple = sin(x * 7.5f + y * 9.2f + z * 6.4f) * 0.08f

            if (zNorm < -0.25f) {
                val fWeight = (-zNorm - 0.25f) / 0.75f
                if (xNorm < 0f) {
                    val d = car.dentFL * fWeight
                    z += d * 0.52f; x += d * 0.22f; y += d * (0.14f + ripple)
                } else {
                    val d = car.dentFR * fWeight
                    z += d * 0.52f; x -= d * 0.22f; y += d * (0.14f + ripple)
                }
                if (y > 0.72f && abs(xNorm) < 0.85f && zNorm > -0.92f) {
                    y += car.dentHood * 0.28f * fWeight
                    z += car.dentHood * 0.14f
                }
            }
            if (zNorm > 0.25f) {
                val rWeight = (zNorm - 0.25f) / 0.75f
                if (xNorm < 0f) {
                    val d = car.dentRL * rWeight
                    z -= d * 0.44f; x += d * 0.18f; y += d * (0.08f + ripple)
                } else {
                    val d = car.dentRR * rWeight
                    z -= d * 0.44f; x -= d * 0.18f; y += d * (0.08f + ripple)
                }
            }
            if (y > car.type.bodyHeight + 0.35f) {
                y -= car.dentRoof * (0.28f + abs(ripple) * 0.4f)
                x += car.dentRoof * ripple * 0.8f
            }

            val localDmg = max(
                if (zNorm < 0f) (if (xNorm < 0f) car.dentFL else car.dentFR)
                else (if (xNorm < 0f) car.dentRL else car.dentRR),
                car.dentRoof * 0.6f,
            )
            val dark = (1f - localDmg * 0.32f) * scorch
            r *= dark; g *= dark; b *= dark
            if (car.exploded) {
                em = 0f
            } else if (car.health < 45f && zNorm < -0.5f && em < 0.1f) {
                r *= 0.82f; g *= 0.82f; b *= 0.82f
            }

            work[o] = x; work[o + 1] = y; work[o + 2] = z
            work[o + 3] = nx; work[o + 4] = ny; work[o + 5] = nz
            work[o + 6] = r.coerceIn(0f, 1f)
            work[o + 7] = g.coerceIn(0f, 1f)
            work[o + 8] = b.coerceIn(0f, 1f)
            work[o + 9] = em
        }

        mesh.updateDynamic(work, vCount)
    }

    private fun buildBaseCarVertices(type: CarType, bodyHex: Int, isPolice: Boolean): FloatArray {
        val m = MeshBuilder(820)
        val w = type.width
        val l = type.length
        val bh = type.bodyHeight
        val ch = type.cabinHeight
        val baseY = type.wheelRadius * 0.82f
        val glass = 0xFF1E2D3D.toInt()
        val trim = 0xFF20242A.toInt()
        val headlight = 0xFFFFF4C2.toInt()
        val taillight = 0xFFE62B1E.toInt()
        val plate = 0xFFF4F6F8.toInt()

        val segZ = 3
        val segL = l / segZ
        for (iz in 0 until segZ) {
            val zCenter = -l * 0.5f + segL * (iz + 0.5f)
            val hMul = if (iz == 0 && !type.isVan) 0.90f else if (iz == 2 && !type.isVan && !type.isHatch) 0.93f else 1.0f
            m.box(0f, baseY + bh * hMul * 0.5f, zCenter, w, bh * hMul, segL + 0.02f, bodyHex)
        }

        val bCol = if (type == CarType.DAMAS) 0xFF262A30.toInt() else trim
        m.box(0f, baseY + 0.14f, -l * 0.5f - 0.07f, w * 0.98f, 0.24f, 0.20f, bCol)
        m.box(0f, baseY + 0.15f, l * 0.5f + 0.07f, w * 0.98f, 0.25f, 0.20f, bCol)

        val cabL = when {
            type.isVan -> l * 0.90f
            type.isHatch -> l * 0.62f
            else -> l * 0.50f
        }
        val cabZ = when {
            type.isVan -> 0.08f
            type.isHatch -> 0.26f
            else -> 0.16f
        }
        val cabY = baseY + bh + ch * 0.45f
        m.box(0f, cabY, cabZ, w * 0.86f, ch * 0.82f, cabL, glass)
        m.box(0f, baseY + bh + ch * 0.90f, cabZ + (if (type.isVan) 0f else 0.04f), w * 0.84f, 0.14f, cabL * 0.88f, bodyHex)
        m.box(-w * 0.42f, cabY, cabZ - cabL * 0.42f, 0.10f, ch * 0.85f, 0.14f, bodyHex)
        m.box(w * 0.42f, cabY, cabZ - cabL * 0.42f, 0.10f, ch * 0.85f, 0.14f, bodyHex)
        m.box(-w * 0.42f, cabY, cabZ + cabL * 0.42f, 0.10f, ch * 0.85f, 0.18f, bodyHex)
        m.box(w * 0.42f, cabY, cabZ + cabL * 0.42f, 0.10f, ch * 0.85f, 0.18f, bodyHex)

        m.box(-w * 0.54f, baseY + bh + 0.12f, cabZ - cabL * 0.34f, 0.16f, 0.11f, 0.14f, bodyHex)
        m.box(w * 0.54f, baseY + bh + 0.12f, cabZ - cabL * 0.34f, 0.16f, 0.11f, 0.14f, bodyHex)

        m.box(0f, baseY + bh * 0.38f, -l * 0.5f - 0.02f, w * 0.52f, bh * 0.28f, 0.08f, 0xFF14171C.toInt())

        m.box(-w * 0.34f, baseY + bh * 0.50f, -l * 0.5f - 0.03f, 0.36f, 0.17f, 0.08f, headlight, emissive = 1.0f)
        m.box(w * 0.34f, baseY + bh * 0.50f, -l * 0.5f - 0.03f, 0.36f, 0.17f, 0.08f, headlight, emissive = 1.0f)

        m.box(-w * 0.34f, baseY + bh * 0.54f, l * 0.5f + 0.03f, 0.38f, 0.18f, 0.08f, taillight, emissive = 0.9f)
        m.box(w * 0.34f, baseY + bh * 0.54f, l * 0.5f + 0.03f, 0.38f, 0.18f, 0.08f, taillight, emissive = 0.9f)

        m.box(0f, baseY + 0.18f, -l * 0.5f - 0.18f, 0.56f, 0.13f, 0.03f, plate)
        m.box(0.24f, baseY + 0.18f, -l * 0.5f - 0.19f, 0.08f, 0.13f, 0.03f, 0xFF0099B5.toInt())
        m.box(0f, baseY + 0.20f, l * 0.5f + 0.18f, 0.56f, 0.13f, 0.03f, plate)
        m.box(-0.24f, baseY + 0.20f, l * 0.5f + 0.19f, 0.08f, 0.13f, 0.03f, 0xFF0099B5.toInt())

        if (type == CarType.DAMAS) {
            m.box(-w * 0.505f, baseY + bh * 0.68f, 0f, 0.03f, 0.09f, l * 0.94f, 0xFF0077B6.toInt())
            m.box(w * 0.505f, baseY + bh * 0.68f, 0f, 0.03f, 0.09f, l * 0.94f, 0xFF0077B6.toInt())
        }

        // Authentic Uzbek Militsiya / YPX patrol livery & roof lightbar!
        if (isPolice) {
            val pBlue = 0xFF1D4ED8.toInt()
            m.box(-w * 0.505f, baseY + bh * 0.58f, 0f, 0.04f, 0.16f, l * 0.94f, pBlue)
            m.box(w * 0.505f, baseY + bh * 0.58f, 0f, 0.04f, 0.16f, l * 0.94f, pBlue)
            val barY = baseY + bh + ch + 0.11f
            m.box(-0.32f, barY, cabZ, 0.44f, 0.14f, 0.24f, 0xFFEF4444.toInt(), emissive = 1.0f)
            m.box(0.32f, barY, cabZ, 0.44f, 0.14f, 0.24f, 0xFF3B82F6.toInt(), emissive = 1.0f)
        }

        return m.toRawFloatArray()
    }
}
