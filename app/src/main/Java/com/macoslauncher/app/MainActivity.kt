package com.macoslauncher.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import rikka.shizuku.Shizuku
import java.io.File
import java.io.FileOutputStream

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: SharedPreferences

    // Views utama
    private lateinit var rootDesktop: FrameLayout
    private lateinit var bgImageWallpaper: ImageView
    private lateinit var bgVideoWallpaper: VideoView
    private lateinit var topMenuBar: LinearLayout
    private lateinit var topProfileAvatar: ImageView
    private lateinit var topProfileName: TextView
    private lateinit var btnTopMultitask: TextView
    private lateinit var btnTopNotchpad: TextView
    private lateinit var txtBatteryStatus: TextView
    private lateinit var macDock: LinearLayout

    // Floating window
    private lateinit var macWindow: LinearLayout
    private lateinit var windowTitleBar: LinearLayout
    private lateinit var windowTitleText: TextView
    private lateinit var btnWinClose: View
    private lateinit var btnWinMinimize: View
    private lateinit var btnWinMaximize: View
    private lateinit var btnWinResizeHandle: View
    private lateinit var desktopAppGrid: RecyclerView
    private lateinit var contentNotepad: LinearLayout
    private lateinit var edtNotepad: EditText
    private lateinit var btnSaveNote: Button
    private lateinit var contentTaskManager: LinearLayout
    private lateinit var txtRamInfo: TextView
    private lateinit var txtProcessList: TextView
    private lateinit var btnRefreshTask: Button
    private lateinit var contentSettings: ScrollView
    private lateinit var settingsProfileAvatar: ImageView
    private lateinit var edtProfileName: EditText
    private lateinit var btnPickAvatar: Button
    private lateinit var btnSaveProfile: Button
    private lateinit var btnScaleDown: Button
    private lateinit var btnScaleUp: Button
    private lateinit var txtUiScale: TextView
    private lateinit var btnCycleTheme: Button
    private lateinit var btnResetDefaultWallpaper: Button
    private lateinit var btnPickImageWallpaper: Button
    private lateinit var btnPickVideoWallpaper: Button
    private lateinit var btnToggleVideoSound: Button
    private lateinit var btnRequestShizuku: Button
    private lateinit var btnOpenOverlayPerm: Button
    private lateinit var btnOpenDevOptions: Button

    // Notchpad & virtual cursor
    private lateinit var notchpadSurface: LinearLayout
    private lateinit var virtualCursor: ImageView

    // Overlay Setup awal (Perizinan + Profil)
    private var setupOverlayView: FrameLayout? = null
    private var setupAvatarPreview: ImageView? = null
    private var setupNameInput: EditText? = null
    private var setupPermStatusText: TextView? = null
    private var isPickingSetupAvatar = false

    // State aplikasi
    private var uiScale = 1.0f
    private var themeIndex = 0
    private val themeNames = listOf("Dark", "Midnight", "Graphite")
    private var videoSoundOn = true
    private var notchpadEnabled = false
    private var isMaximized = false
    private var savedWidth = 0
    private var savedHeight = 0
    private var savedX = 0f
    private var savedY = 0f

    private var cursorX = 400f
    private var cursorY = 250f
    private var lastPadX = 0f
    private var lastPadY = 0f
    private var padDownX = 0f
    private var padDownY = 0f
    private var padMoved = false

    private val uiHandler = Handler(Looper.getMainLooper())
    private var isActivityDestroyed = false

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            try {
                val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
                if (level >= 0 && scale > 0) {
                    val pct = (level * 100) / scale
                    txtBatteryStatus.text = "$pct%"
                }
            } catch (_: Throwable) {
            }
        }
    }

    private val shizukuPermissionListener =
        Shizuku.OnRequestPermissionResultListener { _, grantResult ->
            try {
                if (!isActivityDestroyed) {
                    updateShizukuStatusLabel()
                    val msg = if (grantResult == PackageManager.PERMISSION_GRANTED) {
                        "Izin Shizuku aktif! Aplikasi Android bisa buka mode floating."
                    } else {
                        "Izin Shizuku ditolak."
                    }
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                }
            } catch (_: Throwable) {
            }
        }

    private val pickAvatarLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            if (uri != null) {
                val savedFile = copyUriToInternalFile(uri, "profile_avatar.jpg")
                if (savedFile != null) {
                    prefs.edit().putString("profile_avatar_path", savedFile.absolutePath).apply()
                    refreshProfileUI()
                    Toast.makeText(this, "Foto profil disimpan", Toast.LENGTH_SHORT).show()
                }
            }
            isPickingSetupAvatar = false
        }

    private val pickImageWallpaperLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            if (uri != null) {
                val savedFile = copyUriToInternalFile(uri, "custom_wallpaper.jpg")
                if (savedFile != null) {
                    prefs.edit()
                        .putString("wallpaper_type", "image")
                        .putString("wallpaper_path", savedFile.absolutePath)
                        .apply()
                    applyWallpaper()
                }
            }
        }

    private val pickVideoWallpaperLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            if (uri != null) {
                val savedFile = copyUriToInternalFile(uri, "live_wallpaper.mp4")
                if (savedFile != null) {
                    prefs.edit()
                        .putString("wallpaper_type", "video")
                        .putString("wallpaper_path", savedFile.absolutePath)
                        .apply()
                    applyWallpaper()
                }
            }
        }

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        setContentView(R.layout.activity_main)

        prefs = getSharedPreferences("macos_launcher_prefs", Context.MODE_PRIVATE)
        bindViews()

        try {
            Shizuku.addRequestPermissionResultListener(shizukuPermissionListener)
        } catch (_: Throwable) {
        }

        setupWindowControls()
        setupDockAndTopBar()
        setupSettingsControls()
        setupNotchpadAndCursor()

        loadSavedState()
        applyWallpaper()
        refreshProfileUI()
        updateShizukuStatusLabel()

        // Cek apakah setup awal (perizinan + profil) sudah selesai
        val setupCompleted = prefs.getBoolean("setup_completed", false)
        if (!setupCompleted) {
            showInitialSetupScreen()
        } else {
            loadInstalledAppsIntoGrid()
        }
    }

    override fun onStart() {
        super.onStart()
        try {
            registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        } catch (_: Throwable) {
        }
    }

    override fun onStop() {
        super.onStop()
        try {
            unregisterReceiver(batteryReceiver)
        } catch (_: Throwable) {
        }
    }

    override fun onResume() {
        super.onResume()
        try {
            if (prefs.getString("wallpaper_type", "default") == "video") {
                if (!bgVideoWallpaper.isPlaying) {
                    bgVideoWallpaper.start()
                }
            }
            updateShizukuStatusLabel()
            refreshSetupPermissionStatus()
        } catch (_: Throwable) {
        }
    }

    override fun onDestroy() {
        isActivityDestroyed = true
        uiHandler.removeCallbacksAndMessages(null)
        try {
            Shizuku.removeRequestPermissionResultListener(shizukuPermissionListener)
        } catch (_: Throwable) {
        }
        try {
            bgVideoWallpaper.stopPlayback()
        } catch (_: Throwable) {
        }
        super.onDestroy()
    }

    // =========================================================
    // 0. SETUP AWAL: PERIZINAN & BUAT PROFIL SEBELUM MASUK DESKTOP
    // =========================================================
    private fun showInitialSetupScreen() {
        if (setupOverlayView != null) return

        val overlay = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#E60B0F17"))
            isClickable = true
            isFocusable = true
        }

        val card = LinearLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                dp(520),
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(18))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#FF1C222D"))
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.parseColor("#44FFFFFF"))
            }
        }

        val title = TextView(this).apply {
            text = "Setup Awal macOS Launcher"
            setTextColor(Color.WHITE)
            textSize = 16f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

        val subtitle = TextView(this).apply {
            text = "Atur perizinan penting dan buat profil pengguna terlebih dahulu sebelum masuk ke desktop."
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 11.5f
            setPadding(0, dp(4), 0, dp(12))
        }

        // Bagian Profil
        val profileRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(10))
        }

        val avatarView = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
            scaleType = ImageView.ScaleType.CENTER_CROP
            setImageResource(R.drawable.ic_default_profile)
        }
        setupAvatarPreview = avatarView

        val nameInput = EditText(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f).apply {
                marginStart = dp(10)
                marginEnd = dp(8)
            }
            hint = "Nama profil kamu..."
            setText(prefs.getString("profile_name", ""))
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#64748B"))
            textSize = 12.5f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            setPadding(dp(10), 0, dp(10), 0)
            setBackgroundColor(Color.parseColor("#11161F"))
        }
        setupNameInput = nameInput

        val btnChoosePhoto = Button(this).apply {
            text = "Foto"
            textSize = 11f
            setOnClickListener {
                isPickingSetupAvatar = true
                pickAvatarLauncher.launch("image/*")
            }
        }

        profileRow.addView(avatarView)
        profileRow.addView(nameInput)
        profileRow.addView(btnChoosePhoto)

        // Bagian Perizinan
        val permTitle = TextView(this).apply {
            text = "Perizinan Sistem & Shizuku"
            setTextColor(Color.parseColor("#93C5FD"))
            textSize = 12f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, dp(4), 0, dp(6))
        }

        val permStatus = TextView(this).apply {
            textSize = 11f
            setTextColor(Color.parseColor("#E2E8F0"))
            setPadding(0, 0, 0, dp(8))
        }
        setupPermStatusText = permStatus

        val permButtonsRow1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(6))
        }

        val btnGrantBasicPerms = Button(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply {
                marginEnd = dp(6)
            }
            text = "Izin Media & Notif"
            textSize = 11f
            setOnClickListener { requestBasicMediaAndNotifPermissions() }
        }

        val btnGrantOverlay = Button(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f)
            text = "Izin Overlay"
            textSize = 11f
            setOnClickListener { openOverlayPermissionPage() }
        }

        permButtonsRow1.addView(btnGrantBasicPerms)
        permButtonsRow1.addView(btnGrantOverlay)

        val permButtonsRow2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(12))
        }

        val btnGrantShizukuSetup = Button(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply {
                marginEnd = dp(6)
            }
            text = "Hubungkan Shizuku"
            textSize = 11f
            setOnClickListener { handleShizukuAction() }
        }

        val btnSkipPermNote = Button(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f)
            text = "Cek Status Izin"
            textSize = 11f
            setOnClickListener {
                refreshSetupPermissionStatus()
                updateShizukuStatusLabel()
            }
        }

        permButtonsRow2.addView(btnGrantShizukuSetup)
        permButtonsRow2.addView(btnSkipPermNote)

        // Tombol Selesai Setup -> Masuk ke Desktop
        val btnFinishSetup = Button(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(42)
            )
            text = "Simpan Profil & Masuk ke Desktop"
            textSize = 12.5f
            setOnClickListener {
                val enteredName = nameInput.text?.toString()?.trim().orEmpty()
                if (enteredName.isEmpty()) {
                    Toast.makeText(
                        this@MainActivity,
                        "Isi nama profil dulu sebelum mulai ya",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@setOnClickListener
                }

                prefs.edit()
                    .putString("profile_name", enteredName)
                    .putBoolean("setup_completed", true)
                    .apply()

                refreshProfileUI()
                removeInitialSetupScreen()
                loadInstalledAppsIntoGrid()
                Toast.makeText(
                    this@MainActivity,
                    "Selamat datang, $enteredName!",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        card.addView(title)
        card.addView(subtitle)
        card.addView(profileRow)
        card.addView(permTitle)
        card.addView(permStatus)
        card.addView(permButtonsRow1)
        card.addView(permButtonsRow2)
        card.addView(btnFinishSetup)

        val scrollCard = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            isFillViewport = true
        }
        val centerWrapper = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        centerWrapper.addView(card)
        scrollCard.addView(centerWrapper)
        overlay.addView(scrollCard)

        rootDesktop.addView(overlay)
        setupOverlayView = overlay

        refreshProfileUI()
        refreshSetupPermissionStatus()
    }

    private fun removeInitialSetupScreen() {
        setupOverlayView?.let {
            rootDesktop.removeView(it)
        }
        setupOverlayView = null
        setupAvatarPreview = null
        setupNameInput = null
        setupPermStatusText = null
    }

    private fun refreshSetupPermissionStatus() {
        val overlayOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(this)
        } else {
            true
        }
        val mediaOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
        val shizukuOk = safeHasShizukuPermission()

        setupPermStatusText?.text = buildString {
            append("• Overlay: ").append(if (overlayOk) "Aktif" else "Belum aktif")
            append("  |  • Media: ").append(if (mediaOk) "Diizinkan" else "Opsional/Belum")
            append("  |  • Shizuku: ").append(if (shizukuOk) "Siap" else "Belum aktif")
        }
    }

    private fun requestBasicMediaAndNotifPermissions() {
        try {
            val perms = mutableListOf<String>()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                perms.add(Manifest.permission.READ_MEDIA_IMAGES)
                perms.add(Manifest.permission.READ_MEDIA_VIDEO)
                perms.add(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                perms.add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
            val missing = perms.filter {
                ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
            }
            if (missing.isNotEmpty()) {
                ActivityCompat.requestPermissions(this, missing.toTypedArray(), 2001)
            } else {
                Toast.makeText(this, "Perizinan media/notifikasi sudah aktif", Toast.LENGTH_SHORT).show()
            }
            refreshSetupPermissionStatus()
        } catch (_: Throwable) {
        }
    }

    private fun openOverlayPermissionPage() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            }
        } catch (_: Throwable) {
            Toast.makeText(this, "Buka pengaturan Tampil di Atas App Lain secara manual", Toast.LENGTH_SHORT).show()
        }
    }

    // =========================================================
    // 1. BIND VIEWS & STATE
    // =========================================================
    private fun bindViews() {
        rootDesktop = findViewById(R.id.rootDesktop)
        bgImageWallpaper = findViewById(R.id.bgImageWallpaper)
        bgVideoWallpaper = findViewById(R.id.bgVideoWallpaper)
        topMenuBar = findViewById(R.id.topMenuBar)
        topProfileAvatar = findViewById(R.id.topProfileAvatar)
        topProfileName = findViewById(R.id.topProfileName)
        btnTopMultitask = findViewById(R.id.btnTopMultitask)
        btnTopNotchpad = findViewById(R.id.btnTopNotchpad)
        txtBatteryStatus = findViewById(R.id.txtBatteryStatus)
        macDock = findViewById(R.id.macDock)

        macWindow = findViewById(R.id.macWindow)
        windowTitleBar = findViewById(R.id.windowTitleBar)
        windowTitleText = findViewById(R.id.windowTitleText)
        btnWinClose = findViewById(R.id.btnWinClose)
        btnWinMinimize = findViewById(R.id.btnWinMinimize)
        btnWinMaximize = findViewById(R.id.btnWinMaximize)
        btnWinResizeHandle = findViewById(R.id.btnWinResizeHandle)

        desktopAppGrid = findViewById(R.id.desktopAppGrid)
        contentNotepad = findViewById(R.id.contentNotepad)
        edtNotepad = findViewById(R.id.edtNotepad)
        btnSaveNote = findViewById(R.id.btnSaveNote)

        contentTaskManager = findViewById(R.id.contentTaskManager)
        txtRamInfo = findViewById(R.id.txtRamInfo)
        txtProcessList = findViewById(R.id.txtProcessList)
        btnRefreshTask = findViewById(R.id.btnRefreshTask)

        contentSettings = findViewById(R.id.contentSettings)
        settingsProfileAvatar = findViewById(R.id.settingsProfileAvatar)
        edtProfileName = findViewById(R.id.edtProfileName)
        btnPickAvatar = findViewById(R.id.btnPickAvatar)
        btnSaveProfile = findViewById(R.id.btnSaveProfile)
        btnScaleDown = findViewById(R.id.btnScaleDown)
        btnScaleUp = findViewById(R.id.btnScaleUp)
        txtUiScale = findViewById(R.id.txtUiScale)
        btnCycleTheme = findViewById(R.id.btnCycleTheme)
        btnResetDefaultWallpaper = findViewById(R.id.btnResetDefaultWallpaper)
        btnPickImageWallpaper = findViewById(R.id.btnPickImageWallpaper)
        btnPickVideoWallpaper = findViewById(R.id.btnPickVideoWallpaper)
        btnToggleVideoSound = findViewById(R.id.btnToggleVideoSound)
        btnRequestShizuku = findViewById(R.id.btnRequestShizuku)
        btnOpenOverlayPerm = findViewById(R.id.btnOpenOverlayPerm)
        btnOpenDevOptions = findViewById(R.id.btnOpenDevOptions)

        notchpadSurface = findViewById(R.id.notchpadSurface)
        virtualCursor = findViewById(R.id.virtualCursor)
    }

    private fun loadSavedState() {
        edtNotepad.setText(prefs.getString("saved_note", ""))
        uiScale = prefs.getFloat("ui_scale", 1.0f)
        themeIndex = prefs.getInt("theme_index", 0)
        videoSoundOn = prefs.getBoolean("video_sound", true)
        notchpadEnabled = prefs.getBoolean("notchpad_enabled", false)

        applyUiScale()
        applyTheme()
        updateVideoSoundButton()
        updateNotchpadState(notchpadEnabled)
    }

    private fun refreshProfileUI() {
        val name = prefs.getString("profile_name", "macOS User") ?: "macOS User"
        val displayName = if (name.isBlank()) "macOS User" else name

        topProfileName.text = displayName
        edtProfileName.setText(displayName)
        if (!isPickingSetupAvatar && setupNameInput != null && setupNameInput?.text.isNullOrBlank()) {
            setupNameInput?.setText(displayName)
        }

        val avatarPath = prefs.getString("profile_avatar_path", null)
        val bitmap = avatarPath?.let { loadSafeBitmap(it) }
        if (bitmap != null) {
            topProfileAvatar.setImageBitmap(bitmap)
            settingsProfileAvatar.setImageBitmap(bitmap)
            setupAvatarPreview?.setImageBitmap(bitmap)
        } else {
            topProfileAvatar.setImageResource(R.drawable.ic_default_profile)
            settingsProfileAvatar.setImageResource(R.drawable.ic_default_profile)
            setupAvatarPreview?.setImageResource(R.drawable.ic_default_profile)
        }
    }

    // =========================================================
    // 2. SHIZUKU SAFE HELPERS (ANTI-CRASH)
    // =========================================================
    private fun safePingShizuku(): Boolean {
        return try {
            Shizuku.pingBinder()
        } catch (_: Throwable) {
            false
        }
    }

    private fun safeHasShizukuPermission(): Boolean {
        return try {
            safePingShizuku() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
    }

    private fun safeRequestShizukuPermission() {
        try {
            if (safePingShizuku()) {
                Shizuku.requestPermission(1001)
            }
        } catch (_: Throwable) {
        }
    }

    private fun updateShizukuStatusLabel() {
        try {
            val active = safePingShizuku()
            val granted = safeHasShizukuPermission()
            btnTopMultitask.text = when {
                granted -> "Shizuku: Floating Ready"
                active -> "Shizuku: Minta Izin"
                else -> "Shizuku: Off"
            }
            btnRequestShizuku.text = when {
                granted -> "Shizuku Aktif (Mode Floating Siap)"
                active -> "Minta Izin Shizuku Sekarang"
                else -> "Shizuku Belum Aktif (Buka App Shizuku)"
            }
        } catch (_: Throwable) {
        }
    }

    private fun handleShizukuAction() {
        if (!safePingShizuku()) {
            Toast.makeText(
                this,
                "Layanan Shizuku belum berjalan. Jalankan Shizuku dulu ya.",
                Toast.LENGTH_SHORT
            ).show()
            try {
                val launchShizuku = packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
                if (launchShizuku != null) startActivity(launchShizuku)
            } catch (_: Throwable) {
            }
            return
        }

        if (!safeHasShizukuPermission()) {
            safeRequestShizukuPermission()
        } else {
            Toast.makeText(this, "Shizuku sudah aktif & diizinkan!", Toast.LENGTH_SHORT).show()
        }
        updateShizukuStatusLabel()
        refreshSetupPermissionStatus()
    }

    // =========================================================
    // 3. WINDOW FLOATING & DOCK
    // =========================================================
    @SuppressLint("ClickableViewAccessibility")
    private fun setupWindowControls() {
        var dX = 0f
        var dY = 0f

        windowTitleBar.setOnTouchListener { _, event ->
            if (isMaximized) return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    dX = macWindow.x - event.rawX
                    dY = macWindow.y - event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    macWindow.x = event.rawX + dX
                    macWindow.y = event.rawY + dY
                    true
                }
                else -> false
            }
        }

        var startW = 0
        var startH = 0
        var startRawX = 0f
        var startRawY = 0f

        btnWinResizeHandle.setOnTouchListener { _, event ->
            if (isMaximized) return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startW = macWindow.width.takeIf { it > 0 } ?: dp(460)
                    startH = macWindow.height.takeIf { it > 0 } ?: dp(265)
                    startRawX = event.rawX
                    startRawY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val newW = (startW + (event.rawX - startRawX).toInt()).coerceIn(dp(280), rootDesktop.width - dp(24))
                    val newH = (startH + (event.rawY - startRawY).toInt()).coerceIn(dp(180), rootDesktop.height - dp(60))
                    macWindow.layoutParams = FrameLayout.LayoutParams(newW, newH)
                    macWindow.requestLayout()
                    true
                }
                else -> false
            }
        }

        btnWinClose.setOnClickListener {
            macWindow.visibility = View.GONE
            isMaximized = false
        }

        btnWinMinimize.setOnClickListener {
            macWindow.visibility = View.GONE
            Toast.makeText(this, "Jendela diminimalkan ke Dock", Toast.LENGTH_SHORT).show()
        }

        btnWinMaximize.setOnClickListener {
            if (!isMaximized) {
                savedWidth = macWindow.width.takeIf { it > 0 } ?: dp(460)
                savedHeight = macWindow.height.takeIf { it > 0 } ?: dp(265)
                savedX = macWindow.x
                savedY = macWindow.y

                val maxW = (rootDesktop.width - dp(20)).coerceAtLeast(dp(300))
                val maxH = (rootDesktop.height - dp(96)).coerceAtLeast(dp(180))
                macWindow.layoutParams = FrameLayout.LayoutParams(maxW, maxH).apply {
                    topMargin = dp(36)
                    leftMargin = dp(10)
                }
                macWindow.x = dp(10).toFloat()
                macWindow.y = dp(36).toFloat()
                isMaximized = true
            } else {
                macWindow.layoutParams = FrameLayout.LayoutParams(savedWidth, savedHeight)
                macWindow.x = savedX
                macWindow.y = savedY
                isMaximized = false
            }
        }
    }

    private fun openFloatingTab(tabIndex: Int, title: String) {
        macWindow.visibility = View.VISIBLE
        windowTitleText.text = title
        desktopAppGrid.visibility = if (tabIndex == 0) View.VISIBLE else View.GONE
        contentNotepad.visibility = if (tabIndex == 1) View.VISIBLE else View.GONE
        contentTaskManager.visibility = if (tabIndex == 2) View.VISIBLE else View.GONE
        contentSettings.visibility = if (tabIndex == 3) View.VISIBLE else View.GONE

        if (tabIndex == 0) {
            loadInstalledAppsIntoGrid()
        } else if (tabIndex == 2) {
            refreshTaskManagerInfo()
        }
    }

    private fun setupDockAndTopBar() {
        findViewById<View>(R.id.dockApps).setOnClickListener {
            openFloatingTab(0, "Applications (Floating)")
        }
        findViewById<View>(R.id.dockNotepad).setOnClickListener {
            openFloatingTab(1, "Notepad")
        }
        findViewById<View>(R.id.dockTaskMgr).setOnClickListener {
            openFloatingTab(2, "Task Manager")
        }
        findViewById<View>(R.id.dockSettings).setOnClickListener {
            openFloatingTab(3, "System Settings")
        }

        topProfileName.setOnClickListener {
            openFloatingTab(3, "System Settings — Profil")
        }
        topProfileAvatar.setOnClickListener {
            openFloatingTab(3, "System Settings — Profil")
        }
        btnTopMultitask.setOnClickListener {
            handleShizukuAction()
        }
        btnTopNotchpad.setOnClickListener {
            updateNotchpadState(!notchpadEnabled)
        }

        btnSaveNote.setOnClickListener {
            prefs.edit().putString("saved_note", edtNotepad.text?.toString() ?: "").apply()
            Toast.makeText(this, "Catatan tersimpan", Toast.LENGTH_SHORT).show()
        }

        btnRefreshTask.setOnClickListener {
            refreshTaskManagerInfo()
        }
    }

    private fun loadInstalledAppsIntoGrid() {
        try {
            desktopAppGrid.layoutManager = GridLayoutManager(this, 5)
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveList = packageManager.queryIntentActivities(mainIntent, 0)
            val apps = resolveList
                .mapNotNull { info ->
                    val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                    if (pkg == packageName) return@mapNotNull null
                    val label = info.loadLabel(packageManager)?.toString() ?: pkg
                    val icon = info.loadIcon(packageManager)
                    AppInfo(label = label, packageName = pkg, icon = icon)
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }

            desktopAppGrid.adapter = AppAdapter(apps) { app ->
                launchAppFloating(app)
            }
        } catch (_: Throwable) {
        }
    }

    private fun launchAppFloating(app: AppInfo) {
        try {
            val intent = packageManager.getLaunchIntentForPackage(app.packageName)
            if (intent == null) {
                Toast.makeText(this, "Tidak bisa membuka ${app.label}", Toast.LENGTH_SHORT).show()
                return
            }

            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                try {
                    val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                    val w = (rootDesktop.width * 0.65f).toInt().coerceAtLeast(360)
                    val h = (rootDesktop.height * 0.72f).toInt().coerceAtLeast(320)
                    val left = (rootDesktop.width * 0.25f).toInt()
                    val top = (rootDesktop.height * 0.14f).toInt()
                    val rect = android.graphics.Rect(left, top, left + w, top + h)

                    val options = android.app.ActivityOptions.makeBasic()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        options.setLaunchWindowingMode(5) // WINDOWING_MODE_FREEFORM
                    }
                    options.setLaunchBounds(rect)
                    startActivity(intent, options.toBundle())
                    return
                } catch (_: Throwable) {
                }
            }

            startActivity(intent)
        } catch (_: Throwable) {
            Toast.makeText(this, "Gagal menjalankan ${app.label}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun refreshTaskManagerInfo() {
        try {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val memInfo = ActivityManager.MemoryInfo()
            am.getMemoryInfo(memInfo)

            val availMb = memInfo.availMem / (1024 * 1024)
            val totalMb = memInfo.totalMem / (1024 * 1024)
            txtRamInfo.text = "Memori RAM Tersedia: ${availMb} MB / ${totalMb} MB"

            val running = am.runningAppProcesses.orEmpty()
            txtProcessList.text = if (running.isEmpty()) {
                "Daftar proses aktif terbatas oleh kebijakan Android 16."
            } else {
                running.take(12).joinToString("\n") { "• ${it.processName} (PID ${it.pid})" }
            }
        } catch (_: Throwable) {
            txtRamInfo.text = "Memori RAM: Tidak dapat dibaca"
        }
    }

    // =========================================================
    // 4. SETTINGS, WALLPAPER & THEME
    // =========================================================
    private fun setupSettingsControls() {
        btnPickAvatar.setOnClickListener {
            isPickingSetupAvatar = false
            pickAvatarLauncher.launch("image/*")
        }

        btnSaveProfile.setOnClickListener {
            val name = edtProfileName.text?.toString()?.trim().orEmpty()
            if (name.isEmpty()) {
                Toast.makeText(this, "Nama profil tidak boleh kosong", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            prefs.edit().putString("profile_name", name).apply()
            refreshProfileUI()
            Toast.makeText(this, "Profil diperbarui", Toast.LENGTH_SHORT).show()
        }

        btnScaleDown.setOnClickListener {
            uiScale = (uiScale - 0.05f).coerceAtLeast(0.8f)
            prefs.edit().putFloat("ui_scale", uiScale).apply()
            applyUiScale()
        }

        btnScaleUp.setOnClickListener {
            uiScale = (uiScale + 0.05f).coerceAtMost(1.3f)
            prefs.edit().putFloat("ui_scale", uiScale).apply()
            applyUiScale()
        }

        btnCycleTheme.setOnClickListener {
            themeIndex = (themeIndex + 1) % themeNames.size
            prefs.edit().putInt("theme_index", themeIndex).apply()
            applyTheme()
        }

        btnResetDefaultWallpaper.setOnClickListener {
            prefs.edit()
                .putString("wallpaper_type", "default")
                .remove("wallpaper_path")
                .apply()
            applyWallpaper()
        }

        btnPickImageWallpaper.setOnClickListener {
            pickImageWallpaperLauncher.launch("image/*")
        }

        btnPickVideoWallpaper.setOnClickListener {
            pickVideoWallpaperLauncher.launch("video/*")
        }

        btnToggleVideoSound.setOnClickListener {
            videoSoundOn = !videoSoundOn
            prefs.edit().putBoolean("video_sound", videoSoundOn).apply()
            updateVideoSoundButton()
            applyWallpaper()
        }

        btnRequestShizuku.setOnClickListener {
            handleShizukuAction()
        }

        btnOpenOverlayPerm.setOnClickListener {
            openOverlayPermissionPage()
        }

        btnOpenDevOptions.setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
            } catch (_: Throwable) {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            }
        }
    }

    private fun applyUiScale() {
        txtUiScale.text = "${(uiScale * 100).toInt()}%"
        macDock.scaleX = uiScale
        macDock.scaleY = uiScale
    }

    private fun applyTheme() {
        val name = themeNames[themeIndex]
        btnCycleTheme.text = "Tema: $name"
        val barColor = when (themeIndex) {
            1 -> Color.parseColor("#990F172A")
            2 -> Color.parseColor("#9918181B")
            else -> Color.parseColor("#88111111")
        }
        topMenuBar.setBackgroundColor(barColor)
    }

    private fun updateVideoSoundButton() {
        btnToggleVideoSound.text = if (videoSoundOn) {
            "Suara Live Wallpaper: ON"
        } else {
            "Suara Live Wallpaper: OFF"
        }
    }

    private fun applyWallpaper() {
        val type = prefs.getString("wallpaper_type", "default") ?: "default"
        val path = prefs.getString("wallpaper_path", null)

        try {
            bgVideoWallpaper.stopPlayback()
        } catch (_: Throwable) {
        }

        if (type == "video" && path != null && File(path).exists()) {
            bgImageWallpaper.visibility = View.GONE
            bgVideoWallpaper.visibility = View.VISIBLE
            try {
                bgVideoWallpaper.setVideoPath(path)
                bgVideoWallpaper.setOnPreparedListener { mp ->
                    mp.isLooping = true
                    val vol = if (videoSoundOn) 1f else 0f
                    mp.setVolume(vol, vol)
                    bgVideoWallpaper.start()
                }
                bgVideoWallpaper.start()
            } catch (_: Throwable) {
                bgVideoWallpaper.visibility = View.GONE
                bgImageWallpaper.visibility = View.VISIBLE
                bgImageWallpaper.setImageResource(R.drawable.default_wallpaper)
            }
        } else if (type == "image" && path != null && File(path).exists()) {
            bgVideoWallpaper.visibility = View.GONE
            bgImageWallpaper.visibility = View.VISIBLE
            val bmp = loadSafeBitmap(path)
            if (bmp != null) {
                bgImageWallpaper.setImageBitmap(bmp)
            } else {
                bgImageWallpaper.setImageResource(R.drawable.default_wallpaper)
            }
        } else {
            bgVideoWallpaper.visibility = View.GONE
            bgImageWallpaper.visibility = View.VISIBLE
            bgImageWallpaper.setImageResource(R.drawable.default_wallpaper)
        }
    }

    // =========================================================
    // 5. NOTCHPAD & KURSOR VIRTUAL
    // =========================================================
    @SuppressLint("ClickableViewAccessibility")
    private fun setupNotchpadAndCursor() {
        notchpadSurface.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    lastPadX = event.rawX
                    lastPadY = event.rawY
                    padDownX = event.rawX
                    padDownY = event.rawY
                    padMoved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - lastPadX) * 1.6f
                    val dy = (event.rawY - lastPadY) * 1.6f
                    if (kotlin.math.abs(event.rawX - padDownX) > 10f ||
                        kotlin.math.abs(event.rawY - padDownY) > 10f
                    ) {
                        padMoved = true
                    }
                    cursorX = (cursorX + dx).coerceIn(0f, (rootDesktop.width - 24).coerceAtLeast(0).toFloat())
                    cursorY = (cursorY + dy).coerceIn(0f, (rootDesktop.height - 24).coerceAtLeast(0).toFloat())
                    virtualCursor.x = cursorX
                    virtualCursor.y = cursorY
                    lastPadX = event.rawX
                    lastPadY = event.rawY
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!padMoved) {
                        Toast.makeText(
                            this,
                            "Klik di (${cursorX.toInt()}, ${cursorY.toInt()})",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun updateNotchpadState(enabled: Boolean) {
        notchpadEnabled = enabled
        prefs.edit().putBoolean("notchpad_enabled", enabled).apply()
        notchpadSurface.visibility = if (enabled) View.VISIBLE else View.GONE
        virtualCursor.visibility = if (enabled) View.VISIBLE else View.GONE
        btnTopNotchpad.text = if (enabled) "Notchpad: ON" else "Notchpad: OFF"
        if (enabled) {
            virtualCursor.x = cursorX
            virtualCursor.y = cursorY
        }
    }

    // =========================================================
    // 6. UTILITAS FILE & GAMBAR
    // =========================================================
    private fun copyUriToInternalFile(uri: Uri, filename: String): File? {
        return try {
            val outFile = File(filesDir, filename)
            contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            }
            if (outFile.exists() && outFile.length() > 0) outFile else null
        } catch (_: Throwable) {
            null
        }
    }

    private fun loadSafeBitmap(path: String): Bitmap? {
        return try {
            val opts = BitmapFactory.Options().apply {
                inSampleSize = 2
            }
            BitmapFactory.decodeFile(path, opts)
        } catch (_: Throwable) {
            null
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}
