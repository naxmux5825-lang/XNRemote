package com.xnremote.app

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private val bg = Color.rgb(9, 15, 29)
    private val panel = Color.rgb(19, 29, 49)
    private val muted = Color.rgb(157, 174, 199)
    private val blue = Color.rgb(48, 123, 255)
    private val green = Color.rgb(24, 145, 111)
    private val white = Color.WHITE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        render()
    }

    private fun render() {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), dp(28), dp(22), dp(28))
            setBackgroundColor(bg)
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(bg)
            addView(content)
        }

        val logo = TextView(this).apply {
            text = "XN"
            textSize = 23f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(white)
            background = rounded(blue, 18)
            layoutParams = LinearLayout.LayoutParams(dp(66), dp(66))
        }
        content.addView(logo)
        content.addView(text("XN REMOTE", 22f, white, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, dp(4))
        })
        content.addView(text("ANDROID TO ANDROID ASSISTANCE", 11f, muted, true).apply {
            gravity = Gravity.CENTER
            letterSpacing = 0.12f
        })
        content.addView(text("What would you like to do?", 25f, white, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(38), 0, dp(8))
        })
        content.addView(text("Choose the role for this phone.", 14f, muted, false).apply {
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(22))
        })

        content.addView(roleButton("Share My Screen", "Show this phone's screen on the other phone", blue) {
            openPairing(PairingActivity.ROLE_SHARE)
        }, marginParams(bottom = 14))
        content.addView(roleButton("View Other Phone", "Watch the screen shared by the other phone", green) {
            openPairing(PairingActivity.ROLE_VIEW)
        }, marginParams(bottom = 22))

        val privacy = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(panel, 18)
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        privacy.addView(text("YOUR PRIVACY", 12f, Color.rgb(116, 174, 255), true))
        privacy.addView(text(
            "Screen sharing starts only after the phone owner approves Android's screen-capture prompt. The other device must also approve pairing.",
            13f, muted, false
        ).apply { setPadding(0, dp(8), 0, 0); setLineSpacing(dp(3).toFloat(), 1f) })
        content.addView(privacy, marginParams(bottom = 14))
        content.addView(roleButton("Stop Screen Sharing", "Stop any active screen-sharing service", panel) {
            stopService(Intent(this, ScreenCaptureService::class.java))
        })
        setContentView(scroll)
    }

    private fun openPairing(role: String) {
        startActivity(Intent(this, PairingActivity::class.java).putExtra(PairingActivity.EXTRA_ROLE, role))
    }

    private fun roleButton(label: String, detail: String, color: Int, action: () -> Unit) =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(color, 18)
            setPadding(dp(18), dp(17), dp(18), dp(17))
            isClickable = true
            isFocusable = true
            addView(text(label, 18f, white, true))
            addView(text(detail, 12f, white, false).apply {
                alpha = 0.88f
                setPadding(0, dp(5), 0, 0)
            })
            setOnClickListener { action() }
        }

    private fun text(value: String, size: Float, color: Int, bold: Boolean) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun marginParams(bottom: Int = 0) =
        LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(bottom) }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
