package com.muxretro.horrorgame

import android.app.Activity
import android.os.Bundle
import android.view.MotionEvent
import android.opengl.GLSurfaceView
import android.opengl.GLES20
import android.opengl.Matrix
import android.os.SystemClock
import kotlin.math.*

class MainActivity : Activity() {
    private lateinit var game: GameView
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); game=GameView(); setContentView(game) }
    override fun onPause(){ super.onPause(); game.onPause() }
    override fun onResume(){ super.onResume(); game.onResume() }
    inner class GameView : GLSurfaceView(this@MainActivity) {
        val renderer=HorrorRenderer()
        init {
            setEGLContextClientVersion(2); setRenderer(renderer); renderMode=RENDERMODE_CONTINUOUSLY
            setOnTouchListener { _, e ->
                if(e.action==MotionEvent.ACTION_DOWN || e.action==MotionEvent.ACTION_MOVE) renderer.look(e.x/width-.5f,e.y/height-.5f)
                true
            }
        }
    }
}

class HorrorRenderer : GLSurfaceView.Renderer {
    private var program=0
    private var aPos=0; private var uMvp=0; private var uColor=0; private var uLight=0
    private val projection=FloatArray(16); private val view=FloatArray(16); private val model=FloatArray(16); private val mvp=FloatArray(16)
    private var yaw=0f; private var pitch=0f; private var lastX=0f; private var lastY=0f
    private var start=SystemClock.uptimeMillis()
    private val vertices=floatArrayOf(
      -1f,-1f,1f, 1f,-1f,1f, 1f,1f,1f, -1f,-1f,1f, 1f,1f,1f, -1f,1f,1f,
      -1f,-1f,-1f, -1f,1f,-1f, 1f,1f,-1f, -1f,-1f,-1f, 1f,1f,-1f, 1f,-1f,-1f,
      -1f,1f,-1f, -1f,1f,1f, 1f,1f,1f, -1f,1f,-1f, 1f,1f,1f, 1f,1f,-1f,
      -1f,-1f,-1f, 1f,-1f,-1f, 1f,-1f,1f, -1f,-1f,-1f, 1f,-1f,1f, -1f,-1f,1f,
      1f,-1f,-1f, 1f,1f,-1f, 1f,1f,1f, 1f,-1f,-1f, 1f,1f,1f, 1f,-1f,1f,
      -1f,-1f,-1f, -1f,-1f,1f, -1f,1f,1f, -1f,-1f,-1f, -1f,1f,1f, -1f,1f,-1f
    )
    private val vb=java.nio.ByteBuffer.allocateDirect(vertices.size*4).order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer().apply{put(vertices);position(0)}
    override fun onSurfaceCreated(gl:javax.microedition.khronos.opengles.GL10?, config:javax.microedition.khronos.egl.EGLConfig?) {
        GLES20.glClearColor(.008f,.012f,.018f,1f); GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        val vs="attribute vec4 aPosition; uniform mat4 uMVP; void main(){gl_Position=uMVP*aPosition;}"
        val fs="precision mediump float; uniform vec4 uColor; uniform float uLight; void main(){float grain=.91+.09*sin(gl_FragCoord.x*.21)*sin(gl_FragCoord.y*.17); gl_FragColor=vec4(uColor.rgb*grain*uLight,uColor.a);}"
        program=GLES20.glCreateProgram()
        val v=shader(GLES20.GL_VERTEX_SHADER,vs); val f=shader(GLES20.GL_FRAGMENT_SHADER,fs)
        GLES20.glAttachShader(program,v); GLES20.glAttachShader(program,f); GLES20.glLinkProgram(program)
        aPos=GLES20.glGetAttribLocation(program,"aPosition"); uMvp=GLES20.glGetUniformLocation(program,"uMVP")
        uColor=GLES20.glGetUniformLocation(program,"uColor"); uLight=GLES20.glGetUniformLocation(program,"uLight")
        start=SystemClock.uptimeMillis()
    }
    private fun shader(type:Int,src:String):Int { val s=GLES20.glCreateShader(type); GLES20.glShaderSource(s,src); GLES20.glCompileShader(s); return s }
    override fun onSurfaceChanged(gl:javax.microedition.khronos.opengles.GL10?,w:Int,h:Int) {
        GLES20.glViewport(0,0,w,h); Matrix.perspectiveM(projection,0,72f,w.toFloat()/h.coerceAtLeast(1),.1f,80f)
    }
    fun look(x:Float,y:Float) { yaw+=(x-lastX)*1.3f; pitch=(pitch+(y-lastY)*.45f).coerceIn(-.7f,.7f); lastX=x; lastY=y }
    override fun onDrawFrame(gl:javax.microedition.khronos.opengles.GL10?) {
        val t=(SystemClock.uptimeMillis()-start)/1000f
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT); GLES20.glUseProgram(program)
        Matrix.setLookAtM(view,0,0f,1.55f,5.4f,0f,1.35f,0f,0f,1f,0f)
        Matrix.rotateM(view,0,pitch*30f,1f,0f,0f); Matrix.rotateM(view,0,yaw*24f,0f,1f,0f)
        // Corridor architecture
        draw(0f,-.08f,-9f,5f,.12f,22f,.16f,.20f,.20f,.9f)
        draw(0f,3.8f,-9f,5f,.12f,22f,.045f,.06f,.065f,.55f)
        draw(-4.7f,1.8f,-9f,.12f,3.8f,22f,.10f,.14f,.15f,.8f)
        draw(4.7f,1.8f,-9f,.12f,3.8f,22f,.10f,.14f,.15f,.8f)
        for(i in 0..10){ val z=-i*2.1f
            draw(-2.2f,1.7f,z,.035f,3.3f,.04f,.28f,.33f,.30f,.8f)
            draw(2.2f,1.7f,z,.035f,3.3f,.04f,.28f,.33f,.30f,.8f)
        }
        val flicker=if((t*7).toInt()%17==0) .28f else .9f
        draw(0f,3.48f,-5f,.55f,.025f,.18f,.55f,.72f,.62f,flicker)
        draw(0f,3.48f,-13f,.55f,.025f,.18f,.55f,.72f,.62f,.72f)
        // Creature silhouette, glowing eyes and moving shadow
        val sway=sin(t*.8f)*.18f
        draw(sway,1.45f,-12f,.52f,1.05f,.28f,.035f,.055f,.05f,.95f)
        draw(sway-.18f,2.12f,-12f,.13f,.11f,.08f,.95f,.055f,.035f,1f)
        draw(sway+.18f,2.12f,-12f,.13f,.11f,.08f,.95f,.055f,.035f,1f)
        draw(sway,1.05f,-12f,.25f,.25f,.2f,.012f,.02f,.018f,.9f)
        draw(-2.9f,1.7f,-3.2f,.55f,.7f,.035f,.25f,.055f,.04f,.9f)
        draw(0f,1.4f,-4f,1.15f,.015f,4f,.33f,.40f,.32f,flicker)
    }
    private fun draw(x:Float,y:Float,z:Float,sx:Float,sy:Float,sz:Float,r:Float,g:Float,b:Float,light:Float){
        Matrix.setIdentityM(model,0); Matrix.translateM(model,0,x,y,z); Matrix.scaleM(model,0,sx,sy,sz)
        Matrix.multiplyMM(mvp,0,view,0,model,0); Matrix.multiplyMM(mvp,0,projection,0,mvp,0)
        GLES20.glUniformMatrix4fv(uMvp,1,false,mvp,0); GLES20.glUniform4f(uColor,r,g,b,1f); GLES20.glUniform1f(uLight,light)
        vb.position(0); GLES20.glEnableVertexAttribArray(aPos); GLES20.glVertexAttribPointer(aPos,3,GLES20.GL_FLOAT,false,0,vb)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,36)
    }
}
