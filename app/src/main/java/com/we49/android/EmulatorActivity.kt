package com.we49.android

import android.app.AlertDialog
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback

class EmulatorActivity : ComponentActivity(), SurfaceHolder.Callback {
    private lateinit var settings: Settings
    private lateinit var mixer: InputMixer
    private lateinit var controllers: ControllerManager
    private lateinit var overlay: TextView
    private val handler = Handler(Looper.getMainLooper())
    private var uri = ""
    private var editControls = false
    private var menu: AlertDialog? = null

    private val ticker = object : Runnable {
        override fun run() {
            val frames = NativeBridge.takeStats()[0]
            overlay.text = "$frames FPS"
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = Settings(this)
        editControls = intent.getBooleanExtra(EXTRA_EDIT, false)
        uri = intent.getStringExtra(EXTRA_URI).orEmpty()
        mixer = InputMixer { button, value -> if (!editControls) NativeBridge.setInput(button, value) }
        controllers = ControllerManager(mixer, settings.deadzone, settings.curve)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val root = FrameLayout(this)
        if (!editControls) {
            EmulatorManager.initialize(this)
            root.addView(SurfaceView(this).also { it.holder.addCallback(this) })
        }
        root.addView(PadView(this, settings, mixer, editControls))
        overlay = TextView(this).apply {
            setTextColor(-1)
            textSize = 14f
            setPadding(24, 8, 24, 8)
            text = if (editControls) "Drag the buttons, then press Back" else ""
        }
        root.addView(overlay, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL))
        setContentView(root)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = if (editControls) finish() else showMenu()
        })
    }

    private fun showMenu() {
        mixer.clear()
        EmulatorManager.setUserPaused(true)
        val items = arrayOf("Resume", "Save state", "Load state", "Restart game", "Exit")
        menu = AlertDialog.Builder(this).setTitle("Paused").setItems(items) { _, which ->
            when (which) {
                1 -> report("State saved", "Save failed") { NativeBridge.saveState(0) }
                2 -> report("State loaded", "No state to load") { NativeBridge.loadState(0) }
                3 -> guarded { NativeBridge.reset() }
                4 -> finish()
            }
            if (which != 4) guarded { EmulatorManager.setUserPaused(false) }
        }.setOnCancelListener { guarded { EmulatorManager.setUserPaused(false) } }.show()
    }

    private fun report(ok: String, failed: String, action: () -> Boolean) = guarded {
        Toast.makeText(this, if (action()) ok else failed, Toast.LENGTH_SHORT).show()
    }

    private fun guarded(action: () -> Unit) {
        try {
            action()
        } catch (e: IllegalStateException) {
            Toast.makeText(this, e.message, Toast.LENGTH_LONG).show()
            finish()
        }
    }

    override fun surfaceCreated(holder: SurfaceHolder) {}

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = guarded {
        EmulatorManager.onSurface(holder.surface, uri, settings)
        handler.removeCallbacks(ticker)
        if (settings.showFps) handler.post(ticker)
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        handler.removeCallbacks(ticker)
        EmulatorManager.onBackground()
    }

    override fun onPause() {
        super.onPause()
        mixer.clear()
        if (!editControls) EmulatorManager.onBackground()
    }

    override fun onResume() {
        super.onResume()
        if (!editControls) EmulatorManager.onForeground()
    }

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        menu?.dismiss()
        if (isFinishing && !editControls) EmulatorManager.shutdown()
        super.onDestroy()
    }

    override fun dispatchKeyEvent(event: KeyEvent) = controllers.onKey(event) || super.dispatchKeyEvent(event)
    override fun dispatchGenericMotionEvent(event: MotionEvent) = controllers.onMotion(event) || super.dispatchGenericMotionEvent(event)

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) {
            mixer.clear()
        } else if (android.os.Build.VERSION.SDK_INT >= 30) {
            window.insetsController?.hide(WindowInsets.Type.systemBars())
            window.insetsController?.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = 0x1706 // immersive sticky fullscreen
        }
    }

    companion object {
        const val EXTRA_URI = "uri"
        const val EXTRA_EDIT = "editControls"
    }
}
