package com.muttstrap.mobile

import android.app.Activity
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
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

        val flagsInput = EditText(this).apply {
            setText(
                """{
  "FFlagDebugDisplayFPS": "True",
  "FIntRobloxGuiBlurIntensity": "0"
}""",
            )
            minLines = 8
            gravity = android.view.Gravity.TOP
            setSingleLine(false)
            setHorizontallyScrolling(false)
        }
        root.addView(flagsInput)

        val status = TextView(this).apply {
            text = getString(R.string.notice)
            textSize = 14f
            setPadding(0, 24, 0, 12)
        }

        root.addView(Button(this).apply {
            text = getString(R.string.apply_layer1)
            setOnClickListener {
                val result = Layer1Applier.apply(
                    context = this@MainActivity,
                    flagsJson = flagsInput.text.toString(),
                    restartRoblox = true,
                )
                status.text = buildString {
                    append(if (result.ok) "OK" else "FAILED")
                    append("\n")
                    append(result.message)
                    append("\nTarget: ").append(result.targetPath)
                    append("\nExport: ").append(result.exportedPath)
                    append("\nBackup: ").append(result.backupPath)
                }
            }
        })

        root.addView(Button(this).apply {
            text = getString(R.string.open_roblox)
            setOnClickListener {
                val intent = packageManager.getLaunchIntentForPackage("com.roblox.client")
                if (intent != null) startActivity(intent)
            }
        })

        root.addView(status)

        val scroll = ScrollView(this).apply { addView(root) }
        setContentView(scroll)
    }
}
