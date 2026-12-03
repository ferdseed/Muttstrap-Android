package com.muttstrap.mobile

import android.app.Activity
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import rikka.shizuku.Shizuku
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val io = Executors.newSingleThreadExecutor()
    private lateinit var statusView: TextView
    private lateinit var resultView: TextView
    private lateinit var applyButton: Button
    private lateinit var grantButton: Button

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == ShizukuRunner.REQUEST_PERMISSION) {
            runOnUiThread {
                refreshShizukuStatus()
                if (grantResult == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    resultView.text = getString(R.string.shizuku_granted)
                } else {
                    resultView.text = getString(R.string.shizuku_denied)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
        }

        root.addView(TextView(this).apply {
            text = getString(R.string.title)
            textSize = 24f
        })

        root.addView(TextView(this).apply {
            text = getString(R.string.subtitle)
            textSize = 16f
            setPadding(0, 12, 0, 12)
        })

        statusView = TextView(this).apply {
            text = getString(R.string.notice)
            textSize = 14f
            setPadding(0, 0, 0, 16)
        }
        root.addView(statusView)

        val flagsInput = EditText(this).apply {
            setText(getString(R.string.default_flags))
            minLines = 8
            gravity = android.view.Gravity.TOP
            setSingleLine(false)
            setHorizontallyScrolling(false)
        }
        root.addView(flagsInput)

        root.addView(Button(this).apply {
            text = getString(R.string.check_shizuku)
            setOnClickListener { refreshShizukuStatus() }
        })

        grantButton = Button(this).apply {
            text = getString(R.string.grant_shizuku)
            setOnClickListener {
                val requested = ShizukuRunner.requestPermission()
                resultView.text = if (requested) {
                    getString(R.string.shizuku_waiting)
                } else {
                    getString(R.string.shizuku_unavailable)
                }
            }
        }
        root.addView(grantButton)

        applyButton = Button(this).apply {
            text = getString(R.string.apply_layer1)
            setOnClickListener {
                applyButton.isEnabled = false
                resultView.text = getString(R.string.applying)
                val json = flagsInput.text.toString()
                io.execute {
                    val result = Layer1Applier.apply(
                        context = this@MainActivity,
                        flagsJson = json,
                        restartRoblox = true,
                    )
                    runOnUiThread {
                        resultView.text = buildString {
                            append(getString(if (result.ok) R.string.result_ok else R.string.result_failed))
                            append("\n")
                            append(result.message)
                            append("\n").append(getString(R.string.label_target, result.targetPath))
                            append("\n").append(getString(R.string.label_export, result.exportedPath))
                            append("\n").append(getString(R.string.label_backup, result.backupPath))
                            append("\n").append(getString(R.string.label_uid, result.shizukuUid))
                        }
                        applyButton.isEnabled = true
                        refreshShizukuStatus(keepResult = true)
                    }
                }
            }
        }
        root.addView(applyButton)

        root.addView(Button(this).apply {
            text = getString(R.string.open_roblox)
            setOnClickListener {
                val intent = packageManager.getLaunchIntentForPackage("com.roblox.client")
                if (intent != null) {
                    startActivity(intent)
                } else {
                    resultView.text = getString(R.string.roblox_missing)
                }
            }
        })

        resultView = TextView(this).apply {
            text = ""
            textSize = 14f
            setPadding(0, 16, 0, 12)
        }
        root.addView(resultView)

        val scroll = ScrollView(this).apply { addView(root) }
        setContentView(scroll)

        try {
            Shizuku.addRequestPermissionResultListener(permissionListener)
        } catch (_: Exception) {
        }
        refreshShizukuStatus()
    }

    override fun onResume() {
        super.onResume()
        if (::statusView.isInitialized) refreshShizukuStatus(keepResult = true)
    }

    override fun onDestroy() {
        ShizukuRunner.removePermissionListener(permissionListener)
        io.shutdownNow()
        super.onDestroy()
    }

    private fun refreshShizukuStatus(keepResult: Boolean = false) {
        val status = ShizukuRunner.status(this)
        statusView.text = buildString {
            append(status.describe())
            if (status.binderRunning) {
                append("\n").append(
                    getString(
                        R.string.status_uid_line,
                        status.uid,
                        getString(
                            if (status.permissionGranted) R.string.permission_granted
                            else R.string.permission_not_granted,
                        ),
                    ),
                )
            }
        }
        grantButton.isEnabled = status.binderRunning && !status.preV11 && !status.permissionGranted
        applyButton.isEnabled = status.ready
        if (!keepResult && !status.ready) {
            resultView.text = getString(R.string.shizuku_required)
        }
    }
}
