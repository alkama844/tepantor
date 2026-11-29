package com.android.nafijrahaman.tepantor.game.input

import com.android.nafijrahaman.tepantor.data.models.ControlMode
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs

/**
 * Strictly lock-free Single-Producer Single-Consumer (SPSC) cross-thread touch input controller.
 *
 * UI thread writes lightweight touch events into a pre-allocated 128-slot ring buffer with
 * zero locks and zero heap allocations; the GL simulation thread drains all queued events at
 * the start of every frame so even sub-frame fast taps never drop and touch latency stays
 * under a single frame even during frame-rate dips.
 */
class InputController {

    private enum class EventType {
        NONE,
        DOWN,
        MOVE,
        UP,
        CANCEL,
        BOOST,
        JUMP_TAP
    }

    private class QueuedTouchEvent {
        var type: EventType = EventType.NONE
        var pointerId: Int = -1
        var x: Float = 0f
        var y: Float = 0f
        var viewWidth: Float = 1f
        var timestampNanos: Long = 0L
    }

    private val queueCapacity = 128
    private val queueMask = queueCapacity - 1
    private val ring = Array(queueCapacity) { QueuedTouchEvent() }
    private val writeIdx = AtomicInteger(0)
    private val readIdx = AtomicInteger(0)

    @Volatile
    var controlMode: ControlMode = ControlMode.HYBRID_ONE_TOUCH

    @Volatile
    var lastInputLatencyMs: Float = 0f
        private set

    // Owned exclusively by simulation thread after draining the ring buffer
    private var activeJumpPointerId: Int = -1
    private var activeTrickPointerId: Int = -1
    private var pointerDownX: Float = 0f
    private var pointerDownY: Float = 0f
    private var swipeConsumed: Boolean = false

    private var jumpHeldState: Boolean = false
    private var backflipHeldState: Boolean = false
    private var frontflipHeldState: Boolean = false
    private var glideHeldState: Boolean = false

    // Pending edge triggers (survive fast tap DOWN+UP within same frame)
    private var pendingJumpPress: Boolean = false
    private var pendingBoost: Boolean = false
    private var pendingJumpTimestampNanos: Long = 0L

    data class InputFrame(
        var jumpPressed: Boolean = false,
        var jumpHeld: Boolean = false,
        var backflipHeld: Boolean = false,
        var frontflipHeld: Boolean = false,
        var glideHeld: Boolean = false,
        var boostTriggered: Boolean = false
    )

    // --- UI Thread (Non-blocking, lock-free SPSC producer) ---

    fun onTouchDown(pointerId: Int, x: Float, y: Float, viewWidth: Float, timestampNanos: Long = System.nanoTime()) {
        enqueue(EventType.DOWN, pointerId, x, y, viewWidth, timestampNanos)
    }

    fun onTouchMove(pointerId: Int, x: Float, y: Float, viewWidth: Float, timestampNanos: Long = System.nanoTime()) {
        enqueue(EventType.MOVE, pointerId, x, y, viewWidth, timestampNanos)
    }

    fun onTouchUp(pointerId: Int, timestampNanos: Long = System.nanoTime()) {
        enqueue(EventType.UP, pointerId, 0f, 0f, 1f, timestampNanos)
    }

    fun requestBoost(timestampNanos: Long = System.nanoTime()) {
        enqueue(EventType.BOOST, -1, 0f, 0f, 1f, timestampNanos)
    }

    fun requestJumpTap(timestampNanos: Long = System.nanoTime()) {
        enqueue(EventType.JUMP_TAP, -1, 0f, 0f, 1f, timestampNanos)
    }

    fun clearAll() {
        enqueue(EventType.CANCEL, -1, 0f, 0f, 1f, System.nanoTime())
    }

    /**
     * Immediately drains any queued events and clears local input state on the simulation thread.
     */
    fun resetImmediateOnSimThread() {
        drainQueue()
        resetAllLocalState()
    }

    /**
     * Direct deterministic state setter for pure JVM unit tests.
     */
    fun setHoldStateForTesting(
        jumpPressed: Boolean,
        jumpHeld: Boolean,
        backflipHeld: Boolean = false,
        glideHeld: Boolean = false,
        boost: Boolean = false
    ) {
        drainQueue()
        if (jumpPressed) {
            pendingJumpPress = true
            pendingJumpTimestampNanos = System.nanoTime()
        }
        jumpHeldState = jumpHeld
        backflipHeldState = backflipHeld
        glideHeldState = glideHeld
        if (boost) pendingBoost = true
    }

    private fun enqueue(
        type: EventType,
        pointerId: Int,
        x: Float,
        y: Float,
        viewWidth: Float,
        timestampNanos: Long
    ) {
        val w = writeIdx.get()
        val r = readIdx.get()
        val pending = w - r
        // Reserve headroom for critical DOWN/UP/CANCEL events; skip redundant MOVE bursts if filling up
        if (type == EventType.MOVE && pending >= queueCapacity - 16) return
        if (pending >= queueCapacity - 1) return

        val slot = ring[w and queueMask]
        slot.pointerId = pointerId
        slot.x = x
        slot.y = y
        slot.viewWidth = viewWidth
        slot.timestampNanos = timestampNanos
        slot.type = type
        // Volatile publish ensures all slot writes are visible before writeIdx increments
        writeIdx.set(w + 1)
    }

    // --- Simulation Thread (Single consumer) ---

    fun consumeFrame(out: InputFrame, nowNanos: Long = System.nanoTime()) {
        drainQueue()

        if (pendingJumpPress && pendingJumpTimestampNanos > 0L) {
            lastInputLatencyMs = ((nowNanos - pendingJumpTimestampNanos).coerceAtLeast(0L) / 1_000_000f)
            pendingJumpTimestampNanos = 0L
        }

        out.jumpPressed = pendingJumpPress
        out.jumpHeld = jumpHeldState
        out.backflipHeld = backflipHeldState
        out.frontflipHeld = frontflipHeldState
        out.glideHeld = glideHeldState
        out.boostTriggered = pendingBoost

        // Edge-triggered flags clear after being handed to simulation
        pendingJumpPress = false
        pendingBoost = false
    }

    private fun drainQueue() {
        var r = readIdx.get()
        val w = writeIdx.get()
        while (r < w) {
            val ev = ring[r and queueMask]
            processEvent(ev)
            ev.type = EventType.NONE
            r++
        }
        readIdx.set(r)
    }

    private fun processEvent(ev: QueuedTouchEvent) {
        when (ev.type) {
            EventType.DOWN -> handleDown(ev.pointerId, ev.x, ev.y, ev.viewWidth, ev.timestampNanos)
            EventType.MOVE -> handleMove(ev.pointerId, ev.x, ev.y, ev.viewWidth)
            EventType.UP -> handleUp(ev.pointerId)
            EventType.CANCEL -> resetAllLocalState()
            EventType.BOOST -> pendingBoost = true
            EventType.JUMP_TAP -> {
                pendingJumpPress = true
                pendingJumpTimestampNanos = ev.timestampNanos
            }
            EventType.NONE -> Unit
        }
    }

    private fun handleDown(pointerId: Int, x: Float, y: Float, viewWidth: Float, timestampNanos: Long) {
        val isLeftZone = viewWidth > 0f && x < viewWidth * 0.44f
        when (controlMode) {
            ControlMode.HYBRID_ONE_TOUCH -> {
                if (activeJumpPointerId == -1) {
                    activeJumpPointerId = pointerId
                    pointerDownX = x
                    pointerDownY = y
                    swipeConsumed = false
                    pendingJumpPress = true
                    pendingJumpTimestampNanos = timestampNanos
                    jumpHeldState = true
                    backflipHeldState = true
                    glideHeldState = true
                } else if (activeTrickPointerId == -1 && pointerId != activeJumpPointerId) {
                    activeTrickPointerId = pointerId
                    frontflipHeldState = true
                    glideHeldState = true
                }
            }
            ControlMode.PRO_DUAL_ZONE -> {
                if (isLeftZone) {
                    if (activeTrickPointerId == -1) {
                        activeTrickPointerId = pointerId
                        pointerDownX = x
                        pointerDownY = y
                        swipeConsumed = false
                        backflipHeldState = true
                    }
                } else {
                    if (activeJumpPointerId == -1) {
                        activeJumpPointerId = pointerId
                        pointerDownX = x
                        pointerDownY = y
                        swipeConsumed = false
                        pendingJumpPress = true
                        pendingJumpTimestampNanos = timestampNanos
                        jumpHeldState = true
                        glideHeldState = true
                    }
                }
            }
        }
    }

    private fun handleMove(pointerId: Int, x: Float, y: Float, viewWidth: Float) {
        if (swipeConsumed || viewWidth <= 0f) return
        if (pointerId == activeJumpPointerId || pointerId == activeTrickPointerId) {
            val dx = x - pointerDownX
            val dy = y - pointerDownY
            val swipeThreshold = viewWidth * 0.085f
            if (dx > swipeThreshold && dx > abs(dy) * 1.35f) {
                pendingBoost = true
                swipeConsumed = true
            }
        }
    }

    private fun handleUp(pointerId: Int) {
        if (pointerId == activeJumpPointerId) {
            activeJumpPointerId = -1
            jumpHeldState = false
            if (controlMode == ControlMode.HYBRID_ONE_TOUCH) {
                backflipHeldState = false
                if (activeTrickPointerId == -1) glideHeldState = false
            } else {
                glideHeldState = false
            }
        }
        if (pointerId == activeTrickPointerId) {
            activeTrickPointerId = -1
            frontflipHeldState = false
            if (controlMode == ControlMode.PRO_DUAL_ZONE) {
                backflipHeldState = false
            } else if (activeJumpPointerId == -1) {
                glideHeldState = false
            }
        }
    }

    private fun resetAllLocalState() {
        activeJumpPointerId = -1
        activeTrickPointerId = -1
        swipeConsumed = false
        jumpHeldState = false
        backflipHeldState = false
        frontflipHeldState = false
        glideHeldState = false
        pendingJumpPress = false
        pendingBoost = false
    }
}
