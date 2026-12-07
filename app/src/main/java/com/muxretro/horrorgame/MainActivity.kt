package com.muxretro.horrorgame

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.*
import android.graphics.drawable.GradientDrawable
import android.opengl.GLSurfaceView
import android.opengl.GLES20
import android.opengl.Matrix
import android.os.SystemClock
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import kotlin.math.*
import java.util.UUID

class MainActivity : Activity() {
    private lateinit var game: GameView
    private lateinit var overlay: LinearLayout
    private lateinit var menu: LinearLayout
    private lateinit var status: TextView
    private var roomCode: String? = null
    private var roomListener: com.google.firebase.database.ValueEventListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN)
        val root = FrameLayout(this)
        game = GameView()
        root.addView(game, FrameLayout.LayoutParams(-1, -1))
        overlay = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(28, 18, 28, 18) }
        overlay.background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xB900080B.toInt(), 0x6600080B, 0xB900080B.toInt()))
        val lp = FrameLayout.LayoutParams(-1, -1)
        root.addView(overlay, lp)
        showMenu()
        setContentView(root)
    }

    private fun text(value: String, size: Float, color: Int = Color.WHITE, bold: Boolean = false): TextView = TextView(this).apply {
        text = value; textSize = size; setTextColor(color); gravity = Gravity.CENTER
        if (bold) typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    }
    private fun button(label: String, primary: Boolean = false, action: () -> Unit): TextView = TextView(this).apply {
        text = label; textSize = 17f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        background = GradientDrawable().apply { cornerRadius = 16f; setColor(if (primary) 0xFF8F171D.toInt() else 0xCC172126.toInt()); setStroke(1, if (primary) 0xFFFF5A50.toInt() else 0xFF526068.toInt()) }
        setPadding(22, 16, 22, 16); isClickable = true; isFocusable = true; setOnClickListener { action() }
    }
    private fun showMenu() {
        game.renderer.setScene(HorrorRenderer.Scene.MENU)
        overlay.removeAllViews(); overlay.gravity = Gravity.CENTER
        overlay.addView(text("NIGHT SHIFT", 38f, 0xFFFFE9E4.toInt(), true))
        overlay.addView(text("НЕ ОСТАВАЙСЯ ПОСЛЕДНИМ", 11f, 0xFFFF625B.toInt(), true))
        val gap = View(this).apply { layoutParams = LinearLayout.LayoutParams(1, 16) }; overlay.addView(gap)
        overlay.addView(text("Персонаж: Ночной исследователь", 14f, 0xFFCED5D8.toInt()))
        overlay.addView(text("Один коридор. И кто-то уже здесь.", 13f, 0xFF9BA8AD.toInt()))
        val spacer = View(this).apply { layoutParams = LinearLayout.LayoutParams(1, 22) }; overlay.addView(spacer)
        overlay.addView(button("ИГРАТЬ", true) { startSolo() }, LinearLayout.LayoutParams(260, 58).apply { bottomMargin = 12 })
        overlay.addView(button("ИГРАТЬ ОНЛАЙН", false) { showOnline() }, LinearLayout.LayoutParams(260, 58))
        overlay.addView(text("v2.0 • ONLINE PREVIEW", 10f, 0xFF718087.toInt()).apply { setPadding(0, 20, 0, 0) })
    }
    private fun startSolo() { overlay.removeAllViews(); game.renderer.setScene(HorrorRenderer.Scene.GAME); showBackButton() }
    private fun showBackButton() {
        overlay.gravity = Gravity.TOP or Gravity.START
        val back = button("‹ МЕНЮ", false) { showMenu() }
        overlay.addView(back, LinearLayout.LayoutParams(130, 48).apply { topMargin = 18; leftMargin = 18 })
        overlay.background = GradientDrawable().apply { setColor(Color.TRANSPARENT) }
    }
    private fun showOnline() {
        overlay.removeAllViews(); overlay.background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xE600080B.toInt(), 0xB900080B.toInt()))
        overlay.addView(text("ОНЛАЙН", 30f, 0xFFFFE9E4.toInt(), true))
        overlay.addView(text("Создай комнату и пригласи друга по коду", 13f, 0xFFB7C1C5.toInt()))
        status = text("Проверяем подключение Firebase…", 12f, 0xFFFFB2A9.toInt()); status.setPadding(0, 14, 0, 14); overlay.addView(status)
        overlay.addView(button("СОЗДАТЬ КОМНАТУ", true) { createRoom() }, LinearLayout.LayoutParams(280, 54).apply { bottomMargin = 10; topMargin = 8 })
        overlay.addView(button("ПРИСОЕДИНИТЬСЯ ПО КОДУ", false) { askRoomCode() }, LinearLayout.LayoutParams(280, 54))
        overlay.addView(button("НАЗАД", false) { showMenu() }, LinearLayout.LayoutParams(180, 46).apply { topMargin = 18 })
        if (FirebaseApp.getApps(this).isEmpty()) status.text = "Firebase не настроен. Добавь google-services.json в папку app."
        else status.text = "Firebase подключён. Можно создавать комнаты."
    }
    private fun db() = FirebaseDatabase.getInstance().reference
    private fun withAuth(action: () -> Unit) {
        val auth = FirebaseAuth.getInstance()
        if (auth.currentUser != null) action() else auth.signInAnonymously()
            .addOnSuccessListener { action() }
            .addOnFailureListener { status.text = "Ошибка входа Firebase: ${it.localizedMessage}" }
    }
    private fun createRoom() {
        if (FirebaseApp.getApps(this).isEmpty()) { firebaseHelp(); return }
        withAuth {
            val code = (100000..999999).random().toString(); val uid = FirebaseAuth.getInstance().currentUser!!.uid
            val data = mapOf("createdAt" to System.currentTimeMillis(), "host" to uid, "state" to "waiting", "players/$uid/name" to "Игрок", "players/$uid/ready" to true)
            db().child("rooms").child(code).updateChildren(data).addOnSuccessListener { roomCode = code; showRoom(code, true) }
                .addOnFailureListener { status.text = "Не удалось создать комнату: ${it.localizedMessage}" }
        }
    }
    private fun askRoomCode() {
        if (FirebaseApp.getApps(this).isEmpty()) { firebaseHelp(); return }
        val input = EditText(this).apply { hint = "6-значный код"; inputType = android.text.InputType.TYPE_CLASS_NUMBER; filters = arrayOf(android.text.InputFilter.LengthFilter(6)) }
        AlertDialog.Builder(this).setTitle("Войти в комнату").setView(input).setNegativeButton("Отмена", null).setPositiveButton("Войти") { _, _ -> joinRoom(input.text.toString()) }.show()
    }
    private fun joinRoom(code: String) {
        if (!code.matches(Regex("\\d{6}"))) { status.text = "Введи шестизначный код."; return }
        withAuth {
            db().child("rooms").child(code).get().addOnSuccessListener { snap ->
                if (!snap.exists()) { status.text = "Комната не найдена."; return@addOnSuccessListener }
                val uid = FirebaseAuth.getInstance().currentUser!!.uid
                db().child("rooms").child(code).child("players").child(uid).setValue(mapOf("name" to "Игрок", "ready" to true)).addOnSuccessListener { roomCode = code; showRoom(code, false) }
            }.addOnFailureListener { status.text = "Ошибка подключения: ${it.localizedMessage}" }
        }
    }
    private fun showRoom(code: String, host: Boolean) {
        overlay.removeAllViews(); overlay.background = GradientDrawable().apply { setColor(0xE600080B.toInt()) }
        overlay.addView(text("КОМНАТА", 28f, 0xFFFFE9E4.toInt(), true))
        overlay.addView(text(code, 42f, 0xFFFF625B.toInt(), true))
        overlay.addView(text("Передай этот код другу", 13f, 0xFFB7C1C5.toInt()))
        val players = text("Ожидаем игроков…", 15f); players.setPadding(0, 22, 0, 22); overlay.addView(players)
        val ref = db().child("rooms").child(code).child("players")
        roomListener?.let { ref.removeEventListener(it) }
        roomListener = object : com.google.firebase.database.ValueEventListener {
            override fun onDataChange(snapshot: com.google.firebase.database.DataSnapshot) { players.text = "Игроков в комнате: ${snapshot.childrenCount}" }
            override fun onCancelled(error: com.google.firebase.database.DatabaseError) { players.text = "Связь потеряна: ${error.message}" }
        }
        ref.addValueEventListener(roomListener!!)
        overlay.addView(text("Это пока лобби-подключение. Синхронизация совместной игры будет следующим этапом.", 12f, 0xFF9BA8AD.toInt()))
        overlay.addView(button("В МЕНЮ", false) { roomListener?.let { ref.removeEventListener(it) }; showMenu() }, LinearLayout.LayoutParams(200, 50).apply { topMargin = 22 })
    }
    private fun firebaseHelp() {
        AlertDialog.Builder(this).setTitle("Нужна настройка Firebase").setMessage("Создай проект Firebase, добавь Android-приложение с package name com.muxretro.horrorgame, скачай google-services.json и положи его в HorrorGame/app/. Затем включи Realtime Database.").setPositiveButton("Понятно", null).show()
    }
    override fun onPause() { super.onPause(); if (::game.isInitialized) game.onPause() }
    override fun onResume() { super.onResume(); if (::game.isInitialized) game.onResume() }

    inner class GameView : GLSurfaceView(this@MainActivity) {
        val renderer = HorrorRenderer()
        init {
            setEGLContextClientVersion(2); setRenderer(renderer); renderMode = RENDERMODE_CONTINUOUSLY
            setOnTouchListener { _, e -> if (e.action == MotionEvent.ACTION_DOWN || e.action == MotionEvent.ACTION_MOVE) renderer.look(e.x / width - .5f, e.y / height - .5f); true }
        }
    }
}

class HorrorRenderer : GLSurfaceView.Renderer {
    enum class Scene { MENU, GAME }
    @Volatile private var scene = Scene.MENU
    fun setScene(s: Scene) { scene = s; yaw = 0f; pitch = 0f }
    private var program=0; private var aPos=0; private var uMvp=0; private var uColor=0; private var uLight=0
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
        program=GLES20.glCreateProgram(); val v=shader(GLES20.GL_VERTEX_SHADER,vs); val f=shader(GLES20.GL_FRAGMENT_SHADER,fs)
        GLES20.glAttachShader(program,v); GLES20.glAttachShader(program,f); GLES20.glLinkProgram(program)
        aPos=GLES20.glGetAttribLocation(program,"aPosition"); uMvp=GLES20.glGetUniformLocation(program,"uMVP"); uColor=GLES20.glGetUniformLocation(program,"uColor"); uLight=GLES20.glGetUniformLocation(program,"uLight")
        start=SystemClock.uptimeMillis()
    }
    private fun shader(type:Int,src:String):Int { val s=GLES20.glCreateShader(type); GLES20.glShaderSource(s,src); GLES20.glCompileShader(s); return s }
    override fun onSurfaceChanged(gl:javax.microedition.khronos.opengles.GL10?,w:Int,h:Int) { GLES20.glViewport(0,0,w,h); Matrix.perspectiveM(projection,0,65f,w.toFloat()/h.coerceAtLeast(1),.1f,80f) }
    fun look(x:Float,y:Float) { yaw+=(x-lastX)*1.3f; pitch=(pitch+(y-lastY)*.45f).coerceIn(-.7f,.7f); lastX=x; lastY=y }
    override fun onDrawFrame(gl:javax.microedition.khronos.opengles.GL10?) {
        val t=(SystemClock.uptimeMillis()-start)/1000f; GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT); GLES20.glUseProgram(program)
        if (scene == Scene.MENU) drawMenuCharacter(t) else drawCorridor(t)
    }
    private fun camera(x:Float,y:Float,z:Float, tx:Float,ty:Float,tz:Float) { Matrix.setLookAtM(view,0,x,y,z,tx,ty,tz,0f,1f,0f) }
    private fun drawMenuCharacter(t:Float) {
        camera(0f,1.8f,7.8f,0f,1.45f,0f); Matrix.rotateM(view,0,sin(t*.35f)*5f,0f,1f,0f)
        draw(0f,-.08f,-1f,3.8f,.12f,3.8f,.025f,.035f,.04f,.7f)
        draw(0f,2.4f,-2.8f,3.5f,.025f,.025f,.35f,.04f,.045f,.8f)
        // Stylized low-poly explorer character assembled from 3D body parts
        val bob=sin(t*1.7f)*.035f
        draw(0f,1.35f+bob,0f,.42f,.62f,.25f,.055f,.075f,.085f,1f) // coat torso
        draw(0f,2.18f+bob,0f,.29f,.31f,.28f,.12f,.14f,.15f,1f) // head
        draw(0f,2.18f+bob,.245f,.20f,.13f,.025f,.012f,.016f,.018f,1f) // face shadow
        draw(-.11f,2.2f+bob,.272f,.035f,.025f,.018f,.9f,.06f,.045f,1f)
        draw(.11f,2.2f+bob,.272f,.035f,.025f,.018f,.9f,.06f,.045f,1f)
        draw(-.52f,1.43f+bob,0f,.16f,.53f,.17f,.045f,.06f,.07f,1f); draw(.52f,1.43f+bob,0f,.16f,.53f,.17f,.045f,.06f,.07f,1f)
        draw(-.18f,.55f+bob,0f,.18f,.52f,.20f,.025f,.03f,.035f,1f); draw(.18f,.55f+bob,0f,.18f,.52f,.20f,.025f,.03f,.035f,1f)
        draw(-.18f,.08f+bob,.05f,.22f,.12f,.34f,.09f,.10f,.11f,1f); draw(.18f,.08f+bob,.05f,.22f,.12f,.34f,.09f,.10f,.11f,1f)
        // Deep, foggy background pillars
        for(i in 0..5){ val z=-i*1.3f-2f; draw(-2.2f,1.4f,z,.08f,1.5f,.08f,.12f,.15f,.16f,.7f); draw(2.2f,1.4f,z,.08f,1.5f,.08f,.12f,.15f,.16f,.7f) }
    }
    private fun drawCorridor(t:Float) {
        camera(0f,1.55f,5.4f,0f,1.35f,0f); Matrix.rotateM(view,0,pitch*30f,1f,0f,0f); Matrix.rotateM(view,0,yaw*24f,0f,1f,0f)
        draw(0f,-.08f,-9f,5f,.12f,22f,.16f,.20f,.20f,.9f); draw(0f,3.8f,-9f,5f,.12f,22f,.045f,.06f,.065f,.55f)
        draw(-4.7f,1.8f,-9f,.12f,3.8f,22f,.10f,.14f,.15f,.8f); draw(4.7f,1.8f,-9f,.12f,3.8f,22f,.10f,.14f,.15f,.8f)
        for(i in 0..10){ val z=-i*2.1f; draw(-2.2f,1.7f,z,.035f,3.3f,.04f,.28f,.33f,.30f,.8f); draw(2.2f,1.7f,z,.035f,3.3f,.04f,.28f,.33f,.30f,.8f) }
        val flicker=if((t*7).toInt()%17==0) .28f else .9f
        draw(0f,3.48f,-5f,.55f,.025f,.18f,.55f,.72f,.62f,flicker); draw(0f,3.48f,-13f,.55f,.025f,.18f,.55f,.72f,.62f,.72f)
        val sway=sin(t*.8f)*.18f; draw(sway,1.45f,-12f,.52f,1.05f,.28f,.035f,.055f,.05f,.95f); draw(sway-.18f,2.12f,-12f,.13f,.11f,.08f,.95f,.055f,.035f,1f); draw(sway+.18f,2.12f,-12f,.13f,.11f,.08f,.95f,.055f,.035f,1f)
        draw(sway,1.05f,-12f,.25f,.25f,.2f,.012f,.02f,.018f,.9f); draw(-2.9f,1.7f,-3.2f,.55f,.7f,.035f,.25f,.055f,.04f,.9f)
    }
    private fun draw(x:Float,y:Float,z:Float,sx:Float,sy:Float,sz:Float,r:Float,g:Float,b:Float,light:Float){
        Matrix.setIdentityM(model,0); Matrix.translateM(model,0,x,y,z); Matrix.scaleM(model,0,sx,sy,sz); Matrix.multiplyMM(mvp,0,view,0,model,0); Matrix.multiplyMM(mvp,0,projection,0,mvp,0)
        GLES20.glUniformMatrix4fv(uMvp,1,false,mvp,0); GLES20.glUniform4f(uColor,r,g,b,1f); GLES20.glUniform1f(uLight,light); vb.position(0); GLES20.glEnableVertexAttribArray(aPos); GLES20.glVertexAttribPointer(aPos,3,GLES20.GL_FLOAT,false,0,vb); GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,36)
    }
}
