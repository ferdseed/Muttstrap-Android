package com.muttstrap.mobile

import android.app.Activity
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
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
import android.widget.Toast
import com.muttstrap.mobile.ui.UiKit
import org.json.JSONObject
import rikka.shizuku.Shizuku
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val io = Executors.newSingleThreadExecutor()

    private lateinit var rootFrame: FrameLayout
    private lateinit var pageContainer: FrameLayout
    private lateinit var drawer: LinearLayout
    private lateinit var scrim: View
    private lateinit var footerDot: View
    private lateinit var footerStatus: TextView
    private lateinit var footerFlags: TextView
    private lateinit var flagInput: EditText

    private var currentPage = 0
    private var presetGames: List<PresetGame> = emptyList()
    private var selectedGameTag: String? = null
    private var lastResult: String = ""
    private var shizukuStatus: ShizukuRunner.Status? = null

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == ShizukuRunner.REQUEST_PERMISSION) {
            runOnUiThread {
                refreshShizukuStatus()
                if (grantResult == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    setFooter("Shizuku access granted", false)
                } else {
                    setFooter("Shizuku access denied", true)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = UiKit.BG_BASE
        window.navigationBarColor = UiKit.BG_BASE

        rootFrame = FrameLayout(this).apply { setBackgroundColor(UiKit.BG_BASE) }
        setBackgroundImage(rootFrame)

        val shell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            )
        }
        shell.addView(buildTitleBar())
        pageContainer = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        shell.addView(pageContainer)
        shell.addView(buildFooter())
        rootFrame.addView(shell)

        buildDrawer()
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
        if (::footerStatus.isInitialized) refreshShizukuStatus(keepResult = true)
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
                frame.addView(ImageView(this).apply {
                    setImageDrawable(BitmapDrawable(resources, bmp).apply { alpha = 105 })
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT,
                    )
                })
            }
        } catch (_: Exception) {
        }
    }

    private fun buildTitleBar(): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(8))
        }

        bar.addView(UiKit.text(this, "\u2630", 22f, UiKit.TEXT).apply {
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(40)).apply { rightMargin = dp(6) }
            isClickable = true
            setOnClickListener { openDrawer() }
        })

        try {
            assets.open("muttstrap/muttstrap_icon.png").use { input ->
                bar.addView(UiKit.centeredLogo(this, input.readBytes(), 30).apply {
                    (layoutParams as LinearLayout.LayoutParams).rightMargin = dp(8)
                })
            }
        } catch (_: Exception) {
        }

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(UiKit.text(this, "Muttstrap", 18f, UiKit.TEXT, true))
        titleCol.addView(UiKit.text(this, "Android \u2022 Layer 1", 10f, UiKit.TEXT_MUTED))
        bar.addView(titleCol)

        bar.addView(UiKit.chip(this, "v1.0.0").apply { setTextColor(UiKit.GOLD) })
        return bar
    }

    private fun buildFooter(): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply { setColor(Color.parseColor("#F018181A")) }
            setPadding(dp(14), dp(8), dp(14), dp(8))
        }

        val info = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        footerDot = UiKit.statusDot(this, false, 9)
        info.addView(footerDot)
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), 0, dp(8), 0)
        }
        footerStatus = UiKit.text(this, "Checking Shizuku\u2026", 11f, UiKit.TEXT_SOFT, true).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        footerFlags = UiKit.text(this, "0 flags", 10f, UiKit.TEXT_MUTED)
        texts.addView(footerStatus)
        texts.addView(footerFlags)
        info.addView(texts)
        bar.addView(info)

        bar.addView(UiKit.lightButton(this, "Save").apply {
            textSize = 11f
            minHeight = dp(36)
            setPadding(dp(12), 0, dp(12), 0)
            setOnClickListener { exportOnly() }
        })

        bar.addView(UiKit.primaryButton(this, "Save and Launch").apply {
            textSize = 11f
            minHeight = dp(36)
            setPadding(dp(12), 0, dp(12), 0)
            (layoutParams as LinearLayout.LayoutParams).rightMargin = 0
            setOnClickListener { applyFlags() }
        })
        return bar
    }

    private fun buildDrawer() {
        scrim = View(this).apply {
            setBackgroundColor(Color.parseColor("#99000000"))
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            )
            setOnClickListener { closeDrawer() }
        }
        rootFrame.addView(scrim)

        drawer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = UiKit.rounded(Color.parseColor("#F01D1D20"), null, 0)
            layoutParams = FrameLayout.LayoutParams(dp(280), FrameLayout.LayoutParams.MATCH_PARENT, Gravity.START)
            translationX = -dp(280).toFloat()
            visibility = View.INVISIBLE
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(10))
        }
        try {
            assets.open("muttstrap/muttstrap_icon.png").use { input ->
                header.addView(UiKit.centeredLogo(this, input.readBytes(), 28).apply {
                    (layoutParams as LinearLayout.LayoutParams).rightMargin = dp(10)
                })
            }
        } catch (_: Exception) {
        }
        header.addView(UiKit.text(this, "Muttstrap", 17f, UiKit.TEXT, true))
        drawer.addView(header)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            isVerticalScrollBarEnabled = false
        }
        val rail = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, dp(12), dp(12))
        }

        rail.addView(UiKit.sectionLabel(this, "Play"))
        navItem(rail, "Home", 0)
        navItem(rail, "Shop", 1)

        rail.addView(UiKit.sectionLabel(this, "Core"))
        navItem(rail, "Integrations", 2)
        navItem(rail, "Global", 3)
        navItem(rail, "Mods", 4)

        rail.addView(UiKit.sectionLabel(this, "Configure"))
        navItem(rail, "FastFlag", 5)
        navItem(rail, "Preset Flags", 6)
        navItem(rail, "FastFlag Settings", 7)
        navItem(rail, "Macro", 8)
        navItem(rail, "Optimizer", 9)

        rail.addView(UiKit.sectionLabel(this, "Injection"))
        navItem(rail, "Console", 10)

        rail.addView(UiKit.spacer(this, 10))
        navItem(rail, "Appearance", 11)
        navItem(rail, "Settings", 12)
        navItem(rail, "About", 13)

        scroll.addView(rail)
        drawer.addView(scroll)
        rootFrame.addView(drawer)
    }

    private fun navItem(parent: LinearLayout, label: String, page: Int) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(9), dp(12), dp(9))
            isClickable = true
            setOnClickListener {
                closeDrawer()
                renderPage(page)
            }
        }
        val active = currentPage == page
        row.background = UiKit.rounded(
            if (active) UiKit.PILL else Color.TRANSPARENT,
            null,
            6,
        )
        row.addView(UiKit.text(this, label, 13f, if (active) UiKit.TEXT else UiKit.TEXT_SOFT, active))
        parent.addView(row)
    }

    private fun openDrawer() {
        drawer.visibility = View.VISIBLE
        scrim.visibility = View.VISIBLE
        scrim.bringToFront()
        drawer.bringToFront()
        drawer.animate().translationX(0f).setDuration(180).start()
    }

    private fun closeDrawer() {
        drawer.animate().translationX(-dp(280).toFloat()).setDuration(160).withEndAction {
            drawer.visibility = View.INVISIBLE
            scrim.visibility = View.GONE
        }.start()
    }

    private fun renderPage(index: Int) {
        currentPage = index
        pageContainer.removeAllViews()
        val page = when (index) {
            0 -> homePage()
            1 -> stubPage("Shop", "Preset and mod shop", "The Muttstrap shop is a Windows-only storefront and is not wired into the Android build.")
            2 -> stubPage("Integrations", "Discord and account integrations", "Desktop integrations such as Discord RPC and account switching are not implemented on Android.")
            3 -> stubPage("Global", "Global flag settings", "Global and per-place flag sets are not split on Android yet. Use the FastFlag editor for one shared ClientAppSettings.json.")
            4 -> stubPage("Mods", "Layer 2 mod injection", "Mods need live memory injection. Layer 2 is Windows-only and deliberately not ported; the Android build only writes Layer 1 flags.")
            5 -> fastFlagsPage()
            6 -> presetsPage()
            7 -> stubPage("FastFlag Settings", "Sync and importer options", "Flag sync, importer and FFM settings are not implemented in the Android build.")
            8 -> stubPage("Macro", "Input automation", "Macros rely on Windows input injection and are not available on Android.")
            9 -> stubPage("Optimizer", "System tweaks", "The optimizer changes Windows services, registry keys and Roblox packages. None of that applies to Android.")
            10 -> stubPage("Console", "Live flag console", "The console reads and writes live Roblox memory through Layer 2. That path is not implemented on Android.")
            11 -> appearancePage()
            12 -> settingsPage()
            else -> aboutPage()
        }
        pageContainer.addView(page)
        rebuildDrawer()
        refreshShizukuStatus(keepResult = true)
    }

    private fun rebuildDrawer() {
        rootFrame.removeView(drawer)
        rootFrame.removeView(scrim)
        buildDrawer()
    }

    private fun scrollWrap(content: LinearLayout): ScrollView = ScrollView(this).apply {
        isFillViewport = true
        content.setPadding(dp(16), dp(10), dp(16), dp(28))
        addView(content)
    }

    // ---------------------------------------------------------------- pages

    private fun homePage(): View {
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(UiKit.header(this, "Home", "Roblox FastFlags on Android through Shizuku. No root in the app."))

        val hero = UiKit.card(this)
        val heroRow = UiKit.horizontal(this)
        try {
            assets.open("muttstrap/muttstrap_logo.png").use { input ->
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                val bitmap = BitmapFactory.decodeStream(input, null, opts)
                if (bitmap != null) {
                    heroRow.addView(ImageView(this).apply {
                        setImageBitmap(bitmap)
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        layoutParams = LinearLayout.LayoutParams(0, dp(64), 1f)
                    })
                }
            }
        } catch (_: Exception) {
        }
        hero.addView(heroRow)
        hero.addView(UiKit.text(this, "FastFlags, presets and a clean launch flow \u2014 built for Android.", 12f, UiKit.TEXT_MUTED).apply {
            setPadding(0, dp(10), 0, dp(12))
        })
        val shizukuLine = UiKit.text(this, "", 12f, UiKit.TEXT_SOFT, true)
        shizukuLine.tag = "home-shizuku"
        hero.addView(shizukuLine)
        hero.addView(UiKit.spacer(this, 10))
        val heroActions = UiKit.horizontal(this)
        heroActions.addView(UiKit.primaryButton(this, "Launch Roblox").apply { setOnClickListener { openPackage("com.roblox.client") } })
        heroActions.addView(UiKit.darkButton(this, "Open Shizuku").apply { setOnClickListener { openPackage("moe.shizuku.privileged.api") } })
        hero.addView(heroActions)
        content.addView(hero)

        val join = UiKit.card(this)
        join.addView(UiKit.text(this, "Join game", 15f, UiKit.TEXT, true))
        join.addView(UiKit.text(this, "Place ID or roblox.com/games link. Opens Roblox directly.", 11f, UiKit.TEXT_MUTED).apply {
            setPadding(0, dp(3), 0, dp(8))
        })
        val placeInput = EditText(this).apply {
            setText("10449761463")
            setTextColor(UiKit.TEXT_SOFT)
            background = UiKit.rounded(UiKit.INPUT_BG, UiKit.DARK_BTN_BORDER, 8)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            inputType = InputType.TYPE_CLASS_TEXT
            maxLines = 1
        }
        join.addView(placeInput)
        join.addView(UiKit.spacer(this, 8))
        join.addView(UiKit.primaryButton(this, "Play").apply {
            setOnClickListener { joinGame(placeInput.text.toString()) }
        })
        content.addView(join)

        val tiles = UiKit.card(this)
        tiles.addView(UiKit.text(this, "Game presets", 15f, UiKit.TEXT, true))
        tiles.addView(UiKit.text(this, "Tap a game to open its bundled flag presets.", 11f, UiKit.TEXT_MUTED).apply {
            setPadding(0, dp(3), 0, dp(10))
        })
        val rowScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val featured = listOf(
            "allgame" to "All Game",
            "jailbreak" to "Jailbreak",
            "murdermystery2" to "Murder Mystery 2",
            "forsaken" to "Forsaken",
            "evade" to "Evade",
            "hypershot" to "Hypershot",
        )
        featured.forEach { (tag, name) ->
            row.addView(gameTile(tag, name) {
                selectedGameTag = tag
                renderPage(6)
            })
        }
        rowScroll.addView(row)
        tiles.addView(rowScroll)
        content.addView(tiles)

        refreshHomeStatus(shizukuLine)
        return scrollWrap(content)
    }

    private fun gameTile(tag: String, name: String, onClick: () -> Unit): View {
        val tile = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(dp(104), LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                rightMargin = dp(10)
            }
            isClickable = true
            setOnClickListener { onClick() }
        }
        try {
            assets.open("muttstrap/games/$tag.png").use { input ->
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                val bitmap = BitmapFactory.decodeStream(input, null, opts)
                tile.addView(ImageView(this).apply {
                    setImageBitmap(bitmap)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    layoutParams = LinearLayout.LayoutParams(dp(104), dp(84))
                    background = UiKit.rounded(UiKit.CARD_INNER, UiKit.CARD_BORDER, 8)
                    clipToOutline = true
                })
            }
        } catch (_: Exception) {
            tile.addView(View(this).apply {
                setBackgroundColor(UiKit.CARD_INNER)
                layoutParams = LinearLayout.LayoutParams(dp(104), dp(84))
            })
        }
        tile.addView(UiKit.text(this, name, 11f, UiKit.TEXT_SOFT, true).apply {
            setPadding(0, dp(5), 0, 0)
            maxLines = 2
        })
        return tile
    }

    private fun fastFlagsPage(): View {
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(UiKit.header(this, "FastFlag", "Layer 1: write ClientAppSettings.json through Shizuku."))

        val editorCard = UiKit.card(this)
        editorCard.addView(UiKit.text(this, "ClientAppSettings.json", 15f, UiKit.TEXT, true))
        editorCard.addView(UiKit.text(this, "Booleans become True/False, numbers become strings, invalid entries are dropped. Target: /data/local/tmp/ClientAppSettings.json", 11f, UiKit.TEXT_MUTED).apply {
            setPadding(0, dp(4), 0, dp(10))
        })
        if (!::flagInput.isInitialized) {
            ensureFlagInput()
        } else {
            (flagInput.parent as? ViewGroup)?.removeView(flagInput)
        }
        editorCard.addView(flagInput)
        content.addView(editorCard)

        if (lastResult.isNotEmpty()) {
            val resultCard = UiKit.card(this)
            resultCard.addView(UiKit.text(this, lastResult, 11f, UiKit.TEXT_MUTED, mono = false))
            content.addView(resultCard)
        }

        val actions = UiKit.card(this)
        actions.addView(UiKit.text(this, "Shizuku", 14f, UiKit.TEXT, true))
        val statusLine = UiKit.text(this, "", 12f, UiKit.TEXT_SOFT)
        statusLine.tag = "ff-shizuku"
        actions.addView(statusLine)
        actions.addView(UiKit.spacer(this, 8))
        val row = UiKit.horizontal(this)
        row.addView(UiKit.darkButton(this, "Check").apply { setOnClickListener { refreshShizukuStatus() } })
        row.addView(UiKit.darkButton(this, "Grant access").apply {
            setOnClickListener {
                if (!ShizukuRunner.requestPermission()) {
                    Toast.makeText(this@MainActivity, R.string.shizuku_unavailable, Toast.LENGTH_SHORT).show()
                }
            }
        })
        row.addView(UiKit.darkButton(this, "Clear").apply {
            (layoutParams as LinearLayout.LayoutParams).rightMargin = 0
            setOnClickListener { flagInput.setText("{}") }
        })
        actions.addView(row)
        content.addView(actions)

        refreshShizukuStatus(keepResult = true)
        updateFlagCount(flagInput.text.toString())
        return scrollWrap(content)
    }

    private fun presetsPage(): View {
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(UiKit.header(this, "Preset Flags", "Bundled presets from the original Muttstrap assets. Tap one to edit it."))

        if (presetGames.isEmpty()) {
            val loading = UiKit.card(this)
            loading.addView(UiKit.text(this, "Loading preset catalog\u2026", 13f, UiKit.TEXT_MUTED))
            content.addView(loading)
            return scrollWrap(content)
        }

        val gameRow = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
        }
        val chips = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        presetGames.forEach { game ->
            val selected = game.gameTag == selectedGameTag
            chips.addView(UiKit.chip(this, game.gameName).apply {
                setTextColor(if (selected) UiKit.BG_BASE else UiKit.TEXT_SOFT)
                background = UiKit.rounded(
                    if (selected) UiKit.LIGHT_BTN else UiKit.PILL,
                    if (selected) null else UiKit.DARK_BTN_BORDER,
                    14,
                )
                setOnClickListener {
                    selectedGameTag = game.gameTag
                    renderPage(6)
                }
            })
        }
        gameRow.addView(chips)
        content.addView(gameRow)

        val selected = presetGames.firstOrNull { it.gameTag == selectedGameTag } ?: presetGames.first()
        selectedGameTag = selected.gameTag

        val card = UiKit.card(this)
        card.addView(UiKit.text(this, selected.gameName, 16f, UiKit.TEXT, true))
        card.addView(UiKit.text(this, "${selected.items.size} preset${if (selected.items.size == 1) "" else "s"}", 11f, UiKit.TEXT_MUTED).apply {
            setPadding(0, dp(2), 0, dp(8))
        })
        selected.items.forEach { item ->
            val inner = UiKit.innerCard(this)
            inner.addView(UiKit.text(this, item.label, 14f, UiKit.TEXT, true))
            inner.addView(UiKit.text(this, item.presetId, 11f, UiKit.TEXT_DIM, mono = true))
            val actions = UiKit.horizontal(this).apply { setPadding(0, dp(8), 0, 0) }
            actions.addView(UiKit.primaryButton(this, "Edit").apply {
                textSize = 11f
                minHeight = dp(34)
                setOnClickListener { loadPreset(item, applyNow = false) }
            })
            actions.addView(UiKit.darkButton(this, "Apply").apply {
                textSize = 11f
                minHeight = dp(34)
                setOnClickListener { loadPreset(item, applyNow = true) }
            })
            inner.addView(actions)
            card.addView(inner)
        }
        content.addView(card)
        return scrollWrap(content)
    }

    private fun settingsPage(): View {
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(UiKit.header(this, "Settings", "Shizuku, Roblox and the Android Layer 1 target."))

        val status = ShizukuRunner.status(this)
        val shizuku = UiKit.card(this)
        shizuku.addView(UiKit.text(this, "Shizuku", 15f, UiKit.TEXT, true))
        listOf(
            "Installed" to status.managerInstalled,
            "Running" to status.binderRunning,
            "Permission granted" to status.permissionGranted,
        ).forEach { (label, ok) ->
            val row = UiKit.horizontal(this)
            row.addView(UiKit.text(this, label, 12f, UiKit.TEXT_SOFT).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            row.addView(UiKit.text(this, if (ok) "yes" else "no", 12f, if (ok) UiKit.SUCCESS else UiKit.DANGER, true))
            shizuku.addView(row)
        }
        shizuku.addView(UiKit.text(this, "UID ${status.uid}", 12f, UiKit.TEXT_MUTED).apply {
            setPadding(0, dp(6), 0, 0)
        })
        shizuku.addView(UiKit.spacer(this, 8))
        val buttons = UiKit.horizontal(this)
        buttons.addView(UiKit.darkButton(this, "Check").apply { setOnClickListener { refreshShizukuStatus() } })
        buttons.addView(UiKit.darkButton(this, "Grant").apply {
            setOnClickListener { ShizukuRunner.requestPermission() }
        })
        shizuku.addView(buttons)
        content.addView(shizuku)

        val target = UiKit.card(this)
        target.addView(UiKit.text(this, "Layer 1 target", 15f, UiKit.TEXT, true))
        target.addView(UiKit.text(this, "/data/local/tmp/ClientAppSettings.json", 12f, UiKit.GOLD, mono = true).apply {
            setPadding(0, dp(6), 0, dp(6))
        })
        target.addView(UiKit.text(this, "Backup: /data/local/tmp/ClientAppSettings.json.muttstrap-backup", 11f, UiKit.TEXT_MUTED, mono = true))
        target.addView(UiKit.text(this, "Export copy: app private files/layer1/ClientAppSettings.export.json", 11f, UiKit.TEXT_MUTED).apply {
            setPadding(0, dp(6), 0, 0)
        })
        content.addView(target)

        val roblox = UiKit.card(this)
        roblox.addView(UiKit.text(this, "Roblox", 15f, UiKit.TEXT, true))
        val installed = packageManager.getLaunchIntentForPackage("com.roblox.client") != null
        roblox.addView(UiKit.text(this, if (installed) "com.roblox.client is installed." else "com.roblox.client is not installed.", 12f, if (installed) UiKit.SUCCESS else UiKit.DANGER))
        roblox.addView(UiKit.spacer(this, 8))
        roblox.addView(UiKit.darkButton(this, "Open Roblox").apply { setOnClickListener { openPackage("com.roblox.client") } })
        content.addView(roblox)
        return scrollWrap(content)
    }

    private fun appearancePage(): View {
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(UiKit.header(this, "Appearance", "Muttstrap dark theme, translated from the desktop token set."))
        val card = UiKit.card(this)
        card.addView(UiKit.text(this, "Colors", 15f, UiKit.TEXT, true))
        listOf(
            "Background" to UiKit.BG_BASE,
            "Card" to UiKit.CARD_SOLID,
            "Play / primary" to UiKit.PLAY,
            "Success" to UiKit.SUCCESS,
            "Danger" to UiKit.DANGER,
        ).forEach { (label, color) ->
            val row = UiKit.horizontal(this).apply { setPadding(0, dp(8), 0, 0) }
            row.addView(View(this).apply {
                background = UiKit.rounded(color, UiKit.CARD_BORDER, 7)
                layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply { rightMargin = dp(10) }
            })
            row.addView(UiKit.text(this, label, 12f, UiKit.TEXT_SOFT))
            card.addView(row)
        }
        content.addView(card)

        val note = UiKit.card(this)
        note.addView(UiKit.text(this, "Background art", 15f, UiKit.TEXT, true))
        note.addView(UiKit.text(this, "The original bg.png is used at reduced opacity so cards keep contrast on OLED phones.", 12f, UiKit.TEXT_MUTED).apply {
            setPadding(0, dp(6), 0, 0)
        })
        content.addView(note)
        return scrollWrap(content)
    }

    private fun aboutPage(): View {
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(UiKit.header(this, "About", "Muttstrap Mobile 1.0.0 \u2014 Android Layer 1."))

        val links = UiKit.card(this)
        links.addView(UiKit.text(this, "Original project", 15f, UiKit.TEXT, true))
        links.addView(UiKit.text(this, "Muttstrap 1.0.0 by 4anti \u2014 Windows Rust + Slint. MIT licensed. Source is preserved under reference/upstream.", 12f, UiKit.TEXT_MUTED).apply {
            setPadding(0, dp(6), 0, dp(10))
        })
        links.addView(UiKit.darkButton(this, "Open upstream on GitHub").apply {
            setOnClickListener {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/4anti/Muttstrap")))
            }
        })
        content.addView(links)

        val implemented = UiKit.card(this)
        implemented.addView(UiKit.text(this, "Implemented", 15f, UiKit.SUCCESS, true))
        listOf(
            "Shizuku permission, status and UID",
            "FastFlag JSON editor and normalization",
            "Write, verify, back up and relaunch Roblox",
            "Bundled preset catalog and game shortcuts",
            "Debug APK, unit tests, lint and CI",
        ).forEach { implemented.addView(bullet(it)) }
        content.addView(implemented)

        val missing = UiKit.card(this)
        missing.addView(UiKit.text(this, "Not in this build", 15f, UiKit.DANGER, true))
        listOf(
            "Full Windows page parity (Shop, Mods, Macro, Optimizer, Console)",
            "Layer 2 live memory injection",
            "Roblox account switching and friend/server browser",
            "On-device verification of flag effects",
        ).forEach { missing.addView(bullet(it, UiKit.TEXT_MUTED)) }
        content.addView(missing)

        val honesty = UiKit.card(this)
        honesty.addView(UiKit.text(this, "Verified here", 15f, UiKit.GOLD, true))
        honesty.addView(UiKit.text(this, "APK builds, unit tests pass, lint passes and CI is green. Shizuku and Roblox behavior still needs a real device test.", 12f, UiKit.TEXT_MUTED).apply {
            setPadding(0, dp(6), 0, 0)
        })
        content.addView(honesty)
        return scrollWrap(content)
    }

    private fun stubPage(title: String, subtitle: String, body: String): View {
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(UiKit.header(this, title, subtitle))
        val card = UiKit.card(this)
        card.addView(UiKit.text(this, "Not available on Android", 15f, UiKit.DANGER, true))
        card.addView(UiKit.text(this, body, 12f, UiKit.TEXT_MUTED).apply {
            setPadding(0, dp(8), 0, 0)
        })
        content.addView(card)

        val why = UiKit.card(this)
        why.addView(UiKit.text(this, "Why it is here", 15f, UiKit.TEXT, true))
        why.addView(UiKit.text(this, "The page and its original source stay in the repository so the mobile app mirrors the desktop navigation. Implementing it needs Android-specific APIs, not a direct port.", 12f, UiKit.TEXT_MUTED).apply {
            setPadding(0, dp(8), 0, 0)
        })
        content.addView(why)
        return scrollWrap(content)
    }

    private fun bullet(text: String, color: Int = UiKit.TEXT_SOFT): View =
        UiKit.text(this, "\u2022 $text", 12f, color).apply { setPadding(0, dp(4), 0, 0) }

    private fun ensureFlagInput() {
        if (::flagInput.isInitialized) return
        flagInput = EditText(this).apply {
            setText(getString(R.string.default_flags))
            setTextColor(UiKit.TEXT_SOFT)
            setHintTextColor(UiKit.TEXT_DIM)
            background = UiKit.rounded(UiKit.INPUT_BG, UiKit.DARK_BTN_BORDER, 8)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.MONOSPACE
            minLines = 12
            gravity = Gravity.TOP or Gravity.START
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setHorizontallyScrolling(false)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    updateFlagCount(s?.toString().orEmpty())
                }
            })
        }
    }

    // -------------------------------------------------------------- actions

    private fun joinGame(input: String) {
        val placeId = Regex("""(?:roblox\.com/games/)?(\d{3,})""")
            .find(input.trim())?.groupValues?.getOrNull(1)
        if (placeId == null) {
            Toast.makeText(this, "Enter a numeric place ID or a roblox.com/games link.", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = Uri.parse("roblox://experiences/start?placeId=$placeId")
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: Exception) {
            Toast.makeText(this, "Roblox is not installed or cannot handle that link.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun applyFlags() {
        if (!::flagInput.isInitialized) {
            renderPage(5)
            setFooter("Edit or load flags first", true)
            return
        }
        val json = flagInput.text.toString()
        setFooter("Writing through Shizuku\u2026", false)
        io.execute {
            val result = Layer1Applier.apply(this, json, restartRoblox = true)
            runOnUiThread {
                lastResult = formatResult(result)
                setFooter(
                    if (result.ok) "Flags written \u2014 Roblox relaunched" else "Write failed: ${result.message.lineSequence().firstOrNull().orEmpty()}",
                    !result.ok,
                )
                if (currentPage == 5) renderPage(5)
                refreshShizukuStatus(keepResult = true)
            }
        }
    }

    private fun exportOnly() {
        if (!::flagInput.isInitialized) {
            renderPage(5)
            setFooter("Edit or load flags first", true)
            return
        }
        val json = flagInput.text.toString()
        io.execute {
            val message = try {
                val normalized = Layer1Applier.normalizeFlags(json).toString(2)
                val file = Layer1Applier.exportOnly(this, normalized)
                "Saved normalized JSON to ${file.absolutePath}"
            } catch (e: Exception) {
                "Invalid JSON: ${e.message}"
            }
            runOnUiThread { setFooter(message, message.startsWith("Invalid")) }
        }
    }

    private fun formatResult(result: Layer1Applier.Result): String = buildString {
        append(getString(if (result.ok) R.string.result_ok else R.string.result_failed))
        append("\n").append(result.message)
        append("\n").append(getString(R.string.label_target, result.targetPath))
        append("\n").append(getString(R.string.label_export, result.exportedPath))
        append("\n").append(getString(R.string.label_backup, result.backupPath))
        append("\n").append(getString(R.string.label_uid, result.shizukuUid))
    }

    private fun setFooter(message: String, error: Boolean) {
        footerStatus.text = message
        footerStatus.setTextColor(if (error) UiKit.DANGER else UiKit.TEXT_SOFT)
        footerDot.background = UiKit.rounded(if (error) UiKit.DANGER else UiKit.SUCCESS, null, 9)
    }

    private fun refreshShizukuStatus(keepResult: Boolean = false) {
        val status = ShizukuRunner.status(this)
        shizukuStatus = status
        footerDot.background = UiKit.rounded(if (status.ready) UiKit.SUCCESS else UiKit.DANGER, null, 9)
        footerStatus.text = status.describe()
        footerFlags.text = flagCountText()

        pageContainer.findViewWithTag<TextView>("home-shizuku")?.let { refreshHomeStatus(it) }
        pageContainer.findViewWithTag<TextView>("ff-shizuku")?.let {
            it.text = buildString {
                append(status.describe())
                if (status.binderRunning) append(" (UID ${status.uid})")
            }
        }
        if (!keepResult && lastResult.isNotEmpty() && currentPage == 5) renderPage(5)
    }

    private fun refreshHomeStatus(target: TextView) {
        val status = shizukuStatus ?: ShizukuRunner.status(this)
        target.text = buildString {
            append(status.describe())
            if (status.binderRunning) append("\nUID ${status.uid} \u2022 permission ${if (status.permissionGranted) "granted" else "not granted"}")
        }
    }

    private fun updateFlagCount(json: String) {
        var count = 0
        try {
            val obj = JSONObject(json)
            val keys = obj.keys()
            while (keys.hasNext()) {
                keys.next()
                count++
            }
        } catch (_: Exception) {
            count = 0
        }
        if (::footerFlags.isInitialized) {
            footerFlags.text = "$count flag${if (count == 1) "" else "s"}"
        }
    }

    private fun flagCountText(): String {
        val json = if (::flagInput.isInitialized) flagInput.text.toString() else "{}"
        var count = 0
        try {
            val keys = JSONObject(json).keys()
            while (keys.hasNext()) { keys.next(); count++ }
        } catch (_: Exception) {
        }
        return "$count flag${if (count == 1) "" else "s"}"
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
                if (currentPage == 6) renderPage(6)
            }
        }
    }

    private fun loadPreset(item: PresetItem, applyNow: Boolean) {
        io.execute {
            try {
                val json = PresetCatalog.readAsFlagJson(this, item)
                runOnUiThread {
                    ensureFlagInput()
                    flagInput.setText(json)
                }
                if (applyNow) {
                    val result = Layer1Applier.apply(this, json, restartRoblox = true)
                    runOnUiThread {
                        lastResult = formatResult(result)
                        setFooter(
                            if (result.ok) "Applied ${item.gameName} / ${item.label}" else "Apply failed: ${result.message.lineSequence().firstOrNull()}",
                            !result.ok,
                        )
                        renderPage(5)
                    }
                } else {
                    runOnUiThread {
                        lastResult = "Loaded preset: ${item.gameName} / ${item.label}"
                        setFooter("Preset loaded into editor", false)
                        renderPage(5)
                    }
                }
            } catch (e: Exception) {
                runOnUiThread { setFooter("Could not load preset: ${e.message}", true) }
            }
        }
    }

    private fun openPackage(pkg: String) {
        val intent = packageManager.getLaunchIntentForPackage(pkg)
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        } else {
            setFooter("$pkg is not installed", true)
        }
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (::drawer.isInitialized && drawer.visibility == View.VISIBLE && drawer.translationX > -dp(279).toFloat()) {
            closeDrawer()
            return
        }
        if (currentPage != 0) {
            renderPage(0)
            return
        }
        @Suppress("DEPRECATION")
        super.onBackPressed()
    }

    private fun dp(value: Int): Int = UiKit.dp(this, value)
}
