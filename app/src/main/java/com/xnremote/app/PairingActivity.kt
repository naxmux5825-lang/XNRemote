package com.xnremote.app

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.xnremote.app.pairing.PairingCode

class PairingActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showPairingScreen()
    }

    private fun showPairingScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 32, 28, 32)
            setBackgroundColor(0xFF101522.toInt())
        }

        val title = TextView(this).apply {
            text = "Pair a device"
            textSize = 26f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
        }
        root.addView(title)

        val description = TextView(this).apply {
            text = "Pairing needs a secure server connection. This temporary local demo code does not connect devices yet."
            textSize = 14f
            setTextColor(0xFFB8C2D8.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 18, 0, 22)
        }
        root.addView(description)

        val code = TextView(this).apply {
            text = PairingCode.generate()
            textSize = 36f
            letterSpacing = 0.25f
            setTextColor(0xFF75D6FF.toInt())
            gravity = Gravity.CENTER
        }
        root.addView(code)

        val regenerate = Button(this).apply {
            text = "Generate another demo code"
            isAllCaps = false
            setOnClickListener { code.text = PairingCode.generate() }
        }
        root.addView(regenerate)

        val back = Button(this).apply {
            text = "Back"
            isAllCaps = false
            setOnClickListener { finish() }
        }
        root.addView(back)

        setContentView(root)
    }
}
