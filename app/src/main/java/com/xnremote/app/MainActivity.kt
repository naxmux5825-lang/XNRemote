package com.xnremote.app

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private val bg = Color.rgb(246, 248, 252)
    private val ink = Color.rgb(30, 42, 58)
    private val muted = Color.rgb(111, 125, 145)
    private val blue = Color.rgb(43, 116, 238)
    private val green = Color.rgb(22, 157, 119)
    private val white = Color.WHITE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.systemUiVisibility = android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or
            android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        render()
    }

    private fun render() {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(28))
            setBackgroundColor(bg)
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(bg)
            addView(content)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(this).apply {
            text = "XN"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(white)
            background = rounded(blue, 14)
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
        })
        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
            addView(text("XN Remote", 20f, ink, true))
            addView(text("Remote access made simple", 12f, muted, false))
        }
        header.addView(brand)
        content.addView(header)

        content.addView(text("Remote Desk", 27f, ink, true).apply {
            setPadding(0, dp(30), 0, dp(5))
        })
        content.addView(text("Connect to another Android device or share this screen.", 14f, muted, false))

        val remoteCard = card()
        remoteCard.addView(text("REMOTE DESK", 11f, blue, true))
        remoteCard.addView(text("Enter the remote device ID", 18f, ink, true).apply {
            setPadding(0, dp(8), 0, dp(12))
        })
        val remoteId = EditText(this).apply {
            hint = "Enter 6-digit access code"
            setSingleLine(true)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            textSize = 18f
            gravity = Gravity.CENTER
            letterSpacing = 0.16f
            setTextColor(ink)
            setHintTextColor(muted)
            setPadding(dp(14), dp(15), dp(14), dp(15))
            background = rounded(Color.rgb(242, 246, 252), 12)
        }
        remoteCard.addView(remoteId)
        remoteCard.addView(actionButton("Connect", blue) {
            val code = remoteId.text.toString().trim()
            if (code.length != 6) {
                remoteId.error = "Enter the 6-digit code"
            } else {
                startActivity(Intent(this, PairingActivity::class.java)
                    .putExtra(PairingActivity.EXTRA_ROLE, PairingActivity.ROLE_VIEW)
                    .putExtra(PairingActivity.EXTRA_REMOTE_CODE, code))
            }
        }, margin(top = 12))
        content.addView(remoteCard, margin(top = 22))

        val thisDevice = card()
        thisDevice.addView(text("THIS DEVICE", 11f, green, true))
        thisDevice.addView(text("Share your screen", 19f, ink, true).apply {
            setPadding(0, dp(8), 0, dp(5))
        })
        thisDevice.addView(text("Create a temporary access code and approve each incoming connection.", 13f, muted, false))
        thisDevice.addView(actionButton("Share this device", green) {
            startActivity(Intent(this, PairingActivity::class.java)
                .putExtra(PairingActivity.EXTRA_ROLE, PairingActivity.ROLE_SHARE))
        }, margin(top = 14))
        content.addView(thisDevice, margin(top = 14))

        val privacy = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(Color.rgb(232, 240, 251), 14)
            setPadding(dp(14), dp(14), dp(14), dp(14))
        }
        privacy.addView(text("🔒", 20f, blue, true))
        privacy.addView(text("  Secure by consent\n  Screen sharing starts only after the device owner approves.", 12f, muted, false))
        content.addView(privacy, margin(top = 18))
        content.addView(actionButton("Stop screen sharing", Color.rgb(83, 96, 115)) {
            stopService(Intent(this, ScreenCaptureService::class.java))
        }, margin(top = 14))
        setContentView(scroll)
    }

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(white, 18)
        setPadding(dp(17), dp(18), dp(17), dp(18))
        elevation = dp(2).toFloat()
    }

    private fun actionButton(label: String, color: Int, action: () -> Unit) =
        Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(white)
            minHeight = dp(52)
            background = rounded(color, 13)
            stateListAnimator = null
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

    private fun margin(top: Int = 0) = LinearLayout.LayoutParams(-1, -2).apply {
        topMargin = dp(top)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}