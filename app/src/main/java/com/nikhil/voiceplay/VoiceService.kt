package com.nikhil.voiceplay

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.PointF
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.LinearLayout
import android.widget.TextView
import java.util.ArrayList
import java.util.LinkedHashMap

/**
 * Turns spoken commands into touch gestures on screen positions the user calibrated.
 * It never reads the screen or the game: it only converts voice into taps, holds and swipes.
 *
 * Gesture design: holds (move joystick, fire) are real long-lasting touches that are only
 * re-issued when a new voice command arrives, so your own fingers keep working in between.
 */
class VoiceService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: VoiceService? = null
        private const val HOLD_MS = 50000L
        private const val AUTO_RELEASE_MS = 90000L
        private val LANG_TAGS = arrayOf("en-IN", "hi-IN", "te-IN")
        private val LANG_NAMES = arrayOf("EN", "HI", "TE")
    }

    private class Hold(val x0: Float, val y0: Float, val x1: Float, val y1: Float) {
        var stroke: GestureDescription.StrokeDescription? = null
    }

    private class Shot(val path: Path, val durationMs: Long)

    private val main = Handler(Looper.getMainLooper())
    private lateinit var wm: WindowManager

    // gesture engine
    private val holds = LinkedHashMap<String, Hold>()
    private val pendingShots = ArrayList<Shot>()
    private var inFlight = false
    private var gen = 0
    private var batchDepth = 0
    private var dirty = false
    private var weaponSlot = 0
    private var lastPkg: String? = null
    private var holdPkg: String? = null
    private val autoRelease = Runnable { releaseAll() }

    // speech
    private var recognizer: SpeechRecognizer? = null
    private var wantListening = false
    private var handled = 0
    private val restartRunnable = Runnable { createAndStart() }

    // overlay
    private var panel: View? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private var statusView: TextView? = null
    private var micBtn: TextView? = null
    private var langBtn: TextView? = null
    private var corner = 0
    private var calib: CalibView? = null

    private var screenReceiver: BroadcastReceiver? = null

    // ------------------------------------------------------------------ lifecycle

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        showPanel()

        val rc = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                releaseAll()
            }
        }
        screenReceiver = rc
        registerReceiver(rc, IntentFilter(Intent.ACTION_SCREEN_OFF))

        if (hasMic()) {
            startListening()
        } else {
            setStatus("Open VoicePlay app and allow microphone")
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == "com.android.systemui") return
        if (pkg == packageName) return
        lastPkg = pkg
        // The game is no longer in front: let go of everything so the phone is usable again.
        val hp = holdPkg
        if (hp != null && hp != pkg) releaseAll()
    }

    override fun onInterrupt() {
        releaseAll()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        shutdown()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        shutdown()
        super.onDestroy()
    }

    private fun shutdown() {
        if (!::wm.isInitialized) {
            instance = null
            return
        }
        stopListening()
        releaseAll()
        closeCalib()
        try {
            screenReceiver?.let { unregisterReceiver(it) }
        } catch (e: Exception) {
        }
        screenReceiver = null
        try {
            panel?.let { wm.removeView(it) }
        } catch (e: Exception) {
        }
        panel = null
        instance = null
    }

    private fun hasMic(): Boolean =
        checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    // ------------------------------------------------------------------ overlay panel

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun chip(text: String, onClick: () -> Unit): TextView {
        val t = TextView(this)
        t.text = text
        t.setTextColor(Color.WHITE)
        t.textSize = 13f
        t.setPadding(dp(8), dp(4), dp(8), dp(4))
        t.setOnClickListener { onClick() }
        return t
    }

    private fun showPanel() {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.setBackgroundColor(0xBB000000.toInt())
        row.setPadding(dp(4), dp(2), dp(4), dp(2))
        row.gravity = Gravity.CENTER_VERTICAL

        val st = TextView(this)
        st.setTextColor(Color.WHITE)
        st.textSize = 11f
        st.maxWidth = dp(180)
        st.text = "VoicePlay"
        statusView = st

        val mic = chip("MIC") { toggleMic() }
        micBtn = mic
        val lang = chip(LANG_NAMES[Store.getLang(this)]) { cycleLang() }
        langBtn = lang
        val cal = chip("SETUP") { startCalib() }
        val mv = chip("MOVE") { cycleCorner() }
        val off = chip("STOP") { fullStop() }
        off.setTextColor(0xFFFF5252.toInt())

        row.addView(st)
        row.addView(mic)
        row.addView(lang)
        row.addView(cal)
        row.addView(mv)
        row.addView(off)

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        panelParams = lp
        applyCorner()
        panel = row
        try {
            wm.addView(row, lp)
        } catch (e: Exception) {
        }
        updateMicUi()
    }

    private fun applyCorner() {
        val lp = panelParams ?: return
        when (corner) {
            0 -> { lp.gravity = Gravity.TOP or Gravity.START }
            1 -> { lp.gravity = Gravity.TOP or Gravity.END }
            2 -> { lp.gravity = Gravity.BOTTOM or Gravity.END }
            else -> { lp.gravity = Gravity.BOTTOM or Gravity.START }
        }
        lp.x = dp(4)
        lp.y = dp(4)
    }

    private fun cycleCorner() {
        corner = (corner + 1) % 4
        applyCorner()
        panel?.let {
            try {
                wm.updateViewLayout(it, panelParams)
            } catch (e: Exception) {
            }
        }
    }

    private fun setStatus(s: String) {
        main.post { statusView?.text = s }
    }

    private fun updateMicUi() {
        micBtn?.text = if (wantListening) "MIC ON" else "MIC OFF"
        micBtn?.setTextColor(if (wantListening) 0xFF69F0AE.toInt() else 0xFFFF8A80.toInt())
    }

    private fun toggleMic() {
        if (wantListening) {
            stopListening()
            releaseAll()
            setStatus("Mic off")
        } else if (hasMic()) {
            startListening()
        } else {
            setStatus("Open VoicePlay app and allow microphone")
        }
    }

    private fun cycleLang() {
        val n = (Store.getLang(this) + 1) % LANG_TAGS.size
        Store.setLang(this, n)
        langBtn?.text = LANG_NAMES[n]
        if (wantListening) {
            main.removeCallbacks(restartRunnable)
            main.post { createAndStart() }
        }
    }

    // ------------------------------------------------------------------ calibration

    private fun startCalib() {
        if (calib != null) return
        releaseAll()
        val v = CalibView(this, { id, x, y -> Store.set(this, id, x, y) }, { closeCalib() })
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        try {
            wm.addView(v, lp)
            calib = v
        } catch (e: Exception) {
            setStatus("Could not open setup")
        }
    }

    private fun closeCalib() {
        calib?.let {
            try {
                wm.removeView(it)
            } catch (e: Exception) {
            }
        }
        calib = null
        setStatus("Setup saved (" + Store.calibratedCount(this) + "/" + Store.items.size + ")")
    }

    // ------------------------------------------------------------------ speech

    private fun startListening() {
        wantListening = true
        updateMicUi()
        setStatus("Listening...")
        main.removeCallbacks(restartRunnable)
        main.post { createAndStart() }
    }

    private fun stopListening() {
        wantListening = false
        main.removeCallbacks(restartRunnable)
        try {
            recognizer?.cancel()
            recognizer?.destroy()
        } catch (e: Exception) {
        }
        recognizer = null
        updateMicUi()
    }

    private fun scheduleRestart(delay: Long) {
        if (!wantListening) return
        main.removeCallbacks(restartRunnable)
        main.postDelayed(restartRunnable, delay)
    }

    private fun createAndStart() {
        if (!wantListening) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            setStatus("Speech service not available")
            return
        }
        try {
            recognizer?.destroy()
        } catch (e: Exception) {
        }
        val r = SpeechRecognizer.createSpeechRecognizer(this)
        r.setRecognitionListener(listener)
        recognizer = r
        handled = 0
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, LANG_TAGS[Store.getLang(this)])
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
        try {
            r.startListening(i)
        } catch (e: Exception) {
            scheduleRestart(800)
        }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onEvent(eventType: Int, params: Bundle?) {}

        override fun onError(error: Int) {
            if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                wantListening = false
                updateMicUi()
                setStatus("Microphone permission missing")
                return
            }
            val d = if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 1000L else 250L
            scheduleRestart(d)
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val list = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val text = list?.firstOrNull() ?: return
            process(text, true)
        }

        override fun onResults(results: Bundle?) {
            val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val text = list?.firstOrNull()
            if (text != null) process(text, false)
            scheduleRestart(120)
        }
    }

    private fun process(text: String, partial: Boolean) {
        val cmds = Commands.parse(text, partial)
        if (cmds.size > handled) {
            batchDepth++
            for (k in handled until cmds.size) execute(cmds[k])
            handled = cmds.size
            batchDepth--
            flush()
        }
    }

    // ------------------------------------------------------------------ command execution

    private fun screen(): DisplayMetrics {
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(dm)
        return dm
    }

    private fun execute(c: Cmd) {
        setStatus("Heard: " + c.label)
        when (c) {
            is Cmd.Move -> doMove(c)
            is Cmd.StopAll -> releaseAll()
            is Cmd.StopMove -> release("move")
            is Cmd.Fire -> startFire()
            is Cmd.StopFire -> release("fire")
            is Cmd.Burst -> {
                startFire()
                main.postDelayed({ release("fire") }, c.ms)
            }
            is Cmd.Tap -> tap(c.id)
            is Cmd.ChangeWeapon -> changeWeapon()
            is Cmd.Aim -> doAim(c)
            is Cmd.Turn -> doTurn()
            is Cmd.Holster -> doHolster()
            is Cmd.Mark -> doMark()
            is Cmd.Rush -> {
                doMove(Cmd.Move(0f, -1f, "forward"))
                later(700) { tap("SPRINT") }
            }
        }
    }

    // ------------------------------------------------------------------ multi-step macros

    private val macroSteps = ArrayList<Runnable>()

    private fun later(ms: Long, block: () -> Unit) {
        val r = object : Runnable {
            override fun run() {
                macroSteps.remove(this)
                block()
            }
        }
        macroSteps.add(r)
        main.postDelayed(r, ms)
    }

    private fun cancelMacros() {
        for (r in macroSteps) main.removeCallbacks(r)
        macroSteps.clear()
    }

    private fun tapAt(x: Float, y: Float) {
        val path = Path()
        path.moveTo(x, y)
        pendingShots.add(Shot(path, 50))
        changed()
    }

    /** Put the weapon away: tap the fist slot, or the weapon slot that is in hand. */
    private fun doHolster() {
        val f = Store.get(this, "HOLSTER")
        if (f != null) {
            tapAt(f.x, f.y)
        } else {
            tap(if (weaponSlot == 0) "W1" else "W2")
        }
    }

    /** Open the map, double-tap the middle to drop a marker, close the map. */
    private fun doMark() {
        val m = need("MAP") ?: return
        tapAt(m.x, m.y)
        later(900) {
            val dm = screen()
            val mx = dm.widthPixels / 2f
            val my = dm.heightPixels / 2f
            tapAt(mx, my)
            later(160) { tapAt(mx, my) }
        }
        later(1900) {
            val x = Store.get(this, "MAPCLOSE")
            if (x != null) tapAt(x.x, x.y) else performGlobalAction(GLOBAL_ACTION_BACK)
        }
    }

    private fun need(id: String): PointF? {
        val p = Store.get(this, id)
        if (p == null) setStatus("Not set up: " + id + " (tap SETUP)")
        return p
    }

    private fun doMove(c: Cmd.Move) {
        val j = need("JOY") ?: return
        val e = Store.get(this, "JOY_EDGE")
        val dm = screen()
        val r = if (e != null) {
            val dx = e.x - j.x
            val dy = e.y - j.y
            Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat().coerceAtLeast(40f)
        } else {
            0.08f * Math.max(dm.widthPixels, dm.heightPixels)
        }
        val x1 = j.x + c.dx * r * 0.95f
        val y1 = j.y + c.dy * r * 0.95f
        holds["move"] = Hold(j.x, j.y, x1, y1)
        changed()
    }

    private fun startFire() {
        val f = need("FIRE") ?: return
        if (holds.containsKey("fire")) return
        holds["fire"] = Hold(f.x, f.y, f.x, f.y)
        changed()
    }

    private fun release(key: String) {
        if (holds.remove(key) != null) changed()
    }

    private fun releaseAll() {
        cancelMacros()
        main.removeCallbacks(autoRelease)
        holdPkg = null
        if (holds.isEmpty() && !inFlight) return
        holds.clear()
        changed()
    }

    private fun tap(id: String) {
        val p = need(id) ?: return
        val path = Path()
        path.moveTo(p.x, p.y)
        pendingShots.add(Shot(path, 60))
        changed()
    }

    private fun changeWeapon() {
        val w1 = Store.get(this, "W1")
        val w2 = Store.get(this, "W2")
        if (w1 == null && w2 == null) {
            setStatus("Not set up: WEAPON slots (tap SETUP)")
            return
        }
        val target = if (w1 != null && w2 != null) {
            weaponSlot = 1 - weaponSlot
            if (weaponSlot == 0) "W1" else "W2"
        } else if (w1 != null) "W1" else "W2"
        tap(target)
    }

    private fun lookAmount(level: Int, dm: DisplayMetrics): Float {
        val w = Math.max(dm.widthPixels, dm.heightPixels).toFloat()
        val frac = when (level) {
            0 -> 0.05f
            2 -> 0.30f
            else -> 0.14f
        }
        return w * frac * Store.getSens(this)
    }

    private fun aimPoint(dm: DisplayMetrics): PointF {
        return Store.get(this, "AIM") ?: PointF(dm.widthPixels * 0.75f, dm.heightPixels * 0.5f)
    }

    private fun swipeFromAim(dx: Float, dy: Float, ms: Long) {
        val dm = screen()
        val a = aimPoint(dm)
        val ex = (a.x + dx).coerceIn(10f, dm.widthPixels - 10f)
        val ey = (a.y + dy).coerceIn(10f, dm.heightPixels - 10f)
        val path = Path()
        path.moveTo(a.x, a.y)
        path.lineTo(ex, ey)
        pendingShots.add(Shot(path, ms))
        changed()
    }

    private fun doAim(c: Cmd.Aim) {
        val amt = lookAmount(c.level, screen()) * (if (c.fine) 0.4f else 1f)
        swipeFromAim(c.dx * amt, c.dy * amt, 140)
    }

    private fun doTurn() {
        val dm = screen()
        swipeFromAim(Math.max(dm.widthPixels, dm.heightPixels) * 0.55f * Store.getSens(this), 0f, 200)
    }

    // ------------------------------------------------------------------ gesture engine

    private fun changed() {
        dirty = true
        if (batchDepth == 0) flush()
    }

    private fun flush() {
        if (!dirty) return
        dirty = false
        val shots = ArrayList(pendingShots)
        pendingShots.clear()
        main.removeCallbacks(resumeRunnable)
        dispatchNow(shots)
        main.removeCallbacks(autoRelease)
        if (holds.isNotEmpty()) {
            if (holdPkg == null) holdPkg = lastPkg
            main.postDelayed(autoRelease, AUTO_RELEASE_MS)
        }
    }

    /** Starts a fresh gesture (cancelling any running one): every active hold is pressed again, plus one-shot taps/swipes. */
    private fun dispatchNow(shots: List<Shot>) {
        if (holds.isEmpty() && shots.isEmpty() && !inFlight) return
        var dur = 100L
        for (s in shots) if (s.durationMs > dur) dur = s.durationMs

        val b = GestureDescription.Builder()
        var n = 0
        for (h in holds.values) {
            val path = Path()
            path.moveTo(h.x0, h.y0)
            if (h.x0 != h.x1 || h.y0 != h.y1) path.lineTo(h.x1, h.y1)
            val st = GestureDescription.StrokeDescription(path, 0, dur, true)
            h.stroke = st
            b.addStroke(st)
            n++
        }
        for (s in shots) {
            b.addStroke(GestureDescription.StrokeDescription(s.path, 0, s.durationMs.coerceAtLeast(1), false))
            n++
        }
        if (n == 0) {
            // Nothing is held any more but an old gesture may still be pressing: replace it with a harmless short tap.
            val a = aimPoint(screen())
            val path = Path()
            path.moveTo(a.x, a.y)
            b.addStroke(GestureDescription.StrokeDescription(path, 0, 20, false))
        }
        send(b.build())
    }

    private fun send(g: GestureDescription) {
        gen++
        val my = gen
        inFlight = true
        val ok = dispatchGesture(g, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                if (my == gen) onChunkDone()
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                if (my == gen) onChunkCancelled()
            }
        }, null)
        if (!ok) {
            inFlight = false
            for (h in holds.values) h.stroke = null
        }
    }

    /** The short press-down gesture finished: keep the holds alive with one long continuation. */
    private fun onChunkDone() {
        if (holds.isEmpty()) {
            inFlight = false
            return
        }
        val b = GestureDescription.Builder()
        var n = 0
        for (h in holds.values) {
            val prev = h.stroke ?: continue
            val path = Path()
            path.moveTo(h.x1, h.y1)
            val nx = prev.continueStroke(path, 0, HOLD_MS, true)
            h.stroke = nx
            b.addStroke(nx)
            n++
        }
        if (n == 0) {
            inFlight = false
            dispatchNow(emptyList())
            return
        }
        send(b.build())
    }

    /**
     * Something else cancelled our touches, most likely your own finger on the screen
     * (Android cancels app-made touches when a real touch arrives).
     * We must NOT restart straight away, because restarting would cancel your finger in turn.
     */
    private fun onChunkCancelled() {
        inFlight = false
        for (h in holds.values) h.stroke = null
        if (holds.isEmpty()) return
        main.removeCallbacks(resumeRunnable)
        val d = Store.getResumeMs(this)
        if (d > 0) {
            setStatus("Touch detected - voice holds resume in " + (d / 1000f) + "s")
            main.postDelayed(resumeRunnable, d)
        } else {
            setStatus("Touch detected - voice holds released")
            holds.clear()
            holdPkg = null
            main.removeCallbacks(autoRelease)
        }
    }

    private val resumeRunnable = Runnable {
        if (!inFlight && holds.isNotEmpty()) {
            setStatus("Voice holds resumed")
            dispatchNow(emptyList())
        }
    }

    /** Completely stop: let go of everything, mic off, and switch the accessibility service off. */
    fun fullStop() {
        stopListening()
        releaseAll()
        setStatus("VoicePlay stopped")
        main.postDelayed({
            try {
                disableSelf()
            } catch (e: Exception) {
            }
        }, 300)
    }
}
