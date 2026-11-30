package com.android.nafijrahaman.tepantor.game.rendering

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLUtils
import android.util.Log
import androidx.annotation.DrawableRes
import com.android.nafijrahaman.tepantor.data.models.GraphicsQuality
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * Memory-safe OpenGL ES 2.0 texture cache for hand-painted world vistas.
 * Decodes drawables off the GL thread to avoid frame-drop stalls, downsamples based on
 * GraphicsQuality for API 21+ low-RAM compatibility, uses GL_MIRRORED_REPEAT horizontally
 * for seamless infinite parallax scrolling, and recycles CPU bitmaps immediately after upload.
 */
class TextureManager(private val appContext: Context) {

    private data class CacheKey(@DrawableRes val resId: Int, val sampleSize: Int)

    private val glTextureIds = HashMap<CacheKey, Int>(8)
    private val pendingBitmaps = ConcurrentHashMap<CacheKey, Bitmap>()
    private val loadingKeys = ConcurrentHashMap.newKeySet<CacheKey>()
    private val decodeExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "tepantor-tex-decode").apply {
            isDaemon = true
            priority = Thread.NORM_PRIORITY - 1
        }
    }

    /**
     * Returns an uploaded OpenGL texture handle (0 while async decode is in flight).
     * Must be invoked on the OpenGL thread.
     */
    fun getVistaTexture(@DrawableRes resId: Int, effectiveQuality: GraphicsQuality): Int {
        val sampleSize = effectiveQuality.textureSampleSize.coerceAtLeast(1)
        val key = CacheKey(resId, sampleSize)

        glTextureIds[key]?.let { existing ->
            if (existing != 0) return existing
        }

        // Upload if background decode finished
        pendingBitmaps.remove(key)?.let { bitmap ->
            val texId = uploadBitmapToGl(bitmap)
            bitmap.recycle()
            if (texId != 0) {
                glTextureIds[key] = texId
                return texId
            }
        }

        // Fall back to any other sampleSize already in VRAM for smooth instant transitions
        for ((cachedKey, cachedId) in glTextureIds) {
            if (cachedKey.resId == resId && cachedId != 0) {
                requestAsyncDecode(key, effectiveQuality)
                return cachedId
            }
        }

        requestAsyncDecode(key, effectiveQuality)
        return 0
    }

    private fun requestAsyncDecode(key: CacheKey, effectiveQuality: GraphicsQuality) {
        if (!loadingKeys.add(key)) return
        decodeExecutor.execute {
            try {
                val maxWidth = when (effectiveQuality) {
                    GraphicsQuality.LOW -> 640
                    GraphicsQuality.MEDIUM -> 960
                    else -> 1280
                }
                val bounds = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                    inScaled = false
                }
                BitmapFactory.decodeResource(appContext.resources, key.resId, bounds)
                var computedSample = key.sampleSize.coerceAtLeast(1)
                if (bounds.outWidth > 0) {
                    while ((bounds.outWidth / computedSample) > maxWidth && computedSample < 16) {
                        computedSample *= 2
                    }
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = computedSample
                    inScaled = false
                    // Opaque hand-painted JPEG vistas use RGB_565 to cut RAM and GL upload time in half
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                val bmp = BitmapFactory.decodeResource(appContext.resources, key.resId, opts)
                if (bmp != null) {
                    val previous = pendingBitmaps.put(key, bmp)
                    previous?.recycle()
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to decode vista drawable ${key.resId}", t)
            } finally {
                loadingKeys.remove(key)
            }
        }
    }

    private fun uploadBitmapToGl(bitmap: Bitmap): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val texId = ids[0]
        if (texId == 0) return 0

        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        // GL_MIRRORED_REPEAT produces zero visible seams during continuous horizontal parallax
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_MIRRORED_REPEAT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        return texId
    }

    /**
     * Call when the GL context is recreated (onSurfaceCreated) so stale handles are cleared.
     */
    fun onGlContextRecreated() {
        glTextureIds.clear()
    }

    /**
     * Disposes all GPU textures and pending decoded bitmaps cleanly.
     */
    fun releaseGl() {
        if (glTextureIds.isNotEmpty()) {
            val ids = glTextureIds.values.filter { it != 0 }.toIntArray()
            if (ids.isNotEmpty()) {
                GLES20.glDeleteTextures(ids.size, ids, 0)
            }
            glTextureIds.clear()
        }
        val iter = pendingBitmaps.values.iterator()
        while (iter.hasNext()) {
            val bmp = iter.next()
            iter.remove()
            if (!bmp.isRecycled) bmp.recycle()
        }
    }

    companion object {
        private const val TAG = "TextureManager"
    }
}
