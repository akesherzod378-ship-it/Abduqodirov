package com.example.engine

import android.opengl.Matrix
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class Vec3(var x: Float = 0f, var y: Float = 0f, var z: Float = 0f) {
    fun copyFrom(o: Vec3) {
        x = o.x; y = o.y; z = o.z
    }

    fun set(nx: Float, ny: Float, nz: Float) {
        x = nx; y = ny; z = nz
    }

    fun lengthSq(): Float = x * x + y * y + z * z
    fun length(): Float = sqrt(lengthSq())

    fun normalize(): Vec3 {
        val len = length()
        if (len > 1e-5f) {
            x /= len; y /= len; z /= len
        }
        return this
    }

    fun distXZ(ox: Float, oz: Float): Float {
        val dx = x - ox
        val dz = z - oz
        return sqrt(dx * dx + dz * dz)
    }

    fun distSqXZ(ox: Float, oz: Float): Float {
        val dx = x - ox
        val dz = z - oz
        return dx * dx + dz * dz
    }

    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
}

object Math3D {
    const val DEG2RAD = (PI / 180.0).toFloat()
    const val RAD2DEG = (180.0 / PI).toFloat()

    fun clamp(v: Float, lo: Float, hi: Float): Float = max(lo, min(hi, v))
    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * clamp(t, 0f, 1f)
    fun lerpUnclamped(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
        val t = clamp((x - edge0) / (edge1 - edge0), 0f, 1f)
        return t * t * (3f - 2f * t)
    }

    fun normalizeAngleRad(angle: Float): Float {
        var a = angle
        while (a > PI) a -= (2.0 * PI).toFloat()
        while (a < -PI) a += (2.0 * PI).toFloat()
        return a
    }

    fun lerpAngleRad(from: Float, to: Float, t: Float): Float {
        val diff = normalizeAngleRad(to - from)
        return from + diff * clamp(t, 0f, 1f)
    }

    fun forwardX(yaw: Float): Float = sin(yaw)
    fun forwardZ(yaw: Float): Float = -cos(yaw)
    fun rightX(yaw: Float): Float = cos(yaw)
    fun rightZ(yaw: Float): Float = sin(yaw)

    fun angleFromDirXZ(dx: Float, dz: Float): Float = atan2(dx, -dz)

    fun lerpColor(out: FloatArray, a: FloatArray, b: FloatArray, t: Float) {
        val ct = clamp(t, 0f, 1f)
        out[0] = a[0] + (b[0] - a[0]) * ct
        out[1] = a[1] + (b[1] - a[1]) * ct
        out[2] = a[2] + (b[2] - a[2]) * ct
    }

    /**
     * Ray-AABB intersection returning distance >= 0 or Float.MAX_VALUE on miss.
     */
    fun rayIntersectsAabb(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        minX: Float, minY: Float, minZ: Float,
        maxX: Float, maxY: Float, maxZ: Float,
        maxDist: Float,
    ): Float {
        var tmin = 0f
        var tmax = maxDist

        if (kotlin.math.abs(dx) < 1e-6f) {
            if (ox < minX || ox > maxX) return Float.MAX_VALUE
        } else {
            val invD = 1f / dx
            var t1 = (minX - ox) * invD
            var t2 = (maxX - ox) * invD
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
            tmin = max(tmin, t1)
            tmax = min(tmax, t2)
            if (tmin > tmax) return Float.MAX_VALUE
        }

        if (kotlin.math.abs(dy) < 1e-6f) {
            if (oy < minY || oy > maxY) return Float.MAX_VALUE
        } else {
            val invD = 1f / dy
            var t1 = (minY - oy) * invD
            var t2 = (maxY - oy) * invD
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
            tmin = max(tmin, t1)
            tmax = min(tmax, t2)
            if (tmin > tmax) return Float.MAX_VALUE
        }

        if (kotlin.math.abs(dz) < 1e-6f) {
            if (oz < minZ || oz > maxZ) return Float.MAX_VALUE
        } else {
            val invD = 1f / dz
            var t1 = (minZ - oz) * invD
            var t2 = (maxZ - oz) * invD
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
            tmin = max(tmin, t1)
            tmax = min(tmax, t2)
            if (tmin > tmax) return Float.MAX_VALUE
        }

        return tmin
    }

    /**
     * Ray-sphere intersection returning distance >= 0 or Float.MAX_VALUE on miss.
     */
    fun rayIntersectsSphere(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        cx: Float, cy: Float, cz: Float,
        radius: Float,
        maxDist: Float,
    ): Float {
        val mx = ox - cx
        val my = oy - cy
        val mz = oz - cz
        val b = mx * dx + my * dy + mz * dz
        val c = mx * mx + my * my + mz * mz - radius * radius
        if (c > 0f && b > 0f) return Float.MAX_VALUE
        val discr = b * b - c
        if (discr < 0f) return Float.MAX_VALUE
        var t = -b - sqrt(discr)
        if (t < 0f) t = 0f
        return if (t <= maxDist) t else Float.MAX_VALUE
    }

    fun setTransform(
        out: FloatArray,
        tx: Float, ty: Float, tz: Float,
        yawRad: Float,
        pitchRad: Float = 0f,
        rollRad: Float = 0f,
        sx: Float = 1f, sy: Float = 1f, sz: Float = 1f,
    ) {
        Matrix.setIdentityM(out, 0)
        Matrix.translateM(out, 0, tx, ty, tz)
        if (yawRad != 0f) Matrix.rotateM(out, 0, -yawRad * RAD2DEG, 0f, 1f, 0f)
        if (pitchRad != 0f) Matrix.rotateM(out, 0, pitchRad * RAD2DEG, 1f, 0f, 0f)
        if (rollRad != 0f) Matrix.rotateM(out, 0, rollRad * RAD2DEG, 0f, 0f, 1f)
        if (sx != 1f || sy != 1f || sz != 1f) Matrix.scaleM(out, 0, sx, sy, sz)
    }
}
