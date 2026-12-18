package com.nikhil.voiceplay

sealed class Cmd(val label: String) {
    class Move(val dx: Float, val dy: Float, label: String) : Cmd(label)
    class StopAll : Cmd("stop")
    class Fire : Cmd("fire")
    class StopFire : Cmd("stop fire")
    class Burst(val ms: Long, label: String) : Cmd(label)
    class Tap(val id: String, label: String) : Cmd(label)
    class Aim(val dx: Int, val dy: Int, val level: Int, label: String) : Cmd(label)
    class Turn : Cmd("turn around")
}

object Commands {

    private val phrases = ArrayList<Pair<List<String>, String>>()

    private fun p(key: String, vararg list: String) {
        for (s in list) phrases.add(Pair(s.lowercase().split(" "), key))
    }

    init {
        // movement (joystick hold)
        p("FWD", "forward", "front", "ahead", "straight", "run", "mundhuku", "munduku", "mundu",
            "aage", "aagey", "seedha", "ముందుకు", "ముందు", "आगे", "सीधा")
        p("BACK", "backward", "backwards", "reverse", "back", "venakku", "venaka", "venakki",
            "peeche", "pichhe", "వెనక", "వెనుక", "వెనక్కి", "पीछे")
        p("GOL", "move left", "go left", "strafe left", "walk left", "side left")
        p("GOR", "move right", "go right", "strafe right", "walk right", "side right")
        p("STOP", "stop", "halt", "wait", "freeze", "aagu", "aapu", "ruko", "ruk",
            "ఆగు", "ఆపు", "रुको", "रुक")

        // fire
        p("STOPFIRE", "stop fire", "stop firing", "cease fire", "fire off", "stop shooting",
            "stop shoot", "fire stop", "firing stop", "కాల్పులు ఆపు", "kaalpu aapu")
        p("FIRE", "fire", "firing", "shoot", "open fire", "kaalchu", "kalchu", "kalpu",
            "కాల్చు", "కాల్చండి", "गोली", "फायर", "चलाओ", "goli")
        p("BURST", "burst", "short fire", "double")
        p("SPRAY", "spray")
        p("SINGLE", "single", "one shot", "tap fire")

        // stance / actions
        p("JUMP", "jump", "hop", "kudu", "kudhu", "దూకు", "कूदो", "कूद")
        p("CROUCH", "crouch", "duck", "sit", "kurcho", "కూర్చో", "बैठो")
        p("PRONE", "prone", "lie", "padukko", "పడుకో", "लेट")
        p("RELOAD", "reload", "re load", "rilod", "రీలోడ్", "रीलोड")
        p("HEAL", "heal", "medkit", "bandage", "health", "first aid", "med", "హీల్", "हील")
        p("W1", "weapon one", "weapon 1", "gun one", "gun 1", "first gun", "primary", "one gun")
        p("W2", "weapon two", "weapon 2", "gun two", "gun 2", "second gun", "secondary", "two gun")
        p("GRENADE", "grenade", "throw grenade", "bomb", "frag", "గ్రెనేడ్", "ग्रेनेड")
        p("SCOPE", "scope", "ads", "zoom", "aim down")
        p("PICKUP", "pickup", "pick up", "pick", "loot", "take", "teesuko", "తీసుకో", "उठाओ")
        p("VEHICLE", "vehicle", "car", "drive", "enter", "exit", "get in", "get out", "bike", "buggy")
        p("SPRINT", "sprint", "dash", "run fast")
        p("LEANL", "lean left", "peek left")
        p("LEANR", "lean right", "peek right")

        // look / aim (screen swipe)
        p("AL", "left", "turn left", "look left", "aim left", "edama", "ఎడమ", "ఎడమవైపు", "बाएं", "baayen", "bayen")
        p("AR", "right", "turn right", "look right", "aim right", "kudi", "కుడి", "दाएं", "dayen", "daayen")
        p("AU", "up", "look up", "aim up", "paiki", "పైకి", "ऊपर", "upar")
        p("AD", "down", "look down", "kindaki", "kinda", "కిందకి", "नीचे", "niche")
        p("TURN", "turn around", "look back", "turn back", "spin", "venakki tiragu", "వెనక్కి తిరుగు")

        // modifiers for look
        p("LITTLE", "little", "a bit", "bit", "slightly", "small", "tiny", "konchem", "కొంచెం", "thoda", "थोड़ा", "chinna")
        p("MORE", "more", "a lot", "lot", "full", "big", "huge", "ekkuva", "ఎక్కువ", "zyada", "jyada")

        phrases.sortByDescending { it.first.size }
    }

    private val aimKeys = setOf("AL", "AR", "AU", "AD")

    fun parse(text: String, partial: Boolean): List<Cmd> {
        val clean = text.lowercase().replace(Regex("[^\\p{L}\\p{M}\\p{N}\\s]"), " ")
        val t = clean.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val keys = ArrayList<String>()
        var i = 0
        while (i < t.size) {
            var matched = false
            for ((ph, key) in phrases) {
                if (i + ph.size <= t.size && ph.indices.all { t[i + it] == ph[it] }) {
                    keys.add(key)
                    i += ph.size
                    matched = true
                    break
                }
            }
            if (!matched) i++
        }

        val out = ArrayList<Cmd>()
        val used = BooleanArray(keys.size)
        for (j in keys.indices) {
            if (used[j]) continue
            val k = keys[j]
            when (k) {
                "FWD" -> out.add(Cmd.Move(0f, -1f, "forward"))
                "BACK" -> out.add(Cmd.Move(0f, 1f, "back"))
                "GOL" -> out.add(Cmd.Move(-1f, 0f, "move left"))
                "GOR" -> out.add(Cmd.Move(1f, 0f, "move right"))
                "STOP" -> out.add(Cmd.StopAll())
                "STOPFIRE" -> out.add(Cmd.StopFire())
                "FIRE" -> out.add(Cmd.Fire())
                "BURST" -> out.add(Cmd.Burst(450, "burst"))
                "SPRAY" -> out.add(Cmd.Burst(1300, "spray"))
                "SINGLE" -> out.add(Cmd.Tap("FIRE", "single shot"))
                "JUMP" -> out.add(Cmd.Tap("JUMP", "jump"))
                "CROUCH" -> out.add(Cmd.Tap("CROUCH", "crouch"))
                "PRONE" -> out.add(Cmd.Tap("PRONE", "prone"))
                "RELOAD" -> out.add(Cmd.Tap("RELOAD", "reload"))
                "HEAL" -> out.add(Cmd.Tap("HEAL", "heal"))
                "W1" -> out.add(Cmd.Tap("W1", "weapon 1"))
                "W2" -> out.add(Cmd.Tap("W2", "weapon 2"))
                "GRENADE" -> out.add(Cmd.Tap("GRENADE", "grenade"))
                "SCOPE" -> out.add(Cmd.Tap("SCOPE", "scope"))
                "PICKUP" -> out.add(Cmd.Tap("PICKUP", "pick up"))
                "VEHICLE" -> out.add(Cmd.Tap("VEHICLE", "vehicle"))
                "SPRINT" -> out.add(Cmd.Tap("SPRINT", "sprint"))
                "LEANL" -> out.add(Cmd.Tap("LEANL", "lean left"))
                "LEANR" -> out.add(Cmd.Tap("LEANR", "lean right"))
                "TURN" -> out.add(Cmd.Turn())
                "AL", "AR", "AU", "AD" -> {
                    var level = 1
                    if (j + 1 < keys.size && !used[j + 1] && (keys[j + 1] == "LITTLE" || keys[j + 1] == "MORE")) {
                        level = if (keys[j + 1] == "LITTLE") 0 else 2
                        used[j + 1] = true
                    } else if (j > 0 && !used[j - 1] && (keys[j - 1] == "LITTLE" || keys[j - 1] == "MORE")) {
                        level = if (keys[j - 1] == "LITTLE") 0 else 2
                        used[j - 1] = true
                    }
                    when (k) {
                        "AL" -> out.add(Cmd.Aim(-1, 0, level, "look left"))
                        "AR" -> out.add(Cmd.Aim(1, 0, level, "look right"))
                        "AU" -> out.add(Cmd.Aim(0, -1, level, "look up"))
                        else -> out.add(Cmd.Aim(0, 1, level, "look down"))
                    }
                }
                else -> {}
            }
        }
        // While speech is still partial, a trailing look command may still get a "little/more" word.
        if (partial && keys.isNotEmpty() && keys.last() in aimKeys && out.isNotEmpty() && out.last() is Cmd.Aim) {
            out.removeAt(out.size - 1)
        }
        return out
    }
}
