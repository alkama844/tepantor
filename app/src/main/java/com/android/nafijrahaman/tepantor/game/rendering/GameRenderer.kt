package com.android.nafijrahaman.tepantor.game.rendering

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.android.nafijrahaman.tepantor.game.GameEngine
import com.android.nafijrahaman.tepantor.game.HudSnapshot
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * OpenGL ES 2.0 GLSurfaceView.Renderer bridging hardware-accelerated rendering with GameEngine.
 * Keeps allocations out of onDrawFrame and throttles HUD snapshot updates to Compose.
 */
class GameRenderer(
    private val engine: GameEngine,
    private val onHudSnapshot: (HudSnapshot) -> Unit
) : GLSurfaceView.Renderer {

    private val batch = DynamicBatch2D(maxTriangles = 6400)
    private val backdropRenderer = WorldBackdropRenderer()
    private val entityRenderer = EntityRenderer()

    private val screenMvp = FloatArray(16)
    private val worldMvp = FloatArray(16)

    private var surfaceAspect: Float = 16f / 9f
    private var lastFrameNanos: Long = 0L
    private var hudEmitAccumulator: Float = 0f
    private var visualClock: Float = 0f

    private var fpsFrameCounter: Int = 0
    private var fpsClock: Float = 0f
    private var measuredFps: Int = 60

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.07f, 0.05f, 0.11f, 1.0f)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        batch.initGl()
        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        val safeW = width.coerceAtLeast(1)
        val safeH = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, safeW, safeH)
        surfaceAspect = safeW.toFloat() / safeH.toFloat()
        Matrix.orthoM(screenMvp, 0, 0f, surfaceAspect, 0f, 1f, -1f, 1f)
        engine.updateViewport(safeW, safeH)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val rawDt = if (lastFrameNanos == 0L) 1f / 60f else (now - lastFrameNanos) / 1_000_000_000f
        lastFrameNanos = now
        val dt = rawDt.coerceIn(0f, 0.05f)
        visualClock += dt

        // Measure smoothed FPS
        fpsFrameCounter++
        fpsClock += rawDt.coerceIn(0f, 0.25f)
        if (fpsClock >= 0.5f) {
            measuredFps = (fpsFrameCounter / fpsClock).toInt().coerceIn(1, 144)
            fpsFrameCounter = 0
            fpsClock = 0f
        }

        // Advance simulation
        engine.update(dt)

        // Render frame
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        val cam = engine.camera
        backdropRenderer.render(
            batch = batch,
            screenMvp = screenMvp,
            aspect = surfaceAspect,
            cameraX = cam.x,
            world = engine.worldConfig,
            env = engine.environment,
            quality = engine.settings.graphicsQuality,
            clock = visualClock
        )

        Matrix.orthoM(worldMvp, 0, cam.left, cam.right, cam.bottom, cam.top, -1f, 1f)
        entityRenderer.render(batch, worldMvp, engine)

        // Emit HUD snapshot at ~20 Hz to avoid needless Compose recompositions
        hudEmitAccumulator += dt
        if (hudEmitAccumulator >= 0.05f) {
            hudEmitAccumulator = 0f
            onHudSnapshot(engine.snapshotHud(measuredFps))
        }
    }

    fun release() {
        batch.releaseGl()
    }
}
