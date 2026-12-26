package com.pluemo.app

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.SurfaceView
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.swordfish.libretrodroid.session.LibretroDroidSession
import com.swordfish.libretrodroid.session.InitialState
import com.swordfish.libretrodroid.session.SessionConfig
import com.swordfish.libretrodroid.session.SessionState
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.File

class EmbeddedPlayerActivity : ComponentActivity() {
    private var sessionCreated = false
    private var dpadX = 0f
    private var dpadY = 0f
    private lateinit var gamePath: String
    private lateinit var gameName: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            )
        gamePath = intent.getStringExtra(EXTRA_GAME_PATH) ?: return failAndClose("Missing game file path.")
        val corePath = intent.getStringExtra(EXTRA_CORE_PATH) ?: return failAndClose("Missing built-in emulator core.")
        gameName = intent.getStringExtra(EXTRA_GAME_NAME) ?: File(gamePath).name

        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        val surface = SurfaceView(this).apply { keepScreenOn = true; isFocusable = true; isFocusableInTouchMode = true }
        root.addView(surface, FrameLayout.LayoutParams(-1, -1))
        root.addView(buildTouchControls(), FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        setContentView(root)

        try {
            val core = File(corePath)
            val game = File(gamePath)
            check(core.isFile && core.length() > 4096L) { "Built-in emulator core is missing." }
            check(game.isFile && game.length() > 0L) { "Game file is missing or empty." }
            val refreshRate = windowManager.defaultDisplay.refreshRate.takeIf { it > 0f } ?: 60f
            val config = SessionConfig(
                coreFilePath = core.absolutePath,
                game = SessionConfig.GameSource.Path(game.absolutePath),
                systemDirectory = EmbeddedCoreInstaller.systemDirectory(this).absolutePath,
                savesDirectory = EmbeddedCoreInstaller.saveDirectory(this).absolutePath,
                glesVersion = SessionConfig.GlesVersion.GLES_3,
                refreshRate = refreshRate,
                preferLowLatencyAudio = true,
                rumbleEventsEnabled = true
            )
            LibretroDroidSession.create(config, initialSram = loadSram(), initialState = loadSaveState())
            sessionCreated = true
            LibretroDroidSession.attach(surface)
            lifecycleScope.launch {
                LibretroDroidSession.state.collect { state ->
                    if (state is SessionState.Failed) {
                        PluemoDebug.add("Embedded emulator failed: ${state.error.javaClass.simpleName}: ${state.error.message}")
                        Toast.makeText(this@EmbeddedPlayerActivity, "Emulator error: ${state.error.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        } catch (error: Exception) {
            PluemoDebug.add("Embedded player initialization failed: ${error.javaClass.simpleName}: ${error.message}")
            failAndClose(error.message ?: "Could not initialize built-in emulator.")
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
        middle.addView(control("◀") { setDpad(-1f, 0f) })
        middle.addView(control("●") { setDpad(0f, 0f) })
        middle.addView(control("▶") { setDpad(1f, 0f) })
        dpad.addView(control("▲") { setDpad(0f, -1f) })
        dpad.addView(middle)
        dpad.addView(control("▼") { setDpad(0f, 1f) })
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
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { setDpad(0f, 0f); true }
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
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> LibretroDroidSession.sendKeyEvent(KeyEvent.ACTION_DOWN, key)
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> LibretroDroidSession.sendKeyEvent(KeyEvent.ACTION_UP, key)
                }
                true
            }
        }

    private fun setDpad(x: Float, y: Float) {
        dpadX = x
        dpadY = y
        if (sessionCreated) LibretroDroidSession.sendMotionEvent(LibretroDroidSession.MOTION_SOURCE_DPAD, x, y)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val supported = setOf(
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B,
            KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y,
            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1,
            KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_SELECT
        )
        if (event.keyCode in supported) {
            LibretroDroidSession.sendKeyEvent(event.action, event.keyCode)
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if ((event.source and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK &&
            event.action == MotionEvent.ACTION_MOVE && sessionCreated) {
            LibretroDroidSession.sendMotionEvent(
                LibretroDroidSession.MOTION_SOURCE_DPAD,
                event.getAxisValue(MotionEvent.AXIS_HAT_X), event.getAxisValue(MotionEvent.AXIS_HAT_Y)
            )
            LibretroDroidSession.sendMotionEvent(
                LibretroDroidSession.MOTION_SOURCE_ANALOG_LEFT,
                event.getAxisValue(MotionEvent.AXIS_X), event.getAxisValue(MotionEvent.AXIS_Y)
            )
            LibretroDroidSession.sendMotionEvent(
                LibretroDroidSession.MOTION_SOURCE_ANALOG_RIGHT,
                event.getAxisValue(MotionEvent.AXIS_Z), event.getAxisValue(MotionEvent.AXIS_RZ)
            )
            return true
        }
        return super.onGenericMotionEvent(event)
    }

    private fun loadSaveState(): InitialState? {
        val file = File(EmbeddedCoreInstaller.saveDirectory(this), "${File(gamePath).name}.state")
        val data = file.takeIf { it.isFile && it.length() in 1..(64L * 1024L * 1024L) }?.readBytes() ?: return null
        PluemoDebug.add("Restoring saved state: $gameName (${data.size} bytes)")
        return InitialState(data)
    }

    private fun loadSram(): ByteArray? {
        val file = File(EmbeddedCoreInstaller.saveDirectory(this), "${File(gamePath).name}.srm")
        return file.takeIf { it.isFile && it.length() in 1..(16L * 1024L * 1024L) }?.readBytes()
    }

    private suspend fun persistSaveData() {
        try {
            val sram = LibretroDroidSession.serializeSRAM()
            val state = LibretroDroidSession.serializeState()
            withContext(Dispatchers.IO) {
                val directory = EmbeddedCoreInstaller.saveDirectory(this@EmbeddedPlayerActivity)
                if (sram.isNotEmpty()) File(directory, "${File(gamePath).name}.srm").writeBytes(sram)
                if (state.isNotEmpty() && state.size <= 64 * 1024 * 1024) {
                    File(directory, "${File(gamePath).name}.state").writeBytes(state)
                }
            }
            PluemoDebug.add("Saved game data: $gameName / SRAM=${sram.size} bytes / state=${state.size} bytes")
        } catch (error: Exception) {
            PluemoDebug.add("Save-data persistence failed for $gameName: ${error.message}")
        }
    }

    override fun onPause() {
        if (sessionCreated) runBlocking { persistSaveData() }
        super.onPause()
    }

    override fun onStart() {
        super.onStart()
        if (sessionCreated) LibretroDroidSession.start()
    }

    override fun onStop() {
        if (sessionCreated) LibretroDroidSession.stop()
        super.onStop()
    }

    override fun onDestroy() {
        if (sessionCreated) {
            try {
                LibretroDroidSession.stop()
                LibretroDroidSession.detach()
                LibretroDroidSession.destroy()
            } catch (error: Exception) {
                PluemoDebug.add("Player shutdown warning: ${error.message}")
            }
            sessionCreated = false
        }
        super.onDestroy()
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
