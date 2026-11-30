package com.android.nafijrahaman.tepantor.game.rendering

import android.opengl.GLES20
import android.util.Log

/**
 * Compiles and manages OpenGL ES 2.0 shader programs cleanly with proper error handling and disposal.
 */
class GlShaderProgram(
    vertexSource: String,
    fragmentSource: String
) {
    val programId: Int
    val positionHandle: Int
    val colorHandle: Int
    val uvHandle: Int
    val mvpMatrixHandle: Int
    val textureUniformHandle: Int

    init {
        val vShader = compileShader(GLES20.GL_VERTEX_SHADER, vertexSource)
        val fShader = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vShader)
        GLES20.glAttachShader(prog, fShader)
        GLES20.glLinkProgram(prog)

        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            val info = GLES20.glGetProgramInfoLog(prog)
            GLES20.glDeleteProgram(prog)
            Log.e(TAG, "Shader program link failed: $info")
            programId = 0
        } else {
            programId = prog
        }

        GLES20.glDeleteShader(vShader)
        GLES20.glDeleteShader(fShader)

        positionHandle = if (programId != 0) GLES20.glGetAttribLocation(programId, "aPosition") else -1
        colorHandle = if (programId != 0) GLES20.glGetAttribLocation(programId, "aColor") else -1
        uvHandle = if (programId != 0) GLES20.glGetAttribLocation(programId, "aUv") else -1
        mvpMatrixHandle = if (programId != 0) GLES20.glGetUniformLocation(programId, "uMvpMatrix") else -1
        textureUniformHandle = if (programId != 0) GLES20.glGetUniformLocation(programId, "uTexture") else -1
    }

    fun use() {
        if (programId != 0) {
            GLES20.glUseProgram(programId)
        }
    }

    fun release() {
        if (programId != 0) {
            GLES20.glDeleteProgram(programId)
        }
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            val info = GLES20.glGetShaderInfoLog(shader)
            Log.e(TAG, "Shader compile failed: $info")
            GLES20.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    companion object {
        private const val TAG = "GlShaderProgram"

        const val SOLID_VERTEX_SHADER = """
            uniform mat4 uMvpMatrix;
            attribute vec2 aPosition;
            attribute vec4 aColor;
            varying vec4 vColor;
            void main() {
                vColor = aColor;
                gl_Position = uMvpMatrix * vec4(aPosition, 0.0, 1.0);
            }
        """

        const val SOLID_FRAGMENT_SHADER = """
            precision mediump float;
            varying vec4 vColor;
            void main() {
                gl_FragColor = vColor;
            }
        """

        const val GLOW_VERTEX_SHADER = """
            uniform mat4 uMvpMatrix;
            attribute vec2 aPosition;
            attribute vec4 aColor;
            attribute vec2 aUv;
            varying vec4 vColor;
            varying vec2 vUv;
            void main() {
                vColor = aColor;
                vUv = aUv;
                gl_Position = uMvpMatrix * vec4(aPosition, 0.0, 1.0);
            }
        """

        const val GLOW_FRAGMENT_SHADER = """
            precision mediump float;
            varying vec4 vColor;
            varying vec2 vUv;
            void main() {
                vec2 d = vUv - vec2(0.5, 0.5);
                float dist = length(d) * 2.0;
                float falloff = clamp(1.0 - dist, 0.0, 1.0);
                float glow = falloff * falloff;
                gl_FragColor = vec4(vColor.rgb, vColor.a * glow);
            }
        """

        const val TEXTURED_VERTEX_SHADER = """
            uniform mat4 uMvpMatrix;
            attribute vec2 aPosition;
            attribute vec4 aColor;
            attribute vec2 aUv;
            varying vec4 vColor;
            varying vec2 vUv;
            void main() {
                vColor = aColor;
                vUv = aUv;
                gl_Position = uMvpMatrix * vec4(aPosition, 0.0, 1.0);
            }
        """

        const val TEXTURED_FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexture;
            varying vec4 vColor;
            varying vec2 vUv;
            void main() {
                vec4 texel = texture2D(uTexture, vUv);
                gl_FragColor = vec4(texel.rgb * vColor.rgb, texel.a * vColor.a);
            }
        """
    }
}
