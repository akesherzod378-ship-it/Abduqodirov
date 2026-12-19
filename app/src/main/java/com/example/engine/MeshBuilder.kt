package com.example.engine

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Interleaved vertex format: pos(3) + normal(3) + color(3) + emissive(1) = 10 floats (40 bytes).
 */
class GpuMesh(val vertexCount: Int, val buffer: FloatBuffer) {
    private var vboId: Int = 0

    fun uploadToGpu() {
        if (vertexCount == 0) return
        val ids = IntArray(1)
        GLES20.glGenBuffers(1, ids, 0)
        vboId = ids[0]
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
        buffer.position(0)
        GLES20.glBufferData(
            GLES20.GL_ARRAY_BUFFER,
            vertexCount * MeshBuilder.STRIDE_BYTES,
            buffer,
            GLES20.GL_STATIC_DRAW,
        )
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    fun updateDynamic(data: FloatArray, newVertexCount: Int) {
        buffer.position(0)
        buffer.put(data, 0, newVertexCount * MeshBuilder.FLOATS_PER_VERTEX)
        buffer.position(0)
        if (vboId != 0) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
            GLES20.glBufferSubData(
                GLES20.GL_ARRAY_BUFFER,
                0,
                newVertexCount * MeshBuilder.STRIDE_BYTES,
                buffer,
            )
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        }
    }

    fun bindAndDraw(
        posLoc: Int,
        normLoc: Int,
        colLoc: Int,
        emissiveLoc: Int,
        mode: Int = GLES20.GL_TRIANGLES,
        overrideCount: Int = vertexCount,
    ) {
        if (overrideCount <= 0) return
        if (vboId != 0) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
            GLES20.glEnableVertexAttribArray(posLoc)
            GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, MeshBuilder.STRIDE_BYTES, 0)
            if (normLoc >= 0) {
                GLES20.glEnableVertexAttribArray(normLoc)
                GLES20.glVertexAttribPointer(normLoc, 3, GLES20.GL_FLOAT, false, MeshBuilder.STRIDE_BYTES, 12)
            }
            if (colLoc >= 0) {
                GLES20.glEnableVertexAttribArray(colLoc)
                GLES20.glVertexAttribPointer(colLoc, 3, GLES20.GL_FLOAT, false, MeshBuilder.STRIDE_BYTES, 24)
            }
            if (emissiveLoc >= 0) {
                GLES20.glEnableVertexAttribArray(emissiveLoc)
                GLES20.glVertexAttribPointer(emissiveLoc, 1, GLES20.GL_FLOAT, false, MeshBuilder.STRIDE_BYTES, 36)
            }
            GLES20.glDrawArrays(mode, 0, overrideCount)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        } else {
            buffer.position(0)
            GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, MeshBuilder.STRIDE_BYTES, buffer)
            GLES20.glEnableVertexAttribArray(posLoc)
            if (normLoc >= 0) {
                buffer.position(3)
                GLES20.glVertexAttribPointer(normLoc, 3, GLES20.GL_FLOAT, false, MeshBuilder.STRIDE_BYTES, buffer)
                GLES20.glEnableVertexAttribArray(normLoc)
            }
            if (colLoc >= 0) {
                buffer.position(6)
                GLES20.glVertexAttribPointer(colLoc, 3, GLES20.GL_FLOAT, false, MeshBuilder.STRIDE_BYTES, buffer)
                GLES20.glEnableVertexAttribArray(colLoc)
            }
            if (emissiveLoc >= 0) {
                buffer.position(9)
                GLES20.glVertexAttribPointer(emissiveLoc, 1, GLES20.GL_FLOAT, false, MeshBuilder.STRIDE_BYTES, buffer)
                GLES20.glEnableVertexAttribArray(emissiveLoc)
            }
            GLES20.glDrawArrays(mode, 0, overrideCount)
        }
    }

    fun release() {
        if (vboId != 0) {
            GLES20.glDeleteBuffers(1, intArrayOf(vboId), 0)
            vboId = 0
        }
    }
}

class MeshBuilder(initialVertices: Int = 1024) {
    companion object {
        const val FLOATS_PER_VERTEX = 10
        const val STRIDE_BYTES = FLOATS_PER_VERTEX * 4

        fun rgb(hex: Int): FloatArray = floatArrayOf(
            ((hex shr 16) and 0xFF) / 255f,
            ((hex shr 8) and 0xFF) / 255f,
            (hex and 0xFF) / 255f,
        )
    }

    private var data = FloatArray(initialVertices * FLOATS_PER_VERTEX)
    var vertexCount = 0
        private set

    private fun ensureCapacity(extraVertices: Int) {
        val needed = (vertexCount + extraVertices) * FLOATS_PER_VERTEX
        if (needed > data.size) {
            var newSize = data.size * 2
            while (newSize < needed) newSize *= 2
            data = data.copyOf(newSize)
        }
    }

    fun vertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f,
    ) {
        ensureCapacity(1)
        val i = vertexCount * FLOATS_PER_VERTEX
        data[i] = x
        data[i + 1] = y
        data[i + 2] = z
        data[i + 3] = nx
        data[i + 4] = ny
        data[i + 5] = nz
        data[i + 6] = r
        data[i + 7] = g
        data[i + 8] = b
        data[i + 9] = emissive
        vertexCount++
    }

    fun tri(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f,
    ) {
        val ux = x2 - x1; val uy = y2 - y1; val uz = z2 - z1
        val vx = x3 - x1; val vy = y3 - y1; val vz = z3 - z1
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz)
        if (len > 1e-6f) {
            nx /= len; ny /= len; nz /= len
        } else {
            ny = 1f
        }
        vertex(x1, y1, z1, nx, ny, nz, r, g, b, emissive)
        vertex(x2, y2, z2, nx, ny, nz, r, g, b, emissive)
        vertex(x3, y3, z3, nx, ny, nz, r, g, b, emissive)
    }

    fun quad(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        x4: Float, y4: Float, z4: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f,
    ) {
        vertex(x1, y1, z1, nx, ny, nz, r, g, b, emissive)
        vertex(x2, y2, z2, nx, ny, nz, r, g, b, emissive)
        vertex(x3, y3, z3, nx, ny, nz, r, g, b, emissive)
        vertex(x1, y1, z1, nx, ny, nz, r, g, b, emissive)
        vertex(x3, y3, z3, nx, ny, nz, r, g, b, emissive)
        vertex(x4, y4, z4, nx, ny, nz, r, g, b, emissive)
    }

    fun flatQuadY(
        x0: Float, z0: Float, x1: Float, z1: Float, y: Float,
        r: Float, g: Float, b: Float, emissive: Float = 0f,
    ) {
        quad(
            x0, y, z0,
            x0, y, z1,
            x1, y, z1,
            x1, y, z0,
            0f, 1f, 0f,
            r, g, b, emissive,
        )
    }

    fun box(
        cx: Float, cy: Float, cz: Float,
        w: Float, h: Float, d: Float,
        hex: Int,
        emissive: Float = 0f,
        shadeTopBottom: Boolean = true,
    ) {
        val c = rgb(hex)
        boxRgb(cx, cy, cz, w, h, d, c[0], c[1], c[2], emissive, shadeTopBottom)
    }

    fun boxRgb(
        cx: Float, cy: Float, cz: Float,
        w: Float, h: Float, d: Float,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f,
        shadeTopBottom: Boolean = true,
    ) {
        val hx = w * 0.5f
        val hy = h * 0.5f
        val hz = d * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz
        val topMul = if (shadeTopBottom) 1.06f else 1f
        val botMul = if (shadeTopBottom) 0.78f else 1f
        val sideMul = if (shadeTopBottom) 0.94f else 1f

        // +Z front
        quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, 1f, r, g, b, emissive)
        // -Z back
        quad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, -1f, r, g, b, emissive)
        // +X right
        quad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1f, 0f, 0f, r * sideMul, g * sideMul, b * sideMul, emissive)
        // -X left
        quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1f, 0f, 0f, r * sideMul, g * sideMul, b * sideMul, emissive)
        // +Y top
        quad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0f, 1f, 0f,
            minOf(1f, r * topMul), minOf(1f, g * topMul), minOf(1f, b * topMul), emissive)
        // -Y bottom
        quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0f, -1f, 0f, r * botMul, g * botMul, b * botMul, emissive)
    }

    /**
     * Rotated box around Y axis (yaw in radians), centered at (cx, cy, cz).
     */
    fun boxYaw(
        cx: Float, cy: Float, cz: Float,
        w: Float, h: Float, d: Float,
        yaw: Float,
        hex: Int,
        emissive: Float = 0f,
    ) {
        val c = rgb(hex)
        val cosY = cos(yaw)
        val sinY = sin(yaw)
        val hx = w * 0.5f
        val hy = h * 0.5f
        val hz = d * 0.5f
        fun tx(lx: Float, lz: Float) = cx + lx * cosY + lz * sinY
        fun tz(lx: Float, lz: Float) = cz - lx * sinY + lz * cosY
        val y0 = cy - hy; val y1 = cy + hy

        // Front (+Z local)
        quad(tx(-hx, hz), y0, tz(-hx, hz), tx(hx, hz), y0, tz(hx, hz), tx(hx, hz), y1, tz(hx, hz), tx(-hx, hz), y1, tz(-hx, hz), sinY, 0f, cosY, c[0], c[1], c[2], emissive)
        // Back (-Z local)
        quad(tx(hx, -hz), y0, tz(hx, -hz), tx(-hx, -hz), y0, tz(-hx, -hz), tx(-hx, -hz), y1, tz(-hx, -hz), tx(hx, -hz), y1, tz(hx, -hz), -sinY, 0f, -cosY, c[0], c[1], c[2], emissive)
        // Right (+X local)
        quad(tx(hx, hz), y0, tz(hx, hz), tx(hx, -hz), y0, tz(hx, -hz), tx(hx, -hz), y1, tz(hx, -hz), tx(hx, hz), y1, tz(hx, hz), cosY, 0f, -sinY, c[0] * 0.92f, c[1] * 0.92f, c[2] * 0.92f, emissive)
        // Left (-X local)
        quad(tx(-hx, -hz), y0, tz(-hx, -hz), tx(-hx, hz), y0, tz(-hx, hz), tx(-hx, hz), y1, tz(-hx, hz), tx(-hx, -hz), y1, tz(-hx, -hz), -cosY, 0f, sinY, c[0] * 0.92f, c[1] * 0.92f, c[2] * 0.92f, emissive)
        // Top
        quad(tx(-hx, hz), y1, tz(-hx, hz), tx(hx, hz), y1, tz(hx, hz), tx(hx, -hz), y1, tz(hx, -hz), tx(-hx, -hz), y1, tz(-hx, -hz), 0f, 1f, 0f, minOf(1f, c[0] * 1.05f), minOf(1f, c[1] * 1.05f), minOf(1f, c[2] * 1.05f), emissive)
    }

    /**
     * Vertical cylinder / frustum (tapered column).
     */
    fun frustum(
        cx: Float, y0: Float, cz: Float,
        r0: Float, r1: Float, height: Float,
        segments: Int, hex: Int,
        capTop: Boolean = true, capBottom: Boolean = false,
        emissive: Float = 0f,
    ) {
        val c = rgb(hex)
        val y1 = y0 + height
        val step = (2.0 * PI / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val cos0 = cos(a0); val sin0 = sin(a0)
            val cos1 = cos(a1); val sin1 = sin(a1)
            val x00 = cx + cos0 * r0; val z00 = cz + sin0 * r0
            val x10 = cx + cos1 * r0; val z10 = cz + sin1 * r0
            val x11 = cx + cos1 * r1; val z11 = cz + sin1 * r1
            val x01 = cx + cos0 * r1; val z01 = cz + sin0 * r1
            val nmx = (cos0 + cos1) * 0.5f
            val nmz = (sin0 + sin1) * 0.5f
            quad(
                x00, y0, z00,
                x10, y0, z10,
                x11, y1, z11,
                x01, y1, z01,
                nmx, (r0 - r1) / (height + 0.001f), nmz,
                c[0], c[1], c[2], emissive,
            )
            if (capTop && r1 > 0.001f) {
                tri(
                    cx, y1, cz,
                    x01, y1, z01,
                    x11, y1, z11,
                    minOf(1f, c[0] * 1.06f), minOf(1f, c[1] * 1.06f), minOf(1f, c[2] * 1.06f), emissive,
                )
            }
            if (capBottom && r0 > 0.001f) {
                tri(
                    cx, y0, cz,
                    x10, y0, z10,
                    x00, y0, z00,
                    c[0] * 0.8f, c[1] * 0.8f, c[2] * 0.8f, emissive,
                )
            }
        }
    }

    /**
     * Cylinder oriented along X axis (ideal for wheels).
     */
    fun wheelX(cx: Float, cy: Float, cz: Float, radius: Float, width: Float, segments: Int, tireHex: Int, rimHex: Int) {
        val tc = rgb(tireHex)
        val rc = rgb(rimHex)
        val hw = width * 0.5f
        val step = (2.0 * PI / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val y0 = cy + cos(a0) * radius; val z0 = cz + sin(a0) * radius
            val y1 = cy + cos(a1) * radius; val z1 = cz + sin(a1) * radius
            val ny = (cos(a0) + cos(a1)) * 0.5f
            val nz = (sin(a0) + sin(a1)) * 0.5f
            quad(
                cx - hw, y0, z0,
                cx + hw, y0, z0,
                cx + hw, y1, z1,
                cx - hw, y1, z1,
                0f, ny, nz,
                tc[0], tc[1], tc[2],
            )
            // Caps
            tri(cx + hw, cy, cz, cx + hw, y1, z1, cx + hw, y0, z0, tc[0], tc[1], tc[2])
            tri(cx - hw, cy, cz, cx - hw, y0, z0, cx - hw, y1, z1, tc[0], tc[1], tc[2])
            // Inner bright rim disc
            val rr = radius * 0.58f
            val ry0 = cy + cos(a0) * rr; val rz0 = cz + sin(a0) * rr
            val ry1 = cy + cos(a1) * rr; val rz1 = cz + sin(a1) * rr
            tri(cx + hw + 0.01f, cy, cz, cx + hw + 0.01f, ry1, rz1, cx + hw + 0.01f, ry0, rz0, rc[0], rc[1], rc[2])
            tri(cx - hw - 0.01f, cy, cz, cx - hw - 0.01f, ry0, rz0, cx - hw - 0.01f, ry1, rz1, rc[0], rc[1], rc[2])
        }
    }

    /**
     * Low-poly UV sphere/dome for trees, lamp globes, Chorsu dome, and heads.
     */
    fun dome(
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        latSegs: Int, lonSegs: Int,
        hex: Int,
        halfOnly: Boolean = false,
        ribbed: Boolean = false,
        emissive: Float = 0f,
    ) {
        val c = rgb(hex)
        val maxLat = if (halfOnly) latSegs else latSegs
        val latRange = if (halfOnly) (PI * 0.5).toFloat() else PI.toFloat()
        for (i in 0 until maxLat) {
            val v0 = i.toFloat() / maxLat
            val v1 = (i + 1).toFloat() / maxLat
            val t0 = v0 * latRange
            val t1 = v1 * latRange
            val sinT0 = sin(t0); val cosT0 = cos(t0)
            val sinT1 = sin(t1); val cosT1 = cos(t1)
            for (j in 0 until lonSegs) {
                val p0 = (j.toFloat() / lonSegs) * (2.0 * PI).toFloat()
                val p1 = ((j + 1).toFloat() / lonSegs) * (2.0 * PI).toFloat()
                val ribShade = if (ribbed && j % 2 == 0) 0.90f else 1.0f
                val shade = (0.85f + 0.18f * cosT0) * ribShade
                val cr = minOf(1f, c[0] * shade)
                val cg = minOf(1f, c[1] * shade)
                val cb = minOf(1f, c[2] * shade)

                val x00 = cx + sinT0 * cos(p0) * rx; val y00 = cy + cosT0 * ry; val z00 = cz + sinT0 * sin(p0) * rz
                val x10 = cx + sinT1 * cos(p0) * rx; val y10 = cy + cosT1 * ry; val z10 = cz + sinT1 * sin(p0) * rz
                val x11 = cx + sinT1 * cos(p1) * rx; val y11 = cy + cosT1 * ry; val z11 = cz + sinT1 * sin(p1) * rz
                val x01 = cx + sinT0 * cos(p1) * rx; val y01 = cy + cosT0 * ry; val z01 = cz + sinT0 * sin(p1) * rz

                val nx = sinT0 * cos((p0 + p1) * 0.5f)
                val ny = (cosT0 + cosT1) * 0.5f
                val nz = sinT0 * sin((p0 + p1) * 0.5f)
                quad(x00, y00, z00, x10, y10, z10, x11, y11, z11, x01, y01, z01, nx, ny, nz, cr, cg, cb, emissive)
            }
        }
    }

    /**
     * Sloped strut beam connecting two 3D points (great for TV Tower tripod legs & lattice braces).
     */
    fun beam(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        thickness: Float,
        hex: Int,
        emissive: Float = 0f,
    ) {
        val c = rgb(hex)
        val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
        val len = sqrt(dx * dx + dy * dy + dz * dz)
        if (len < 1e-4f) return
        val fx = dx / len; val fy = dy / len; val fz = dz / len
        // Pick orthogonal right vector
        val upx = if (kotlin.math.abs(fy) > 0.9f) 1f else 0f
        val upy = if (kotlin.math.abs(fy) > 0.9f) 0f else 1f
        var rx = fy * 0f - fz * upy
        var ry = fz * upx - fx * 0f
        var rz = fx * upy - fy * upx
        val rlen = sqrt(rx * rx + ry * ry + rz * rz)
        if (rlen < 1e-4f) return
        rx = rx / rlen * thickness * 0.5f
        ry = ry / rlen * thickness * 0.5f
        rz = rz / rlen * thickness * 0.5f
        // Up vector
        var ux = fy * rz - fz * ry
        var uy = fz * rx - fx * rz
        var uz = fx * ry - fy * rx
        val ulen = sqrt(ux * ux + uy * uy + uz * uz)
        if (ulen < 1e-4f) return
        ux = ux / ulen * thickness * 0.5f
        uy = uy / ulen * thickness * 0.5f
        uz = uz / ulen * thickness * 0.5f

        val a0 = floatArrayOf(x0 - rx - ux, y0 - ry - uy, z0 - rz - uz)
        val b0 = floatArrayOf(x0 + rx - ux, y0 + ry - uy, z0 + rz - uz)
        val c0 = floatArrayOf(x0 + rx + ux, y0 + ry + uy, z0 + rz + uz)
        val d0 = floatArrayOf(x0 - rx + ux, y0 - ry + uy, z0 - rz + uz)

        val a1 = floatArrayOf(x1 - rx - ux, y1 - ry - uy, z1 - rz - uz)
        val b1 = floatArrayOf(x1 + rx - ux, y1 + ry - uy, z1 + rz - uz)
        val c1 = floatArrayOf(x1 + rx + ux, y1 + ry + uy, z1 + rz + uz)
        val d1 = floatArrayOf(x1 - rx + ux, y1 - ry + uy, z1 - rz + uz)

        tri(a0[0], a0[1], a0[2], b0[0], b0[1], b0[2], b1[0], b1[1], b1[2], c[0], c[1], c[2], emissive)
        tri(a0[0], a0[1], a0[2], b1[0], b1[1], b1[2], a1[0], a1[1], a1[2], c[0], c[1], c[2], emissive)
        tri(b0[0], b0[1], b0[2], c0[0], c0[1], c0[2], c1[0], c1[1], c1[2], c[0] * 0.9f, c[1] * 0.9f, c[2] * 0.9f, emissive)
        tri(b0[0], b0[1], b0[2], c1[0], c1[1], c1[2], b1[0], b1[1], b1[2], c[0] * 0.9f, c[1] * 0.9f, c[2] * 0.9f, emissive)
        tri(c0[0], c0[1], c0[2], d0[0], d0[1], d0[2], d1[0], d1[1], d1[2], c[0] * 1.05f, c[1] * 1.05f, c[2] * 1.05f, emissive)
        tri(c0[0], c0[1], c0[2], d1[0], d1[1], d1[2], c1[0], c1[1], c1[2], c[0] * 1.05f, c[1] * 1.05f, c[2] * 1.05f, emissive)
        tri(d0[0], d0[1], d0[2], a0[0], a0[1], a0[2], a1[0], a1[1], a1[2], c[0] * 0.85f, c[1] * 0.85f, c[2] * 0.85f, emissive)
        tri(d0[0], d0[1], d0[2], a1[0], a1[1], a1[2], d1[0], d1[1], d1[2], c[0] * 0.85f, c[1] * 0.85f, c[2] * 0.85f, emissive)
    }

    /**
     * Pitched hip/gable roof for villas and dachas.
     */
    fun gableRoof(
        cx: Float, baseY: Float, cz: Float,
        w: Float, h: Float, d: Float,
        hex: Int,
    ) {
        val c = rgb(hex)
        val hx = w * 0.5f; val hz = d * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val z0 = cz - hz; val z1 = cz + hz
        val y1 = baseY + h
        // Left slope
        tri(x0, baseY, z0, x0, baseY, z1, cx, y1, z1, c[0], c[1], c[2])
        tri(x0, baseY, z0, cx, y1, z1, cx, y1, z0, c[0], c[1], c[2])
        // Right slope
        tri(x1, baseY, z1, x1, baseY, z0, cx, y1, z0, c[0] * 0.9f, c[1] * 0.9f, c[2] * 0.9f)
        tri(x1, baseY, z1, cx, y1, z0, cx, y1, z1, c[0] * 0.9f, c[1] * 0.9f, c[2] * 0.9f)
        // Front & back gables
        tri(x0, baseY, z1, x1, baseY, z1, cx, y1, z1, c[0] * 0.82f, c[1] * 0.82f, c[2] * 0.82f)
        tri(x1, baseY, z0, x0, baseY, z0, cx, y1, z0, c[0] * 0.82f, c[1] * 0.82f, c[2] * 0.82f)
    }

    /**
     * Flat ring / annulus on XZ plane (Amir Temur square concentric rings, fountains, roads).
     */
    fun ringY(
        cx: Float, cz: Float, y: Float,
        innerR: Float, outerR: Float,
        segments: Int, hex: Int, emissive: Float = 0f,
    ) {
        val c = rgb(hex)
        val step = (2.0 * PI / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            quad(
                cx + c0 * innerR, y, cz + s0 * innerR,
                cx + c0 * outerR, y, cz + s0 * outerR,
                cx + c1 * outerR, y, cz + s1 * outerR,
                cx + c1 * innerR, y, cz + s1 * innerR,
                0f, 1f, 0f,
                c[0], c[1], c[2], emissive,
            )
        }
    }

    fun toRawFloatArray(): FloatArray = data.copyOf(vertexCount * FLOATS_PER_VERTEX)

    fun build(): GpuMesh {
        val used = vertexCount * FLOATS_PER_VERTEX
        val bb = ByteBuffer.allocateDirect(used * 4).order(ByteOrder.nativeOrder())
        val fb = bb.asFloatBuffer()
        fb.put(data, 0, used)
        fb.position(0)
        return GpuMesh(vertexCount, fb)
    }
}
