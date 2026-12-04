package com.muttstrap.mobile.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Space
import android.widget.TextView

/** Muttstrap theme tokens, translated from upstream `ui/theme.slint`. */
object UiKit {
    val BG_BASE = Color.parseColor("#141416")
    val CARD = Color.parseColor("#F02A2A2A")
    val CARD_SOLID = Color.parseColor("#2A2A2A")
    val CARD_BORDER = Color.parseColor("#353535")
    val CARD_INNER = Color.parseColor("#2C2C2C")
    val DIVIDER = Color.parseColor("#38383B")
    val INPUT_BG = Color.parseColor("#1E1E20")
    val TEXT = Color.parseColor("#FFFFFF")
    val TEXT_SOFT = Color.parseColor("#E6E6E6")
    val TEXT_MUTED = Color.parseColor("#A0A0A0")
    val TEXT_DIM = Color.parseColor("#8A8A8A")
    val PILL = Color.parseColor("#2B2B30")
    val NAV_HOVER = Color.parseColor("#17FFFFFF")
    val PLAY = Color.parseColor("#335FFF")
    val PLAY_PRESS = Color.parseColor("#2A52E0")
    val LIGHT_BTN = Color.parseColor("#E2E7EB")
    val LIGHT_BTN_TEXT = Color.parseColor("#141416")
    val DARK_BTN = Color.parseColor("#252528")
    val DARK_BTN_BORDER = Color.parseColor("#3A3A3A")
    val SUCCESS = Color.parseColor("#22C55E")
    val DANGER = Color.parseColor("#FF6B6B")
    val GOLD = Color.parseColor("#FFD700")

    fun dp(context: Context, value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics,
        ).toInt()
    }

    fun rounded(fill: Int, stroke: Int? = null, radius: Int = 10): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius.toFloat()
            setColor(fill)
            if (stroke != null) setStroke(dpStatic(1), stroke)
        }
    }

    private fun dpStatic(value: Int): Int = (value * 3f).toInt()

    fun text(
        context: Context,
        value: String,
        sp: Float = 12f,
        color: Int = TEXT_SOFT,
        bold: Boolean = false,
        mono: Boolean = false,
    ): TextView = TextView(context).apply {
        text = value
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
        if (mono) setTypeface(Typeface.MONOSPACE)
    }

    fun card(context: Context, padding: Int = 16): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(CARD_SOLID, CARD_BORDER, 12)
        val p = dp(context, padding)
        setPadding(p, p, p, p)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { bottomMargin = dp(context, 12) }
    }

    fun innerCard(context: Context): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(CARD_INNER, null, 8)
        val p = dp(context, 12)
        setPadding(p, p, p, p)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = dp(context, 8) }
    }

    fun sectionLabel(context: Context, value: String): TextView = text(
        context,
        value.uppercase(),
        sp = 10f,
        color = TEXT_MUTED,
        bold = true,
    ).apply {
        val p = dp(context, 4)
        setPadding(p, dp(context, 12), p, dp(context, 6))
    }

    fun header(context: Context, title: String, subtitle: String): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        addView(text(context, title, 24f, TEXT, true))
        addView(text(context, subtitle, 12f, TEXT_MUTED).apply {
            setPadding(0, dp(context, 4), 0, dp(context, 16))
        })
    }

    fun primaryButton(context: Context, label: String): Button = Button(context).apply {
        text = label
        isAllCaps = false
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        setTextColor(TEXT)
        setTypeface(typeface, Typeface.BOLD)
        background = rounded(PLAY, null, 8)
        minHeight = dp(context, 40)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { rightMargin = dp(context, 8) }
    }

    fun lightButton(context: Context, label: String): Button = Button(context).apply {
        text = label
        isAllCaps = false
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        setTextColor(LIGHT_BTN_TEXT)
        setTypeface(typeface, Typeface.BOLD)
        background = rounded(LIGHT_BTN, null, 8)
        minHeight = dp(context, 40)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { rightMargin = dp(context, 8) }
    }

    fun darkButton(context: Context, label: String): Button = Button(context).apply {
        text = label
        isAllCaps = false
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        setTextColor(TEXT_SOFT)
        background = rounded(DARK_BTN, DARK_BTN_BORDER, 8)
        minHeight = dp(context, 40)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { rightMargin = dp(context, 8) }
    }

    fun chip(context: Context, label: String): TextView = text(context, label, 11f, TEXT_SOFT, true).apply {
        background = rounded(PILL, DARK_BTN_BORDER, 14)
        val h = dp(context, 10)
        setPadding(dp(context, 14), h, dp(context, 14), h)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { rightMargin = dp(context, 6); bottomMargin = dp(context, 6) }
    }

    fun divider(context: Context): View = View(context).apply {
        setBackgroundColor(DIVIDER)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(context, 1),
        ).apply { topMargin = dp(context, 10); bottomMargin = dp(context, 10) }
    }

    fun spacer(context: Context, heightDp: Int): View = Space(context).apply {
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(context, heightDp),
        )
    }

    fun statusDot(context: Context, ok: Boolean, sizeDp: Int = 10): View = View(context).apply {
        background = rounded(if (ok) SUCCESS else DANGER, null, sizeDp)
        layoutParams = LinearLayout.LayoutParams(dp(context, sizeDp), dp(context, sizeDp))
    }

    fun centeredLogo(context: Context, bytes: ByteArray, sizeDp: Int): ImageView {
        val bitmap = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        return ImageView(context).apply {
            setImageBitmap(bitmap)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(dp(context, sizeDp), dp(context, sizeDp))
        }
    }

    fun gravity(gravity: Int): LinearLayout.LayoutParams.() -> Unit = { this.gravity = gravity }

    fun horizontal(context: Context): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
}
