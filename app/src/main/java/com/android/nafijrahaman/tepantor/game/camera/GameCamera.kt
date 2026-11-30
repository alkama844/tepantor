package com.android.nafijrahaman.tepantor.game.camera

import com.android.nafijrahaman.tepantor.game.GameConfig
import kotlin.math.sin

/**
 * Calm, smoothly eased atmospheric follow camera.
 * Keeps generous forward terrain visibility with controlled vertical tracking and minimal shake.
 */
class GameCamera {
    var x: Float = 0f
        private set
    var y: Float = 3.2f
        private set
    var zoom: Float = 1.0f
        private set

    var shakeOffsetX: Float = 0f
        private set
    var shakeOffsetY: Float = 0f
        private set

    private var shakeIntensity: Float = 0f
    private var shakeClock: Float = 0f

    var virtualWidth: Float = GameConfig.VIRTUAL_HEIGHT * (16f / 9f)
        private set
    val virtualHeight: Float
        get() = GameConfig.VIRTUAL_HEIGHT * zoom

    fun updateViewport(pixelWidth: Int, pixelHeight: Int) {
        val aspect = if (pixelHeight > 0) pixelWidth.toFloat() / pixelHeight.toFloat() else 16f / 9f
        virtualWidth = GameConfig.VIRTUAL_HEIGHT * aspect.coerceIn(1.33f, 2.5f)
    }

    fun snapTo(playerX: Float, playerY: Float) {
        x = playerX + virtualWidth * 0.25f
        y = playerY + 1.70f
        zoom = 1.0f
        shakeIntensity = 0f
        shakeOffsetX = 0f
        shakeOffsetY = 0f
    }

    fun triggerShake(amount: Float, reducedMotion: Boolean) {
        if (reducedMotion) return
        // Restrained micro-shake only on real physical impact
        shakeIntensity = maxOf(shakeIntensity, amount.coerceIn(0f, 0.26f))
    }

    fun update(
        dt: Float,
        playerX: Float,
        playerY: Float,
        playerVx: Float,
        groundY: Float,
        reducedMotion: Boolean,
        fallingInChasm: Boolean = false
    ) {
        // Generous look-ahead so upcoming dunes & obstacles are always clearly visible
        val speedNorm = ((playerVx - 5.5f) / 14f).coerceIn(0f, 1f)
        val lookAhead = virtualWidth * (0.24f + speedNorm * 0.05f)
        val targetX = if (fallingInChasm) playerX + virtualWidth * 0.14f else playerX + lookAhead

        val altitudeAboveGround = (playerY - groundY).coerceAtLeast(0f)
        val fallOffset = if (fallingInChasm) (playerY - groundY).coerceIn(-2.2f, 0f) * 0.45f else 0f
        val targetY = groundY + 1.75f + altitudeAboveGround * 0.42f + fallOffset

        val targetZoom = if (reducedMotion) {
            1.0f
        } else {
            (1.0f + speedNorm * 0.06f + (altitudeAboveGround * 0.018f).coerceIn(0f, 0.10f))
                .coerceIn(0.98f, 1.16f)
        }

        // Gentle exponential damping for cinematic smoothness without lag
        val xBlend = (dt * 7.2f).coerceIn(0f, 1f)
        val yBlend = (dt * 3.6f).coerceIn(0f, 1f)
        val zBlend = (dt * 2.0f).coerceIn(0f, 1f)

        x += (targetX - x) * xBlend
        y += (targetY - y) * yBlend
        zoom += (targetZoom - zoom) * zBlend

        if (shakeIntensity > 0.002f && !reducedMotion) {
            shakeClock += dt * 36f
            shakeOffsetX = sin(shakeClock * 1.2f) * shakeIntensity
            shakeOffsetY = sin(shakeClock * 1.9f + 0.7f) * shakeIntensity * 0.65f
            shakeIntensity = (shakeIntensity - dt * 1.7f).coerceAtLeast(0f)
        } else {
            shakeIntensity = 0f
            shakeOffsetX = 0f
            shakeOffsetY = 0f
        }
    }

    val left: Float get() = (x + shakeOffsetX) - (virtualWidth * zoom) * 0.5f
    val right: Float get() = (x + shakeOffsetX) + (virtualWidth * zoom) * 0.5f
    val bottom: Float get() = (y + shakeOffsetY) - (GameConfig.VIRTUAL_HEIGHT * zoom) * 0.5f
    val top: Float get() = (y + shakeOffsetY) + (GameConfig.VIRTUAL_HEIGHT * zoom) * 0.5f
}
