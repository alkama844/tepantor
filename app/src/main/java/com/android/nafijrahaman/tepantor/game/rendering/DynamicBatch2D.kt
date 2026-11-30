package com.android.nafijrahaman.tepantor.game.rendering

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Zero-allocation dynamic OpenGL ES 2.0 triangle batcher.
 * Supports both flat/gradient colored geometry (stride 6 floats) and radial soft-glow quads (stride 8 floats).
 */
class DynamicBatch2D(maxTriangles: Int = 6144) {

    private val solidStride = 6 // x, y, r, g, b, a
    private val solidMaxVerts = maxTriangles * 3
    private val solidArray = FloatArray(solidMaxVerts * solidStride)
    private val solidBuffer: FloatBuffer = ByteBuffer
        .allocateDirect(solidArray.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
    private var solidVertCount = 0

    private val glowStride = 8 // x, y, r, g, b, a, u, v
    private val glowMaxVerts = 2048 * 3
    private val glowArray = FloatArray(glowMaxVerts * glowStride)
    private val glowBuffer: FloatBuffer = ByteBuffer
        .allocateDirect(glowArray.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
    private var glowVertCount = 0

    private val texQuadArray = FloatArray(6 * 8)
    private val texQuadBuffer: FloatBuffer = ByteBuffer
        .allocateDirect(texQuadArray.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()

    private var solidShader: GlShaderProgram? = null
    private var glowShader: GlShaderProgram? = null
    private var texturedShader: GlShaderProgram? = null

    fun initGl() {
        solidShader = GlShaderProgram(GlShaderProgram.SOLID_VERTEX_SHADER, GlShaderProgram.SOLID_FRAGMENT_SHADER)
        glowShader = GlShaderProgram(GlShaderProgram.GLOW_VERTEX_SHADER, GlShaderProgram.GLOW_FRAGMENT_SHADER)
        texturedShader = GlShaderProgram(GlShaderProgram.TEXTURED_VERTEX_SHADER, GlShaderProgram.TEXTURED_FRAGMENT_SHADER)
    }

    fun releaseGl() {
        solidShader?.release()
        glowShader?.release()
        texturedShader?.release()
        solidShader = null
        glowShader = null
        texturedShader = null
    }

    fun begin() {
        solidVertCount = 0
        glowVertCount = 0
    }

    fun addTriangle(
        x1: Float, y1: Float, r1: Float, g1: Float, b1: Float, a1: Float,
        x2: Float, y2: Float, r2: Float, g2: Float, b2: Float, a2: Float,
        x3: Float, y3: Float, r3: Float, g3: Float, b3: Float, a3: Float
    ) {
        if (solidVertCount + 3 > solidMaxVerts) return
        putSolidVertex(x1, y1, r1, g1, b1, a1)
        putSolidVertex(x2, y2, r2, g2, b2, a2)
        putSolidVertex(x3, y3, r3, g3, b3, a3)
    }

    fun addQuad(
        x: Float, y: Float, w: Float, h: Float,
        r: Float, g: Float, b: Float, a: Float
    ) {
        addGradientQuad(x, y, x + w, y + h, r, g, b, a, r, g, b, a)
    }

    fun addGradientQuad(
        left: Float, bottom: Float, right: Float, top: Float,
        br: Float, bg: Float, bb: Float, ba: Float,
        tr: Float, tg: Float, tb: Float, ta: Float
    ) {
        if (solidVertCount + 6 > solidMaxVerts) return
        putSolidVertex(left, bottom, br, bg, bb, ba)
        putSolidVertex(right, bottom, br, bg, bb, ba)
        putSolidVertex(right, top, tr, tg, tb, ta)

        putSolidVertex(left, bottom, br, bg, bb, ba)
        putSolidVertex(right, top, tr, tg, tb, ta)
        putSolidVertex(left, top, tr, tg, tb, ta)
    }

    fun addQuadArbitrary(
        x1: Float, y1: Float,
        x2: Float, y2: Float,
        x3: Float, y3: Float,
        x4: Float, y4: Float,
        r: Float, g: Float, b: Float, a: Float
    ) {
        if (solidVertCount + 6 > solidMaxVerts) return
        putSolidVertex(x1, y1, r, g, b, a)
        putSolidVertex(x2, y2, r, g, b, a)
        putSolidVertex(x3, y3, r, g, b, a)

        putSolidVertex(x1, y1, r, g, b, a)
        putSolidVertex(x3, y3, r, g, b, a)
        putSolidVertex(x4, y4, r, g, b, a)
    }

    fun addRotatedRect(
        cx: Float, cy: Float, w: Float, h: Float, angleRad: Float,
        r: Float, g: Float, b: Float, a: Float
    ) {
        val hw = w * 0.5f
        val hh = h * 0.5f
        val c = cos(angleRad)
        val s = sin(angleRad)

        val x1 = cx + (-hw * c - -hh * s)
        val y1 = cy + (-hw * s + -hh * c)
        val x2 = cx + (hw * c - -hh * s)
        val y2 = cy + (hw * s + -hh * c)
        val x3 = cx + (hw * c - hh * s)
        val y3 = cy + (hw * s + hh * c)
        val x4 = cx + (-hw * c - hh * s)
        val y4 = cy + (-hw * s + hh * c)

        addQuadArbitrary(x1, y1, x2, y2, x3, y3, x4, y4, r, g, b, a)
    }

    fun addLineSegment(
        x1: Float, y1: Float, x2: Float, y2: Float, thickness: Float,
        r: Float, g: Float, b: Float, a: Float
    ) {
        val dx = x2 - x1
        val dy = y2 - y1
        val len = sqrt(dx * dx + dy * dy)
        if (len < 0.0001f) return
        val nx = -dy / len * (thickness * 0.5f)
        val ny = dx / len * (thickness * 0.5f)
        addQuadArbitrary(
            x1 - nx, y1 - ny,
            x2 - nx, y2 - ny,
            x2 + nx, y2 + ny,
            x1 + nx, y1 + ny,
            r, g, b, a
        )
    }

    fun addCircle(
        cx: Float, cy: Float, radius: Float, segments: Int,
        r: Float, g: Float, b: Float, a: Float
    ) {
        addEllipse(cx, cy, radius, radius, segments, r, g, b, a)
    }

    fun addEllipse(
        cx: Float, cy: Float, rx: Float, ry: Float, segments: Int,
        r: Float, g: Float, b: Float, a: Float
    ) {
        val step = (Math.PI * 2.0 / segments).toFloat()
        var prevX = cx + rx
        var prevY = cy
        for (i in 1..segments) {
            val ang = i * step
            val nx = cx + cos(ang) * rx
            val ny = cy + sin(ang) * ry
            addTriangle(
                cx, cy, r, g, b, a,
                prevX, prevY, r, g, b, a,
                nx, ny, r, g, b, a
            )
            prevX = nx
            prevY = ny
        }
    }

    fun addGlowDisc(
        cx: Float, cy: Float, radius: Float,
        r: Float, g: Float, b: Float, a: Float
    ) {
        if (glowVertCount + 6 > glowMaxVerts) return
        val l = cx - radius
        val rt = cx + radius
        val bt = cy - radius
        val tp = cy + radius

        putGlowVertex(l, bt, r, g, b, a, 0f, 0f)
        putGlowVertex(rt, bt, r, g, b, a, 1f, 0f)
        putGlowVertex(rt, tp, r, g, b, a, 1f, 1f)

        putGlowVertex(l, bt, r, g, b, a, 0f, 0f)
        putGlowVertex(rt, tp, r, g, b, a, 1f, 1f)
        putGlowVertex(l, tp, r, g, b, a, 0f, 1f)
    }

    fun flushSolid(mvpMatrix: FloatArray) {
        val shader = solidShader ?: return
        if (solidVertCount == 0 || shader.programId == 0) return

        shader.use()
        GLES20.glUniformMatrix4fv(shader.mvpMatrixHandle, 1, false, mvpMatrix, 0)

        solidBuffer.clear()
        solidBuffer.put(solidArray, 0, solidVertCount * solidStride)
        solidBuffer.position(0)

        val byteStride = solidStride * 4
        GLES20.glEnableVertexAttribArray(shader.positionHandle)
        GLES20.glVertexAttribPointer(shader.positionHandle, 2, GLES20.GL_FLOAT, false, byteStride, solidBuffer)

        solidBuffer.position(2)
        GLES20.glEnableVertexAttribArray(shader.colorHandle)
        GLES20.glVertexAttribPointer(shader.colorHandle, 4, GLES20.GL_FLOAT, false, byteStride, solidBuffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, solidVertCount)

        GLES20.glDisableVertexAttribArray(shader.positionHandle)
        GLES20.glDisableVertexAttribArray(shader.colorHandle)
        solidVertCount = 0
    }

    fun flushGlow(mvpMatrix: FloatArray, additive: Boolean = true) {
        val shader = glowShader ?: return
        if (glowVertCount == 0 || shader.programId == 0) return

        if (additive) {
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        } else {
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        }

        shader.use()
        GLES20.glUniformMatrix4fv(shader.mvpMatrixHandle, 1, false, mvpMatrix, 0)

        glowBuffer.clear()
        glowBuffer.put(glowArray, 0, glowVertCount * glowStride)
        glowBuffer.position(0)

        val byteStride = glowStride * 4
        GLES20.glEnableVertexAttribArray(shader.positionHandle)
        GLES20.glVertexAttribPointer(shader.positionHandle, 2, GLES20.GL_FLOAT, false, byteStride, glowBuffer)

        glowBuffer.position(2)
        GLES20.glEnableVertexAttribArray(shader.colorHandle)
        GLES20.glVertexAttribPointer(shader.colorHandle, 4, GLES20.GL_FLOAT, false, byteStride, glowBuffer)

        glowBuffer.position(6)
        GLES20.glEnableVertexAttribArray(shader.uvHandle)
        GLES20.glVertexAttribPointer(shader.uvHandle, 2, GLES20.GL_FLOAT, false, byteStride, glowBuffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, glowVertCount)

        GLES20.glDisableVertexAttribArray(shader.positionHandle)
        GLES20.glDisableVertexAttribArray(shader.colorHandle)
        GLES20.glDisableVertexAttribArray(shader.uvHandle)

        // Restore standard alpha blend
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        glowVertCount = 0
    }

    /**
     * Renders a single UV-scrolled textured quad (zero allocation) with vertical alpha feathering
     * and dynamic atmospheric color tinting.
     */
    fun drawTexturedQuad(
        mvpMatrix: FloatArray,
        textureId: Int,
        left: Float,
        bottom: Float,
        right: Float,
        top: Float,
        uLeft: Float,
        uRight: Float,
        vBottom: Float,
        vTop: Float,
        tintR: Float,
        tintG: Float,
        tintB: Float,
        bottomAlpha: Float,
        topAlpha: Float
    ) {
        val shader = texturedShader ?: return
        if (textureId == 0 || shader.programId == 0) return

        fun putTexVert(idx: Int, x: Float, y: Float, a: Float, u: Float, v: Float) {
            val base = idx * 8
            texQuadArray[base] = x
            texQuadArray[base + 1] = y
            texQuadArray[base + 2] = tintR
            texQuadArray[base + 3] = tintG
            texQuadArray[base + 4] = tintB
            texQuadArray[base + 5] = a
            texQuadArray[base + 6] = u
            texQuadArray[base + 7] = v
        }

        // OpenGL texels: v=1.0 is bottom of Android Bitmap, v=0.0 is top
        putTexVert(0, left, bottom, bottomAlpha, uLeft, vBottom)
        putTexVert(1, right, bottom, bottomAlpha, uRight, vBottom)
        putTexVert(2, right, top, topAlpha, uRight, vTop)

        putTexVert(3, left, bottom, bottomAlpha, uLeft, vBottom)
        putTexVert(4, right, top, topAlpha, uRight, vTop)
        putTexVert(5, left, top, topAlpha, uLeft, vTop)

        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        shader.use()
        GLES20.glUniformMatrix4fv(shader.mvpMatrixHandle, 1, false, mvpMatrix, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glUniform1i(shader.textureUniformHandle, 0)

        texQuadBuffer.clear()
        texQuadBuffer.put(texQuadArray)
        texQuadBuffer.position(0)

        val byteStride = 8 * 4
        GLES20.glEnableVertexAttribArray(shader.positionHandle)
        GLES20.glVertexAttribPointer(shader.positionHandle, 2, GLES20.GL_FLOAT, false, byteStride, texQuadBuffer)

        texQuadBuffer.position(2)
        GLES20.glEnableVertexAttribArray(shader.colorHandle)
        GLES20.glVertexAttribPointer(shader.colorHandle, 4, GLES20.GL_FLOAT, false, byteStride, texQuadBuffer)

        texQuadBuffer.position(6)
        GLES20.glEnableVertexAttribArray(shader.uvHandle)
        GLES20.glVertexAttribPointer(shader.uvHandle, 2, GLES20.GL_FLOAT, false, byteStride, texQuadBuffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)

        GLES20.glDisableVertexAttribArray(shader.positionHandle)
        GLES20.glDisableVertexAttribArray(shader.colorHandle)
        GLES20.glDisableVertexAttribArray(shader.uvHandle)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
    }

    private fun putSolidVertex(x: Float, y: Float, r: Float, g: Float, b: Float, a: Float) {
        val base = solidVertCount * solidStride
        solidArray[base] = x
        solidArray[base + 1] = y
        solidArray[base + 2] = r
        solidArray[base + 3] = g
        solidArray[base + 4] = b
        solidArray[base + 5] = a
        solidVertCount++
    }

    private fun putGlowVertex(x: Float, y: Float, r: Float, g: Float, b: Float, a: Float, u: Float, v: Float) {
        val base = glowVertCount * glowStride
        glowArray[base] = x
        glowArray[base + 1] = y
        glowArray[base + 2] = r
        glowArray[base + 3] = g
        glowArray[base + 4] = b
        glowArray[base + 5] = a
        glowArray[base + 6] = u
        glowArray[base + 7] = v
        glowVertCount++
    }
}
