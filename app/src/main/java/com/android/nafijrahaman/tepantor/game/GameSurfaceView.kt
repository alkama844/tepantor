package com.android.nafijrahaman.tepantor.game

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import android.os.Build
import android.view.MotionEvent
import com.android.nafijrahaman.tepantor.game.rendering.GameRenderer

/**
 * Hardware-accelerated OpenGL ES 2.0 GLSurfaceView for TEPANTORER MATH.
 * Requests unbuffered MotionEvent dispatch on API 21+ and writes touch events directly
 * into the lock-free InputController with zero Compose state lag.
 */
@SuppressLint("ViewConstructor")
class GameSurfaceView(
    context: Context,
    private val engine: GameEngine,
    onHudSnapshot: (HudSnapshot) -> Unit
) : GLSurfaceView(context) {

    val gameRenderer: GameRenderer

    @Volatile
    var touchInputEnabled: Boolean = false

    init {
        setEGLContextClientVersion(2)
        preserveEGLContextOnPause = true
        gameRenderer = GameRenderer(context.applicationContext, engine, onHudSnapshot)
        setRenderer(gameRenderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!touchInputEnabled && engine.runPhase != RunPhase.PLAYING) return false
        if (engine.runPhase != RunPhase.PLAYING) return false

        val nowNanos = System.nanoTime()
        val vw = width.toFloat().coerceAtLeast(1f)
        val actionIndex = event.actionIndex
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    requestUnbufferedDispatch(event)
                }
                val id = event.getPointerId(actionIndex)
                engine.input.onTouchDown(id, event.getX(actionIndex), event.getY(actionIndex), vw, nowNanos)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                val id = event.getPointerId(actionIndex)
                engine.input.onTouchDown(id, event.getX(actionIndex), event.getY(actionIndex), vw, nowNanos)
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until event.pointerCount) {
                    val id = event.getPointerId(i)
                    engine.input.onTouchMove(id, event.getX(i), event.getY(i), vw, nowNanos)
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                val id = event.getPointerId(actionIndex)
                engine.input.onTouchUp(id, nowNanos)
            }
            MotionEvent.ACTION_UP -> {
                val id = event.getPointerId(actionIndex)
                engine.input.onTouchUp(id, nowNanos)
                // Last finger lifted: guard against any stale stray pointer state
                if (event.pointerCount <= 1) {
                    // Edge-triggered pendingJumpPress was already recorded on DOWN; only clear held pointers if needed
                    // handled cleanly by onTouchUp(id)
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                engine.input.clearAll()
            }
        }
        return true
    }

    override fun onPause() {
        engine.input.clearAll()
        super.onPause()
    }
}
