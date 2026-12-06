package com.example.screenrec

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.*

class MainActivity : Activity() {

    private val prefs by lazy { getSharedPreferences("rec", Context.MODE_PRIVATE) }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 3)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
        }
        spinner(root, "Resolution", Cfg.resLabels, "res", 0)
        spinner(root, "Video quality (bitrate)", Cfg.bitrates().map { "${it}Mbps" }, "bit", 2)
        spinner(root, "Frame rate", Cfg.fpsOpts.map { "${it}fps" }, "fps", 1)
        spinner(root, "Sound source", Cfg.audioLabels, "aud", 0)

        val sw = Switch(this).apply {
            text = "Floating record button"
            setPadding(0, 48, 0, 16)
            isChecked = prefs.getBoolean("floating", false) && Settings.canDrawOverlays(this@MainActivity)
        }
        sw.setOnCheckedChangeListener { v, on ->
            if (on) {
                if (!Settings.canDrawOverlays(this)) {
                    v.isChecked = false
                    Toast.makeText(this, "\"Display over other apps\" on koro, tarpor abar chalu koro", Toast.LENGTH_LONG).show()
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                    return@setOnCheckedChangeListener
                }
                prefs.edit().putBoolean("floating", true).apply()
                startForegroundService(Intent(this, FloatingService::class.java).setAction(FloatingService.SHOW))
            } else {
                prefs.edit().putBoolean("floating", false).apply()
                startService(Intent(this, FloatingService::class.java).setAction(FloatingService.CLOSE))
            }
        }
        root.addView(sw)

        root.addView(TextView(this).apply {
            text = "Floating button recording shuru hole lukiye jabe, video-te ashbe na. Stop korle abar ashbe."
            setPadding(0, 16, 0, 32)
        })

        root.addView(TextView(this).apply {
            text = "Pause shortcut: Recording cholar shomoy Volume Down duibar chaple pause hobe, " +
                "tarpor [Resume][Stop] floating panel ashbe. Er jonno Accessibility-te " +
                "\"Recorder volume shortcut\" on koro. (Recording cholar shomoy volume key onno kaje lagbe na.)"
            setPadding(0, 16, 0, 8)
        })
        root.addView(Button(this).apply {
            text = "Accessibility settings kholo"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        })

        root.addView(Button(this).apply {
            text = "Start recording"
            setOnClickListener {
                startActivity(Intent(this@MainActivity, CaptureActivity::class.java))
                moveTaskToBack(true)
            }
        })
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun spinner(parent: LinearLayout, label: String, items: List<String>, key: String, def: Int) {
        parent.addView(TextView(this).apply { text = label; textSize = 16f; setPadding(0, 32, 0, 0) })
        val s = Spinner(this)
        s.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, items)
        s.setSelection(prefs.getInt(key, def).coerceIn(0, items.size - 1))
        s.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                prefs.edit().putInt(key, pos).apply()
            }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        parent.addView(s)
    }
}
