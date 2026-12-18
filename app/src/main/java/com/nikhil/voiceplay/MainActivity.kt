package com.nikhil.voiceplay

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var micStatus: TextView
    private lateinit var svcStatus: TextView
    private lateinit var calStatus: TextView
    private lateinit var sensLabel: TextView

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun text(s: String, size: Float, bold: Boolean = false): TextView {
        val t = TextView(this)
        t.text = s
        t.textSize = size
        t.setTextColor(Color.BLACK)
        if (bold) t.setTypeface(t.typeface, android.graphics.Typeface.BOLD)
        t.setPadding(0, dp(6), 0, dp(2))
        return t
    }

    private fun button(s: String, onClick: () -> Unit): Button {
        val b = Button(this)
        b.text = s
        b.setOnClickListener { onClick() }
        return b
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(16), dp(20), dp(16), dp(24))

        col.addView(text("VoicePlay", 26f, true))
        col.addView(text("Control a touch-screen game with your voice. Your spoken commands become taps, holds and swipes on positions you set up. It does not read the screen and does not aim for you.", 14f))

        col.addView(text("Step 1: Microphone", 17f, true))
        micStatus = text("", 14f)
        col.addView(micStatus)
        col.addView(button("Allow microphone") {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        })

        col.addView(text("Step 2: Turn on the accessibility service", 17f, true))
        svcStatus = text("", 14f)
        col.addView(svcStatus)
        col.addView(button("Open accessibility settings") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        col.addView(text("Find VoicePlay in the list and switch it ON. A small bar with MIC / EN / SETUP / MOVE appears on top of the screen.", 13f))

        col.addView(text("Step 3: Set up your controls", 17f, true))
        calStatus = text("", 14f)
        col.addView(calStatus)
        col.addView(text("Open the game in landscape, tap SETUP on the small bar, then touch each control one by one (joystick, fire, jump...). Use the same screen layout while playing.", 13f))
        col.addView(button("Reset saved positions") {
            Store.clearAll(this)
            refresh()
        })

        col.addView(text("Look sensitivity", 17f, true))
        sensLabel = text("", 14f)
        col.addView(sensLabel)
        val seek = SeekBar(this)
        seek.max = 25
        seek.progress = ((Store.getSens(this) - 0.5f) * 10f).toInt().coerceIn(0, 25)
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                Store.setSens(this@MainActivity, 0.5f + p / 10f)
                refresh()
            }

            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        col.addView(seek)

        col.addView(text("Voice commands (English / Hindi / Telugu)", 17f, true))
        col.addView(text(
            "MOVE:  forward, back, move left, move right, stop (stops everything)\n" +
                "LOOK:  left, right, up, down  (add: little / more)  - turn around\n" +
                "FIRE:  fire (holds), stop fire, burst, spray, single\n" +
                "ACTIONS:  jump, crouch, prone, reload, heal, scope, grenade, pick up, vehicle, sprint, lean left, lean right\n" +
                "WEAPONS:  weapon one, weapon two\n\n" +
                "Telugu / Hindi examples:  mundhuku, venakku, aagu, kaalchu, kudu, edama, kudi, konchem, ekkuva, aage, peeche, ruko, goli, baayen, dayen, thoda, zyada\n\n" +
                "Use the EN / HI / TE chip on the bar to switch the speech language.", 13f))

        col.addView(text("Notes", 17f, true))
        col.addView(text(
            "- Game voice chat and this app both use the microphone. Android may give it to only one at a time.\n" +
                "- Games can have anti-cheat rules about automated touches. Try on a spare account first.\n" +
                "- If a hold gets stuck, say stop or tap the MIC chip to turn it off.", 13f))

        val sv = ScrollView(this)
        sv.addView(col)
        setContentView(sv)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        refresh()
    }

    private fun serviceEnabled(): Boolean {
        val s = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return s.contains(packageName + "/" + VoiceService::class.java.name)
    }

    private fun refresh() {
        val mic = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        micStatus.text = if (mic) "Microphone: allowed" else "Microphone: NOT allowed yet"
        micStatus.setTextColor(if (mic) 0xFF2E7D32.toInt() else 0xFFC62828.toInt())
        val svc = serviceEnabled()
        svcStatus.text = if (svc) "Accessibility service: ON" else "Accessibility service: OFF"
        svcStatus.setTextColor(if (svc) 0xFF2E7D32.toInt() else 0xFFC62828.toInt())
        calStatus.text = "Controls set up: " + Store.calibratedCount(this) + " / " + Store.items.size
        sensLabel.text = "Sensitivity: " + String.format("%.1f", Store.getSens(this)) + "x  (higher = bigger look movement)"
    }
}
