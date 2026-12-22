package com.magicmouse.bt

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors
import kotlin.math.hypot

@SuppressLint("ClickableViewAccessibility", "MissingPermission")
class MainActivity : AppCompatActivity() {

    private var bluetoothAdapter: BluetoothAdapter? = null
    private var hidDevice: BluetoothHidDevice? = null
    private var hostDevice: BluetoothDevice? = null
    private var appRegistered = false

    private var mouseButtons: Int = 0
    private val activeKeys = linkedSetOf<Int>()
    private var modifierMask: Int = 0
    private var sensitivity: Float = 1.5f

    private var fracX = 0f
    private var fracY = 0f
    private var scrollAcc = 0f

    private lateinit var tvStatus: TextView
    private lateinit var panelPad: FrameLayout
    private lateinit var panelGame: LinearLayout
    private lateinit var clickBar: LinearLayout
    private lateinit var tabPad: Button
    private lateinit var tabGame: Button
    private lateinit var hotbarRow: LinearLayout
    private lateinit var extraRow: LinearLayout
    private lateinit var btnJump: Button

    private val btExecutor = Executors.newSingleThreadExecutor()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            initHidProfile()
        } else {
            Toast.makeText(this, "لازم توافق على صلاحية البلوتوث", Toast.LENGTH_LONG).show()
        }
    }

    private data class KeyAction(val label: String, val key: String, val toggle: Boolean = false)
    private data class GamePreset(
        val jumpLabel: String,
        val hotbar: List<KeyAction>,
        val extra: List<KeyAction>
    )

    private val presets = mapOf(
        "fps" to GamePreset(
            jumpLabel = "قفز (Space)",
            hotbar = listOf(
                KeyAction("1", "1"), KeyAction("2", "2"), KeyAction("3", "3"),
                KeyAction("R تعمير", "r"), KeyAction("Tab", "tab")
            ),
            extra = listOf(
                KeyAction("جري (Ctrl)", "ctrl", true),
                KeyAction("انحناء", "shift", true),
                KeyAction("تفاعل (E)", "e"),
                KeyAction("Esc", "esc")
            )
        ),
        "minecraft" to GamePreset(
            jumpLabel = "قفز (Space)",
            hotbar = listOf(
                KeyAction("1", "1"), KeyAction("2", "2"), KeyAction("3", "3"),
                KeyAction("4", "4"), KeyAction("5", "5")
            ),
            extra = listOf(
                KeyAction("جري (Ctrl)", "ctrl", true),
                KeyAction("زحف (Shift)", "shift", true),
                KeyAction("شنطة (E)", "e"),
                KeyAction("رمي (Q)", "q")
            )
        ),
        "gta" to GamePreset(
            jumpLabel = "فرامل يد (Space)",
            hotbar = listOf(
                KeyAction("F ركوب", "f"), KeyAction("R", "r"), KeyAction("C كاميرا", "c"),
                KeyAction("Tab", "tab"), KeyAction("Esc", "esc")
            ),
            extra = listOf(
                KeyAction("جري (Shift)", "shift", true),
                KeyAction("منظور (V)", "v"),
                KeyAction("تفاعل (E)", "e"),
                KeyAction("خريطة (M)", "m")
            )
        ),
        "indie" to GamePreset(
            jumpLabel = "قفز (Space)",
            hotbar = listOf(
                KeyAction("Z", "z"), KeyAction("X", "x"), KeyAction("C", "c"),
                KeyAction("Enter", "enter"), KeyAction("Esc", "esc")
            ),
            extra = listOf(
                KeyAction("Shift", "shift", true),
                KeyAction("Ctrl", "ctrl", true),
                KeyAction("Tab", "tab"),
                KeyAction("R", "r")
            )
        )
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val btManager = getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
        bluetoothAdapter = btManager.adapter

        tvStatus = findViewById(R.id.tvStatus)
        panelPad = findViewById(R.id.panelPad)
        panelGame = findViewById(R.id.panelGame)
        clickBar = findViewById(R.id.clickBar)
        tabPad = findViewById(R.id.tabPad)
        tabGame = findViewById(R.id.tabGame)
        hotbarRow = findViewById(R.id.hotbarRow)
        extraRow = findViewById(R.id.extraRow)
        btnJump = findViewById(R.id.btnJump)

        setupUi()
        ensurePermissionsAndInit()
    }

    private fun setupUi() {
        findViewById<Button>(R.id.btnConnect).setOnClickListener {
            if (!hasBtPermissions()) {
                ensurePermissionsAndInit()
                return@setOnClickListener
            }
            showDevicePicker()
        }

        findViewById<Button>(R.id.btnDiscoverable).setOnClickListener {
            if (!hasBtPermissions()) {
                ensurePermissionsAndInit()
                return@setOnClickListener
            }
            val intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
                putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 180)
            }
            startActivity(intent)
        }

        // Tabs
        tabPad.setOnClickListener { switchTab(false) }
        tabGame.setOnClickListener { switchTab(true) }

        // Sensitivity
        val tvSens = findViewById<TextView>(R.id.tvSens)
        findViewById<SeekBar>(R.id.seekSens).setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                sensitivity = 0.5f + (progress / 10f)
                tvSens.text = String.format("%.1fx", sensitivity)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        // Trackpad & bottom mouse buttons
        setupTrackpad(panelPad)
        bindMouseButton(findViewById(R.id.btnLeftClick), 0x01)
        bindMouseButton(findViewById(R.id.btnRightClick), 0x02)
        bindMouseButton(findViewById(R.id.btnMidClick), 0x04)

        // Game mode controls
        setupCameraLook(findViewById(R.id.gameLookPad))
        bindHoldKey(findViewById(R.id.btnW), "w")
        bindHoldKey(findViewById(R.id.btnA), "a")
        bindHoldKey(findViewById(R.id.btnS), "s")
        bindHoldKey(findViewById(R.id.btnD), "d")
        bindHoldKey(btnJump, "space")
        bindMouseButton(findViewById(R.id.btnGameLeft), 0x01)
        bindMouseButton(findViewById(R.id.btnGameRight), 0x02)

        // Game presets
        val presetButtons = mapOf(
            "fps" to findViewById<Button>(R.id.presetFps),
            "minecraft" to findViewById<Button>(R.id.presetMc),
            "gta" to findViewById<Button>(R.id.presetGta),
            "indie" to findViewById<Button>(R.id.presetIndie)
        )
        presetButtons.forEach { (name, btn) ->
            btn.setOnClickListener {
                presetButtons.forEach { (k, b) ->
                    val active = k == name
                    b.backgroundTintList = ColorStateList.valueOf(
                        Color.parseColor(if (active) "#166534" else "#1C2844")
                    )
                    b.setTextColor(Color.parseColor(if (active) "#FFFFFF" else "#CBD5E1"))
                }
                applyPreset(name)
                btn.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            }
        }
        applyPreset("fps")
    }

    private fun switchTab(game: Boolean) {
        panelPad.visibility = if (game) View.GONE else View.VISIBLE
        clickBar.visibility = if (game) View.GONE else View.VISIBLE
        panelGame.visibility = if (game) View.VISIBLE else View.GONE
        tabPad.backgroundTintList = ColorStateList.valueOf(Color.parseColor(if (game) "#1C2844" else "#2563EB"))
        tabGame.backgroundTintList = ColorStateList.valueOf(Color.parseColor(if (game) "#16A34A" else "#1C2844"))
    }

    private fun applyPreset(name: String) {
        val preset = presets[name] ?: presets["fps"]!!
        btnJump.text = preset.jumpLabel

        hotbarRow.removeAllViews()
        for (action in preset.hotbar) {
            val b = Button(this).apply {
                text = action.label
                textSize = 11f
                setTextColor(Color.WHITE)
                backgroundTintList = ColorStateList.valueOf(Color.parseColor("#18243E"))
                layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f).apply {
                    marginEnd = dp(4)
                }
                setPadding(0, 0, 0, 0)
                setOnClickListener {
                    tapKey(action.key)
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                }
            }
            hotbarRow.addView(b)
        }

        extraRow.removeAllViews()
        for (action in preset.extra) {
            var toggled = false
            val b = Button(this).apply {
                text = action.label
                textSize = 10f
                setTextColor(Color.WHITE)
                backgroundTintList = ColorStateList.valueOf(Color.parseColor("#1C2844"))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                    marginEnd = dp(4)
                }
                setPadding(0, 0, 0, 0)
                setOnClickListener {
                    if (action.toggle) {
                        toggled = !toggled
                        setKeyState(action.key, toggled)
                        backgroundTintList = ColorStateList.valueOf(
                            Color.parseColor(if (toggled) "#B45309" else "#1C2844")
                        )
                    } else {
                        tapKey(action.key)
                    }
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                }
            }
            extraRow.addView(b)
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun setupTrackpad(view: View) {
        var lastX = 0f
        var lastY = 0f
        var startX = 0f
        var startY = 0f
        var downTime = 0L
        var maxPointers = 0
        var moved = false
        var scrollLastY = 0f

        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastX = event.x
                    lastY = event.y
                    startX = event.x
                    startY = event.y
                    downTime = System.currentTimeMillis()
                    maxPointers = 1
                    moved = false
                }
                MotionEvent.ACTION_POINTER_DOWN -> {
                    maxPointers = maxOf(maxPointers, event.pointerCount)
                    if (event.pointerCount == 2) {
                        scrollLastY = (event.getY(0) + event.getY(1)) / 2f
                    }
                }
                MotionEvent.ACTION_MOVE -> {
                    if (event.pointerCount == 1 && maxPointers == 1) {
                        val dx = (event.x - lastX) * sensitivity
                        val dy = (event.y - lastY) * sensitivity
                        lastX = event.x
                        lastY = event.y
                        if (hypot(event.x - startX, event.y - startY) > 12f) moved = true
                        sendMouseDelta(dx, dy)
                    } else if (event.pointerCount == 2) {
                        val avgY = (event.getY(0) + event.getY(1)) / 2f
                        val dy = avgY - scrollLastY
                        scrollLastY = avgY
                        moved = true
                        scrollAcc += dy * 0.12f
                        val wheel = scrollAcc.toInt().coerceIn(-127, 127)
                        if (wheel != 0) {
                            scrollAcc -= wheel
                            sendMouseReport(0, 0, wheel)
                        }
                    }
                }
                MotionEvent.ACTION_UP -> {
                    val elapsed = System.currentTimeMillis() - downTime
                    if (!moved && elapsed < 240) {
                        if (maxPointers == 1) clickMouse(0x01)
                        else if (maxPointers == 2) clickMouse(0x02)
                    }
                    maxPointers = 0
                }
            }
            true
        }
    }

    private fun setupCameraLook(view: View) {
        var activeId = MotionEvent.INVALID_POINTER_ID
        var lastX = 0f
        var lastY = 0f

        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                    val idx = event.actionIndex
                    activeId = event.getPointerId(idx)
                    lastX = event.getX(idx)
                    lastY = event.getY(idx)
                }
                MotionEvent.ACTION_MOVE -> {
                    val idx = event.findPointerIndex(activeId)
                    if (idx != -1) {
                        val x = event.getX(idx)
                        val y = event.getY(idx)
                        val dx = (x - lastX) * sensitivity * 1.4f
                        val dy = (y - lastY) * sensitivity * 1.4f
                        lastX = x
                        lastY = y
                        sendMouseDelta(dx, dy)
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    activeId = MotionEvent.INVALID_POINTER_ID
                }
                MotionEvent.ACTION_POINTER_UP -> {
                    val idx = event.actionIndex
                    if (event.getPointerId(idx) == activeId) {
                        activeId = MotionEvent.INVALID_POINTER_ID
                    }
                }
            }
            true
        }
    }

    private fun bindMouseButton(btn: Button, mask: Int) {
        btn.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    mouseButtons = mouseButtons or mask
                    sendMouseReport(0, 0, 0)
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    mouseButtons = mouseButtons and mask.inv()
                    sendMouseReport(0, 0, 0)
                }
            }
            false
        }
    }

    private fun bindHoldKey(btn: Button, key: String) {
        btn.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    setKeyState(key, true)
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    setKeyState(key, false)
                }
            }
            false
        }
    }

    private fun sendMouseDelta(dx: Float, dy: Float) {
        fracX += dx
        fracY += dy
        var ix = fracX.toInt()
        var iy = fracY.toInt()
        if (ix == 0 && iy == 0) return
        fracX -= ix
        fracY -= iy
        while (ix != 0 || iy != 0) {
            val stepX = ix.coerceIn(-127, 127)
            val stepY = iy.coerceIn(-127, 127)
            sendMouseReport(stepX, stepY, 0)
            ix -= stepX
            iy -= stepY
        }
    }

    private fun clickMouse(mask: Int) {
        mouseButtons = mouseButtons or mask
        sendMouseReport(0, 0, 0)
        mouseButtons = mouseButtons and mask.inv()
        sendMouseReport(0, 0, 0)
    }

    private fun sendMouseReport(dx: Int, dy: Int, wheel: Int) {
        val hid = hidDevice ?: return
        val host = hostDevice ?: return
        val report = byteArrayOf(
            mouseButtons.toByte(),
            dx.coerceIn(-127, 127).toByte(),
            dy.coerceIn(-127, 127).toByte(),
            wheel.coerceIn(-127, 127).toByte()
        )
        hid.sendReport(host, HidDescriptor.REPORT_ID_MOUSE, report)
    }

    private fun setKeyState(keyName: String, down: Boolean) {
        val k = keyName.lowercase()
        val mod = HidDescriptor.MODIFIERS[k]
        if (mod != null) {
            modifierMask = if (down) modifierMask or mod else modifierMask and mod.inv()
            sendKeyboardReport()
            return
        }
        val code = HidDescriptor.KEY_CODES[k] ?: return
        if (down) {
            if (activeKeys.size < 6) activeKeys.add(code)
        } else {
            activeKeys.remove(code)
        }
        sendKeyboardReport()
    }

    private fun tapKey(keyName: String) {
        setKeyState(keyName, true)
        setKeyState(keyName, false)
    }

    private fun sendKeyboardReport() {
        val hid = hidDevice ?: return
        val host = hostDevice ?: return
        val report = ByteArray(8)
        report[0] = modifierMask.toByte()
        report[1] = 0
        var i = 2
        for (code in activeKeys) {
            if (i >= 8) break
            report[i++] = code.toByte()
        }
        hid.sendReport(host, HidDescriptor.REPORT_ID_KEYBOARD, report)
    }

    private fun hasBtPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_ADVERTISE) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun ensurePermissionsAndInit() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !hasBtPermissions()) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_ADVERTISE
                )
            )
        } else {
            initHidProfile()
        }
    }

    private fun initHidProfile() {
        val adapter = bluetoothAdapter ?: run {
            updateStatus("لا يوجد بلوتوث", "#EF4444")
            return
        }
        if (!adapter.isEnabled) {
            Toast.makeText(this, "شغّل البلوتوث في الموبايل الأول", Toast.LENGTH_LONG).show()
            updateStatus("البلوتوث مقفول", "#EF4444")
            return
        }
        if (hidDevice != null) {
            registerHidApp()
            return
        }
        adapter.getProfileProxy(this, object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                if (profile == BluetoothProfile.HID_DEVICE) {
                    hidDevice = proxy as BluetoothHidDevice
                    registerHidApp()
                }
            }
            override fun onServiceDisconnected(profile: Int) {
                if (profile == BluetoothProfile.HID_DEVICE) {
                    hidDevice = null
                    appRegistered = false
                    updateStatus("تم فصل الخدمة", "#EF4444")
                }
            }
        }, BluetoothProfile.HID_DEVICE)
    }

    private fun registerHidApp() {
        val hid = hidDevice ?: return
        if (appRegistered) return

        val sdp = BluetoothHidDeviceAppSdpSettings(
            "Magic Mouse BT",
            "Wireless Mouse & Gamepad",
            "MagicMouse",
            BluetoothHidDevice.SUBCLASS1_COMBO,
            HidDescriptor.DESCRIPTOR
        )

        hid.registerApp(sdp, null, null, btExecutor, object : BluetoothHidDevice.Callback() {
            override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
                appRegistered = registered
                runOnUiThread {
                    if (registered) {
                        updateStatus("جاهز للاتصال", "#38BDF8")
                    } else {
                        updateStatus("غير مسجل", "#F59E0B")
                    }
                }
            }

            override fun onConnectionStateChanged(device: BluetoothDevice, state: Int) {
                runOnUiThread {
                    when (state) {
                        BluetoothProfile.STATE_CONNECTED -> {
                            hostDevice = device
                            updateStatus("متصل: ${device.name ?: "PC"}", "#22C55E")
                        }
                        BluetoothProfile.STATE_CONNECTING -> {
                            updateStatus("جاري الاتصال...", "#F59E0B")
                        }
                        BluetoothProfile.STATE_DISCONNECTED -> {
                            if (hostDevice?.address == device.address) hostDevice = null
                            updateStatus("غير متصل", "#EF4444")
                        }
                    }
                }
            }
        })
    }

    private fun showDevicePicker() {
        val bonded = bluetoothAdapter?.bondedDevices?.toList().orEmpty()
        if (bonded.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle("مفيش أجهزة مقترنة")
                .setMessage("دوس 'إظهار للبحث' وابحث عن الموبايل من إعدادات البلوتوث في ويندوز واعمل Pair الأول.")
                .setPositiveButton("تمام", null)
                .show()
            return
        }
        val names = bonded.map { "${it.name ?: "Unknown"}\n${it.address}" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("اختار الكمبيوتر")
            .setItems(names) { _, which ->
                val target = bonded[which]
                hostDevice = target
                hidDevice?.connect(target)
                updateStatus("جاري الاتصال...", "#F59E0B")
            }
            .show()
    }

    private fun updateStatus(text: String, colorHex: String) {
        tvStatus.text = text
        tvStatus.setTextColor(Color.parseColor(colorHex))
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            hidDevice?.unregisterApp()
            bluetoothAdapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, hidDevice)
        } catch (_: Exception) {}
        btExecutor.shutdown()
    }
}
