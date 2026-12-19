package com.nikhil.voiceplay

import android.content.Context
import android.graphics.PointF

object Store {

    data class Item(val id: String, val title: String, val hint: String)

    val items = listOf(
        Item("JOY", "Joystick CENTER", "Touch the middle of the movement joystick"),
        Item("JOY_EDGE", "Joystick EDGE", "Touch the top edge of the joystick circle"),
        Item("AIM", "Look / aim area", "Touch the middle of the free area on the right side"),
        Item("FIRE", "FIRE button", "Touch the main fire button"),
        Item("JUMP", "JUMP button", "Touch the jump button"),
        Item("CROUCH", "CROUCH button", "Touch the crouch button"),
        Item("PRONE", "PRONE button", "Touch the prone (lie down) button"),
        Item("RELOAD", "RELOAD button", "Touch the reload button"),
        Item("SCOPE", "SCOPE / ADS button", "Touch the scope button"),
        Item("HEAL", "HEAL / medkit button", "Touch the medical / heal button"),
        Item("W1", "WEAPON 1 slot", "Touch the first weapon slot"),
        Item("W2", "WEAPON 2 slot", "Touch the second weapon slot"),
        Item("GRENADE", "GRENADE button", "Touch the grenade button"),
        Item("PICKUP", "PICK UP button", "Touch where the pick-up button shows"),
        Item("VEHICLE", "VEHICLE button", "Touch where the vehicle button shows"),
        Item("SPRINT", "SPRINT icon", "Touch where the sprint icon shows"),
        Item("LEANL", "LEAN / PEEK LEFT", "Touch the lean left button"),
        Item("LEANR", "LEAN / PEEK RIGHT", "Touch the lean right button"),
        Item("MAP", "MAP button", "Touch the map / mini-map (optional)"),
        Item("BAG", "BACKPACK button", "Touch the backpack button (optional)"),
        Item("VIEW", "VIEW switch button", "Touch the first / third person switch (optional)"),
        Item("HOLSTER", "FIST / put-away slot", "Touch the fist (no weapon) slot in the weapon bar (optional)"),
        Item("MAPCLOSE", "MAP close (X) button", "Open the big map in the game BEFORE pressing SETUP, then touch its close button (optional)")
    )

    private fun prefs(c: Context) = c.getSharedPreferences("voiceplay", Context.MODE_PRIVATE)

    fun get(c: Context, id: String): PointF? {
        val p = prefs(c)
        if (!p.contains(id + "_x")) return null
        return PointF(p.getFloat(id + "_x", 0f), p.getFloat(id + "_y", 0f))
    }

    fun set(c: Context, id: String, x: Float, y: Float) {
        prefs(c).edit().putFloat(id + "_x", x).putFloat(id + "_y", y).apply()
    }

    fun clearAll(c: Context) {
        val e = prefs(c).edit()
        for (i in items) e.remove(i.id + "_x").remove(i.id + "_y")
        e.apply()
    }

    fun calibratedCount(c: Context): Int = items.count { get(c, it.id) != null }

    fun getSens(c: Context): Float = prefs(c).getFloat("sens", 1.0f)
    fun setSens(c: Context, v: Float) { prefs(c).edit().putFloat("sens", v).apply() }

    /** Milliseconds to wait before voice holds restart after the user touched the screen. 0 = do not restart. */
    fun getResumeMs(c: Context): Long = prefs(c).getLong("resume_ms", 1000L)
    fun setResumeMs(c: Context, v: Long) { prefs(c).edit().putLong("resume_ms", v).apply() }

    fun getLang(c: Context): Int = prefs(c).getInt("lang", 0)
    fun setLang(c: Context, v: Int) { prefs(c).edit().putInt("lang", v).apply() }
}
