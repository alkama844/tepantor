package com.android.nafijrahaman.tepantor.game.powers

import com.android.nafijrahaman.tepantor.data.models.AppLanguage
import com.android.nafijrahaman.tepantor.data.models.RgbColor
import com.android.nafijrahaman.tepantor.game.entities.ObstacleEntity
import com.android.nafijrahaman.tepantor.game.entities.ObstacleKind
import kotlin.math.abs

/**
 * All 6 Bengali folklore magical collectible powers for TEPANTORER MATH Version 2.
 * Every power activates immediately upon collection (never via a manual activation button).
 */
enum class MagicalPowerType(
    val key: String,
    val englishName: String,
    val bengaliName: String,
    val isTimed: Boolean,
    val durationSeconds: Float,
    val maxCharges: Int,
    val primaryColor: RgbColor,
    val accentColor: RgbColor
) {
    GOLDEN_TALISMAN(
        key = "golden_talisman",
        englishName = "Golden Talisman",
        bengaliName = "সোনার তাবিজ",
        isTimed = false,
        durationSeconds = 0f,
        maxCharges = 1,
        primaryColor = RgbColor(0.99f, 0.80f, 0.24f),
        accentColor = RgbColor(1.00f, 0.94f, 0.68f)
    ),
    FLYING_CARPET(
        key = "flying_carpet",
        englishName = "Flying Carpet",
        bengaliName = "জাদুর গালিচা",
        isTimed = true,
        durationSeconds = MagicalPowerConfig.FLYING_CARPET_DURATION,
        maxCharges = 0,
        primaryColor = RgbColor(0.84f, 0.18f, 0.28f),
        accentColor = RgbColor(0.98f, 0.78f, 0.30f)
    ),
    WIND_SPIRIT(
        key = "wind_spirit",
        englishName = "Wind Spirit",
        bengaliName = "বায়ুর শক্তি",
        isTimed = true,
        durationSeconds = MagicalPowerConfig.WIND_SPIRIT_DURATION,
        maxCharges = 0,
        primaryColor = RgbColor(0.42f, 0.88f, 0.98f),
        accentColor = RgbColor(0.88f, 0.98f, 1.00f)
    ),
    FOREST_BLESSING(
        key = "forest_blessing",
        englishName = "Forest Blessing",
        bengaliName = "বনদেবীর আশীর্বাদ",
        isTimed = true,
        durationSeconds = MagicalPowerConfig.FOREST_BLESSING_DURATION,
        maxCharges = 1,
        primaryColor = RgbColor(0.28f, 0.82f, 0.44f),
        accentColor = RgbColor(0.76f, 0.98f, 0.62f)
    ),
    THUNDER_POWER(
        key = "thunder_power",
        englishName = "Thunder Power",
        bengaliName = "বজ্রশক্তি",
        isTimed = true,
        durationSeconds = MagicalPowerConfig.THUNDER_POWER_DURATION,
        maxCharges = 0,
        primaryColor = RgbColor(0.56f, 0.76f, 1.00f),
        accentColor = RgbColor(0.96f, 0.98f, 1.00f)
    ),
    PHOENIX_FEATHER(
        key = "phoenix_feather",
        englishName = "Phoenix Feather",
        bengaliName = "অমর পালক",
        isTimed = false,
        durationSeconds = 0f,
        maxCharges = 1,
        primaryColor = RgbColor(0.99f, 0.44f, 0.16f),
        accentColor = RgbColor(1.00f, 0.86f, 0.36f)
    );

    fun displayName(language: AppLanguage): String =
        if (language == AppLanguage.BENGALI) bengaliName else englishName
}

/**
 * Centralized balance constants for all 6 magical powers.
 */
object MagicalPowerConfig {
    const val FLYING_CARPET_DURATION = 7.0f
    const val FLYING_CARPET_HOVER_OFFSET = 2.45f
    const val FLYING_CARPET_DESCENT_GRACE = 0.85f

    const val WIND_SPIRIT_DURATION = 6.5f
    const val WIND_SPIRIT_SPEED_MULTIPLIER = 1.28f

    const val FOREST_BLESSING_DURATION = 8.0f
    const val FOREST_BLESSING_MAGNET_RADIUS = 7.4f
    const val FOREST_BLESSING_MAGNET_SPEED = 18.0f

    const val THUNDER_POWER_DURATION = 5.5f
    const val THUNDER_WAVE_SPEED_BONUS = 12.5f
    const val THUNDER_WAVE_LIFETIME = 1.45f
    const val THUNDER_WAVE_HALF_WIDTH = 1.05f
    const val THUNDER_WAVE_HALF_HEIGHT = 2.6f
    const val THUNDER_PULSE_INTERVAL = 1.85f

    const val TALISMAN_INVULNERABILITY_SECONDS = 0.70f
    const val FOREST_SHIELD_INVULNERABILITY_SECONDS = 0.60f
    const val PHOENIX_RECOVERY_SECONDS = 1.65f
    const val PHOENIX_FLASH_SECONDS = 1.20f

    const val MAX_THUNDER_WAVES = 4
}

/**
 * Immutable lightweight HUD descriptor for active magical powers.
 */
data class ActivePowerHud(
    val type: MagicalPowerType,
    val remainingRatio: Float,
    val remainingSeconds: Float,
    val charges: Int
)

/**
 * Pre-allocated pooled forward-moving lightning energy wave for Thunder Power.
 */
class ThunderWaveEntity {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var life: Float = 0f
    var maxLife: Float = MagicalPowerConfig.THUNDER_WAVE_LIFETIME
    var phase: Float = 0f

    fun spawn(startX: Float, startY: Float, speed: Float) {
        active = true
        x = startX
        y = startY
        vx = speed
        life = MagicalPowerConfig.THUNDER_WAVE_LIFETIME
        maxLife = MagicalPowerConfig.THUNDER_WAVE_LIFETIME
        phase = 0f
    }
}

enum class CollisionDefenseResult {
    NONE,
    INVULNERABLE,
    TALISMAN_ABSORBED,
    FOREST_SHIELD_ABSORBED,
    PHOENIX_REVIVE
}

/**
 * Deterministic fixed-timestep manager for all 6 Bengali folklore magical powers.
 *
 * Rules enforced:
 * - Immediate auto-activation upon collection (no manual activation button).
 * - Duplicate timed power pickup refreshes duration to full configured duration (never stacks).
 * - Duplicate one-use charge power restores 1 unused charge (never stacks > 1).
 * - Deterministic priority for collision protection:
 *   1. Active post-hit / recovery invulnerability window
 *   2. Golden Talisman (1-hit shield)
 *   3. Forest Blessing limited shield (1-hit while active)
 *   4. Phoenix Feather (1-use emergency fatal recovery, also rescues chasm falls)
 * - Compatible powers coexist seamlessly (e.g., Flying Carpet + Forest Blessing + Wind Spirit).
 */
class MagicalPowerManager {

    private val timers = FloatArray(MagicalPowerType.entries.size)
    private val charges = IntArray(MagicalPowerType.entries.size)

    val thunderWaves = Array(MagicalPowerConfig.MAX_THUNDER_WAVES) { ThunderWaveEntity() }

    var invulnerabilityTimer: Float = 0f
        private set
    var carpetDescentGraceTimer: Float = 0f
        private set
    var phoenixFlashTimer: Float = 0f
        private set
    var talismanFlashTimer: Float = 0f
        private set
    var powersCollectedThisRun: Int = 0
        private set

    private var thunderPulseTimer: Float = 0f
    private var prevCarpetActive: Boolean = false

    fun reset() {
        timers.fill(0f)
        charges.fill(0)
        for (w in thunderWaves) w.active = false
        invulnerabilityTimer = 0f
        carpetDescentGraceTimer = 0f
        phoenixFlashTimer = 0f
        talismanFlashTimer = 0f
        powersCollectedThisRun = 0
        thunderPulseTimer = 0f
        prevCarpetActive = false
    }

    /**
     * Immediately activates or refreshes [type] upon collecting a magical power orb.
     * Returns true if a thunder wave should emit immediately.
     */
    fun activate(type: MagicalPowerType, playerX: Float, playerY: Float, playerVx: Float): Boolean {
        powersCollectedThisRun++
        val idx = type.ordinal
        var emittedWave = false

        when (type) {
            MagicalPowerType.GOLDEN_TALISMAN -> {
                // One-use shield: cap at 1 charge (never stacks unlimited charges)
                charges[idx] = type.maxCharges
            }
            MagicalPowerType.PHOENIX_FEATHER -> {
                // One-use fatal recovery: cap at 1 charge (never stacks unlimited charges)
                charges[idx] = type.maxCharges
            }
            MagicalPowerType.FLYING_CARPET -> {
                // Refresh full duration without stacking
                timers[idx] = type.durationSeconds
                carpetDescentGraceTimer = 0f
                prevCarpetActive = true
            }
            MagicalPowerType.WIND_SPIRIT -> {
                // Refresh full duration without stacking
                timers[idx] = type.durationSeconds
            }
            MagicalPowerType.FOREST_BLESSING -> {
                // Refresh full duration and restore 1 limited shield charge without stacking
                timers[idx] = type.durationSeconds
                charges[idx] = type.maxCharges
            }
            MagicalPowerType.THUNDER_POWER -> {
                // Refresh full duration without stacking and unleash an immediate forward lightning wave
                timers[idx] = type.durationSeconds
                thunderPulseTimer = MagicalPowerConfig.THUNDER_PULSE_INTERVAL
                spawnThunderWave(playerX + 0.9f, playerY + 0.7f, playerVx + MagicalPowerConfig.THUNDER_WAVE_SPEED_BONUS)
                emittedWave = true
            }
        }
        return emittedWave
    }

    /**
     * Advances timers, descent grace, invulnerability windows, and thunder wave motion.
     * Returns true if a periodic thunder wave fired during this step.
     */
    fun update(dt: Float, playerX: Float, playerY: Float, playerVx: Float): Boolean {
        var emittedPeriodicWave = false

        for (type in MagicalPowerType.entries) {
            if (!type.isTimed) continue
            val idx = type.ordinal
            if (timers[idx] > 0f) {
                timers[idx] = (timers[idx] - dt).coerceAtLeast(0f)
                if (timers[idx] == 0f && type == MagicalPowerType.FOREST_BLESSING) {
                    // Limited shield expires when Forest Blessing ends
                    charges[idx] = 0
                }
            }
        }

        // Detect Flying Carpet end -> start brief soft descent grace so player returns safely without abrupt drops
        val carpetNow = isFlyingCarpetActive()
        if (prevCarpetActive && !carpetNow) {
            carpetDescentGraceTimer = MagicalPowerConfig.FLYING_CARPET_DESCENT_GRACE
        }
        prevCarpetActive = carpetNow

        if (carpetDescentGraceTimer > 0f) {
            carpetDescentGraceTimer = (carpetDescentGraceTimer - dt).coerceAtLeast(0f)
        }
        if (invulnerabilityTimer > 0f) {
            invulnerabilityTimer = (invulnerabilityTimer - dt).coerceAtLeast(0f)
        }
        if (phoenixFlashTimer > 0f) {
            phoenixFlashTimer = (phoenixFlashTimer - dt).coerceAtLeast(0f)
        }
        if (talismanFlashTimer > 0f) {
            talismanFlashTimer = (talismanFlashTimer - dt).coerceAtLeast(0f)
        }

        // Periodic lightning surge while Thunder Power remains active
        if (isThunderPowerActive()) {
            thunderPulseTimer -= dt
            if (thunderPulseTimer <= 0f) {
                thunderPulseTimer = MagicalPowerConfig.THUNDER_PULSE_INTERVAL
                spawnThunderWave(playerX + 0.9f, playerY + 0.7f, playerVx + MagicalPowerConfig.THUNDER_WAVE_SPEED_BONUS)
                emittedPeriodicWave = true
            }
        }

        // Advance pooled forward-moving lightning waves
        for (i in thunderWaves.indices) {
            val w = thunderWaves[i]
            if (!w.active) continue
            w.life -= dt
            w.phase += dt * 18f
            w.x += w.vx * dt
            if (w.life <= 0f) {
                w.active = false
            }
        }

        return emittedPeriodicWave
    }

    /**
     * Checks active forward-moving Thunder Waves against eligible obstacles ahead.
     * Never affects collectibles or ground terrain patches; destruction is strictly idempotent.
     */
    fun resolveThunderWaveHits(
        obstacles: Array<ObstacleEntity>,
        onObstacleDestroyed: (ObstacleEntity) -> Unit
    ): Int {
        var destroyedCount = 0
        for (wi in thunderWaves.indices) {
            val wave = thunderWaves[wi]
            if (!wave.active) continue
            val wLeft = wave.x - MagicalPowerConfig.THUNDER_WAVE_HALF_WIDTH
            val wRight = wave.x + MagicalPowerConfig.THUNDER_WAVE_HALF_WIDTH
            val wBottom = wave.y - MagicalPowerConfig.THUNDER_WAVE_HALF_HEIGHT
            val wTop = wave.y + MagicalPowerConfig.THUNDER_WAVE_HALF_HEIGHT

            for (oi in obstacles.indices) {
                val obs = obstacles[oi]
                if (!obs.active || obs.smashed) continue
                if (!isThunderDestructible(obs)) continue

                val oHalfW = obs.width * 0.5f
                val oLeft = obs.x - oHalfW
                val oRight = obs.x + oHalfW
                val oBottom = obs.y
                val oTop = obs.y + obs.height

                if (wRight >= oLeft && wLeft <= oRight && wTop >= oBottom && wBottom <= oTop) {
                    obs.smashed = true
                    obs.active = false
                    destroyedCount++
                    onObstacleDestroyed(obs)
                }
            }
        }
        return destroyedCount
    }

    fun isThunderDestructible(obs: ObstacleEntity): Boolean {
        if (!obs.breakableByBoost) return false
        // Terrain-level surface patches (sand pits, slippery ice) are terrain, never shattered by lightning
        return obs.kind != ObstacleKind.SAND_PIT && obs.kind != ObstacleKind.SLIPPERY_ICE_PATCH
    }

    /**
     * Resolves collision protection deterministically according to strict priority rules.
     */
    fun resolveCollisionDefense(isFatalFall: Boolean): CollisionDefenseResult {
        if (isFatalFall) {
            val phoenixIdx = MagicalPowerType.PHOENIX_FEATHER.ordinal
            if (charges[phoenixIdx] > 0) {
                charges[phoenixIdx] = 0
                invulnerabilityTimer = MagicalPowerConfig.PHOENIX_RECOVERY_SECONDS
                phoenixFlashTimer = MagicalPowerConfig.PHOENIX_FLASH_SECONDS
                return CollisionDefenseResult.PHOENIX_REVIVE
            }
            return CollisionDefenseResult.NONE
        }

        if (invulnerabilityTimer > 0f) {
            return CollisionDefenseResult.INVULNERABLE
        }

        // Priority 1: Golden Talisman absorbs 1 eligible collision first
        val talismanIdx = MagicalPowerType.GOLDEN_TALISMAN.ordinal
        if (charges[talismanIdx] > 0) {
            charges[talismanIdx] = 0
            invulnerabilityTimer = MagicalPowerConfig.TALISMAN_INVULNERABILITY_SECONDS
            talismanFlashTimer = 0.65f
            return CollisionDefenseResult.TALISMAN_ABSORBED
        }

        // Priority 2: Forest Blessing limited protection charge (only while Forest Blessing is active)
        val forestIdx = MagicalPowerType.FOREST_BLESSING.ordinal
        if (timers[forestIdx] > 0f && charges[forestIdx] > 0) {
            charges[forestIdx] = 0
            invulnerabilityTimer = MagicalPowerConfig.FOREST_SHIELD_INVULNERABILITY_SECONDS
            return CollisionDefenseResult.FOREST_SHIELD_ABSORBED
        }

        // Priority 3: Phoenix Feather emergency fatal recovery (prevents Game Over once)
        val phoenixIdx = MagicalPowerType.PHOENIX_FEATHER.ordinal
        if (charges[phoenixIdx] > 0) {
            charges[phoenixIdx] = 0
            invulnerabilityTimer = MagicalPowerConfig.PHOENIX_RECOVERY_SECONDS
            phoenixFlashTimer = MagicalPowerConfig.PHOENIX_FLASH_SECONDS
            return CollisionDefenseResult.PHOENIX_REVIVE
        }

        return CollisionDefenseResult.NONE
    }

    fun isActive(type: MagicalPowerType): Boolean {
        val idx = type.ordinal
        return if (type.isTimed) timers[idx] > 0f else charges[idx] > 0
    }

    fun remainingSeconds(type: MagicalPowerType): Float = timers[type.ordinal]
    fun chargesFor(type: MagicalPowerType): Int = charges[type.ordinal]

    fun isFlyingCarpetActive(): Boolean = timers[MagicalPowerType.FLYING_CARPET.ordinal] > 0f
    fun isCarpetLandingGraceActive(): Boolean = carpetDescentGraceTimer > 0f
    fun isWindSpiritActive(): Boolean = timers[MagicalPowerType.WIND_SPIRIT.ordinal] > 0f
    fun isForestBlessingActive(): Boolean = timers[MagicalPowerType.FOREST_BLESSING.ordinal] > 0f
    fun isThunderPowerActive(): Boolean = timers[MagicalPowerType.THUNDER_POWER.ordinal] > 0f
    fun hasGoldenTalisman(): Boolean = charges[MagicalPowerType.GOLDEN_TALISMAN.ordinal] > 0
    fun hasPhoenixFeather(): Boolean = charges[MagicalPowerType.PHOENIX_FEATHER.ordinal] > 0
    fun hasForestShieldCharge(): Boolean = isForestBlessingActive() && charges[MagicalPowerType.FOREST_BLESSING.ordinal] > 0
    fun isInRecoveryWindow(): Boolean = invulnerabilityTimer > 0f || phoenixFlashTimer > 0f

    fun snapshotActivePowers(): List<ActivePowerHud> {
        val list = ArrayList<ActivePowerHud>(6)
        for (type in MagicalPowerType.entries) {
            val idx = type.ordinal
            if (type.isTimed) {
                val rem = timers[idx]
                if (rem > 0f) {
                    val ratio = if (type.durationSeconds > 0f) (rem / type.durationSeconds).coerceIn(0f, 1f) else 0f
                    list.add(
                        ActivePowerHud(
                            type = type,
                            remainingRatio = ratio,
                            remainingSeconds = rem,
                            charges = charges[idx]
                        )
                    )
                }
            } else {
                val ch = charges[idx]
                if (ch > 0) {
                    list.add(
                        ActivePowerHud(
                            type = type,
                            remainingRatio = 1f,
                            remainingSeconds = 0f,
                            charges = ch
                        )
                    )
                }
            }
        }
        return list
    }

    private fun spawnThunderWave(startX: Float, startY: Float, speed: Float) {
        val slot = thunderWaves.firstOrNull { !it.active } ?: thunderWaves.minBy { it.life }
        slot.spawn(startX, startY, speed)
    }

    /**
     * Checks if a collectible orb position is horizontally clear of a player recovery state.
     */
    fun isNearActiveThunderWave(x: Float): Boolean {
        for (w in thunderWaves) {
            if (w.active && abs(w.x - x) < 1.5f) return true
        }
        return false
    }
}
