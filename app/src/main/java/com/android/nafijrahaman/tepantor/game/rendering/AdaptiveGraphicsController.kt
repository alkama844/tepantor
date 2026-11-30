package com.android.nafijrahaman.tepantor.game.rendering

import com.android.nafijrahaman.tepantor.data.models.GraphicsQuality

/**
 * Runtime adaptive graphics controller targeting smooth 60 FPS on modern devices
 * while gracefully preserving playability and visual clarity on low-end API 21+ hardware.
 *
 * When the user selects GraphicsQuality.AUTO:
 * - Initializes to an appropriate tier based on available heap memory & API level.
 * - Steps down (HIGH -> MEDIUM -> LOW) if sustained FPS drops below 44 FPS for 2.5s.
 * - Steps up (LOW -> MEDIUM -> HIGH) if sustained FPS holds >= 56 FPS for 5.0s.
 * When the user explicitly picks LOW, MEDIUM, or HIGH, honors that setting immediately.
 */
class AdaptiveGraphicsController(
    initialAutoTier: GraphicsQuality = detectInitialAutoTier()
) {
    var effectiveQuality: GraphicsQuality = when (initialAutoTier) {
        GraphicsQuality.LOW, GraphicsQuality.MEDIUM, GraphicsQuality.HIGH -> initialAutoTier
        GraphicsQuality.AUTO -> GraphicsQuality.HIGH
    }
        private set

    private var lowFpsSeconds: Float = 0f
    private var highFpsSeconds: Float = 0f

    fun update(requestedQuality: GraphicsQuality, measuredFps: Int, dt: Float): GraphicsQuality {
        if (requestedQuality != GraphicsQuality.AUTO) {
            effectiveQuality = requestedQuality
            lowFpsSeconds = 0f
            highFpsSeconds = 0f
            return effectiveQuality
        }

        val clampedDt = dt.coerceIn(0f, 0.25f)
        if (measuredFps in 1 until STEP_DOWN_FPS) {
            lowFpsSeconds += clampedDt
            highFpsSeconds = 0f
            if (lowFpsSeconds >= STEP_DOWN_HOLD_SECONDS) {
                effectiveQuality = when (effectiveQuality) {
                    GraphicsQuality.HIGH -> GraphicsQuality.MEDIUM
                    GraphicsQuality.MEDIUM -> GraphicsQuality.LOW
                    else -> GraphicsQuality.LOW
                }
                lowFpsSeconds = 0f
            }
        } else if (measuredFps >= STEP_UP_FPS) {
            highFpsSeconds += clampedDt
            lowFpsSeconds = (lowFpsSeconds - clampedDt).coerceAtLeast(0f)
            if (highFpsSeconds >= STEP_UP_HOLD_SECONDS) {
                effectiveQuality = when (effectiveQuality) {
                    GraphicsQuality.LOW -> GraphicsQuality.MEDIUM
                    GraphicsQuality.MEDIUM -> GraphicsQuality.HIGH
                    else -> GraphicsQuality.HIGH
                }
                highFpsSeconds = 0f
            }
        } else {
            // Stable middle band [44..55]: decay timers calmly to prevent oscillation
            lowFpsSeconds = (lowFpsSeconds - clampedDt * 0.5f).coerceAtLeast(0f)
            highFpsSeconds = (highFpsSeconds - clampedDt * 0.5f).coerceAtLeast(0f)
        }

        return effectiveQuality
    }

    companion object {
        const val STEP_DOWN_FPS = 44
        const val STEP_UP_FPS = 56
        const val STEP_DOWN_HOLD_SECONDS = 2.5f
        const val STEP_UP_HOLD_SECONDS = 5.0f

        fun detectInitialAutoTier(
            maxHeapMb: Long = Runtime.getRuntime().maxMemory() / (1024L * 1024L),
            cpuCores: Int = Runtime.getRuntime().availableProcessors()
        ): GraphicsQuality = when {
            maxHeapMb <= 128L || cpuCores <= 2 -> GraphicsQuality.LOW
            maxHeapMb <= 256L || cpuCores <= 4 -> GraphicsQuality.MEDIUM
            else -> GraphicsQuality.HIGH
        }
    }
}
