package com.android.nafijrahaman.tepantor.game.particles

import com.android.nafijrahaman.tepantor.data.models.GraphicsQuality
import com.android.nafijrahaman.tepantor.game.GameConfig
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class ParticleStyle {
    DUST_SOFT,
    SAND_SPRAY,
    GLOW_SPARK,
    WIND_STREAK,
    RAIN_DROP,
    SNOW_FLAKE,
    FLOATING_LEAF
}

/**
 * Zero-allocation struct-of-arrays particle pool.
 * Honors GraphicsQuality scaling and Reduced Motion preferences.
 */
class ParticlePool(private val capacity: Int = GameConfig.MAX_PARTICLES) {
    val active = BooleanArray(capacity)
    val x = FloatArray(capacity)
    val y = FloatArray(capacity)
    val vx = FloatArray(capacity)
    val vy = FloatArray(capacity)
    val life = FloatArray(capacity)
    val maxLife = FloatArray(capacity)
    val size = FloatArray(capacity)
    val r = FloatArray(capacity)
    val g = FloatArray(capacity)
    val b = FloatArray(capacity)
    val a = FloatArray(capacity)
    val style = Array(capacity) { ParticleStyle.DUST_SOFT }

    private var cursor = 0
    private val rng = Random(7421)

    var quality: GraphicsQuality = GraphicsQuality.HIGH
    var reducedMotion: Boolean = false

    val maxActiveAllowed: Int
        get() {
            val base = (capacity * quality.particleScale).toInt().coerceAtLeast(40)
            return if (reducedMotion) (base * 0.45f).toInt().coerceAtLeast(24) else base
        }

    fun clear() {
        for (i in 0 until capacity) {
            active[i] = false
        }
        cursor = 0
    }

    fun spawn(
        px: Float,
        py: Float,
        pvx: Float,
        pvy: Float,
        lifetime: Float,
        pSize: Float,
        pr: Float,
        pg: Float,
        pb: Float,
        pa: Float,
        pStyle: ParticleStyle
    ) {
        val limit = maxActiveAllowed
        val idx = cursor % limit
        cursor = (cursor + 1) % limit
        active[idx] = true
        x[idx] = px
        y[idx] = py
        vx[idx] = pvx
        vy[idx] = pvy
        life[idx] = lifetime
        maxLife[idx] = lifetime.coerceAtLeast(0.05f)
        size[idx] = pSize
        r[idx] = pr
        g[idx] = pg
        b[idx] = pb
        a[idx] = pa
        style[idx] = pStyle
    }

    fun emitBurst(
        cx: Float,
        cy: Float,
        count: Int,
        speedMin: Float,
        speedMax: Float,
        pr: Float,
        pg: Float,
        pb: Float,
        pStyle: ParticleStyle = ParticleStyle.GLOW_SPARK
    ) {
        val scaledCount = ((count * quality.particleScale).toInt() * if (reducedMotion) 0.5f else 1f)
            .toInt().coerceAtLeast(2)
        for (i in 0 until scaledCount) {
            val angle = rng.nextFloat() * 6.283185f
            val speed = speedMin + rng.nextFloat() * (speedMax - speedMin)
            spawn(
                px = cx,
                py = cy,
                pvx = cos(angle) * speed,
                pvy = sin(angle) * speed + 1.2f,
                lifetime = 0.35f + rng.nextFloat() * 0.45f,
                pSize = 0.10f + rng.nextFloat() * 0.14f,
                pr = pr,
                pg = pg,
                pb = pb,
                pa = 0.92f,
                pStyle = pStyle
            )
        }
    }

    fun emitSandSpray(px: Float, py: Float, playerVx: Float, pr: Float, pg: Float, pb: Float, count: Int = 3) {
        val actual = if (reducedMotion) 1 else (count * quality.particleScale).toInt().coerceAtLeast(1)
        for (i in 0 until actual) {
            spawn(
                px = px - 0.18f + rng.nextFloat() * 0.25f,
                py = py + 0.06f,
                pvx = -playerVx * (0.28f + rng.nextFloat() * 0.25f),
                pvy = 0.8f + rng.nextFloat() * 2.1f,
                lifetime = 0.28f + rng.nextFloat() * 0.32f,
                pSize = 0.08f + rng.nextFloat() * 0.10f,
                pr = pr,
                pg = pg,
                pb = pb,
                pa = 0.72f,
                pStyle = ParticleStyle.SAND_SPRAY
            )
        }
    }

    fun update(dt: Float) {
        val limit = capacity
        for (i in 0 until limit) {
            if (!active[i]) continue
            life[i] -= dt
            if (life[i] <= 0f) {
                active[i] = false
                continue
            }
            x[i] += vx[i] * dt
            y[i] += vy[i] * dt
            when (style[i]) {
                ParticleStyle.SAND_SPRAY -> vy[i] -= 7.8f * dt
                ParticleStyle.GLOW_SPARK -> vy[i] -= 1.2f * dt
                ParticleStyle.RAIN_DROP -> Unit
                ParticleStyle.WIND_STREAK -> Unit
                ParticleStyle.DUST_SOFT -> vy[i] += 0.15f * dt
                ParticleStyle.SNOW_FLAKE -> {
                    x[i] += sin(life[i] * 3.4f + i) * 0.55f * dt
                }
                ParticleStyle.FLOATING_LEAF -> {
                    x[i] += sin(life[i] * 2.6f + i) * 0.85f * dt
                    y[i] += cos(life[i] * 3.1f + i) * 0.35f * dt
                }
            }
        }
    }
}
