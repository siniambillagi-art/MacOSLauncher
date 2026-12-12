package com.macoslauncher.app

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.media.MediaPlayer
import android.net.Uri
import android.os.BatteryManager
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import rikka.shizuku.Shizuku
import java.io.File
import java.io.FileOutputStream

class MainActivity : AppCompatActivity() {

    private lateinit var rootDesktop: FrameLayout
    private lateinit var bgImageWallpaper: ImageView
    private lateinit var bgVideoWallpaper: VideoView
    private lateinit var desktopAppGrid: RecyclerView

    private lateinit var topMenuBar: LinearLayout
    private lateinit var macDock: LinearLayout
    private lateinit var topProfileAvatar: ImageView
    private lateinit var topProfileName: TextView
    private lateinit var settingsProfileAvatar: ImageView
    private lateinit var edtProfileName: EditText

    // Jendela floating kustom macOS
    private lateinit var macWindow: LinearLayout
    private lateinit var windowTitleText: TextView
    private lateinit var contentNotepad: LinearLayout
    private lateinit var contentTaskManager: LinearLayout
    private lateinit var contentSettings: ScrollView

    // Notchpad & Kursor Virtual
    private lateinit var notchpadSurface: LinearLayout
    private lateinit var virtualCursor: ImageView
    private var isNotchpadOn = false
    private var cursorX = 320f
    private var cursorY = 180f

    // Pengaturan skala, tema, suara & Shizuku
    private var uiScale = 1.0f
    private var themeIndex = 0
    private var isVideoSoundOn = true
    private var videoMediaPlayer: MediaPlayer? = null

    private val shizukuPermissionListener = Shizuku.OnRequestPermissionResultListener { _, grantResult ->
        val ok = grantResult == PackageManager.PERMISSION_GRANTED
        updateShizukuStatusLabel()
        Toast.makeText(
            this,
            if (ok) "Shizuku diizinkan! App Android akan dibuka sebagai jendela floating."
            else "Izin Shizuku ditolak.",
            Toast.LENGTH_SHORT
        ).show()
    }

    private val pickAvatarLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { saveAvatarFromUri(it) }
    }

    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            bgVideoWallpaper.stopPlayback()
            bgVideoWallpaper.visibility = View.GONE
            bgImageWallpaper.visibility = View.VISIBLE
            bgImageWallpaper.setImageURI(it)
            getSharedPreferences("prefs", MODE_PRIVATE).edit()
                .putString("wall_mode", "image")
                .putString("wall_img", it.toString())
                .apply()
        }
    }

    private val pickVideoLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            startLiveVideoWallpaper(it)
            getSharedPreferences("prefs", MODE_PRIVATE).edit()
                .putString("wall_mode", "video")
                .putString("wall_vid", it.toString())
                .apply()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        Shizuku.addRequestPermissionResultListener(shizukuPermissionListener)

        initViews()
        loadSavedProfileAndSettings()
        setupAppGrid()
        setupDockAndTopBar()
        setupWindowControls()
        setupNotchpad()
        updateBatteryDisplay()
        updateShizukuStatusLabel()
    }

    private fun initViews() {
        rootDesktop = findViewById(R.id.rootDesktop)
        bgImageWallpaper = findViewById(R.id.bgImageWallpaper)
        bgVideoWallpaper = findViewById(R.id.bgVideoWallpaper)
        desktopAppGrid = findViewById(R.id.desktopAppGrid)

        topMenuBar = findViewById(R.id.topMenuBar)
        macDock = findViewById(R.id.macDock)
        topProfileAvatar = findViewById(R.id.topProfileAvatar)
        topProfileName = findViewById(R.id.topProfileName)
        settingsProfileAvatar = findViewById(R.id.settingsProfileAvatar)
        edtProfileName = findViewById(R.id.edtProfileName)

        macWindow = findViewById(R.id.macWindow)
        windowTitleText = findViewById(R.id.windowTitleText)
        contentNotepad = findViewById(R.id.contentNotepad)
        contentTaskManager = findViewById(R.id.contentTaskManager)
        contentSettings = findViewById(R.id.contentSettings)

        notchpadSurface = findViewById(R.id.notchpadSurface)
        virtualCursor = findViewById(R.id.virtualCursor)
    }

    private fun loadSavedProfileAndSettings() {
        val prefs = getSharedPreferences("prefs", MODE_PRIVATE)
        val savedName = prefs.getString("profile_name", "macOS User") ?: "macOS User"
        topProfileName.text = savedName
        edtProfileName.setText(savedName)

        val avatarFile = File(filesDir, "profile_avatar.jpg")
        if (avatarFile.exists()) {
            val bmp = BitmapFactory.decodeFile(avatarFile.absolutePath)
            if (bmp != null) {
                topProfileAvatar.setImageBitmap(bmp)
                settingsProfileAvatar.setImageBitmap(bmp)
            }
        }

        uiScale = prefs.getFloat("ui_scale", 1.0f)
        applyUiScale()

        themeIndex = prefs.getInt("theme_index", 0)
        applyTheme()

        isVideoSoundOn = prefs.getBoolean("video_sound", true)
        findViewById<Button>(R.id.btnToggleVideoSound).text =
            if (isVideoSoundOn) "Suara Live Wallpaper: ON" else "Suara Live Wallpaper: OFF"

        when (prefs.getString("wall_mode", "default")) {
            "image" -> {
                val uriStr = prefs.getString("wall_img", null)
                if (uriStr != null) {
                    bgVideoWallpaper.visibility = View.GONE
                    bgImageWallpaper.visibility = View.VISIBLE
                    bgImageWallpaper.setImageURI(Uri.parse(uriStr))
                }
            }
            "video" -> {
                val uriStr = prefs.getString("wall_vid", null)
                if (uriStr != null) {
                    startLiveVideoWallpaper(Uri.parse(uriStr))
                }
            }
            else -> {
                bgVideoWallpaper.stopPlayback()
                bgVideoWallpaper.visibility = View.GONE
                bgImageWallpaper.visibility = View.VISIBLE
                bgImageWallpaper.setImageResource(R.drawable.default_wallpaper)
            }
        }
    }

    private fun saveAvatarFromUri(uri: Uri) {
        try {
            contentResolver.openInputStream(uri)?.use { input ->
                val outFile = File(filesDir, "profile_avatar.jpg")
                FileOutputStream(outFile).use { output -> input.copyTo(output) }
                val bmp = BitmapFactory.decodeFile(outFile.absolutePath)
                if (bmp != null) {
                    topProfileAvatar.setImageBitmap(bmp)
                    settingsProfileAvatar.setImageBitmap(bmp)
                    Toast.makeText(this, "Foto profil diperbarui!", Toast.LENGTH_SHORT).show()
                }
            }
        } catch (_: Exception) {
            Toast.makeText(this, "Gagal memuat foto profil.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun applyUiScale() {
        findViewById<TextView>(R.id.txtUiScale).text = "${(uiScale * 100).toInt()}%"
        macDock.scaleX = uiScale
        macDock.scaleY = uiScale
        notchpadSurface.scaleX = uiScale
        notchpadSurface.scaleY = uiScale
        macWindow.scaleX = uiScale
        macWindow.scaleY = uiScale
        getSharedPreferences("prefs", MODE_PRIVATE).edit().putFloat("ui_scale", uiScale).apply()
    }

    private fun applyTheme() {
        val btnTheme = findViewById<Button>(R.id.btnCycleTheme)
        val winBg = macWindow.background as? GradientDrawable
        when (themeIndex % 3) {
            0 -> {
                topMenuBar.setBackgroundColor(Color.parseColor("#88111111"))
                winBg?.setColor(Color.parseColor("#EE252526"))
                btnTheme.text = "Tema: Dark"
            }
            1 -> {
                topMenuBar.setBackgroundColor(Color.parseColor("#88172554"))
                winBg?.setColor(Color.parseColor("#EE0F172A"))
                btnTheme.text = "Tema: Midnight"
            }
            else -> {
                topMenuBar.setBackgroundColor(Color.parseColor("#883B0764"))
                winBg?.setColor(Color.parseColor("#EE1E1B4B"))
                btnTheme.text = "Tema: Violet"
            }
        }
        getSharedPreferences("prefs", MODE_PRIVATE).edit().putInt("theme_index", themeIndex).apply()
    }

    private fun updateShizukuStatusLabel() {
        val tv = findViewById<TextView>(R.id.btnTopMultitask)
        val hasShizuku = Shizuku.pingBinder() &&
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        tv.text = if (hasShizuku) "Shizuku: Ready" else "Shizuku: Pair/Izin"
    }

    private fun setupAppGrid() {
        desktopAppGrid.layoutManager = GridLayoutManager(this, 6)
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val apps = packageManager.queryIntentActivities(mainIntent, 0).mapNotNull { info ->
            val pkg = info.activityInfo.packageName
            if (pkg == packageName) return@mapNotNull null
            AppInfo(info.loadLabel(packageManager).toString(), pkg, info.loadIcon(packageManager))
        }.sortedBy { it.name.lowercase() }

        desktopAppGrid.adapter = AppAdapter(apps) { app ->
            launchExternalAppFloating(app.packageName)
        }
    }

    private fun launchExternalAppFloating(pkg: String) {
        val intent = packageManager.getLaunchIntentForPackage(pkg) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        val shizukuReady = Shizuku.pingBinder() &&
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED

        if (!shizukuReady) {
            Toast.makeText(
                this,
                "Aplikasi Android harus terhubung & diberi izin Shizuku untuk mode floating/multitasking.",
                Toast.LENGTH_LONG
            ).show()
            if (Shizuku.pingBinder()) {
                Shizuku.requestPermission(1001)
            }
            return
        }

        try {
            val options = ActivityOptions.makeBasic()
            options.setLaunchBounds(Rect(160, 60, 940, 560))
            startActivity(intent, options.toBundle())
        } catch (_: Exception) {
            startActivity(intent)
        }
    }

    private fun setupDockAndTopBar() {
        findViewById<TextView>(R.id.btnTopMultitask).setOnClickListener {
            if (!Shizuku.pingBinder()) {
                Toast.makeText(this, "Jalankan & pair Shizuku terlebih dahulu.", Toast.LENGTH_LONG).show()
            } else if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(1001)
            } else {
                updateShizukuStatusLabel()
                Toast.makeText(this, "Shizuku aktif & siap untuk mode floating.", Toast.LENGTH_SHORT).show()
            }
        }

        val btnTopNotchpad = findViewById<TextView>(R.id.btnTopNotchpad)
        btnTopNotchpad.setOnClickListener {
            isNotchpadOn = !isNotchpadOn
            btnTopNotchpad.text = if (isNotchpadOn) "Notchpad: ON" else "Notchpad: OFF"
            notchpadSurface.visibility = if (isNotchpadOn) View.VISIBLE else View.GONE
            virtualCursor.visibility = if (isNotchpadOn) View.VISIBLE else View.GONE
            virtualCursor.x = cursorX
            virtualCursor.y = cursorY
        }

        findViewById<View>(R.id.dockApps).setOnClickListener {
            openFloatingWindow("Applications", desktopAppGrid)
        }

        findViewById<View>(R.id.dockNotepad).setOnClickListener {
            openFloatingWindow("Notepad", contentNotepad)
            val noteFile = File(filesDir, "mac_note.txt")
            if (noteFile.exists()) {
                findViewById<EditText>(R.id.edtNotepad).setText(noteFile.readText())
            }
        }

        findViewById<View>(R.id.dockTaskMgr).setOnClickListener {
            openFloatingWindow("Task Manager", contentTaskManager)
            refreshTaskManager()
        }

        findViewById<View>(R.id.dockSettings).setOnClickListener {
            openFloatingWindow("System Preferences", contentSettings)
        }
    }

    private fun openFloatingWindow(title: String, targetContent: View) {
        macWindow.visibility = View.VISIBLE
        windowTitleText.text = title
        desktopAppGrid.visibility = View.GONE
        contentNotepad.visibility = View.GONE
        contentTaskManager.visibility = View.GONE
        contentSettings.visibility = View.GONE
        targetContent.visibility = View.VISIBLE
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupWindowControls() {
        findViewById<View>(R.id.btnWinClose).setOnClickListener {
            macWindow.visibility = View.GONE
        }
        findViewById<View>(R.id.btnWinMinimize).setOnClickListener {
            macWindow.visibility = View.GONE
        }
        var isMaximized = false
        findViewById<View>(R.id.btnWinMaximize).setOnClickListener {
            val params = macWindow.layoutParams
            if (!isMaximized) {
                params.width = FrameLayout.LayoutParams.MATCH_PARENT
                params.height = FrameLayout.LayoutParams.MATCH_PARENT
            } else {
                params.width = (460 * resources.displayMetrics.density).toInt()
                params.height = (265 * resources.displayMetrics.density).toInt()
            }
            macWindow.layoutParams = params
            isMaximized = !isMaximized
        }

        var dX = 0f
        var dY = 0f
        findViewById<View>(R.id.windowTitleBar).setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    dX = macWindow.x - event.rawX
                    dY = macWindow.y - event.rawY
                }
                MotionEvent.ACTION_MOVE -> {
                    macWindow.x = event.rawX + dX
                    macWindow.y = event.rawY + dY
                }
            }
            true
        }

        findViewById<View>(R.id.btnWinResizeHandle).setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_MOVE) {
                val params = macWindow.layoutParams
                params.width = (event.rawX - macWindow.x).toInt().coerceAtLeast(320)
                params.height = (event.rawY - macWindow.y).toInt().coerceAtLeast(210)
                macWindow.layoutParams = params
            }
            true
        }

        findViewById<Button>(R.id.btnSaveNote).setOnClickListener {
            val text = findViewById<EditText>(R.id.edtNotepad).text.toString()
            File(filesDir, "mac_note.txt").writeText(text)
            Toast.makeText(this, "Catatan tersimpan!", Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.btnRefreshTask).setOnClickListener {
            refreshTaskManager()
            Toast.makeText(this, "Status sistem diperbarui.", Toast.LENGTH_SHORT).show()
        }

        // Profil Kustom
        findViewById<Button>(R.id.btnPickAvatar).setOnClickListener {
            pickAvatarLauncher.launch("image/*")
        }
        findViewById<Button>(R.id.btnSaveProfile).setOnClickListener {
            val customName = edtProfileName.text.toString().trim().ifEmpty { "macOS User" }
            topProfileName.text = customName
            getSharedPreferences("prefs", MODE_PRIVATE).edit().putString("profile_name", customName).apply()
            Toast.makeText(this, "Nama profil disimpan!", Toast.LENGTH_SHORT).show()
        }

        // Skala & Tema
        findViewById<Button>(R.id.btnScaleDown).setOnClickListener {
            uiScale = (uiScale - 0.1f).coerceIn(0.7f, 1.3f)
            applyUiScale()
        }
        findViewById<Button>(R.id.btnScaleUp).setOnClickListener {
            uiScale = (uiScale + 0.1f).coerceIn(0.7f, 1.3f)
            applyUiScale()
        }
        findViewById<Button>(R.id.btnCycleTheme).setOnClickListener {
            themeIndex++
            applyTheme()
        }

        // Wallpaper Bawaan & Live Wallpaper Bersuara
        findViewById<Button>(R.id.btnResetDefaultWallpaper).setOnClickListener {
            bgVideoWallpaper.stopPlayback()
            bgVideoWallpaper.visibility = View.GONE
            bgImageWallpaper.visibility = View.VISIBLE
            bgImageWallpaper.setImageResource(R.drawable.default_wallpaper)
            getSharedPreferences("prefs", MODE_PRIVATE).edit().putString("wall_mode", "default").apply()
        }
        findViewById<Button>(R.id.btnPickImageWallpaper).setOnClickListener {
            pickImageLauncher.launch("image/*")
        }
        findViewById<Button>(R.id.btnPickVideoWallpaper).setOnClickListener {
            pickVideoLauncher.launch("video/*")
        }
        val btnSound = findViewById<Button>(R.id.btnToggleVideoSound)
        btnSound.setOnClickListener {
            isVideoSoundOn = !isVideoSoundOn
            btnSound.text = if (isVideoSoundOn) "Suara Live Wallpaper: ON" else "Suara Live Wallpaper: OFF"
            getSharedPreferences("prefs", MODE_PRIVATE).edit().putBoolean("video_sound", isVideoSoundOn).apply()
            val vol = if (isVideoSoundOn) 1.0f else 0.0f
            videoMediaPlayer?.setVolume(vol, vol)
        }

        // Shizuku & Izin Sistem
        findViewById<Button>(R.id.btnRequestShizuku).setOnClickListener {
            if (Shizuku.pingBinder()) {
                Shizuku.requestPermission(1001)
            } else {
                Toast.makeText(this, "Buka aplikasi Shizuku dulu untuk pair/menyalakan layanan.", Toast.LENGTH_LONG).show()
            }
        }
        findViewById<Button>(R.id.btnOpenOverlayPerm).setOnClickListener {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        findViewById<Button>(R.id.btnOpenDevOptions).setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
            } catch (_: Exception) {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            }
        }
    }

    private fun startLiveVideoWallpaper(uri: Uri) {
        bgImageWallpaper.visibility = View.GONE
        bgVideoWallpaper.visibility = View.VISIBLE
        bgVideoWallpaper.setVideoURI(uri)
        bgVideoWallpaper.setOnPreparedListener { mp ->
            videoMediaPlayer = mp
            mp.isLooping = true
            val vol = if (isVideoSoundOn) 1.0f else 0.0f
            mp.setVolume(vol, vol)
            bgVideoWallpaper.start()
        }
    }

    private fun refreshTaskManager() {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        val availMb = memInfo.availMem / (1024 * 1024)
        val totalMb = memInfo.totalMem / (
