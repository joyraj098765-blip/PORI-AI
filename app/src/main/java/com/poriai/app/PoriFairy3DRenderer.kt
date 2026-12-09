package com.poriai.app

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

/** Procedural low-poly 3D fairy rendered locally with OpenGL ES 2.0. All geometry is generated on-device. */
internal class PoriFairy3DRenderer : GLSurfaceView.Renderer {
    @Volatile private var avatarState = PoriAvatarState.IDLE
    @Volatile private var mouth = 0f
    private var program = 0
    private var positionHandle = 0
    private var normalHandle = 0
    private var mvpHandle = 0
    private var modelHandle = 0
    private var colorHandle = 0
    private lateinit var vertices: FloatBuffer
    private lateinit var indices: ShortBuffer
    private var indexCount = 0
    private val projection = FloatArray(16)
    private val view = FloatArray(16)
    private val model = FloatArray(16)
    private val mv = FloatArray(16)
    private val mvp = FloatArray(16)
    private var startTime = System.nanoTime()

    fun setState(value: PoriAvatarState) { avatarState = value }
    fun setMouthOpen(value: Float) { mouth = value.coerceIn(0f, 1f) }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.025f, 0.028f, 0.075f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        program = buildProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        normalHandle = GLES20.glGetAttribLocation(program, "aNormal")
        mvpHandle = GLES20.glGetUniformLocation(program, "uMvp")
        modelHandle = GLES20.glGetUniformLocation(program, "uModel")
        colorHandle = GLES20.glGetUniformLocation(program, "uColor")
        createSphere()
        Matrix.setLookAtM(view, 0, 0f, 0.05f, 5.0f, 0f, -0.02f, 0f, 0f, 1f, 0f)
        startTime = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1)
        Matrix.perspectiveM(projection, 0, 34f, aspect, 0.1f, 30f)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(program)
        val seconds = (System.nanoTime() - startTime) / 1_000_000_000f
        val state = avatarState
        val floatY = sin(seconds * 1.35f) * 0.045f
        val turn = when (state) {
            PoriAvatarState.THINKING -> sin(seconds * 1.8f) * 5.5f
            PoriAvatarState.LISTENING -> sin(seconds * 2.6f) * 2.2f
            PoriAvatarState.SPEAKING -> sin(seconds * 4.0f) * 1.8f
            PoriAvatarState.IDLE -> sin(seconds * 0.7f) * 1.1f
        }
        val aura = when (state) {
            PoriAvatarState.LISTENING -> floatArrayOf(0.35f, 0.82f, 1f, 1f)
            PoriAvatarState.THINKING -> floatArrayOf(0.72f, 0.48f, 1f, 1f)
            PoriAvatarState.SPEAKING -> floatArrayOf(1f, 0.48f, 0.78f, 1f)
            PoriAvatarState.IDLE -> floatArrayOf(0.67f, 0.53f, 0.96f, 1f)
        }

        // Soft orbital lights.
        for (i in 0 until 6) {
            val angle = seconds * (if (state == PoriAvatarState.THINKING) 1.35f else 0.42f) + i * 1.047f
            val x = cos(angle) * 1.20f
            val y = sin(angle) * 1.36f
            drawSphere(x, y + floatY, -0.12f, 0.035f, 0.035f, 0.035f, aura)
        }

        // Hair, shoulders and layered lilac dress.
        drawSphere(0f, 0.02f + floatY, -0.20f, 0.78f, 1.18f, 0.48f, color(0xFFB9ADD8))
        drawSphere(0f, -1.12f + floatY, -0.02f, 0.78f, 0.76f, 0.43f, color(0xFFEDE7FA))
        drawSphere(0f, -1.23f + floatY, 0.20f, 0.60f, 0.62f, 0.34f, color(0xFFD8C7F3))
        drawSphere(0f, -0.58f + floatY, 0.12f, 0.20f, 0.30f, 0.19f, color(0xFFF4DAD9))

        // Full-body limbs: gentle arm gestures and visible legs/boots make the character read as 3D.
        val gesture = when (state) {
            PoriAvatarState.LISTENING -> sin(seconds * 2.3f) * 5.0f
            PoriAvatarState.THINKING -> sin(seconds * 1.4f) * 3.0f
            PoriAvatarState.SPEAKING -> sin(seconds * 5.0f) * 8.0f
            PoriAvatarState.IDLE -> sin(seconds * 0.8f) * 1.5f
        }
        for (side in listOf(-1f, 1f)) {
            val armAngle = side * (8f + gesture)
            drawSphere(side * 0.66f, -0.48f + floatY, 0.18f, 0.17f, 0.48f, 0.17f, color(0xFFFFE8E2), 0f, armAngle)
            drawSphere(side * 0.83f, -0.88f + floatY, 0.23f, 0.14f, 0.42f, 0.14f, color(0xFFFFE8E2), 0f, armAngle * 0.45f)
            drawSphere(side * 0.88f, -1.20f + floatY, 0.25f, 0.16f, 0.15f, 0.14f, color(0xFFFFE8E2))
            drawSphere(side * 0.27f, -1.78f + floatY, 0.12f, 0.19f, 0.43f, 0.18f, color(0xFFFFE8E2))
            drawSphere(side * 0.29f, -2.13f + floatY, 0.20f, 0.23f, 0.14f, 0.30f, color(0xFFB9ADD8))
        }

        // Face and head turn.
        drawSphere(0f, 0.13f + floatY, 0.10f, 0.66f, 0.82f, 0.48f, color(0xFFFFE8E2), turn)
        // Long silver hair behind the face and framing locks.
        drawSphere(0f, 0.64f + floatY, -0.12f, 0.72f, 0.48f, 0.51f, color(0xFFE9E6F5), turn)
        drawSphere(-0.57f, -0.22f + floatY, 0.19f, 0.16f, 0.78f, 0.22f, color(0xFFD8D1EC), turn)
        drawSphere(0.57f, -0.22f + floatY, 0.19f, 0.16f, 0.78f, 0.22f, color(0xFFC8BEDF), turn)
        drawSphere(-0.27f, 0.63f + floatY, 0.40f, 0.29f, 0.23f, 0.16f, color(0xFFFFFCFF), turn)
        drawSphere(0.20f, 0.66f + floatY, 0.40f, 0.31f, 0.22f, 0.16f, color(0xFFE4DFF2), turn)

        // Natural blink cycle; eyes narrow briefly every few seconds.
        val blinkPhase = seconds % 4.1f
        val blinkScale = if (blinkPhase in 3.70f..3.88f) 0.12f else 1f
        for (side in listOf(-1f, 1f)) {
            val eyeX = side * 0.245f
            drawSphere(eyeX, 0.20f + floatY, 0.545f, 0.115f, 0.135f * blinkScale, 0.052f, color(0xFF624A88), turn)
            drawSphere(eyeX, 0.205f + floatY, 0.588f, 0.060f, 0.082f * blinkScale, 0.025f, color(0xFFB89AFF), turn)
            drawSphere(eyeX - 0.018f, 0.238f + floatY, 0.610f, 0.021f, 0.025f * blinkScale, 0.012f, color(0xFFFFFFFF), turn)
            drawSphere(eyeX, 0.405f + floatY, 0.535f, 0.15f, 0.035f, 0.035f, color(0xFFB6A9D4), turn)
        }

        // Mouth aperture is driven by Android TTS utterance progress callbacks.
        val mouthHeight = 0.012f + mouth * 0.105f
        drawSphere(0f, -0.205f + floatY, 0.568f, 0.105f, mouthHeight, 0.035f, color(0xFF9C536C), turn)
        drawSphere(0f, -0.62f + floatY, 0.32f, 0.095f, 0.095f, 0.055f, color(0xFFEAD7FF))
        drawSphere(0f, -0.62f + floatY, 0.375f, 0.048f, 0.048f, 0.025f, color(0xFFA27BD8))
    }

    private fun drawSphere(
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        rgba: FloatArray,
        rotationY: Float = 0f,
        rotationZ: Float = 0f
    ) {
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, x, y, z)
        if (rotationY != 0f) Matrix.rotateM(model, 0, rotationY, 0f, 1f, 0f)
        if (rotationZ != 0f) Matrix.rotateM(model, 0, rotationZ, 0f, 0f, 1f)
        Matrix.scaleM(model, 0, sx, sy, sz)
        Matrix.multiplyMM(mv, 0, view, 0, model, 0)
        Matrix.multiplyMM(mvp, 0, projection, 0, mv, 0)
        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvp, 0)
        GLES20.glUniformMatrix4fv(modelHandle, 1, false, model, 0)
        GLES20.glUniform4fv(colorHandle, 1, rgba, 0)
        vertices.position(0)
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 24, vertices)
        vertices.position(3)
        GLES20.glVertexAttribPointer(normalHandle, 3, GLES20.GL_FLOAT, false, 24, vertices)
        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glEnableVertexAttribArray(normalHandle)
        indices.position(0)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, indexCount, GLES20.GL_UNSIGNED_SHORT, indices)
    }

    private fun createSphere() {
        val stacks = 18
        val slices = 24
        val data = ArrayList<Float>()
        val idx = ArrayList<Short>()
        for (stack in 0..stacks) {
            val phi = Math.PI * stack / stacks
            val y = cos(phi).toFloat()
            val ring = sin(phi).toFloat()
            for (slice in 0..slices) {
                val theta = 2.0 * Math.PI * slice / slices
                val x = (ring * cos(theta)).toFloat()
                val z = (ring * sin(theta)).toFloat()
                data.add(x); data.add(y); data.add(z)
                data.add(x); data.add(y); data.add(z)
            }
        }
        for (stack in 0 until stacks) {
            for (slice in 0 until slices) {
                val first = (stack * (slices + 1) + slice).toShort()
                val second = (first.toInt() + slices + 1).toShort()
                idx.add(first); idx.add(second); idx.add((first + 1).toShort())
                idx.add(second); idx.add((second + 1).toShort()); idx.add((first + 1).toShort())
            }
        }
        val vertexArray = data.toFloatArray()
        val indexArray = ShortArray(idx.size) { idx[it] }
        vertices = ByteBuffer.allocateDirect(vertexArray.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        vertices.put(vertexArray).position(0)
        indices = ByteBuffer.allocateDirect(indexArray.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer()
        indices.put(indexArray).position(0)
        indexCount = indexArray.size
    }

    private fun color(argb: Long): FloatArray = floatArrayOf(
        ((argb shr 16) and 0xFF).toFloat() / 255f,
        ((argb shr 8) and 0xFF).toFloat() / 255f,
        (argb and 0xFF).toFloat() / 255f,
        1f
    )

    private fun buildProgram(vertex: String, fragment: String): Int {
        fun compile(type: Int, source: String): Int {
            val shader = GLES20.glCreateShader(type)
            GLES20.glShaderSource(shader, source)
            GLES20.glCompileShader(shader)
            val status = IntArray(1)
            GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
            check(status[0] == GLES20.GL_TRUE) { GLES20.glGetShaderInfoLog(shader) }
            return shader
        }
        val vs = compile(GLES20.GL_VERTEX_SHADER, vertex)
        val fs = compile(GLES20.GL_FRAGMENT_SHADER, fragment)
        val result = GLES20.glCreateProgram()
        GLES20.glAttachShader(result, vs)
        GLES20.glAttachShader(result, fs)
        GLES20.glLinkProgram(result)
        val status = IntArray(1)
        GLES20.glGetProgramiv(result, GLES20.GL_LINK_STATUS, status, 0)
        check(status[0] == GLES20.GL_TRUE) { GLES20.glGetProgramInfoLog(result) }
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        return result
    }

    private companion object {
        const val VERTEX_SHADER = """
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            uniform mat4 uMvp;
            uniform mat4 uModel;
            varying float vLight;
            void main() {
                vec3 normal = normalize(mat3(uModel) * aNormal);
                vec3 lightDir = normalize(vec3(-0.35, 0.65, 1.0));
                vLight = 0.52 + 0.48 * max(dot(normal, lightDir), 0.0);
                gl_Position = uMvp * vec4(aPosition, 1.0);
            }
        """
        const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec4 uColor;
            varying float vLight;
            void main() {
                gl_FragColor = vec4(uColor.rgb * vLight, uColor.a);
            }
        """
    }
}
