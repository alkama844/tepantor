package com.android.nafijrahaman.tepantor.game.rendering

import com.android.nafijrahaman.tepantor.data.models.WorldConfig
import com.android.nafijrahaman.tepantor.game.GameConfig
import com.android.nafijrahaman.tepantor.game.GameEngine
import com.android.nafijrahaman.tepantor.game.PlayerAnimState
import com.android.nafijrahaman.tepantor.game.wildlife.EagleState
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Hand-painted style articulated renderer for the Nomad Traveler and Eagle Companion.
 * Matches the cohesive adventure identity established by the custom app emblem:
 * - Traveler: cream-linen adventurer tunic, brown leather satchel & cross-strap,
 *   dark umber trousers & laced boots, flowing crimson cloak & dynamic multi-node scarf,
 *   warm sunlit hair & silhouette rim highlights across all 12 physics-driven states.
 * - Eagle Companion: ivory-white crown/head & fanned tail, rich chestnut-umber body,
 *   golden-ochre feathered wings with splayed primary tips across all 7 living states.
 */
class CharacterAndEagleRenderer {

    private val targetPose = FloatArray(22)

    fun renderPlayerShadow(batch: DynamicBatch2D, engine: GameEngine) {
        val p = engine.player
        val elevated = engine.terrain.findGroundedElevatedSupport(p.x, p.y, engine.obstacles)
        val groundY = when {
            elevated != Float.NEGATIVE_INFINITY -> elevated
            !engine.terrain.isInsideGap(p.x) -> engine.terrain.getSurfaceHeightAt(p.x)
            else -> return
        }
        val altitude = (p.y - groundY).coerceAtLeast(0f)
        if (altitude > 5.5f) return
        val factor = (1f - altitude / 5.5f).coerceIn(0f, 1f)
        val rx = 0.54f * (0.55f + 0.45f * factor)
        val ry = 0.11f * (0.55f + 0.45f * factor)
        batch.addEllipse(p.x, groundY + 0.02f, rx, ry, 14, 0.04f, 0.03f, 0.06f, 0.42f * factor)
    }

    fun renderPlayer(batch: DynamicBatch2D, engine: GameEngine, world: WorldConfig) {
        val p = engine.player
        val glow = world.palette.accentGlow
        val light = (0.72f + engine.environment.ambientLightFactor * 0.30f).coerceIn(0.68f, 1.02f)
        val rad = Math.toRadians(p.rotationDeg.toDouble()).toFloat()
        val cosA = cos(rad)
        val sinA = sin(rad)

        fun wx(lx: Float, ly: Float): Float = p.x + lx * cosA - ly * sinA
        fun wy(lx: Float, ly: Float): Float = p.y + lx * sinA + ly * cosA

        // 1. Flowing crimson-scarlet scarf trail with warm sunlit gold edge
        for (i in 0 until GameConfig.SCARF_NODE_COUNT - 1) {
            val t = i.toFloat() / (GameConfig.SCARF_NODE_COUNT - 1).toFloat()
            val thick = 0.135f * (1f - t * 0.50f)
            val sr = ((0.84f - t * 0.10f) * light).coerceIn(0f, 1f)
            val sg = ((0.14f + t * 0.10f) * light).coerceIn(0f, 1f)
            val sb = ((0.13f + t * 0.06f) * light).coerceIn(0f, 1f)
            batch.addLineSegment(
                p.scarfX[i], p.scarfY[i],
                p.scarfX[i + 1], p.scarfY[i + 1],
                thick, sr, sg, sb, 0.96f * (1f - t * 0.18f)
            )
            // Subtle sunlit highlight ribbon along top of scarf
            if (i < GameConfig.SCARF_NODE_COUNT - 3) {
                batch.addLineSegment(
                    p.scarfX[i], p.scarfY[i] + thick * 0.35f,
                    p.scarfX[i + 1], p.scarfY[i + 1] + thick * 0.30f,
                    0.024f, 0.98f, 0.56f, 0.36f, 0.55f * (1f - t)
                )
            }
        }

        // 2. Solar Surge Boost Aura
        if (p.boostTimer > 0f) {
            batch.addGlowDisc(wx(0f, 0.64f), wy(0f, 0.64f), 1.25f, glow.r, glow.g, glow.b, 0.36f)
            batch.addLineSegment(
                wx(-0.22f, 0.56f), wy(-0.22f, 0.56f),
                wx(-1.45f, 0.48f), wy(-1.45f, 0.48f),
                0.24f, glow.r, glow.g, glow.b, 0.44f
            )
        }

        // 2b. Version 2 Bengali Folklore Magical Power Visual Feedback
        val pm = engine.powerManager
        val pulse = 0.85f + 0.15f * sin(p.animClock * 6.5f)
        if (pm.hasGoldenTalisman() || pm.talismanFlashTimer > 0f) {
            val shieldBoost = if (pm.talismanFlashTimer > 0f) 0.55f else 0.24f
            val r = 0.82f + (if (pm.talismanFlashTimer > 0f) 0.24f else 0f)
            val cx = wx(0.02f, 0.68f)
            val cy = wy(0.02f, 0.68f)
            batch.addGlowDisc(cx, cy, r * 1.18f, 1.0f, 0.84f, 0.30f, shieldBoost * pulse)
            val segs = 14
            for (s in 0 until segs) {
                val a0 = (s * Math.PI * 2.0 / segs).toFloat() + p.animClock * 0.9f
                val a1 = ((s + 1) * Math.PI * 2.0 / segs).toFloat() + p.animClock * 0.9f
                batch.addLineSegment(
                    cx + cos(a0) * r, cy + sin(a0) * r,
                    cx + cos(a1) * r, cy + sin(a1) * r,
                    0.032f, 1.0f, 0.88f, 0.42f, (0.58f + shieldBoost * 0.6f).coerceAtMost(0.95f)
                )
            }
        }
        if (pm.isWindSpiritActive()) {
            batch.addGlowDisc(wx(-0.18f, 0.64f), wy(-0.18f, 0.64f), 1.05f, 0.42f, 0.90f, 1.0f, 0.22f * pulse)
            for (k in 0 until 3) {
                val yOff = 0.26f + k * 0.34f + sin(p.animClock * 11f + k * 1.7f) * 0.06f
                val len = 1.25f + k * 0.25f
                batch.addLineSegment(
                    wx(-0.10f, yOff), wy(-0.10f, yOff),
                    wx(-0.10f - len, yOff - 0.04f), wy(-0.10f - len, yOff - 0.04f),
                    0.055f, 0.66f, 0.95f, 1.0f, 0.62f
                )
            }
        }
        if (pm.isForestBlessingActive()) {
            val cx = wx(0.02f, 0.66f)
            val cy = wy(0.02f, 0.66f)
            batch.addGlowDisc(cx, cy, 1.02f, 0.30f, 0.86f, 0.46f, 0.20f * pulse)
            for (k in 0 until 3) {
                val ang = p.animClock * 3.1f + k * 2.094f
                val lx = cx + cos(ang) * 0.72f
                val ly = cy + sin(ang) * 0.56f
                batch.addRotatedRect(lx, ly, 0.16f, 0.075f, ang + 0.6f, 0.48f, 0.94f, 0.52f, 0.92f)
            }
        }
        if (pm.isThunderPowerActive()) {
            val cx = wx(0.08f, 0.68f)
            val cy = wy(0.08f, 0.68f)
            batch.addGlowDisc(cx, cy, 0.96f, 0.58f, 0.80f, 1.0f, 0.24f * pulse)
            val zig = sin(p.animClock * 26f) * 0.16f
            batch.addLineSegment(wx(-0.16f, 0.94f), wy(-0.16f, 0.94f), wx(0.20f, 0.78f + zig), wy(0.20f, 0.78f + zig), 0.042f, 0.88f, 0.96f, 1.0f, 0.85f)
            batch.addLineSegment(wx(0.20f, 0.78f + zig), wy(0.20f, 0.78f + zig), wx(0.46f, 0.58f - zig), wy(0.46f, 0.58f - zig), 0.036f, 0.62f, 0.84f, 1.0f, 0.80f)
        }
        if (pm.hasPhoenixFeather() && pm.phoenixFlashTimer <= 0f) {
            // Subtle warm ember shimmer on cloak hem signifying Phoenix Feather protection
            batch.addGlowDisc(wx(-0.18f, 0.78f), wy(-0.18f, 0.78f), 0.56f, 1.0f, 0.52f, 0.18f, 0.18f * pulse)
        }
        if (pm.phoenixFlashTimer > 0f) {
            val fAlpha = (pm.phoenixFlashTimer / 1.2f).coerceIn(0f, 1f)
            val cx = wx(0f, 0.72f)
            val cy = wy(0f, 0.72f)
            batch.addGlowDisc(cx, cy, 1.85f, 1.0f, 0.56f, 0.16f, 0.44f * fAlpha)
            batch.addTriangle(
                wx(-0.08f, 0.82f), wy(-0.08f, 0.82f), 1.0f, 0.86f, 0.34f, 0.90f * fAlpha,
                wx(-1.32f, 1.44f), wy(-1.32f, 1.44f), 1.0f, 0.36f, 0.12f, 0.22f * fAlpha,
                wx(-0.56f, 0.46f), wy(-0.56f, 0.46f), 1.0f, 0.54f, 0.16f, 0.74f * fAlpha
            )
            batch.addTriangle(
                wx(0.08f, 0.82f), wy(0.08f, 0.82f), 1.0f, 0.86f, 0.34f, 0.90f * fAlpha,
                wx(1.18f, 1.38f), wy(1.18f, 1.38f), 1.0f, 0.36f, 0.12f, 0.22f * fAlpha,
                wx(0.48f, 0.48f), wy(0.48f, 0.48f), 1.0f, 0.54f, 0.16f, 0.74f * fAlpha
            )
        }

        // 3. Horizon Glide luminous energy wings
        if (p.isGliding) {
            batch.addTriangle(
                wx(0.06f, 0.88f), wy(0.06f, 0.88f), glow.r, glow.g, glow.b, 0.78f,
                wx(-0.98f, 1.26f), wy(-0.98f, 1.26f), glow.r, glow.g, glow.b, 0.18f,
                wx(-0.30f, 0.58f), wy(-0.30f, 0.58f), glow.r, glow.g, glow.b, 0.54f
            )
            batch.addTriangle(
                wx(0.06f, 0.88f), wy(0.06f, 0.88f), 1f, 0.97f, 0.86f, 0.68f,
                wx(0.76f, 1.18f), wy(0.76f, 1.18f), glow.r, glow.g, glow.b, 0.16f,
                wx(0.20f, 0.64f), wy(0.20f, 0.64f), glow.r, glow.g, glow.b, 0.48f
            )
            batch.addGlowDisc(wx(0f, 0.94f), wy(0f, 0.94f), 0.95f, glow.r, glow.g, glow.b, 0.24f)
        }

        val showCarpet = pm.isFlyingCarpetActive()
        val showBoard = !showCarpet && when (p.animState) {
            PlayerAnimState.SLIDING,
            PlayerAnimState.BACKFLIP,
            PlayerAnimState.FRONTFLIP,
            PlayerAnimState.BOOSTING -> true
            PlayerAnimState.JUMPING, PlayerAnimState.FALLING -> p.flipsThisAirborne > 0 || abs(p.slopeAngleDeg) > 6f
            else -> false
        }

        // 4. Ornate woven Bengali folklore Flying Carpet OR Hand-carved adventure board
        if (showCarpet) {
            val wave = sin(p.animClock * 9.0f) * 0.055f
            batch.addGlowDisc(wx(0f, 0.02f), wy(0f, 0.02f), 1.05f, 1.0f, 0.76f, 0.28f, 0.30f)
            batch.addLineSegment(
                wx(-0.74f, 0.03f + wave), wy(-0.74f, 0.03f + wave),
                wx(0.76f, 0.06f - wave * 0.5f), wy(0.76f, 0.06f - wave * 0.5f),
                0.145f, 0.78f, 0.14f, 0.24f, 0.98f
            )
            batch.addLineSegment(
                wx(-0.68f, 0.04f + wave), wy(-0.68f, 0.04f + wave),
                wx(0.70f, 0.07f - wave * 0.5f), wy(0.70f, 0.07f - wave * 0.5f),
                0.052f, 0.98f, 0.80f, 0.28f, 0.98f
            )
            // Gold corner tassels trailing behind carpet
            batch.addLineSegment(
                wx(-0.74f, 0.03f + wave), wy(-0.74f, 0.03f + wave),
                wx(-0.96f, -0.02f + wave * 1.4f), wy(-0.96f, -0.02f + wave * 1.4f),
                0.045f, 0.98f, 0.82f, 0.32f, 0.92f
            )
        } else if (showBoard) {
            batch.addLineSegment(
                wx(-0.46f, 0.05f), wy(-0.46f, 0.05f),
                wx(0.48f, 0.07f), wy(0.48f, 0.07f),
                0.095f, 0.58f * light, 0.36f * light, 0.18f * light, 1f
            )
            batch.addLineSegment(
                wx(0.45f, 0.07f), wy(0.45f, 0.07f),
                wx(0.62f, 0.17f), wy(0.62f, 0.17f),
                0.08f, 0.94f * light, 0.74f * light, 0.36f * light, 1f
            )
        }

        // Compute target skeleton joints driven by true distance stride (zero skating)
        val stridePhase = p.strideDistance * 2.55f
        val sSin = sin(stridePhase)
        val sCos = cos(stridePhase)
        val breath = sin(p.animClock * 2.4f) * 0.02f

        var hipX = 0f; var hipY = 0.54f
        var shoulderX = 0.06f; var shoulderY = 0.94f
        var headX = 0.09f; var headY = 1.15f
        var bKneeX = -0.10f; var bKneeY = 0.28f; var bFootX = -0.16f; var bFootY = 0.04f
        var fKneeX = 0.12f; var fKneeY = 0.28f; var fFootX = 0.18f; var fFootY = 0.04f
        var bElbowX = -0.14f; var bElbowY = 0.74f; var bHandX = -0.24f; var bHandY = 0.58f
        var fElbowX = 0.22f; var fElbowY = 0.75f; var fHandX = 0.34f; var fHandY = 0.65f

        when (p.animState) {
            PlayerAnimState.IDLE -> {
                hipY = 0.53f + breath
                shoulderX = 0.02f; shoulderY = 0.95f + breath
                headX = 0.03f; headY = 1.16f + breath
                bKneeX = -0.08f; bKneeY = 0.27f; bFootX = -0.10f; bFootY = 0.04f
                fKneeX = 0.09f; fKneeY = 0.27f; fFootX = 0.12f; fFootY = 0.04f
                bElbowX = -0.12f; bElbowY = 0.73f; bHandX = -0.14f; bHandY = 0.53f
                fElbowX = 0.14f; fElbowY = 0.73f; fHandX = 0.16f; fHandY = 0.53f
            }
            PlayerAnimState.RUNNING -> {
                val bounce = abs(sSin) * 0.052f
                val uphillLean = (p.slopeAngleDeg * 0.004f).coerceIn(-0.08f, 0.10f)
                hipX = 0.02f; hipY = 0.52f + bounce
                shoulderX = 0.11f + uphillLean; shoulderY = 0.94f + bounce
                headX = 0.15f + uphillLean; headY = 1.15f + bounce

                fKneeX = 0.05f + sSin * 0.22f
                fKneeY = 0.29f + (sCos.coerceAtLeast(0f)) * 0.11f
                fFootX = fKneeX + sSin * 0.17f - 0.05f
                fFootY = (0.04f + (sCos.coerceAtLeast(0f)) * 0.15f).coerceAtLeast(0.03f)

                bKneeX = 0.05f - sSin * 0.22f
                bKneeY = 0.29f + ((-sCos).coerceAtLeast(0f)) * 0.11f
                bFootX = bKneeX - sSin * 0.17f - 0.05f
                bFootY = (0.04f + ((-sCos).coerceAtLeast(0f)) * 0.15f).coerceAtLeast(0.03f)

                fElbowX = shoulderX - sSin * 0.18f
                fElbowY = shoulderY - 0.19f
                fHandX = fElbowX + 0.14f - sSin * 0.12f
                fHandY = fElbowY + 0.04f + (-sSin).coerceAtLeast(0f) * 0.12f

                bElbowX = shoulderX + sSin * 0.18f
                bElbowY = shoulderY - 0.19f
                bHandX = bElbowX + 0.14f + sSin * 0.12f
                bHandY = bElbowY + 0.04f + sSin.coerceAtLeast(0f) * 0.12f
            }
            PlayerAnimState.SLIDING -> {
                hipX = -0.02f; hipY = 0.43f
                shoulderX = 0.14f; shoulderY = 0.79f
                headX = 0.20f; headY = 0.98f
                bKneeX = -0.14f; bKneeY = 0.24f; bFootX = -0.22f; bFootY = 0.08f
                fKneeX = 0.18f; fKneeY = 0.26f; fFootX = 0.22f; fFootY = 0.09f
                bElbowX = -0.14f; bElbowY = 0.69f; bHandX = -0.34f; bHandY = 0.63f
                fElbowX = 0.30f; fElbowY = 0.69f; fHandX = 0.42f; fHandY = 0.73f
            }
            PlayerAnimState.JUMPING -> {
                hipX = 0.02f; hipY = 0.57f
                shoulderX = 0.10f; shoulderY = 0.99f
                headX = 0.13f; headY = 1.20f
                fKneeX = 0.22f; fKneeY = 0.44f; fFootX = 0.14f; fFootY = 0.18f
                bKneeX = -0.10f; bKneeY = 0.30f; bFootX = -0.22f; bFootY = 0.06f
                fElbowX = 0.28f; fElbowY = 1.03f; fHandX = 0.38f; fHandY = 1.19f
                bElbowX = -0.12f; bElbowY = 0.85f; bHandX = -0.26f; bHandY = 0.71f
            }
            PlayerAnimState.FALLING -> {
                hipX = 0.0f; hipY = 0.53f
                shoulderX = 0.06f; shoulderY = 0.93f
                headX = 0.10f; headY = 1.14f
                fKneeX = 0.16f; fKneeY = 0.32f; fFootX = 0.18f; fFootY = 0.08f
                bKneeX = -0.14f; bKneeY = 0.34f; bFootX = -0.22f; bFootY = 0.14f
                fElbowX = 0.26f; fElbowY = 0.91f; fHandX = 0.42f; fHandY = 0.99f
                bElbowX = -0.16f; bElbowY = 0.89f; bHandX = -0.32f; bHandY = 0.97f
            }
            PlayerAnimState.LANDING -> {
                hipX = -0.02f; hipY = 0.39f
                shoulderX = 0.12f; shoulderY = 0.75f
                headX = 0.17f; headY = 0.94f
                fKneeX = 0.22f; fKneeY = 0.24f; fFootX = 0.18f; fFootY = 0.05f
                bKneeX = -0.12f; bKneeY = 0.22f; bFootX = -0.18f; bFootY = 0.05f
                fElbowX = 0.28f; fElbowY = 0.63f; fHandX = 0.38f; fHandY = 0.53f
                bElbowX = -0.12f; bElbowY = 0.63f; bHandX = -0.26f; bHandY = 0.55f
            }
            PlayerAnimState.RECOVERING -> {
                val sway = sin(p.animClock * 9.5f) * 0.04f
                hipX = 0.0f; hipY = 0.46f
                shoulderX = 0.14f; shoulderY = 0.85f
                headX = 0.19f; headY = 1.05f
                fKneeX = 0.18f + sway; fKneeY = 0.27f; fFootX = 0.18f; fFootY = 0.04f
                bKneeX = -0.14f - sway; bKneeY = 0.25f; bFootX = -0.20f; bFootY = 0.04f
                fElbowX = 0.26f; fElbowY = 0.72f; fHandX = 0.38f; fHandY = 0.68f
                bElbowX = -0.12f; bElbowY = 0.70f; bHandX = -0.28f; bHandY = 0.64f
            }
            PlayerAnimState.GLIDING -> {
                hipX = -0.14f; hipY = 0.65f
                shoulderX = 0.16f; shoulderY = 0.83f
                headX = 0.32f; headY = 0.91f
                fKneeX = -0.38f; fKneeY = 0.52f; fFootX = -0.62f; fFootY = 0.42f
                bKneeX = -0.42f; bKneeY = 0.58f; bFootX = -0.66f; bFootY = 0.50f
                fElbowX = 0.34f; fElbowY = 0.94f; fHandX = 0.52f; fHandY = 1.02f
                bElbowX = -0.08f; bElbowY = 0.94f; bHandX = -0.34f; bHandY = 1.00f
            }
            PlayerAnimState.BACKFLIP, PlayerAnimState.FRONTFLIP -> {
                hipX = 0.0f; hipY = 0.45f
                shoulderX = 0.08f; shoulderY = 0.79f
                headX = 0.12f; headY = 0.97f
                fKneeX = 0.24f; fKneeY = 0.42f; fFootX = 0.12f; fFootY = 0.14f
                bKneeX = 0.14f; bKneeY = 0.36f; bFootX = -0.04f; bFootY = 0.12f
                fElbowX = 0.24f; fElbowY = 0.62f; fHandX = 0.20f; fHandY = 0.44f
                bElbowX = -0.06f; bElbowY = 0.62f; bHandX = 0.08f; bHandY = 0.42f
            }
            PlayerAnimState.BOOSTING -> {
                hipX = -0.04f; hipY = 0.45f
                shoulderX = 0.22f; shoulderY = 0.79f
                headX = 0.34f; headY = 0.95f
                fKneeX = 0.20f; fKneeY = 0.26f; fFootX = 0.22f; fFootY = 0.08f
                bKneeX = -0.18f; bKneeY = 0.24f; bFootX = -0.26f; bFootY = 0.08f
                fElbowX = 0.36f; fElbowY = 0.72f; fHandX = 0.48f; fHandY = 0.74f
                bElbowX = -0.06f; bElbowY = 0.66f; bHandX = -0.32f; bHandY = 0.58f
            }
            PlayerAnimState.CRASHED -> {
                hipX = -0.08f; hipY = 0.26f
                shoulderX = 0.14f; shoulderY = 0.40f
                headX = 0.26f; headY = 0.52f
                fKneeX = 0.18f; fKneeY = 0.16f; fFootX = 0.26f; fFootY = 0.06f
                bKneeX = -0.20f; bKneeY = 0.18f; bFootX = -0.34f; bFootY = 0.08f
                fElbowX = 0.28f; fElbowY = 0.32f; fHandX = 0.40f; fHandY = 0.18f
                bElbowX = -0.06f; bElbowY = 0.36f; bHandX = -0.22f; bHandY = 0.26f
            }
        }

        targetPose[0] = hipX; targetPose[1] = hipY
        targetPose[2] = shoulderX; targetPose[3] = shoulderY
        targetPose[4] = headX; targetPose[5] = headY
        targetPose[6] = bKneeX; targetPose[7] = bKneeY
        targetPose[8] = bFootX; targetPose[9] = bFootY
        targetPose[10] = fKneeX; targetPose[11] = fKneeY
        targetPose[12] = fFootX; targetPose[13] = fFootY
        targetPose[14] = bElbowX; targetPose[15] = bElbowY
        targetPose[16] = bHandX; targetPose[17] = bHandY
        targetPose[18] = fElbowX; targetPose[19] = fElbowY
        targetPose[20] = fHandX; targetPose[21] = fHandY

        val bp = p.blendedPose
        val blendAlpha = if (bp[25] < 0.5f) 1f else 0.34f
        for (i in 0 until 22) {
            bp[i] = bp[i] + (targetPose[i] - bp[i]) * blendAlpha
        }
        bp[25] = 1f

        val jHipX = bp[0]; val jHipY = bp[1]
        val jShX = bp[2]; val jShY = bp[3]
        val jHeadX = bp[4]; val jHeadY = bp[5]
        val jBKneeX = bp[6]; val jBKneeY = bp[7]
        val jBFootX = bp[8]; val jBFootY = bp[9]
        val jFKneeX = bp[10]; val jFKneeY = bp[11]
        val jFFootX = bp[12]; val jFFootY = bp[13]
        val jBElbowX = bp[14]; val jBElbowY = bp[15]
        val jBHandX = bp[16]; val jBHandY = bp[17]
        val jFElbowX = bp[18]; val jFElbowY = bp[19]
        val jFHandX = bp[20]; val jFHandY = bp[21]

        // Hand-painted Nomad Traveler palette matching app emblem:
        // Warm cream-linen tunic, deep umber trousers, brown leather satchel & boots, crimson cloak
        val tunicR = 0.90f * light; val tunicG = 0.85f * light; val tunicB = 0.76f * light
        val tunicShadowR = 0.72f * light; val tunicShadowG = 0.65f * light; val tunicShadowB = 0.56f * light
        val trouserR = 0.24f * light; val trouserG = 0.16f * light; val trouserB = 0.14f * light
        val trouserBackR = 0.17f * light; val trouserBackG = 0.11f * light; val trouserBackB = 0.10f * light
        val leatherR = 0.44f * light; val leatherG = 0.24f * light; val leatherB = 0.13f * light
        val skinR = 0.86f * light; val skinG = 0.66f * light; val skinB = 0.50f * light
        val cloakR = 0.80f * light; val cloakG = 0.15f * light; val cloakB = 0.15f * light
        val cloakDarkR = 0.54f * light; val cloakDarkG = 0.10f * light; val cloakDarkB = 0.11f * light
        val hairR = 0.16f * light; val hairG = 0.11f * light; val hairB = 0.09f * light
        val goldR = 0.94f * light; val goldG = 0.74f * light; val goldB = 0.36f * light

        // 5. Back arm (sleeve + forearm) & back leg (trouser + boot)
        batch.addLineSegment(wx(jShX, jShY), wy(jShX, jShY), wx(jBElbowX, jBElbowY), wy(jBElbowX, jBElbowY), 0.088f, tunicShadowR, tunicShadowG, tunicShadowB, 1f)
        batch.addLineSegment(wx(jBElbowX, jBElbowY), wy(jBElbowX, jBElbowY), wx(jBHandX, jBHandY), wy(jBHandX, jBHandY), 0.068f, skinR * 0.86f, skinG * 0.86f, skinB * 0.86f, 1f)
        batch.addLineSegment(wx(jHipX, jHipY), wy(jHipX, jHipY), wx(jBKneeX, jBKneeY), wy(jBKneeX, jBKneeY), 0.110f, trouserBackR, trouserBackG, trouserBackB, 1f)
        batch.addLineSegment(wx(jBKneeX, jBKneeY), wy(jBKneeX, jBKneeY), wx(jBFootX, jBFootY), wy(jBFootX, jBFootY), 0.092f, leatherR * 0.78f, leatherG * 0.78f, leatherB * 0.78f, 1f)

        // 6. Layered flowing crimson cloak behind shoulders with golden trim
        val flutter = sin(p.animClock * 7.2f) * 0.062f + (p.vx * 0.015f)
        val cloakTailX = jHipX - 0.44f - flutter * 0.45f
        val cloakTailY = jHipY - 0.08f + flutter
        batch.addTriangle(
            wx(jShX - 0.03f, jShY + 0.04f), wy(jShX - 0.03f, jShY + 0.04f), cloakR, cloakG, cloakB, 0.98f,
            wx(cloakTailX, cloakTailY), wy(cloakTailX, cloakTailY), cloakDarkR, cloakDarkG, cloakDarkB, 0.95f,
            wx(jHipX - 0.06f, jHipY - 0.06f), wy(jHipX - 0.06f, jHipY - 0.06f), cloakDarkR * 1.15f, cloakDarkG * 1.15f, cloakDarkB * 1.15f, 0.96f
        )
        batch.addLineSegment(
            wx(cloakTailX, cloakTailY), wy(cloakTailX, cloakTailY),
            wx(jHipX - 0.06f, jHipY - 0.06f), wy(jHipX - 0.06f, jHipY - 0.06f),
            0.026f, goldR, goldG, goldB, 0.85f
        )

        // 7. Cream-linen adventurer tunic torso + tunic hem + leather belt + satchel & diagonal strap
        batch.addLineSegment(wx(jHipX, jHipY), wy(jHipX, jHipY), wx(jShX, jShY), wy(jShX, jShY), 0.22f, tunicR, tunicG, tunicB, 1f)
        // Lower tunic flare over hip
        batch.addTriangle(
            wx(jHipX - 0.11f, jHipY + 0.02f), wy(jHipX - 0.11f, jHipY + 0.02f), tunicShadowR, tunicShadowG, tunicShadowB, 1f,
            wx(jHipX + 0.12f, jHipY + 0.02f), wy(jHipX + 0.12f, jHipY + 0.02f), tunicR, tunicG, tunicB, 1f,
            wx(jHipX - 0.02f, jHipY - 0.14f), wy(jHipX - 0.02f, jHipY - 0.14f), tunicShadowR, tunicShadowG, tunicShadowB, 1f
        )
        // Diagonal leather satchel strap & belt + bronze buckle
        batch.addLineSegment(
            wx(jShX + 0.06f, jShY - 0.02f), wy(jShX + 0.06f, jShY - 0.02f),
            wx(jHipX - 0.10f, jHipY + 0.02f), wy(jHipX - 0.10f, jHipY + 0.02f),
            0.040f, leatherR, leatherG, leatherB, 1f
        )
        batch.addLineSegment(
            wx(jHipX - 0.11f, jHipY + 0.04f), wy(jHipX - 0.11f, jHipY + 0.04f),
            wx(jHipX + 0.12f, jHipY + 0.06f), wy(jHipX + 0.12f, jHipY + 0.06f),
            0.058f, leatherR * 0.90f, leatherG * 0.90f, leatherB * 0.90f, 1f
        )
        // Swinging leather hip satchel
        val satchelX = jHipX - 0.13f - flutter * 0.15f
        val satchelY = jHipY - 0.04f
        batch.addRotatedRect(wx(satchelX, satchelY), wy(satchelX, satchelY), 0.16f, 0.13f, rad - 0.18f, leatherR * 1.08f, leatherG * 1.05f, leatherB, 1f)
        batch.addCircle(wx(satchelX, satchelY), wy(satchelX, satchelY), 0.022f, 6, goldR, goldG, goldB, 1f)
        batch.addCircle(wx(jHipX + 0.06f, jHipY + 0.055f), wy(jHipX + 0.06f, jHipY + 0.055f), 0.028f, 8, goldR, goldG, goldB, 1f)

        // Crimson shoulder collar wrap
        batch.addLineSegment(
            wx(jShX - 0.09f, jShY + 0.01f), wy(jShX - 0.09f, jShY + 0.01f),
            wx(jShX + 0.10f, jShY + 0.02f), wy(jShX + 0.10f, jShY + 0.02f),
            0.082f, cloakR, cloakG, cloakB, 1f
        )

        // 8. Front leg (trouser + leather boot) & front arm (linen sleeve + leather bracer + hand)
        batch.addLineSegment(wx(jHipX, jHipY), wy(jHipX, jHipY), wx(jFKneeX, jFKneeY), wy(jFKneeX, jFKneeY), 0.114f, trouserR, trouserG, trouserB, 1f)
        batch.addLineSegment(wx(jFKneeX, jFKneeY), wy(jFKneeX, jFKneeY), wx(jFFootX, jFFootY), wy(jFFootX, jFFootY), 0.095f, leatherR, leatherG, leatherB, 1f)
        batch.addLineSegment(wx(jShX, jShY), wy(jShX, jShY), wx(jFElbowX, jFElbowY), wy(jFElbowX, jFElbowY), 0.090f, tunicR, tunicG, tunicB, 1f)
        batch.addLineSegment(wx(jFElbowX, jFElbowY), wy(jFElbowX, jFElbowY), wx(jFHandX, jFHandY), wy(jFHandX, jFHandY), 0.072f, leatherR * 0.95f, leatherG * 0.90f, leatherB * 0.85f, 1f)
        batch.addCircle(wx(jFHandX, jFHandY), wy(jFHandX, jFHandY), 0.042f, 8, skinR, skinG, skinB, 1f)

        // 9. Adventurer head + windswept tousled dark hair + warm sunlit rim
        batch.addCircle(wx(jHeadX, jHeadY), wy(jHeadX, jHeadY), 0.138f, 12, skinR, skinG, skinB, 1f)
        // Windswept dark hair crown & back locks
        batch.addCircle(wx(jHeadX - 0.025f, jHeadY + 0.042f), wy(jHeadX - 0.025f, jHeadY + 0.042f), 0.132f, 12, hairR, hairG, hairB, 1f)
        batch.addTriangle(
            wx(jHeadX - 0.06f, jHeadY + 0.16f), wy(jHeadX - 0.06f, jHeadY + 0.16f), hairR, hairG, hairB, 1f,
            wx(jHeadX - 0.22f, jHeadY + 0.08f), wy(jHeadX - 0.22f, jHeadY + 0.08f), hairR, hairG, hairB, 1f,
            wx(jHeadX - 0.06f, jHeadY - 0.04f), wy(jHeadX - 0.06f, jHeadY - 0.04f), hairR, hairG, hairB, 1f
        )
        batch.addTriangle(
            wx(jHeadX + 0.02f, jHeadY + 0.15f), wy(jHeadX + 0.02f, jHeadY + 0.15f), hairR, hairG, hairB, 1f,
            wx(jHeadX + 0.15f, jHeadY + 0.11f), wy(jHeadX + 0.15f, jHeadY + 0.11f), hairR, hairG, hairB, 1f,
            wx(jHeadX + 0.04f, jHeadY + 0.05f), wy(jHeadX + 0.04f, jHeadY + 0.05f), hairR, hairG, hairB, 1f
        )
        // Warm golden sunlit rim along hair crest for contrast in every biome & night phase
        batch.addLineSegment(
            wx(jHeadX - 0.06f, jHeadY + 0.16f), wy(jHeadX - 0.06f, jHeadY + 0.16f),
            wx(jHeadX + 0.10f, jHeadY + 0.13f), wy(jHeadX + 0.10f, jHeadY + 0.13f),
            0.024f, goldR, goldG, goldB, 0.78f
        )
        // Subtle crisp eye dot
        batch.addCircle(wx(jHeadX + 0.075f, jHeadY + 0.01f), wy(jHeadX + 0.075f, jHeadY + 0.01f), 0.020f, 6, 0.14f, 0.10f, 0.10f, 1f)
    }

    /**
     * Renders the living Eagle Companion matching the app emblem:
     * ivory-white head & tail, rich chestnut-umber body, and sunlit golden-umber feathered wings.
     */
    fun renderEagleCompanion(batch: DynamicBatch2D, engine: GameEngine, world: WorldConfig) {
        val e = engine.eagle
        if (!e.active || e.opacity <= 0.02f) return
        val cam = engine.camera
        if (e.x < cam.left - 2.5f || e.x > cam.right + 2.5f) return

        val a = e.opacity
        val light = (0.74f + engine.environment.ambientLightFactor * 0.28f).coerceIn(0.70f, 1.02f)
        val dir = if (e.facingRight) 1f else -1f
        val rad = Math.toRadians(e.bodyPitchDeg.toDouble()).toFloat() * dir
        val cosA = cos(rad)
        val sinA = sin(rad)

        fun ex(lx: Float, ly: Float): Float = e.x + (lx * dir) * cosA - ly * sinA
        fun ey(lx: Float, ly: Float): Float = e.y + (lx * dir) * sinA + ly * cosA

        // Emblem-matched Sea/Bald-Golden Eagle plumage
        val bodyR = 0.30f * light; val bodyG = 0.17f * light; val bodyB = 0.10f * light
        val wingDarkR = 0.21f * light; val wingDarkG = 0.12f * light; val wingDarkB = 0.07f * light
        val wingGoldR = 0.68f * light; val wingGoldG = 0.42f * light; val wingGoldB = 0.18f * light
        val headWhiteR = 0.96f * light; val headWhiteG = 0.94f * light; val headWhiteB = 0.88f * light
        val tailWhiteR = 0.94f * light; val tailWhiteG = 0.88f * light; val tailWhiteB = 0.78f * light
        val beakR = 0.98f * light; val beakG = 0.78f * light; val beakB = 0.22f * light

        val isPerched = e.state == EagleState.PERCHED_IDLE || e.state == EagleState.PERCHED_LOOK_AROUND

        if (isPerched) {
            val headShiftX = e.headTurnAmount * 0.055f
            val headShiftY = abs(e.headTurnAmount) * 0.018f
            val ruffle = e.featherRuffle

            // Golden talons gripping shoulder
            batch.addLineSegment(ex(-0.04f, 0.02f), ey(-0.04f, 0.02f), ex(-0.06f, -0.04f), ey(-0.06f, -0.04f), 0.032f, beakR, beakG * 0.85f, beakB, a)
            batch.addLineSegment(ex(0.05f, 0.02f), ey(0.05f, 0.02f), ex(0.07f, -0.04f), ey(0.07f, -0.04f), 0.032f, beakR, beakG * 0.85f, beakB, a)

            // Ivory-cream tail feathers angled gracefully behind shoulder
            batch.addTriangle(
                ex(-0.08f, 0.14f), ey(-0.08f, 0.14f), tailWhiteR * 0.88f, tailWhiteG * 0.84f, tailWhiteB * 0.80f, a,
                ex(-0.32f, -0.05f + ruffle * 0.3f), ey(-0.32f, -0.05f + ruffle * 0.3f), tailWhiteR, tailWhiteG, tailWhiteB, a,
                ex(-0.20f, -0.11f), ey(-0.20f, -0.11f), wingGoldR, wingGoldG, wingGoldB, a
            )

            // Upright chestnut torso
            batch.addEllipse(ex(0f, 0.18f), ey(0f, 0.18f), 0.135f, 0.195f, 10, bodyR, bodyG, bodyB, a)

            // Layered folded wing with golden flight feather rim
            val wingLift = e.wingOpenAmount * 0.26f + ruffle * 0.2f
            batch.addTriangle(
                ex(-0.02f, 0.28f), ey(-0.02f, 0.28f), wingDarkR, wingDarkG, wingDarkB, a,
                ex(-0.24f - wingLift * 0.5f, 0.08f + wingLift), ey(-0.24f - wingLift * 0.5f, 0.08f + wingLift), wingGoldR, wingGoldG, wingGoldB, a,
                ex(0.08f, 0.08f), ey(0.08f, 0.08f), wingDarkR, wingDarkG, wingDarkB, a
            )

            // White feathered neck mantle + head + curved golden beak
            val hx = 0.04f + headShiftX
            val hy = 0.38f + headShiftY
            batch.addEllipse(ex(hx * 0.65f, hy - 0.07f), ey(hx * 0.65f, hy - 0.07f), 0.105f, 0.085f, 10, headWhiteR * 0.94f, headWhiteG * 0.94f, headWhiteB * 0.92f, a)
            batch.addCircle(ex(hx, hy), ey(hx, hy), 0.098f, 10, headWhiteR, headWhiteG, headWhiteB, a)
            val beakDir = if (e.headTurnAmount < -0.35f) -1f else 1f
            batch.addTriangle(
                ex(hx + 0.07f * beakDir, hy + 0.02f), ey(hx + 0.07f * beakDir, hy + 0.02f), beakR, beakG, beakB, a,
                ex(hx + 0.07f * beakDir, hy - 0.04f), ey(hx + 0.07f * beakDir, hy - 0.04f), beakR * 0.9f, beakG * 0.85f, beakB, a,
                ex(hx + 0.17f * beakDir, hy - 0.02f), ey(hx + 0.17f * beakDir, hy - 0.02f), beakR, beakG, beakB, a
            )
            batch.addCircle(ex(hx + 0.036f * beakDir, hy + 0.02f), ey(hx + 0.036f * beakDir, hy + 0.02f), 0.018f, 6, 0.12f, 0.09f, 0.06f, a)
        } else {
            // In-flight articulated eagle with splayed golden-umber flight feathers
            val span = 0.62f * (0.45f + 0.55f * e.wingOpenAmount)
            val flap = sin(e.wingPhase) * 0.35f * e.wingOpenAmount
            val secondaryFlap = sin(e.wingPhase - 0.55f) * 0.30f * e.wingOpenAmount

            // Back wing (behind body)
            batch.addTriangle(
                ex(0.02f, 0.04f), ey(0.02f, 0.04f), wingDarkR * 0.88f, wingDarkG * 0.88f, wingDarkB * 0.88f, a * 0.96f,
                ex(-span * 0.36f, 0.12f + flap * 0.78f), ey(-span * 0.36f, 0.12f + flap * 0.78f), wingDarkR, wingDarkG, wingDarkB, a * 0.94f,
                ex(span * 0.58f, 0.16f + secondaryFlap * 0.86f), ey(span * 0.58f, 0.16f + secondaryFlap * 0.86f), wingGoldR * 0.90f, wingGoldG * 0.88f, wingGoldB * 0.85f, a * 0.94f
            )

            // Fanned ivory-white tail feathers with golden rim
            batch.addTriangle(
                ex(-0.14f, 0.0f), ey(-0.14f, 0.0f), bodyR, bodyG, bodyB, a,
                ex(-0.50f, 0.12f), ey(-0.50f, 0.12f), tailWhiteR, tailWhiteG, tailWhiteB, a,
                ex(-0.48f, -0.10f), ey(-0.48f, -0.10f), tailWhiteR * 0.92f, tailWhiteG * 0.88f, tailWhiteB * 0.82f, a
            )

            // Tucked golden talons under body
            batch.addLineSegment(ex(-0.04f, -0.08f), ey(-0.04f, -0.08f), ex(-0.12f, -0.15f), ey(-0.12f, -0.15f), 0.028f, beakR, beakG * 0.85f, beakB, a)

            // Streamlined chestnut body
            batch.addEllipse(ex(0.02f, 0f), ey(0.02f, 0f), 0.25f, 0.115f, 10, bodyR, bodyG, bodyB, a)

            // Crisp white head & neck mantle + curved golden beak
            val hx = 0.27f
            val hy = 0.05f + e.headTurnAmount * 0.02f
            batch.addEllipse(ex(0.18f, 0.03f), ey(0.18f, 0.03f), 0.11f, 0.085f, 8, headWhiteR * 0.95f, headWhiteG * 0.94f, headWhiteB * 0.90f, a)
            batch.addCircle(ex(hx, hy), ey(hx, hy), 0.095f, 10, headWhiteR, headWhiteG, headWhiteB, a)
            batch.addTriangle(
                ex(hx + 0.07f, hy + 0.025f), ey(hx + 0.07f, hy + 0.025f), beakR, beakG, beakB, a,
                ex(hx + 0.07f, hy - 0.035f), ey(hx + 0.07f, hy - 0.035f), beakR * 0.9f, beakG * 0.85f, beakB, a,
                ex(hx + 0.18f, hy - 0.028f), ey(hx + 0.18f, hy - 0.028f), beakR, beakG, beakB, a
            )
            batch.addCircle(ex(hx + 0.036f, hy + 0.02f), ey(hx + 0.036f, hy + 0.02f), 0.017f, 6, 0.12f, 0.09f, 0.06f, a)

            // Foreground articulated 2-segment primary wing + sunlit feather fingers
            val elbowX = -0.06f
            val elbowY = 0.06f + flap * 0.62f
            val tipX = -span * 1.08f
            val tipY = 0.09f + secondaryFlap * 1.14f
            batch.addTriangle(
                ex(0.12f, 0.02f), ey(0.12f, 0.02f), bodyR, bodyG, bodyB, a,
                ex(elbowX, elbowY), ey(elbowX, elbowY), wingDarkR, wingDarkG, wingDarkB, a,
                ex(-0.18f, -0.03f), ey(-0.18f, -0.03f), wingDarkR, wingDarkG, wingDarkB, a
            )
            batch.addTriangle(
                ex(elbowX, elbowY), ey(elbowX, elbowY), wingDarkR, wingDarkG, wingDarkB, a,
                ex(tipX, tipY), ey(tipX, tipY), wingGoldR, wingGoldG, wingGoldB, a,
                ex(-0.24f, -0.02f + flap * 0.25f), ey(-0.24f, -0.02f + flap * 0.25f), wingGoldR * 0.82f, wingGoldG * 0.78f, wingGoldB * 0.74f, a
            )
            // Sunlit golden primary wing-tip feathers
            batch.addLineSegment(ex(tipX * 0.78f, tipY * 0.85f), ey(tipX * 0.78f, tipY * 0.85f), ex(tipX * 1.12f, tipY + 0.06f), ey(tipX * 1.12f, tipY + 0.06f), 0.032f, wingGoldR * 1.18f, wingGoldG * 1.14f, wingGoldB * 1.05f, a)
            batch.addLineSegment(ex(tipX * 0.74f, tipY * 0.78f), ey(tipX * 0.74f, tipY * 0.78f), ex(tipX * 1.06f, tipY - 0.04f), ey(tipX * 1.06f, tipY - 0.04f), 0.030f, wingGoldR * 1.12f, wingGoldG * 1.08f, wingGoldB, a)

            // Subtle warm rim aura so companion always stands out clearly in dusk/night scenes
            val glow = world.palette.accentGlow
            batch.addGlowDisc(ex(0.05f, 0.04f), ey(0.05f, 0.04f), 0.36f, glow.r, glow.g, glow.b, 0.09f * a)
        }
    }
}
