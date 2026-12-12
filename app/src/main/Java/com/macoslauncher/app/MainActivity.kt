package com.macoslauncher.app

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var prefs: SharedPreferences
    private lateinit var rootContainer: FrameLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        rootContainer = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#0B0F17"))
        }
        setContentView(rootContainer)

        try {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } catch (_: Throwable) {
        }

        try {
            prefs = getSharedPreferences("macos_launcher_prefs", Context.MODE_PRIVATE)
            val setupDone = prefs.getBoolean("setup_completed", false)
            if (!setupDone) {
                showSetupScreen()
            } else {
                showDesktopHome()
            }
        } catch (e: Throwable) {
            showErrorScreen(e)
        }
    }

    private fun showSetupScreen() {
        rootContainer.removeAllViews()

        val card = LinearLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                dp(480),
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(18))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1C222D"))
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), Color.parseColor("#44FFFFFF"))
            }
        }

        val title = TextView(this).apply {
            text = "Setup Awal macOS Launcher (Android 16)"
            setTextColor(Color.WHITE)
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
        }

        val info = TextView(this).apply {
            text = "Isi nama profil dan cek perizinan sebelum masuk ke desktop."
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 11.5f
            setPadding(0, dp(4), 0, dp(12))
        }

        val nameInput = EditText(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(40)
            )
            hint = "Masukkan nama profil kamu..."
            setText(prefs.getString("profile_name", ""))
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#64748B"))
            textSize = 12.5f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            setPadding(dp(10), 0, dp(10), 0)
            setBackgroundColor(Color.parseColor("#11161F"))
        }

        val btnOverlay = Button(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(38)
            ).apply {
                topMargin = dp(10)
            }
            text = "Buka Izin Overlay (Tampil di Atas App Lain)"
            textSize = 11f
            setOnClickListener {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:$packageName")
                            )
                        )
                    }
                } catch (e: Throwable) {
                    Toast.makeText(this@MainActivity, e.message ?: "Gagal buka izin", Toast.LENGTH_SHORT).show()
                }
            }
        }

        val btnNext = Button(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(42)
            ).apply {
                topMargin = dp(10)
            }
            text = "Simpan Profil & Masuk Desktop"
            textSize = 12f
            setOnClickListener {
                val nama = nameInput.text?.toString()?.trim().orEmpty()
                if (nama.isEmpty()) {
                    Toast.makeText(this@MainActivity, "Nama profil wajib diisi", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                prefs.edit()
                    .putString("profile_name", nama)
                    .putBoolean("setup_completed", true)
                    .apply()
                showDesktopHome()
            }
        }

        card.addView(title)
        card.addView(info)
        card.addView(nameInput)
        card.addView(btnOverlay)
        card.addView(btnNext)

        val scroll = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            isFillViewport = true
        }
        val wrap = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        wrap.addView(card)
        scroll.addView(wrap)
        rootContainer.addView(scroll)
    }

    private fun showDesktopHome() {
        rootContainer.removeAllViews()
        val nama = prefs.getString("profile_name", "User") ?: "User"

        val box = LinearLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(16), dp(20), dp(16))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#18202C"))
                cornerRadius = dp(14).toFloat()
            }
        }

        val tv = TextView(this).apply {
            text = "macOS Desktop Aktif — Halo, $nama!"
            setTextColor(Color.WHITE)
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
        }

        val btnResetSetup = Button(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(38)
            ).apply {
                topMargin = dp(10)
            }
            text = "Ulang Setup Awal"
            textSize = 11f
            setOnClickListener {
                prefs.edit().putBoolean("setup_completed", false).apply()
                showSetupScreen()
            }
        }

        box.addView(tv)
        box.addView(btnResetSetup)
        rootContainer.addView(box)
    }

    private fun showErrorScreen(e: Throwable) {
        rootContainer.removeAllViews()
        val detail = buildString {
            append(e::class.java.simpleName)
            append(": ")
            append(e.message ?: "Unknown error")
            append("\n")
            append(e.stackTrace.take(5).joinToString("\n") { "at ${it.className}.${it.methodName}(${it.fileName}:${it.lineNumber})" })
        }

        try {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("ErrorLog", detail))
        } catch (_: Throwable) {
        }

        val tv = TextView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(dp(16), dp(16), dp(16), dp(16))
            setTextColor(Color.parseColor("#FCA5A5"))
            textSize = 11f
            text = "Terjadi error (sudah disalin ke clipboard):\n\n$detail"
        }
        rootContainer.addView(tv)
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}
