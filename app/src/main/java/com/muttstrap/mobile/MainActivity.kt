package com.muttstrap.mobile

import android.app.Activity
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.muttstrap.mobile.ui.UiKit
import org.json.JSONObject
import rikka.shizuku.Shizuku
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val io = Executors.newSingleThreadExecutor()

    private lateinit var rootFrame: FrameLayout
    private lateinit var pageContainer: FrameLayout
    private lateinit var statusDot: View
    private lateinit var statusText: TextView
    private lateinit var statusDetail: TextView
    private lateinit var navRow: LinearLayout
    private lateinit var flagInput: EditText
    private lateinit var flagResult: TextView
    private lateinit var applyButton: Button
    private lateinit var grantButton: Button

    private var currentPage = 0
    private var presetGames: List<PresetGame> = emptyList()
    private var selectedGameTag: String? = null

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == ShizukuRunner.REQUEST_PERMISSION) {
            runOnUiThread {
                refreshShizukuStatus()
                flagResult.text = if (grantResult == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    getString(R.string.shizuku_granted)
                } else {
                    getString(R.string.shizuku_denied)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = UiKit.BG_BASE
        window.navigationBarColor = UiKit.BG_BASE

        rootFrame = FrameLayout(this).apply {
            setBackgroundColor(UiKit.BG_BASE)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
        }
        setBackgroundImage(rootFrame)

        val shell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            )
        }

        shell.addView(buildTitleBar())
        shell.addView(buildStatusBar())

        pageContainer = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f,
            )
        }
        shell.addView(pageContainer)
        shell.addView(buildBottomNav())
        rootFrame.addView(shell)
        setContentView(rootFrame)

        try {
            Shizuku.addRequestPermissionResultListener(permissionListener)
        } catch (_: Exception) {
        }

        loadPresets()
        renderPage(0)
        refreshShizukuStatus()
    }

    override fun onResume() {
        super.onResume()
        if (::statusText.isInitialized) refreshShizukuStatus(keepResult = true)
    }

    override fun onDestroy() {
        ShizukuRunner.removePermissionListener(permissionListener)
        io.shutdownNow()
        super.onDestroy()
    }

    private fun setBackgroundImage(frame: FrameLayout) {
        try {
            assets.open("muttstrap/bg.png").use { input ->
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                val bmp = BitmapFactory.decodeStream(input, null, opts) ?: return
                val drawable = BitmapDrawable(resources, bmp).apply { alpha = 110 }
                val bg = ImageView(this).apply {
                    setImageDrawable(drawable)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT,
                    )
                }
                frame.addView(bg)
            }
        } catch (_: Exception) {
        }
    }

    private fun buildTitleBar(): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(UiKit.dp(this@MainActivity, 16), UiKit.dp(this@MainActivity, 14), UiKit.dp(this@MainActivity, 16), UiKit.dp(this@MainActivity, 10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }

        try {
            assets.open("muttstrap/muttstrap_icon.png").use { input ->
                val bytes = input.readBytes()
                bar.addView(UiKit.centeredLogo(this, bytes, 34).apply {
                    (layoutParams as LinearLayout.LayoutParams).rightMargin = UiKit.dp(this@MainActivity, 10)
                })
            }
        } catch (_: Exception) {
        }

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(UiKit.text(this, "Muttstrap", 20f, UiKit.TEXT, true))
        titleCol.addView(UiKit.text(this, "Android Layer 1 • Shizuku", 11f, UiKit.TEXT_MUTED))
        bar.addView(titleCol)

        bar.addView(UiKit.chip(this, "v1.0.0").apply {
            setTextColor(UiKit.GOLD)
        })
        return bar
    }

    private fun buildStatusBar(): View {
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#CC1A1A1C"))
                setStroke(UiKit.dp(this@MainActivity, 1), UiKit.DIVIDER)
            }
            val h = UiKit.dp(this@MainActivity, 12)
            val v = UiKit.dp(this@MainActivity, 10)
            setPadding(h, v, h, v)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }

        statusDot = UiKit.statusDot(this, false)
        wrap.addView(statusDot)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                leftMargin = UiKit.dp(this@MainActivity, 10)
            }
        }
        statusText = UiKit.text(this, getString(R.string.notice), 12f, UiKit.TEXT_SOFT, true)
        statusDetail = UiKit.text(this, "", 11f, UiKit.TEXT_MUTED)
        col.addView(statusText)
        col.addView(statusDetail)
        wrap.addView(col)

        grantButton = UiKit.darkButton(this, getString(R.string.grant_shizuku)).apply {
            textSize = 11f
            minHeight = UiKit.dp(this@MainActivity, 34)
            (layoutParams as LinearLayout.LayoutParams).rightMargin = 0
            setOnClickListener {
                val requested = ShizukuRunner.requestPermission()
                flagResultIfReady().text = if (requested) getString(R.string.shizuku_waiting) else getString(R.string.shizuku_unavailable)
            }
        }
        wrap.addView(grantButton)
        return wrap
    }

    private fun buildBottomNav(): View {
        navRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply { setColor(Color.parseColor("#F018181A")) }
            setPadding(0, UiKit.dp(this@MainActivity, 6), 0, UiKit.dp(this@MainActivity, 8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        val items = listOf("Home" to 0, "FastFlags" to 1, "Presets" to 2, "Info" to 3)
        items.forEach { (label, index) ->
            navRow.addView(navButton(label, index), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        return navRow
    }

    private fun navButton(label: String, index: Int): View {
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, UiKit.dp(this@MainActivity, 6), 0, 0)
            isClickable = true
            isFocusable = true
            setOnClickListener { renderPage(index) }
        }
        val accent = View(this).apply {
            tag = "accent-$index"
            background = GradientDrawable().apply {
                cornerRadius = UiKit.dp(this@MainActivity, 2).toFloat()
                setColor(if (index == currentPage) UiKit.TEXT else Color.TRANSPARENT)
            }
            layoutParams = LinearLayout.LayoutParams(UiKit.dp(this@MainActivity, 20), UiKit.dp(this@MainActivity, 3)).apply {
                bottomMargin = UiKit.dp(this@MainActivity, 6)
            }
        }
        val text = UiKit.text(this, label, 11f, if (index == currentPage) UiKit.TEXT else UiKit.TEXT_MUTED, index == currentPage).apply {
            tag = "nav-$index"
            gravity = Gravity.CENTER_HORIZONTAL
        }
        wrap.addView(accent)
        wrap.addView(text)
        return wrap
    }

    private fun updateNav() {
        for (i in 0 until navRow.childCount) {
            val wrap = navRow.getChildAt(i) as? LinearLayout ?: continue
            val accent = wrap.findViewWithTag<View>("accent-$i")
            val text = wrap.findViewWithTag<TextView>("nav-$i")
            val active = i == currentPage
            (accent?.background as? GradientDrawable)?.setColor(if (active) UiKit.TEXT else Color.TRANSPARENT)
            text?.setTextColor(if (active) UiKit.TEXT else UiKit.TEXT_MUTED)
            text?.setTypeface(text.typeface, if (active) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
        }
    }

    private fun renderPage(index: Int) {
        currentPage = index
        pageContainer.removeAllViews()
        val page = when (index) {
            0 -> homePage()
            1 -> fastFlagsPage()
            2 -> presetsPage()
            else -> infoPage()
        }
        pageContainer.addView(page)
        if (::navRow.isInitialized) updateNav()
    }

    private fun scrollWrap(content: LinearLayout): ScrollView = ScrollView(this).apply {
        isFillViewport = true
        layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT,
        )
        content.setPadding(
            UiKit.dp(this@MainActivity, 16),
            UiKit.dp(this@MainActivity, 12),
            UiKit.dp(this@MainActivity, 16),
            UiKit.dp(this@MainActivity, 24),
        )
        addView(content)
    }

    private fun homePage(): View {
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(UiKit.header(this, "Home", "Write Roblox FastFlags on Android through Shizuku. No root required in the app."))

        val statusCard = UiKit.card(this)
        statusCard.addView(UiKit.text(this, "Shizuku status", 15f, UiKit.TEXT, true))
        statusCard.addView(UiKit.text(this, "Muttstrap uses the same external flag file as other Android flag tools.", 12f, UiKit.TEXT_MUTED).apply {
            setPadding(0, UiKit.dp(this@MainActivity, 4), 0, UiKit.dp(this@MainActivity, 10))
        })
        val shizukuState = UiKit.text(this, "", 13f, UiKit.TEXT_SOFT)
        shizukuState.tag = "home-shizuku"
        statusCard.addView(shizukuState)
        statusCard.addView(UiKit.spacer(this, 10))
        val row = UiKit.horizontal(this)
        row.addView(UiKit.darkButton(this, "Check Shizuku").apply { setOnClickListener { refreshShizukuStatus() } })
        row.addView(UiKit.darkButton(this, "Open Shizuku").apply { setOnClickListener { openPackage("moe.shizuku.privileged.api") } })
        statusCard.addView(row)
        content.addView(statusCard)

        val quick = UiKit.card(this)
        quick.addView(UiKit.text(this, "Quick actions", 15f, UiKit.TEXT, true))
        quick.addView(UiKit.spacer(this, 8))
        val actions = UiKit.horizontal(this)
        actions.addView(UiKit.primaryButton(this, "Open FastFlags").apply { setOnClickListener { renderPage(1) } })
        actions.addView(UiKit.darkButton(this, "Browse Presets").apply { setOnClickListener { renderPage(2) } })
        quick.addView(actions)
        quick.addView(UiKit.spacer(this, 8))
        quick.addView(UiKit.darkButton(this, "Launch Roblox").apply { setOnClickListener { openPackage("com.roblox.client") } })
        content.addView(quick)

        val target = UiKit.card(this)
        target.addView(UiKit.text(this, "Target", 15f, UiKit.TEXT, true))
        target.addView(UiKit.text(this, "/data/local/tmp/ClientAppSettings.json", 12f, UiKit.GOLD, mono = true).apply {
            setPadding(0, UiKit.dp(this@MainActivity, 8), 0, UiKit.dp(this@MainActivity, 8))
        })
        target.addView(UiKit.text(this, "Roblox reads this file at launch. Applying force-stops Roblox and relaunches it. A one-time backup is kept at .muttstrap-backup.", 12f, UiKit.TEXT_MUTED))
        content.addView(target)

        refreshHomeShizuku(shizukuState)
        return scrollWrap(content)
    }

    private fun fastFlagsPage(): View {
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(UiKit.header(this, "FastFlags", "Edit JSON, apply through Shizuku, export to app storage."))

        val editorCard = UiKit.card(this)
        editorCard.addView(UiKit.text(this, "ClientAppSettings.json", 15f, UiKit.TEXT, true))
        editorCard.addView(UiKit.text(this, "Values are normalized to strings. Booleans become True/False. Invalid values are dropped.", 12f, UiKit.TEXT_MUTED).apply {
            setPadding(0, UiKit.dp(this@MainActivity, 4), 0, UiKit.dp(this@MainActivity, 10))
        })

        if (!::flagInput.isInitialized) {
            flagInput = EditText(this).apply {
                setText(getString(R.string.default_flags))
                setTextColor(UiKit.TEXT_SOFT)
                setHintTextColor(UiKit.TEXT_DIM)
                setBackgroundColor(UiKit.INPUT_BG)
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12f)
                typeface = android.graphics.Typeface.MONOSPACE
                minLines = 10
                gravity = Gravity.TOP or Gravity.START
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                setHorizontallyScrolling(true)
                val p = UiKit.dp(this@MainActivity, 12)
                setPadding(p, p, p, p)
            }
        } else {
            (flagInput.parent as? ViewGroup)?.removeView(flagInput)
        }
        editorCard.addView(flagInput)
        content.addView(editorCard)

        val actionCard = UiKit.card(this)
        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        applyButton = UiKit.primaryButton(this, getString(R.string.apply_layer1)).apply {
            setOnClickListener { applyFlags() }
        }
        buttons.addView(applyButton)
        buttons.addView(UiKit.darkButton(this, "Export only").apply { setOnClickListener { exportOnly() } })
        buttons.addView(UiKit.darkButton(this, "Clear").apply {
            (layoutParams as LinearLayout.LayoutParams).rightMargin = 0
            setOnClickListener { flagInput.setText("{}") }
        })
        actionCard.addView(buttons)

        if (!::flagResult.isInitialized) {
            flagResult = UiKit.text(this, getString(R.string.shizuku_required), 12f, UiKit.TEXT_MUTED).apply {
                setPadding(0, UiKit.dp(this@MainActivity, 12), 0, 0)
            }
        } else {
            (flagResult.parent as? ViewGroup)?.removeView(flagResult)
        }
        actionCard.addView(flagResult)
        content.addView(actionCard)

        refreshShizukuStatus(keepResult = true)
        return scrollWrap(content)
    }

    private fun presetsPage(): View {
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(UiKit.header(this, "Presets", "Built-in preset catalog from the original Muttstrap assets. Tap a preset to load it into the editor."))

        if (presetGames.isEmpty()) {
            val loading = UiKit.card(this)
            loading.addView(UiKit.text(this, "Loading preset catalog…", 13f, UiKit.TEXT_MUTED))
            content.addView(loading)
            return scrollWrap(content)
        }

        val gameRow = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = UiKit.dp(this@MainActivity, 8) }
        }
        val chips = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        presetGames.forEach { game ->
            val selected = game.gameTag == selectedGameTag
            val chip = UiKit.chip(this, game.gameName).apply {
                setTextColor(if (selected) UiKit.BG_BASE else UiKit.TEXT_SOFT)
                background = UiKit.rounded(if (selected) UiKit.LIGHT_BTN else UiKit.PILL, if (selected) null else UiKit.DARK_BTN_BORDER, 14)
                setOnClickListener {
                    selectedGameTag = game.gameTag
                    renderPage(2)
                }
            }
            chips.addView(chip)
        }
        gameRow.addView(chips)
        content.addView(gameRow)

        val selected = presetGames.firstOrNull { it.gameTag == selectedGameTag } ?: presetGames.first()
        selectedGameTag = selected.gameTag

        val card = UiKit.card(this)
        card.addView(UiKit.text(this, selected.gameName, 16f, UiKit.TEXT, true))
        card.addView(UiKit.text(this, "${selected.items.size} presets available", 12f, UiKit.TEXT_MUTED).apply {
            setPadding(0, UiKit.dp(this@MainActivity, 2), 0, UiKit.dp(this@MainActivity, 8))
        })

        selected.items.forEach { item ->
            val rowCard = UiKit.innerCard(this)
            rowCard.addView(UiKit.text(this, item.label, 14f, UiKit.TEXT, true))
            rowCard.addView(UiKit.text(this, item.presetId, 11f, UiKit.TEXT_DIM, mono = true))
            val actions = UiKit.horizontal(this).apply {
                setPadding(0, UiKit.dp(this@MainActivity, 8), 0, 0)
            }
            actions.addView(UiKit.primaryButton(this, "Load in editor").apply {
                minHeight = UiKit.dp(this@MainActivity, 36)
                textSize = 11f
                setOnClickListener { loadPreset(item) }
            })
            actions.addView(UiKit.darkButton(this, "Apply now").apply {
                minHeight = UiKit.dp(this@MainActivity, 36)
                textSize = 11f
                setOnClickListener { loadPreset(item, applyNow = true) }
            })
            rowCard.addView(actions)
            card.addView(rowCard)
        }
        content.addView(card)
        return scrollWrap(content)
    }

    private fun infoPage(): View {
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(UiKit.header(this, "Info", "What this build is, and what it is not."))

        val about = UiKit.card(this)
        about.addView(UiKit.text(this, "Muttstrap Mobile", 16f, UiKit.TEXT, true))
        about.addView(UiKit.text(this, "Android Layer 1 FastFlag writer using Shizuku. The original Windows Muttstrap source is preserved in reference/upstream for attribution and future porting work.", 12f, UiKit.TEXT_MUTED).apply {
            setPadding(0, UiKit.dp(this@MainActivity, 8), 0, 0)
        })
        content.addView(about)

        val works = UiKit.card(this)
        works.addView(UiKit.text(this, "Implemented", 15f, UiKit.SUCCESS, true))
        listOf(
            "Shizuku permission/status/UID UI",
            "FastFlag JSON editor + normalization",
            "Write /data/local/tmp/ClientAppSettings.json",
            "Backup, chmod/chcon, atomic move, size check",
            "Roblox force-stop + relaunch",
            "Bundled preset catalog from original assets",
            "Debug APK build, unit tests, lint, CI",
        ).forEach { works.addView(bullet(it)) }
        content.addView(works)

        val missing = UiKit.card(this)
        missing.addView(UiKit.text(this, "Not implemented / not verified", 15f, UiKit.DANGER, true))
        listOf(
            "Full Windows Muttstrap UI/feature parity",
            "Layer 2 live memory injection (Windows-only)",
            "On-device Roblox flag effect verification in this environment",
            "Roblox allowlist / server-side flag override behavior",
            "Mods, macros, account tools, optimizer, multi-instance, protocol handlers",
        ).forEach { missing.addView(bullet(it, UiKit.TEXT_MUTED)) }
        content.addView(missing)

        val safety = UiKit.card(this)
        safety.addView(UiKit.text(this, "Safety", 15f, UiKit.GOLD, true))
        safety.addView(UiKit.text(this, "Do not paste secrets into chat. Keep the Shizuku permission limited to this app. Debug APKs are installable for testing; release builds need your own signing key.", 12f, UiKit.TEXT_MUTED).apply {
            setPadding(0, UiKit.dp(this@MainActivity, 8), 0, 0)
        })
        content.addView(safety)
        return scrollWrap(content)
    }

    private fun bullet(text: String, color: Int = UiKit.TEXT_SOFT): View = UiKit.text(this, "• $text", 12f, color).apply {
        setPadding(0, UiKit.dp(this@MainActivity, 4), 0, 0)
    }

    private fun flagResultIfReady(): TextView {
        if (!::flagResult.isInitialized) {
            flagResult = UiKit.text(this, "", 12f, UiKit.TEXT_MUTED)
        }
        return flagResult
    }

    private fun refreshHomeShizuku(target: TextView? = null) {
        val status = ShizukuRunner.status(this)
        val msg = buildString {
            append(status.describe())
            if (status.binderRunning) {
                append("\nUID ").append(status.uid)
                append(" • permission ").append(if (status.permissionGranted) "granted" else "not granted")
            }
        }
        target?.text = msg
        pageContainer.findViewWithTag<TextView>("home-shizuku")?.text = msg
    }

    private fun refreshShizukuStatus(keepResult: Boolean = false) {
        val status = ShizukuRunner.status(this)
        statusText.text = status.describe()
        statusDetail.text = if (status.binderRunning) {
            "UID ${status.uid} • permission ${if (status.permissionGranted) "granted" else "not granted"}"
        } else {
            "Target: /data/local/tmp/ClientAppSettings.json"
        }
        statusDot.background = UiKit.rounded(if (status.ready) UiKit.SUCCESS else UiKit.DANGER, null, 10)
        grantButton.isEnabled = status.binderRunning && !status.preV11 && !status.permissionGranted
        if (::applyButton.isInitialized) applyButton.isEnabled = status.ready
        refreshHomeShizuku()
        if (!keepResult && ::flagResult.isInitialized && !status.ready) {
            flagResult.text = getString(R.string.shizuku_required)
        }
    }

    private fun applyFlags() {
        if (!::flagInput.isInitialized) return
        applyButton.isEnabled = false
        flagResult.text = getString(R.string.applying)
        val json = flagInput.text.toString()
        io.execute {
            val result = Layer1Applier.apply(this, json, restartRoblox = true)
            runOnUiThread {
                flagResult.text = formatResult(result)
                applyButton.isEnabled = true
                refreshShizukuStatus(keepResult = true)
            }
        }
    }

    private fun exportOnly() {
        if (!::flagInput.isInitialized) return
        io.execute {
            val text = try {
                val normalized = Layer1Applier.normalizeFlags(flagInput.text.toString()).toString(2)
                val file = Layer1Applier.exportOnly(this, normalized)
                "Exported normalized JSON to:\n${file.absolutePath}"
            } catch (e: Exception) {
                "Invalid JSON: ${e.message}"
            }
            runOnUiThread { flagResultIfReady().text = text }
        }
    }

    private fun formatResult(result: Layer1Applier.Result): String = buildString {
        append(getString(if (result.ok) R.string.result_ok else R.string.result_failed))
        append("\n")
        append(result.message)
        append("\n").append(getString(R.string.label_target, result.targetPath))
        append("\n").append(getString(R.string.label_export, result.exportedPath))
        append("\n").append(getString(R.string.label_backup, result.backupPath))
        append("\n").append(getString(R.string.label_uid, result.shizukuUid))
    }

    private fun loadPresets() {
        io.execute {
            val loaded = try {
                PresetCatalog.load(this)
            } catch (_: Exception) {
                emptyList()
            }
            runOnUiThread {
                presetGames = loaded
                if (selectedGameTag == null) selectedGameTag = loaded.firstOrNull()?.gameTag
                if (currentPage == 2) renderPage(2)
            }
        }
    }

    private fun loadPreset(item: PresetItem, applyNow: Boolean = false) {
        io.execute {
            val resultText = try {
                val json = PresetCatalog.readAsFlagJson(this, item)
                runOnUiThread {
                    if (!::flagInput.isInitialized) flagInput = EditText(this)
                    flagInput.setText(json)
                    flagResultIfReady().text = "Loaded preset: ${item.gameName} / ${item.label}"
                    renderPage(1)
                }
                if (applyNow) {
                    val applied = Layer1Applier.apply(this, json, restartRoblox = true)
                    formatResult(applied)
                } else {
                    null
                }
            } catch (e: Exception) {
                "Could not load preset: ${e.message}"
            }
            if (resultText != null) {
                runOnUiThread {
                    flagResultIfReady().text = resultText
                    refreshShizukuStatus(keepResult = true)
                }
            }
        }
    }

    private fun openPackage(pkg: String) {
        val intent = packageManager.getLaunchIntentForPackage(pkg)
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        } else {
            flagResultIfReady().text = if (pkg == "com.roblox.client") {
                getString(R.string.roblox_missing)
            } else {
                "$pkg is not installed."
            }
        }
    }
}
