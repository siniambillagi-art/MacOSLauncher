package com.macoslauncher.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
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
            prefs = getSharedPreferences("macos_launcher_prefs", Context.MODE_PRIVATE)
            if (!prefs.getBoolean("setup_completed", false)) {
                showSetupScreen()
            } else {
                showDesktopHome()
            }
        } catch (e: Throwable) {
            showErrorText(e.stackTraceToString())
        }
    }

    private fun showSetupScreen() {
        rootContainer.removeAllViews()

        val card = LinearLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(18))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1C222D"))
                cornerRadius = dp(14).toFloat()
            }
        }

        val title = TextView(this).apply {
            text = "Setup Awal macOS Launcher"
            setTextColor(Color.WHITE)
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
        }

        val subtitle = TextView(this).apply {
            text = "Buat profil dan cek izin overlay sebelum masuk ke desktop."
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 12f
            setPadding(0, dp(4), 0, dp(12))
        }

        val nameInput = EditText(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(44)
            )
            hint = "Nama profil kamu..."
            setText(prefs.getString("profile_name", ""))
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#64748B"))
            textSize = 13f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            setPadding(dp(12), 0, dp(12), 0)
            setBackgroundColor(Color.parseColor("#11161F"))
        }

        val btnOverlay = Button(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(42)
            ).apply {
                topMargin = dp(10)
            }
            text = "Buka Izin Tampil di Atas App Lain"
            textSize = 12f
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
                    Toast.makeText(this@MainActivity, e.message ?: "Gagal", Toast.LENGTH_SHORT).show()
                }
            }
        }

        val btnSave = Button(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(44)
            ).apply {
                topMargin = dp(10)
            }
            text = "Simpan Profil & Masuk ke Desktop"
            textSize = 12.5f
            setOnClickListener {
                val nama = nameInput.text?.toString()?.trim().orEmpty()
                if (nama.isEmpty()) {
                    Toast.makeText(this@MainActivity, "Isi nama profil dulu ya", Toast.LENGTH_SHORT).show()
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
        card.addView(subtitle)
        card.addView(nameInput)
        card.addView(btnOverlay)
        card.addView(btnSave)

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
            setPadding(dp(20), dp(24), dp(20), dp(24))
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
            setPadding(dp(24), dp(20), dp(24), dp(20))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#18202C"))
                cornerRadius = dp(14).toFloat()
            }
        }

        val tv = TextView(this).apply {
            text = "macOS Desktop — Halo, $nama!"
            setTextColor(Color.WHITE)
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
        }

        val btnReset = Button(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(40)
            ).apply {
                topMargin = dp(12)
            }
            text = "Ulang Setup Awal"
            textSize = 12f
            setOnClickListener {
                prefs.edit().putBoolean("setup_completed", false).apply()
                showSetupScreen()
            }
        }

        box.addView(tv)
        box.addView(btnReset)
        rootContainer.addView(box)
    }

    private fun showErrorText(err: String) {
        rootContainer.removeAllViews()
        val tv = TextView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(dp(16), dp(16), dp(16), dp(16))
            setTextColor(Color.parseColor("#FCA5A5"))
            textSize = 11f
            text = err
        }
        rootContainer.addView(tv)
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}
