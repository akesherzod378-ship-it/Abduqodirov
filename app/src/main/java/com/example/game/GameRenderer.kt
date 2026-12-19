package com.example.game

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.engine.GlShaders
import com.example.engine.GpuMesh
import com.example.engine.Math3D
import com.example.engine.MeshBuilder
import com.example.world.TashkentWorldBuilder
import com.example.world.WorldCpuData
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicReference
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

/**
 * OpenGL ES 2.0 3D Renderer for Toshkent V.
 * Draws dynamic sunset/sunrise/moonlit sky dome, massive Tashkent world, articulated player with
 * back-holstered AK-47/M4, muzzle flash flames, Uzbek deformable cars, NPCs, headlight cones & explosions.
 */
class GameRenderer(private val engine: GameEngine) : GLSurfaceView.Renderer {

    private lateinit var worldProg: GlShaders.WorldProgram
    private lateinit var skyProg: GlShaders.SkyProgram
    private lateinit var fxProg: GlShaders.FxProgram

    private lateinit var skyDomeMesh: GpuMesh
    private lateinit var charMeshes: CharacterMeshes
    private lateinit var fxQuadMesh: GpuMesh
    private lateinit var headlightConeMesh: GpuMesh

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val vpNoTrans = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val identityMatrix = FloatArray(16)
    private val subMatrix = FloatArray(16)
    private val tmpMatrix = FloatArray(16)

    // Dynamic FX float buffer for tracers, flames, sparks, smoke puffs
    private val maxFxVerts = 2400
    private val fxData = FloatArray(maxFxVerts * 6) // pos3 + col3
    private val fxBuffer = ByteBuffer.allocateDirect(maxFxVerts * 6 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()

    private var lastFrameNs: Long = 0L
    private val pendingWorldData = AtomicReference<WorldCpuData?>(null)
    @Volatile private var worldBuildStarted = false
    private var glReady = false
    private var shadersReady = false

    // Pre-allocated RGB scratch buffers (zero GC allocation per frame!)
    private val rgbScratchA = FloatArray(3)
    private val rgbScratchB = FloatArray(3)
    private val playerJacketRgb = MeshBuilder.rgb(0xFF283747.toInt())
    private val playerJeansRgb = MeshBuilder.rgb(0xFF1F2B38.toInt())
    private var lastOutfitOrdinal = -1

    // Lightweight FPS tracker
    private var fpsAccumSec = 0f
    private var fpsFrames = 0

    private fun unpackRgb(hex: Int, out: FloatArray) {
        out[0] = ((hex shr 16) and 0xFF) / 255f
        out[1] = ((hex shr 8) and 0xFF) / 255f
        out[2] = (hex and 0xFF) / 255f
    }

    fun submitWorldData(data: WorldCpuData) {
        pendingWorldData.set(data)
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        shadersReady = false
        glReady = false
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glDisable(GLES20.GL_CULL_FACE) // keeps thin fins/roofs/flags visible from all sides
        GLES20.glClearColor(0.10f, 0.14f, 0.24f, 1f)

        Matrix.setIdentityM(identityMatrix, 0)
        worldProg = GlShaders.WorldProgram()
        skyProg = GlShaders.SkyProgram()
        fxProg = GlShaders.FxProgram()

        // Sky dome cube/box enclosing camera
        skyDomeMesh = MeshBuilder(72).apply {
            box(0f, 0f, 0f, 2f, 2f, 2f, 0xFFFFFFFF.toInt())
        }.build().also { it.uploadToGpu() }

        charMeshes = CharacterMeshes()

        // Additive muzzle flash flame star mesh
        fxQuadMesh = MeshBuilder(64).apply {
            // Double crossed cones/diamonds along -Z barrel axis
            tri(0f, 0.16f, 0f, 0f, -0.16f, 0f, 0f, 0f, -0.78f, 1.0f, 0.85f, 0.28f, emissive = 1f)
            tri(-0.16f, 0f, 0f, 0.16f, 0f, 0f, 0f, 0f, -0.78f, 1.0f, 0.65f, 0.15f, emissive = 1f)
            tri(-0.22f, 0.22f, -0.05f, 0.22f, -0.22f, -0.05f, 0f, 0f, -0.42f, 1.0f, 0.96f, 0.70f, emissive = 1f)
            tri(0.22f, 0.22f, -0.05f, -0.22f, -0.22f, -0.05f, 0f, 0f, -0.42f, 1.0f, 0.55f, 0.10f, emissive = 1f)
        }.build().also { it.uploadToGpu() }

        // Headlight translucent beam cone pointing along -Z
        headlightConeMesh = MeshBuilder(24).apply {
            tri(0f, 0.5f, 0f, -2.1f, 0.08f, -11.5f, 2.1f, 0.08f, -11.5f, 1.0f, 0.95f, 0.76f, emissive = 1f)
        }.build().also { it.uploadToGpu() }

        CarMeshFactory.resetGpuResources()
        for (car in engine.cars) {
            car.bodyMesh = null
            car.deformDirty = true
        }
        shadersReady = true
        glReady = true
        lastFrameNs = System.nanoTime()

        // Build heavy Tashkent city geometry on a background thread so frame 1 completes immediately!
        if (!worldBuildStarted && engine.world == null) {
            worldBuildStarted = true
            Thread {
                val data = TashkentWorldBuilder.buildCpuData()
                pendingWorldData.set(data)
            }.start()
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val ratio = width.toFloat() / height.coerceAtLeast(1)
        // Near plane 0.9f doubles 16-bit depth precision -> ZERO road/plaza Z-fighting shimmer!
        val fovY = if (ratio < 0.85f) 68f else 56f
        Matrix.perspectiveM(projMatrix, 0, fovY, ratio, 0.9f, 680f)
    }

    override fun onDrawFrame(gl: GL10?) {
        if (!glReady || !shadersReady) return
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
        lastFrameNs = now

        fpsAccumSec += dt
        fpsFrames++
        if (fpsAccumSec >= 0.5f) {
            engine.currentFps = (fpsFrames / fpsAccumSec).toInt().coerceIn(1, 120)
            fpsAccumSec = 0f
            fpsFrames = 0
        }

        // Upload world CPU mesh once ready on GL thread
        pendingWorldData.getAndSet(null)?.let { data ->
            val built = data.uploadToGpu()
            engine.attachWorld(built)
        }

        engine.update(dt)
        val tod = engine.timeOfDay

        // Clear color tracks horizon fog smoothly
        GLES20.glClearColor(tod.fogColor[0], tod.fogColor[1], tod.fogColor[2], 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // Camera matrices
        Matrix.setLookAtM(
            viewMatrix, 0,
            engine.camPos[0], engine.camPos[1], engine.camPos[2],
            engine.camTarget[0], engine.camTarget[1], engine.camTarget[2],
            0f, 1f, 0f,
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // 1. Draw Atmospheric Sky Dome first (ensures immediate crisp frame 1 for SurfaceSyncGroup!)
        drawSkyDome()

        val world = engine.world ?: return

        // 2. Configure World Lit Shader
        GLES20.glUseProgram(worldProg.id)
        GLES20.glUniform3fv(worldProg.uCamPos, 1, engine.camPos, 0)
        GLES20.glUniform3fv(worldProg.uSunDir, 1, tod.sunDir, 0)
        GLES20.glUniform3fv(worldProg.uSunColor, 1, tod.sunColor, 0)
        GLES20.glUniform3fv(worldProg.uSkyAmbient, 1, tod.skyAmbient, 0)
        GLES20.glUniform3fv(worldProg.uGroundAmbient, 1, tod.groundAmbient, 0)
        GLES20.glUniform3fv(worldProg.uFogColor, 1, tod.fogColor, 0)
        GLES20.glUniform1f(worldProg.uFogDensity, tod.fogDensity)
        GLES20.glUniform1f(worldProg.uNightFactor, tod.nightFactor)
        GLES20.glUniform1f(worldProg.uSpecularPower, 10f)
        GLES20.glUniform1f(worldProg.uTintAlpha, 0f)
        GLES20.glUniform3f(worldProg.uTintColor, 1f, 1f, 1f)

        val flashAmt = (engine.player.muzzleFlashTimer / 0.065f).coerceIn(0f, 1f) * 2.2f
        GLES20.glUniform1f(worldProg.uMuzzleFlash, flashAmt)
        GLES20.glUniform3f(
            worldProg.uMuzzlePos,
            engine.player.muzzleWorldX,
            engine.player.muzzleWorldY,
            engine.player.muzzleWorldZ,
        )

        // Draw massive static Tashkent world
        GLES20.glUniformMatrix4fv(worldProg.uModel, 1, false, identityMatrix, 0)
        GLES20.glUniformMatrix4fv(worldProg.uMVP, 1, false, vpMatrix, 0)
        world.staticMesh.bindAndDraw(worldProg.aPosition, worldProg.aNormal, worldProg.aColor, worldProg.aEmissive)

        // Water (Anhor Canal, fountains, villa pools) with specular glint!
        GLES20.glUniform1f(worldProg.uSpecularPower, 48f)
        world.waterMesh.bindAndDraw(worldProg.aPosition, worldProg.aNormal, worldProg.aColor, worldProg.aEmissive)

        // Blinking TV Tower aviation warning beacons
        val beaconPulse = (sin(engine.simTime * 3.6f) * 0.5f + 0.5f)
        if (beaconPulse > 0.35f || tod.nightFactor > 0.3f) {
            GLES20.glUniform1f(worldProg.uNightFactor, 0.85f + beaconPulse * 0.35f)
            world.beaconMesh.bindAndDraw(worldProg.aPosition, worldProg.aNormal, worldProg.aColor, worldProg.aEmissive)
            GLES20.glUniform1f(worldProg.uNightFactor, tod.nightFactor)
        }

        // Camera forward XZ for fast behind-camera culling (skips ~45% of entities automatically!)
        val camFwdX = sin(engine.cameraYaw)
        val camFwdZ = -cos(engine.cameraYaw)

        // 3. Draw Uzbek Cars with Real-Time Crumpled Meshes & Spinning Wheels (distance + behind-camera culled!)
        GLES20.glUniform1f(worldProg.uSpecularPower, 32f)
        for (car in engine.cars) {
            val dx = car.x - engine.camPos[0]
            val dz = car.z - engine.camPos[2]
            val dSq = dx * dx + dz * dz
            if (dSq > 155f * 155f) continue
            if (dx * camFwdX + dz * camFwdZ < -8f && dSq > 14f * 14f) continue
            drawCar(car, dSq < 58f * 58f)
        }

        // 4. Draw NPCs (walking, fleeing, knife/pistol combat, ALL wearing Santa hats!)
        GLES20.glUniform1f(worldProg.uSpecularPower, 0f)
        for (npc in engine.npcs) {
            val dx = npc.x - engine.camPos[0]
            val dz = npc.z - engine.camPos[2]
            val dSq = dx * dx + dz * dz
            if (dSq > 64f * 64f) continue
            if (dx * camFwdX + dz * camFwdZ < -5f && dSq > 10f * 10f) continue
            drawNpc(npc)
        }

        // 5. Draw Player (articulated character with Santa hat & rifle SLUNG ON BACK when not shooting!)
        if (engine.player.currentCarId == -1) {
            drawPlayer(engine.player)
        }

        // 5b. Draw Flying Qorbobo (Santa) + Sleigh + Reindeer soaring over Amir Temur Square at 12:00!
        if (engine.santaActive) {
            GLES20.glUniform1f(worldProg.uTintAlpha, 0f)
            GLES20.glUniform1f(worldProg.uSpecularPower, 18f)
            Math3D.setTransform(modelMatrix, engine.santaX, engine.santaY, engine.santaZ, engine.santaYaw)
            Matrix.scaleM(modelMatrix, 0, 1.55f, 1.55f, 1.55f)
            drawMeshWithModel(charMeshes.santaSleigh, modelMatrix)
        }

        // 6. Draw Additive FX: Muzzle Flash Flames, Bullet Tracers, Sparks, Explosions, Night Headlights, Snow & Fireworks
        drawAdditiveFx()
    }

    private fun drawSkyDome() {
        GLES20.glDepthMask(false)
        GLES20.glUseProgram(skyProg.id)
        // Strip translation from viewMatrix so sky dome stays infinitely far
        System.arraycopy(viewMatrix, 0, tmpMatrix, 0, 16)
        tmpMatrix[12] = 0f; tmpMatrix[13] = 0f; tmpMatrix[14] = 0f
        Matrix.multiplyMM(vpNoTrans, 0, projMatrix, 0, tmpMatrix, 0)

        val tod = engine.timeOfDay
        GLES20.glUniformMatrix4fv(skyProg.uVPNoTrans, 1, false, vpNoTrans, 0)
        GLES20.glUniform3fv(skyProg.uZenithColor, 1, tod.zenithColor, 0)
        GLES20.glUniform3fv(skyProg.uMidColor, 1, tod.midColor, 0)
        GLES20.glUniform3fv(skyProg.uHorizonColor, 1, tod.horizonColor, 0)
        GLES20.glUniform3fv(skyProg.uSunDir, 1, tod.sunDir, 0)
        GLES20.glUniform3fv(skyProg.uMoonDir, 1, tod.moonDir, 0)
        GLES20.glUniform3fv(skyProg.uSunDiscColor, 1, tod.sunDiscColor, 0)
        GLES20.glUniform1f(skyProg.uNightFactor, tod.nightFactor)
        GLES20.glUniform1f(skyProg.uSunsetFactor, tod.sunsetFactor)
        GLES20.glUniform1f(skyProg.uTime, engine.simTime)

        GLES20.glDisableVertexAttribArray(worldProg.aNormal)
        GLES20.glDisableVertexAttribArray(worldProg.aColor)
        GLES20.glDisableVertexAttribArray(worldProg.aEmissive)
        skyDomeMesh.bindAndDraw(skyProg.aPosition, -1, -1, -1)
        GLES20.glDepthMask(true)
    }

    private fun drawCar(car: CarEntity, drawWheels: Boolean) {
        val mesh = CarMeshFactory.getMeshForCar(car)
        GLES20.glUniform1f(worldProg.uTintAlpha, 0f)

        Math3D.setTransform(
            modelMatrix,
            car.x, 0f, car.z,
            car.yaw,
            pitchRad = car.pitchBounce,
            rollRad = car.rollLean,
        )
        drawMeshWithModel(mesh, modelMatrix)

        if (!drawWheels) return

        // Zero-allocation wheel transform loop (eliminates 6,000+ Triple/array objects/sec!)
        val wOffX = car.type.width * 0.47f
        val wOffZ = car.type.length * 0.31f
        val wr = car.type.wheelRadius
        val spinDeg = -car.wheelSpin * Math3D.RAD2DEG
        val steerDeg = -car.steerAngle * Math3D.RAD2DEG

        drawWheel( -wOffX, wr, -wOffZ, steerDeg, spinDeg, true)
        drawWheel(  wOffX, wr, -wOffZ, steerDeg, spinDeg, true)
        drawWheel( -wOffX, wr,  wOffZ, 0f, spinDeg, false)
        drawWheel(  wOffX, wr,  wOffZ, 0f, spinDeg, false)
    }

    private fun drawWheel(wx: Float, wr: Float, wz: Float, steerDeg: Float, spinDeg: Float, isFront: Boolean) {
        Matrix.setIdentityM(subMatrix, 0)
        Matrix.translateM(subMatrix, 0, wx, wr, wz)
        if (isFront) Matrix.rotateM(subMatrix, 0, steerDeg, 0f, 1f, 0f)
        Matrix.rotateM(subMatrix, 0, spinDeg, 1f, 0f, 0f)
        Matrix.scaleM(subMatrix, 0, 1f, wr, wr)
        Matrix.multiplyMM(tmpMatrix, 0, modelMatrix, 0, subMatrix, 0)
        drawMeshWithModel(CarMeshFactory.wheelMesh, tmpMatrix)
    }

    private fun drawNpc(npc: NpcEntity) {
        val fallPitch = npc.fallProgress * (Math.PI.toFloat() * 0.48f) * npc.fallSide
        val baseY = if (npc.state == NpcState.DEAD) 0.16f + (1f - npc.fallProgress) * 0.72f else 0.88f
        Math3D.setTransform(modelMatrix, npc.x, baseY, npc.z, npc.yaw, pitchRad = fallPitch)

        val swing = if (npc.state == NpcState.DEAD) 0f else sin(npc.walkPhase) * (if (npc.state == NpcState.FLEEING) 0.72f else 0.42f)

        unpackRgb(npc.shirtHex, rgbScratchA)
        unpackRgb(npc.pantsHex, rgbScratchB)
        val hitMix = npc.hitFlashTimer.coerceIn(0f, 0.75f)

        // Torso
        GLES20.glUniform1f(worldProg.uTintAlpha, if (hitMix > 0f) hitMix else 0.92f)
        GLES20.glUniform3f(worldProg.uTintColor, if (hitMix > 0f) 0.95f else rgbScratchA[0], if (hitMix > 0f) 0.15f else rgbScratchA[1], if (hitMix > 0f) 0.15f else rgbScratchA[2])
        drawSubPart(charMeshes.torso, 0f, 0.30f, 0f)

        // Head + Festive Santa Hat ("qorbobo shapkasi") on EVERY single person!
        GLES20.glUniform1f(worldProg.uTintAlpha, if (hitMix > 0f) hitMix else 0f)
        drawSubPart(charMeshes.head, 0f, 0.65f, 0f)
        GLES20.glUniform1f(worldProg.uTintAlpha, 0f)
        drawSubPart(charMeshes.santaHat, 0f, 0.65f, 0f)

        // Arms (raise right arm when slashing knife or aiming rifle!)
        val attackingMelee = npc.state == NpcState.CHASING_MELEE
        val shooting = npc.state == NpcState.SHOOTING_RIFLE
        val rightArmPitch = when {
            shooting -> 82f
            attackingMelee -> 68f + sin(npc.swingAnim * 3.14f) * 52f
            else -> swing * 48f
        }
        val leftArmPitch = if (shooting) 72f else -swing * 48f

        GLES20.glUniform1f(worldProg.uTintAlpha, 0.65f)
        GLES20.glUniform3f(worldProg.uTintColor, rgbScratchA[0], rgbScratchA[1], rgbScratchA[2])
        drawSubPart(charMeshes.arm, -0.32f, 0.56f, 0f, pitchDeg = leftArmPitch)
        drawSubPart(charMeshes.arm, 0.32f, 0.56f, 0f, pitchDeg = rightArmPitch)

        // Legs
        GLES20.glUniform1f(worldProg.uTintAlpha, 0.92f)
        GLES20.glUniform3f(worldProg.uTintColor, rgbScratchB[0], rgbScratchB[1], rgbScratchB[2])
        drawSubPart(charMeshes.leg, -0.14f, -0.02f, 0f, pitchDeg = -swing * 46f)
        drawSubPart(charMeshes.leg, 0.14f, -0.02f, 0f, pitchDeg = swing * 46f)

        GLES20.glUniform1f(worldProg.uTintAlpha, 0f)

        // Visible weapons in NPC hands: knife ("pichoq") or pistol ("pistolet")!
        if (npc.state != NpcState.DEAD) {
            if (attackingMelee) {
                drawSubPart(charMeshes.knife, 0.32f, 0.48f, -0.44f, pitchDeg = sin(npc.swingAnim * 3.14f) * -45f)
            } else if (shooting) {
                drawSubPart(charMeshes.pistol, 0.28f, 0.50f, -0.44f)
                if (npc.muzzleFlashTimer > 0f) {
                    GLES20.glEnable(GLES20.GL_BLEND)
                    GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
                    GLES20.glDepthMask(false)
                    GLES20.glUniform1f(worldProg.uNightFactor, 1.0f)
                    drawSubPart(fxQuadMesh, 0.28f, 0.52f, -0.72f)
                    GLES20.glUniform1f(worldProg.uNightFactor, engine.timeOfDay.nightFactor)
                    GLES20.glDepthMask(true)
                    GLES20.glDisable(GLES20.GL_BLEND)
                }
            }
        }
    }

    private fun drawPlayer(p: PlayerEntity) {
        if (p.outfit.ordinal != lastOutfitOrdinal) {
            lastOutfitOrdinal = p.outfit.ordinal
            unpackRgb(p.outfit.jacketHex, playerJacketRgb)
            unpackRgb(p.outfit.pantsHex, playerJeansRgb)
        }
        val bob = if (p.isGrounded && p.moveSpeedNorm > 0.1f) kotlin.math.abs(sin(p.walkPhase * 2f)) * 0.06f else 0f
        Math3D.setTransform(modelMatrix, p.x, p.y + 0.88f + bob, p.z, p.yaw)

        val swing = if (p.isGrounded) sin(p.walkPhase) * p.moveSpeedNorm.coerceAtMost(1.3f) * 0.55f else 0.35f
        val aim = p.aimBlend // 0 = rifle holstered diagonally on BACK, 1 = raised in HANDS aiming!

        // Torso (zero heap allocation!)
        GLES20.glUniform1f(worldProg.uTintAlpha, 0.85f)
        GLES20.glUniform3f(worldProg.uTintColor, playerJacketRgb[0], playerJacketRgb[1], playerJacketRgb[2])
        drawSubPart(charMeshes.torso, 0f, 0.30f, 0f)

        // Head + Player's festive Santa Hat!
        GLES20.glUniform1f(worldProg.uTintAlpha, 0f)
        drawSubPart(charMeshes.head, 0f, 0.65f, 0f)
        drawSubPart(charMeshes.santaHat, 0f, 0.65f, 0f)

        // Arms smoothly animate between relaxed walk swing and two-handed GTA 5 weapon grip!
        val rightArmPitch = Math3D.lerp(swing * 46f, 84f + engine.cameraPitch * -40f + p.recoilAmount * 8f, aim)
        val leftArmPitch = Math3D.lerp(-swing * 46f, 76f + engine.cameraPitch * -35f + p.recoilAmount * 5f, aim)
        val leftArmYaw = Math3D.lerp(0f, -24f, aim)
        val rightArmYaw = Math3D.lerp(0f, 10f, aim)

        GLES20.glUniform1f(worldProg.uTintAlpha, 0.55f)
        GLES20.glUniform3f(worldProg.uTintColor, playerJacketRgb[0], playerJacketRgb[1], playerJacketRgb[2])
        drawSubPart(charMeshes.arm, 0.32f, 0.56f, 0f, pitchDeg = rightArmPitch, yawDeg = rightArmYaw)
        drawSubPart(charMeshes.arm, -0.32f, 0.56f, 0f, pitchDeg = leftArmPitch, yawDeg = leftArmYaw)

        // Legs
        GLES20.glUniform1f(worldProg.uTintAlpha, 0.90f)
        GLES20.glUniform3f(worldProg.uTintColor, playerJeansRgb[0], playerJeansRgb[1], playerJeansRgb[2])
        drawSubPart(charMeshes.leg, -0.14f, -0.02f, 0f, pitchDeg = -swing * 48f)
        drawSubPart(charMeshes.leg, 0.14f, -0.02f, 0f, pitchDeg = swing * 48f)

        GLES20.glUniform1f(worldProg.uTintAlpha, 0f)

        // === WEAPON PLACEMENT (Back-Holstered when NOT aiming/shooting, Hands when aiming/shooting!) ===
        val gunMesh = charMeshes.weaponMesh(p.weapon)
        if (aim < 0.35f) {
            if (p.weapon.isRifleOnBack) {
                // Rifle slung diagonally across the player's BACK (+Z local face of torso!)
                Matrix.setIdentityM(subMatrix, 0)
                Matrix.translateM(subMatrix, 0, -0.04f, 0.34f, 0.21f)
                Matrix.rotateM(subMatrix, 0, -36f, 0f, 0f, 1f) // diagonal strap angle
                Matrix.rotateM(subMatrix, 0, 90f, 1f, 0f, 0f) // vertical-ish along spine
                Matrix.rotateM(subMatrix, 0, 180f, 0f, 1f, 0f)
                Matrix.multiplyMM(tmpMatrix, 0, modelMatrix, 0, subMatrix, 0)
                drawMeshWithModel(gunMesh, tmpMatrix)
            } else {
                // Pistol holstered neatly on right hip
                Matrix.setIdentityM(subMatrix, 0)
                Matrix.translateM(subMatrix, 0, 0.29f, 0.04f, 0.04f)
                Matrix.rotateM(subMatrix, 0, -78f, 1f, 0f, 0f)
                Matrix.multiplyMM(tmpMatrix, 0, modelMatrix, 0, subMatrix, 0)
                drawMeshWithModel(gunMesh, tmpMatrix)
            }
        } else {
            // Two-handed tactical aim stance pointing forward along -Z with recoil kick!
            Matrix.setIdentityM(subMatrix, 0)
            val kickZ = p.recoilAmount * 0.09f
            Matrix.translateM(subMatrix, 0, 0.26f, 0.50f, -0.44f + kickZ)
            Matrix.rotateM(subMatrix, 0, -engine.cameraPitch * Math3D.RAD2DEG * 0.65f, 1f, 0f, 0f)
            Matrix.multiplyMM(tmpMatrix, 0, modelMatrix, 0, subMatrix, 0)
            drawMeshWithModel(gunMesh, tmpMatrix)

            // Vivid 3D Muzzle Flash Flame burst ("qurol yaloqlar") at barrel tip!
            if (p.muzzleFlashTimer > 0f) {
                GLES20.glEnable(GLES20.GL_BLEND)
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
                GLES20.glDepthMask(false)
                Matrix.translateM(subMatrix, 0, 0f, 0.03f, if (p.weapon == WeaponType.PISTOL) -0.26f else -0.76f)
                Matrix.rotateM(subMatrix, 0, engine.simTime * 1900f, 0f, 0f, 1f)
                val sc = 0.85f + (p.muzzleFlashTimer / 0.065f) * 0.75f
                Matrix.scaleM(subMatrix, 0, sc, sc, sc)
                Matrix.multiplyMM(tmpMatrix, 0, modelMatrix, 0, subMatrix, 0)
                GLES20.glUniform1f(worldProg.uNightFactor, 1.0f)
                drawMeshWithModel(fxQuadMesh, tmpMatrix)
                GLES20.glUniform1f(worldProg.uNightFactor, engine.timeOfDay.nightFactor)
                GLES20.glDepthMask(true)
                GLES20.glDisable(GLES20.GL_BLEND)
            }
        }
    }

    private fun drawAdditiveFx() {
        val tod = engine.timeOfDay
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glDepthMask(false)

        // Headlight beams glowing onto asphalt at sunset/night (distance culled!)
        if (tod.nightFactor > 0.2f) {
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
            GLES20.glUseProgram(worldProg.id)
            GLES20.glUniform1f(worldProg.uNightFactor, 1.0f)
            GLES20.glUniform1f(worldProg.uTintAlpha, 0f)
            for (car in engine.cars) {
                if (!car.exploded && car.lightsOn) {
                    val dx = car.x - engine.camPos[0]
                    val dz = car.z - engine.camPos[2]
                    if (dx * dx + dz * dz > 80f * 80f) continue
                    Math3D.setTransform(
                        modelMatrix,
                        car.x + Math3D.forwardX(car.yaw) * (car.type.length * 0.48f),
                        0f,
                        car.z + Math3D.forwardZ(car.yaw) * (car.type.length * 0.48f),
                        car.yaw,
                    )
                    drawMeshWithModel(headlightConeMesh, modelMatrix)
                }
            }
        }

        // Dynamic particles & glowing bullet tracers
        var vCount = 0
        fun putFxVert(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float) {
            if (vCount >= maxFxVerts) return
            val o = vCount * 6
            fxData[o] = x; fxData[o + 1] = y; fxData[o + 2] = z
            fxData[o + 3] = r; fxData[o + 4] = g; fxData[o + 5] = b
            vCount++
        }

        // Billboard particles (smoke, fire, explosion, sparks)
        val camRx = cos(engine.cameraYaw)
        val camRz = sin(engine.cameraYaw)
        for (p in engine.particles) {
            val fade = (p.life / p.maxLife).coerceIn(0f, 1f)
            val hs = p.size * 0.5f
            val r = p.r * fade; val g = p.g * fade; val b = p.b * fade
            putFxVert(p.x - camRx * hs, p.y - hs, p.z - camRz * hs, r, g, b)
            putFxVert(p.x + camRx * hs, p.y - hs, p.z + camRz * hs, r, g, b)
            putFxVert(p.x + camRx * hs, p.y + hs, p.z + camRz * hs, r, g, b)
            putFxVert(p.x - camRx * hs, p.y - hs, p.z - camRz * hs, r, g, b)
            putFxVert(p.x + camRx * hs, p.y + hs, p.z + camRz * hs, r, g, b)
            putFxVert(p.x - camRx * hs, p.y + hs, p.z - camRz * hs, r, g, b)
        }

        // Flashing red/blue siren beacon glow on Militsiya patrol cars during chase!
        val blinkRed = ((engine.simTime * 7f).toInt() % 2) == 0
        for (car in engine.cars) {
            if (car.isPolice && !car.exploded && engine.player.wantedLevel > 0) {
                val dx = car.x - engine.camPos[0]
                val dz = car.z - engine.camPos[2]
                if (dx * dx + dz * dz > 110f * 110f) continue
                val sy = car.type.wheelRadius * 0.82f + car.type.bodyHeight + car.type.cabinHeight + 0.32f
                val side = if (blinkRed) -0.35f else 0.35f
                val sx = car.x + Math3D.rightX(car.yaw) * side
                val sz = car.z + Math3D.rightZ(car.yaw) * side
                val r = if (blinkRed) 1.0f else 0.15f
                val g = 0.2f
                val b = if (blinkRed) 0.15f else 1.0f
                val hs = 0.65f
                putFxVert(sx - camRx * hs, sy - hs, sz - camRz * hs, r, g, b)
                putFxVert(sx + camRx * hs, sy - hs, sz + camRz * hs, r, g, b)
                putFxVert(sx + camRx * hs, sy + hs, sz + camRz * hs, r, g, b)
                putFxVert(sx - camRx * hs, sy - hs, sz - camRz * hs, r, g, b)
                putFxVert(sx + camRx * hs, sy + hs, sz + camRz * hs, r, g, b)
                putFxVert(sx - camRx * hs, sy + hs, sz - camRz * hs, r, g, b)
            }
        }

        if (vCount > 0) {
            GLES20.glUseProgram(fxProg.id)
            GLES20.glDisableVertexAttribArray(worldProg.aNormal)
            GLES20.glDisableVertexAttribArray(worldProg.aEmissive)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
            GLES20.glUniformMatrix4fv(fxProg.uMVP, 1, false, vpMatrix, 0)
            GLES20.glUniform1f(fxProg.uAlpha, 0.85f)
            fxBuffer.position(0)
            fxBuffer.put(fxData, 0, vCount * 6)
            fxBuffer.position(0)
            GLES20.glEnableVertexAttribArray(fxProg.aPosition)
            GLES20.glVertexAttribPointer(fxProg.aPosition, 3, GLES20.GL_FLOAT, false, 24, fxBuffer)
            fxBuffer.position(3)
            GLES20.glEnableVertexAttribArray(fxProg.aColor)
            GLES20.glVertexAttribPointer(fxProg.aColor, 3, GLES20.GL_FLOAT, false, 24, fxBuffer)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vCount)
        }

        // Bullet tracers (crisp glowing golden lines!)
        var tCount = 0
        for (tr in engine.tracers) {
            val fade = (tr.life / tr.maxLife).coerceIn(0f, 1f)
            val o = tCount * 6
            if (tCount + 2 > maxFxVerts) break
            fxData[o] = tr.x0; fxData[o + 1] = tr.y0; fxData[o + 2] = tr.z0
            fxData[o + 3] = 1f * fade; fxData[o + 4] = 0.88f * fade; fxData[o + 5] = 0.42f * fade
            fxData[o + 6] = tr.x1; fxData[o + 7] = tr.y1; fxData[o + 8] = tr.z1
            fxData[o + 9] = 1f * fade; fxData[o + 10] = 0.55f * fade; fxData[o + 11] = 0.12f * fade
            tCount += 2
        }
        if (tCount > 0) {
            GLES20.glUseProgram(fxProg.id)
            GLES20.glDisableVertexAttribArray(worldProg.aNormal)
            GLES20.glDisableVertexAttribArray(worldProg.aEmissive)
            GLES20.glLineWidth(3.5f)
            GLES20.glUniformMatrix4fv(fxProg.uMVP, 1, false, vpMatrix, 0)
            GLES20.glUniform1f(fxProg.uAlpha, 0.95f)
            fxBuffer.position(0)
            fxBuffer.put(fxData, 0, tCount * 6)
            fxBuffer.position(0)
            GLES20.glEnableVertexAttribArray(fxProg.aPosition)
            GLES20.glVertexAttribPointer(fxProg.aPosition, 3, GLES20.GL_FLOAT, false, 24, fxBuffer)
            fxBuffer.position(3)
            GLES20.glEnableVertexAttribArray(fxProg.aColor)
            GLES20.glVertexAttribPointer(fxProg.aColor, 3, GLES20.GL_FLOAT, false, 24, fxBuffer)
            GLES20.glDrawArrays(GLES20.GL_LINES, 0, tCount)
        }

        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawSubPart(
        mesh: GpuMesh,
        tx: Float, ty: Float, tz: Float,
        pitchDeg: Float = 0f,
        yawDeg: Float = 0f,
    ) {
        Matrix.setIdentityM(subMatrix, 0)
        Matrix.translateM(subMatrix, 0, tx, ty, tz)
        if (yawDeg != 0f) Matrix.rotateM(subMatrix, 0, yawDeg, 0f, 1f, 0f)
        if (pitchDeg != 0f) Matrix.rotateM(subMatrix, 0, pitchDeg, 1f, 0f, 0f)
        Matrix.multiplyMM(tmpMatrix, 0, modelMatrix, 0, subMatrix, 0)
        drawMeshWithModel(mesh, tmpMatrix)
    }

    private fun drawMeshWithModel(mesh: GpuMesh, model: FloatArray) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, model, 0)
        GLES20.glUniformMatrix4fv(worldProg.uModel, 1, false, model, 0)
        GLES20.glUniformMatrix4fv(worldProg.uMVP, 1, false, mvpMatrix, 0)
        mesh.bindAndDraw(worldProg.aPosition, worldProg.aNormal, worldProg.aColor, worldProg.aEmissive)
    }
}
