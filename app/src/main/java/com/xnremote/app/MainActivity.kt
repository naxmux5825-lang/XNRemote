package com.xnremote.app

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private val captureRequestCode = 4101
    private lateinit var statusText: TextView

    private val bg = Color.rgb(9, 15, 29)
    private val panel = Color.rgb(19, 29, 49)
    private val muted = Color.rgb(157, 174, 199)
    private val blue = Color.rgb(48, 123, 255)
    private val white = Color.WHITE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.systemUiVisibility = 0
        render()
    }

    private fun render() {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(24), dp(22), dp(30))
            setBackgroundColor(bg)
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(bg)
            addView(content)
        }

        val brandRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val logo = TextView(this).apply {
            text = "XN"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(white)
            background = rounded(blue, 16)
            layoutParams = LinearLayout.LayoutParams(dp(54), dp(54))
        }
        brandRow.addView(logo)
        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(13), 0, 0, 0)
        }
        brand.addView(text("XN REMOTE", 19f, white, true))
        brand.addView(text("SECURE DEVICE ASSISTANCE", 10f, muted, true).apply {
            letterSpacing = 0.12f
            setPadding(0, dp(3), 0, 0)
        })
        brandRow.addView(brand)
        content.addView(brandRow)

        val heading = text("Control,\nwith confidence.", 30f, white, true).apply {
            setPadding(0, dp(34), 0, dp(8))
        }
        content.addView(heading)
        content.addView(text("Connect to another Android device securely.", 14f, muted, false))

        val statusCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(panel, 22)
            setPadding(dp(18), dp(18), dp(18), dp(18))
            layoutParams = marginParams(top = 26, bottom = 22)
        }
        val statusHead = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val dot = TextView(this).apply {
            text = "●"
            textSize = 12f
            setTextColor(Color.rgb(255, 183, 77))
        }
        statusHead.addView(dot)
        statusHead.addView(text("  DEVICE STATUS", 11f, muted, true))
        statusCard.addView(statusHead)
        statusText = text("Not connected", 20f, white, true).apply {
            setPadding(0, dp(12), 0, dp(5))
        }
        statusCard.addView(statusText)
        statusCard.addView(text("Pair a device to start a session.", 13f, muted, false))
        content.addView(statusCard)

        content.addView(sectionTitle("GET STARTED"))
        content.addView(primaryButton("Pair another device", "＋") {
            startActivity(Intent(this, PairingActivity::class.java))
        }, marginParams(top = 12, bottom = 10))

        content.addView(secondaryButton("Start screen sharing", "▣") {
            val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            startActivityForResult(manager.createScreenCaptureIntent(), captureRequestCode)
        }, marginParams(bottom = 10))

        content.addView(sectionTitle("DEVICE SETTINGS").apply {
            setPadding(0, dp(22), 0, dp(10))
        })
        content.addView(secondaryButton("Set up accessibility", "◉") {
            startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }, marginParams(bottom = 10))
        content.addView(secondaryButton("Stop screen sharing", "■") {
            stopService(Intent(this, ScreenCaptureService::class.java))
            statusText.text = "Screen sharing stopped"
        }, marginParams(bottom = 18))

        val privacy = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(Color.rgb(15, 25, 43), 18)
            setPadding(dp(16), dp(15), dp(16), dp(15))
        }
        privacy.addView(text("YOUR PRIVACY MATTERS", 11f, Color.rgb(116, 174, 255), true))
        privacy.addView(text(
            "Screen sharing starts only after you approve Android's system prompt. Never approve a connection you do not recognize.",
            12f, muted, false
        ).apply { setPadding(0, dp(7), 0, 0); setLineSpacing(dp(3).toFloat(), 1f) })
        content.addView(privacy)
        content.addView(text("XN Remote • Device assistance", 11f, muted, false).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(24), 0, 0)
        })
        setContentView(scroll)
    }

    private fun sectionTitle(value: String) = text(value, 11f, muted, true).apply {
        letterSpacing = 0.13f
    }

    private fun primaryButton(label: String, symbol: String, action: () -> Unit) =
        makeButton(label, symbol, blue, white, action)

    private fun secondaryButton(label: String, symbol: String, action: () -> Unit) =
        makeButton(label, symbol, panel, white, action)

    private fun makeButton(label: String, symbol: String, color: Int, foreground: Int, action: () -> Unit): Button {
        return Button(this).apply {
            text = "$symbol   $label"
            textSize = 15f
            isAllCaps = false
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(foreground)
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(color, 16)
            minHeight = dp(58)
            setPadding(dp(18), 0, dp(18), 0)
            stateListAnimator = null
            setOnClickListener { action() }
        }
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

    private fun marginParams(top: Int = 0, bottom: Int = 0) =
        LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(top)
            bottomMargin = dp(bottom)
        }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    @Deprecated("Deprecated by Android; retained for compatibility with the starter flow")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == captureRequestCode && resultCode == RESULT_OK && data != null) {
            val serviceIntent = Intent(this, ScreenCaptureService::class.java).apply {
                putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode)
                putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, data)
            }
            startForegroundService(serviceIntent)
            statusText.text = "Screen sharing requested"
        }
    }
}
