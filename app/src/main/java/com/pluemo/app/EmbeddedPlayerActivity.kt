package com.pluemo.app

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.GLRetroViewData
import com.swordfish.libretrodroid.ShaderConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.io.File

class EmbeddedPlayerActivity : ComponentActivity() {
    private lateinit var retroView: GLRetroView
    private lateinit var gamePath: String
    private lateinit var gameName: String
    private var saveRequested = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            )

        gamePath = intent.getStringExtra(EXTRA_GAME_PATH) ?: return failAndClose("Missing game file path.")
        val corePath = intent.getStringExtra(EXTRA_CORE_PATH) ?: return failAndClose("Missing built-in emulator core.")
        gameName = intent.getStringExtra(EXTRA_GAME_NAME) ?: File(gamePath).name

        try {
            val core = File(corePath)
            val game = File(gamePath)
            check(core.isFile && core.length() > 4096L) { "Built-in emulator core is missing." }
            check(game.isFile && game.length() > 0L) { "Game file is missing or empty." }

            val data = GLRetroViewData(this).apply {
                coreFilePath = core.absolutePath
                gameFilePath = game.absolutePath
                systemDirectory = EmbeddedCoreInstaller.systemDirectory(this@EmbeddedPlayerActivity).absolutePath
                savesDirectory = EmbeddedCoreInstaller.saveDirectory(this@EmbeddedPlayerActivity).absolutePath
                saveRAMState = loadSram()
                shader = ShaderConfig.Sharp
                preferLowLatencyAudio = true
                rumbleEventsEnabled = true
            }
            retroView = GLRetroView(this, data)
            retroView.isFocusable = true
            retroView.isFocusableInTouchMode = true

            val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
            root.addView(retroView, FrameLayout.LayoutParams(-1, -1))
            root.addView(buildTouchControls(), FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
            setContentView(root)

            // LibretroDroid owns native create/resume/pause/destroy through the Activity lifecycle.
            lifecycle.addObserver(retroView)
            observePlayerEvents()
        } catch (error: Exception) {
            PluemoDebug.add("Embedded player initialization failed: ${error.javaClass.simpleName}: ${error.message}")
            failAndClose(error.message ?: "Could not initialize built-in emulator.")
        }
    }

    private fun observePlayerEvents() {
        lifecycleScope.launch {
            retroView.getGLRetroErrors().collect { code ->
                val message = when (code) {
                    GLRetroView.ERROR_LOAD_LIBRARY -> "Could not load the emulator core."
                    GLRetroView.ERROR_LOAD_GAME -> "The game file could not be loaded by this core."
                    GLRetroView.ERROR_GL_NOT_COMPATIBLE -> "This device's graphics driver is not compatible."
                    GLRetroView.ERROR_SERIALIZATION -> "The emulator could not restore or save game data."
                    else -> "The emulator reported error $code."
                }
                PluemoDebug.add("Embedded emulator error: $message")
                Toast.makeText(this@EmbeddedPlayerActivity, message, Toast.LENGTH_LONG).show()
            }
        }
        lifecycleScope.launch {
            retroView.getGLRetroEvents().collect { event ->
                if (event == GLRetroView.GLRetroEvents.SurfaceCreated && !saveRequested) {
                    saveRequested = true
                    val state = loadSaveState()
                    if (state != null) {
                        launch(Dispatchers.IO) {
                            try {
                                retroView.unserializeState(state)
                                PluemoDebug.add("Restored saved state: $gameName (${state.size} bytes)")
                            } catch (error: Exception) {
                                PluemoDebug.add("Save-state restore failed for $gameName: ${error.message}")
                            }
                        }
                    }
                }
            }
        }
    }

    private fun buildTouchControls(): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(14, 8, 14, 12)
            setBackgroundColor(0x99070B12.toInt())
        }
        val dpad = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        val middle = LinearLayout(this).apply { gravity = Gravity.CENTER }
        middle.addView(control("◀") { sendDpad(-1f, 0f) })
        middle.addView(control("●") { sendDpad(0f, 0f) })
        middle.addView(control("▶") { sendDpad(1f, 0f) })
        dpad.addView(control("▲") { sendDpad(0f, -1f) })
        dpad.addView(middle)
        dpad.addView(control("▼") { sendDpad(0f, 1f) })
        bar.addView(dpad, LinearLayout.LayoutParams(0, -2, 1f))
        val actions = LinearLayout(this).apply { gravity = Gravity.CENTER; orientation = LinearLayout.HORIZONTAL }
        actions.addView(keyControl("B", KeyEvent.KEYCODE_BUTTON_B))
        actions.addView(keyControl("A", KeyEvent.KEYCODE_BUTTON_A))
        bar.addView(actions, LinearLayout.LayoutParams(0, -2, 1f))
        bar.addView(control("Ⅱ") { finish() })
        return bar
    }

    private fun control(label: String, down: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            textSize = 19f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setBackgroundColor(0xAA263449.toInt())
            setPadding(12, 7, 12, 7)
            setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> { down(); true }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { sendDpad(0f, 0f); true }
                    else -> true
                }
            }
        }

    private fun keyControl(label: String, key: Int): TextView =
        TextView(this).apply {
            text = label
            textSize = 22f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setBackgroundColor(0xAA263449.toInt())
            setPadding(18, 12, 18, 12)
            setOnTouchListener { _, event ->
                if (event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_UP) {
                    retroView.sendKeyEvent(event.action, key)
                } else if (event.actionMasked == MotionEvent.ACTION_CANCEL) {
                    retroView.sendKeyEvent(KeyEvent.ACTION_UP, key)
                }
                true
            }
        }

    private fun sendDpad(x: Float, y: Float) {
        if (::retroView.isInitialized) retroView.sendMotionEvent(GLRetroView.MOTION_SOURCE_DPAD, x, y)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (::retroView.isInitialized) {
            val supported = setOf(
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B,
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y,
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1,
                KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_BUTTON_R2,
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_SELECT
            )
            if (event.keyCode in supported) {
                val key = when (event.keyCode) {
                    KeyEvent.KEYCODE_BUTTON_A -> KeyEvent.KEYCODE_BUTTON_B
                    KeyEvent.KEYCODE_BUTTON_B -> KeyEvent.KEYCODE_BUTTON_A
                    KeyEvent.KEYCODE_BUTTON_X -> KeyEvent.KEYCODE_BUTTON_Y
                    KeyEvent.KEYCODE_BUTTON_Y -> KeyEvent.KEYCODE_BUTTON_X
                    else -> event.keyCode
                }
                retroView.sendKeyEvent(event.action, key)
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (::retroView.isInitialized &&
            (event.source and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK &&
            event.action == MotionEvent.ACTION_MOVE) {
            retroView.sendMotionEvent(
                GLRetroView.MOTION_SOURCE_DPAD,
                event.getAxisValue(MotionEvent.AXIS_HAT_X), event.getAxisValue(MotionEvent.AXIS_HAT_Y)
            )
            retroView.sendMotionEvent(
                GLRetroView.MOTION_SOURCE_ANALOG_LEFT,
                event.getAxisValue(MotionEvent.AXIS_X), event.getAxisValue(MotionEvent.AXIS_Y)
            )
            retroView.sendMotionEvent(
                GLRetroView.MOTION_SOURCE_ANALOG_RIGHT,
                event.getAxisValue(MotionEvent.AXIS_Z), event.getAxisValue(MotionEvent.AXIS_RZ)
            )
            return true
        }
        return super.dispatchGenericMotionEvent(event)
    }

    private fun loadSaveState(): ByteArray? {
        val file = File(EmbeddedCoreInstaller.saveDirectory(this), "${File(gamePath).name}.state")
        return file.takeIf { it.isFile && it.length() in 1..(64L * 1024L * 1024L) }?.readBytes()
    }

    private fun loadSram(): ByteArray? {
        val file = File(EmbeddedCoreInstaller.saveDirectory(this), "${File(gamePath).name}.srm")
        return file.takeIf { it.isFile && it.length() in 1..(16L * 1024L * 1024L) }?.readBytes()
    }

    private fun persistSaveData() {
        if (!::retroView.isInitialized) return
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val sram = retroView.serializeSRAM()
                val state = retroView.serializeState()
                val directory = EmbeddedCoreInstaller.saveDirectory(this@EmbeddedPlayerActivity)
                if (sram.isNotEmpty()) File(directory, "${File(gamePath).name}.srm").writeBytes(sram)
                if (state.isNotEmpty() && state.size <= 64 * 1024 * 1024) {
                    File(directory, "${File(gamePath).name}.state").writeBytes(state)
                }
                PluemoDebug.add("Saved game data: $gameName / SRAM=${sram.size} bytes / state=${state.size} bytes")
            } catch (error: Exception) {
                PluemoDebug.add("Save-data persistence failed for $gameName: ${error.message}")
            }
        }
    }

    override fun onPause() {
        persistSaveData()
        super.onPause()
    }

    private fun failAndClose(message: String) {
        PluemoDebug.add("Player launch error: $message")
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        finish()
    }

    companion object {
        const val EXTRA_GAME_PATH = "com.pluemo.app.extra.GAME_PATH"
        const val EXTRA_CORE_PATH = "com.pluemo.app.extra.CORE_PATH"
        const val EXTRA_GAME_NAME = "com.pluemo.app.extra.GAME_NAME"
    }
}
