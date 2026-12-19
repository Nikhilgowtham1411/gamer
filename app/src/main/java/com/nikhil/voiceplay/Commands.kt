package com.nikhil.voiceplay

sealed class Cmd(val label: String) {
    class Move(val dx: Float, val dy: Float, label: String) : Cmd(label)
    class StopAll : Cmd("stop")
    class StopMove : Cmd("stop moving")
    class Fire : Cmd("fire")
    class StopFire : Cmd("stop fire")
    class Burst(val ms: Long, label: String) : Cmd(label)
    class Tap(val id: String, label: String) : Cmd(label)
    class ChangeWeapon : Cmd("change weapon")
    class Aim(val dx: Int, val dy: Int, val level: Int, label: String, val fine: Boolean = false) : Cmd(label)
    class Turn : Cmd("turn around")
    class Holster : Cmd("put weapons away")
    class Mark : Cmd("mark on map")
    class Rush : Cmd("run fast")
}

/**
 * Phrase tables. A token ending with * matches any word that starts with it
 * (helps with Telugu / Hindi word endings). Exact phrases are tried before * phrases.
 */
object Commands {

    private val phrases = ArrayList<Pair<List<String>, String>>()

    private fun p(key: String, vararg list: String) {
        for (s in list) phrases.add(Pair(s.lowercase().split(" "), key))
    }

    init {
        // ---------------------------------------------------------- movement (joystick hold)
        p("FWD", "forward", "front", "ahead", "straight", "run", "go",
            "mundhuku", "munduku", "mundu", "aage", "aagey", "seedha",
            "ముందు*", "ఫార్వర్డ్", "ఫార్వార్డ్", "రన్", "నేరుగా",
            "आगे", "सीधा", "फॉरवर्ड", "रन")
        p("BACK", "backward", "backwards", "reverse", "back", "venakku", "venaka", "venakki",
            "peeche", "pichhe", "వెనక*", "వెనుక*", "బ్యాక్", "రివర్స్",
            "पीछे", "बैक")
        p("GOL", "move left", "go left", "strafe left", "walk left", "side left",
            "ఎడమకు వెళ్ళు", "ఎడమకు నడువు", "ఎడమకు నడు", "ఎడమవైపు వెళ్ళు", "మూవ్ లెఫ్ట్", "గో లెఫ్ట్", "స్ట్రాఫ్ లెఫ్ట్",
            "edamaku vellu", "edamaku nadu", "baayen chalo", "बाएं चलो", "लेफ्ट चलो", "मूव लेफ्ट")
        p("GOR", "move right", "go right", "strafe right", "walk right", "side right",
            "కుడికి వెళ్ళు", "కుడికి నడువు", "కుడికి నడు", "కుడివైపు వెళ్ళు", "మూవ్ రైట్", "గో రైట్", "స్ట్రాఫ్ రైట్",
            "kudiki vellu", "kudiki nadu", "dayen chalo", "दाएं चलो", "राइट चलो", "मूव राइट")
        p("STOPMOVE", "stop moving", "stop move", "stand", "stand still", "aagipo",
            "నిలబడు", "నిలబ*", "ఆగిపో", "खड़े रहो", "खड़ा हो", "ఆగి ఉండు")
        p("STOP", "stop", "halt", "wait", "freeze", "aagu", "aapu", "ruko", "ruk",
            "ఆగు*", "ఆపు*", "ఆపండి", "స్టాప్", "स्टॉप", "रुको", "रुक*", "बस")

        // ---------------------------------------------------------- fire
        p("STOPFIRE", "stop fire", "stop firing", "cease fire", "fire off", "stop shooting", "stop shoot",
            "fire stop", "firing stop", "kaalpu aapu", "kaalchaku", "kalchaku", "kottaku",
            "ఫైర్ స్టాప్", "స్టాప్ ఫైర్", "ఫైర్ ఆపు", "ఆపు ఫైర్", "కాల్పులు ఆపు", "కాల్చడం ఆపు", "కాల్చకు", "కొట్టకు", "కాల్చొద్దు",
            "फायर बंद", "फायर रोको", "गोली बंद", "गोली रोको", "फायर स्टॉप", "स्टॉप फायर", "रोको फायर")
        p("FIRE", "fire", "firing", "shoot", "open fire", "start fire",
            "kaalchu", "kalchu", "kalpu", "kottu", "gola", "goli", "chalao",
            "ఫైర్", "షూట్", "కాల్చ*", "కొట్టు", "కొట్టండి",
            "फायर", "फ़ायर", "शूट", "गोली", "चलाओ", "मारो")
        p("BURST", "burst", "short fire", "double", "బర్స్ట్", "బరస్ట్", "बर्स्ट", "छोटा फायर")
        p("SPRAY", "spray", "స్ప్రే", "स्प्रे")
        p("SINGLE", "single", "one shot", "tap fire", "సింగిల్", "సింగల్", "सिंगल", "ఒక్క షాట్")

        // ---------------------------------------------------------- stance / actions
        p("JUMP", "jump", "hop", "kudu", "kudhu", "gentu", "eguru",
            "జంప్", "దూక*", "గెంత*", "ఎగుర*", "जंप", "कूद*")
        p("CROUCH", "crouch", "duck", "sit", "sit down", "kurcho", "kursho", "kuchcho",
            "సిట్", "క్రౌచ్", "కూర్చ*", "కూచో", "కూర్చొ*", "बैठ*", "सिट", "क्राउच")
        p("PRONE", "prone", "pron", "prown", "lie", "lie down", "padukko", "padukondi",
            "ప్రోన్", "లై", "పడుక*", "పండుకో", "लेट*", "लेटो", "प्रोन")
        p("RELOAD", "reload", "re load", "rilod", "nimpu",
            "రీలోడ్", "రిలోడ్", "రీ లోడ్", "లోడ్", "నింపు", "रीलोड", "रिलोड", "लोड")
        p("HEAL", "heal", "medkit", "med kit", "bandage", "first aid", "health", "mandu",
            "మందు", "మెడ్ కిట్", "మెడికిట్", "హీల్", "హెల్త్", "బ్యాండేజ్", "వైద్యం",
            "हील", "मेडकिट", "पट्टी", "दवा", "इलाज")
        p("CHANGEW", "change weapon", "switch weapon", "swap weapon", "next weapon", "weapon change",
            "change gun", "switch gun", "swap gun", "gun change", "change", "switch", "swap",
            "maarchu", "marchu", "gun maarchu", "weapon maarchu", "tupaki maarchu", "badlo", "gun badlo", "hathiyar badlo",
            "వెపన్ మార్చు", "గన్ మార్చు", "తుపాకీ మార్చు", "మార్చు", "మార్చండి", "వెపన్ చేంజ్", "గన్ చేంజ్",
            "చేంజ్ వెపన్", "చేంజ్ గన్", "చేంజ్", "స్విచ్", "बदलो", "गन बदलो", "वेपन बदलो", "वेपन चेंज", "गन चेंज", "चेंज")
        p("W1", "weapon one", "weapon 1", "gun one", "gun 1", "first gun", "primary", "one gun", "వెపన్ వన్", "మొదటి గన్")
        p("W2", "weapon two", "weapon 2", "gun two", "gun 2", "second gun", "secondary", "two gun", "వెపన్ టూ", "రెండో గన్")
        p("GRENADE", "grenade", "throw grenade", "nade", "bomb", "frag",
            "గ్రెనేడ్", "బాంబు", "బాంబ్", "ग्रेनेड", "बम")
        p("SCOPE", "scope", "zoom", "ads", "aim down",
            "స్కోప్", "స్కోపు", "జూమ్", "स्कोप", "ज़ूम", "जूम")
        p("PICKUP", "pick up", "pickup", "pick", "loot", "take", "teesuko",
            "తీసుకో", "తీసుకొ", "తీస్కో", "ఎత్తు", "తీసుకోండి", "పిక్", "पिक", "उठाओ", "उठा", "लूट")
        p("VEHICLE", "vehicle", "car", "bike", "buggy", "drive", "enter", "exit", "get in", "get out",
            "ekku", "digu", "gaadi", "వెహికల్", "కారు", "బండి", "బైక్", "ఎక్కు", "దిగు",
            "गाड़ी", "कार", "बाइक", "चढ़ो", "उतरो", "व्हीकल")
        p("HOLSTER", "close weapon", "close weapons", "put away", "put away weapon", "hide weapon", "hide weapons",
            "holster", "weapon close", "weapons close", "weapon off", "fist", "fists", "unarmed",
            "వెపన్ క్లోజ్", "గన్ క్లోజ్", "వెపన్ దాచు", "గన్ దాచు", "తుపాకీ దాచు", "వెపన్ ఆఫ్",
            "हथियार बंद", "वेपन बंद", "गन बंद")
        p("MARK", "mark", "map mark", "mark map", "mark location", "mark point", "mark mid", "mark middle", "mark center",
            "marku", "మార్క్", "మార్క్ చేయి", "మార్క్ చెయ్యి", "मार्क", "मार्क करो")
        p("RUSH", "rush", "run fast", "fast run", "sprint run", "వేగంగా పరుగెత్తు", "तेज दौड़ो")
        p("SAL", "scope left", "scope l", "స్కోప్ ఎడమ*", "स्कोप बाएं")
        p("SAR", "scope right", "scope r", "స్కోప్ కుడి*", "स्कोप दाएं")
        p("SAU", "scope up", "ads up", "స్కోప్ పైకి", "स्कोप ऊपर")
        p("SAD", "scope down", "ads down", "స్కోప్ కిందకి", "స్కోప్ కింద*", "स्कोप नीचे")
        p("SPRINT", "sprint", "dash", "parugu",
            "స్ప్రింట్", "పరుగెత్త*", "పరుగు*", "వేగంగా", "स्प्रिंट", "दौड़ो", "दौड़", "तेज")
        p("MAP", "map", "open map", "మ్యాప్", "మ్యాపు", "नक्शा", "मैप")
        p("BAG", "bag", "backpack", "inventory", "బ్యాగ్", "బ్యాక్‌ప్యాక్", "बैग")
        p("VIEW", "view", "camera view", "change view", "switch view", "వ్యూ", "व्यू")

        // lean / peek
        p("LEANL", "lean left", "peek left", "peak left", "pick left", "peek l",
            "లీన్ లెఫ్ట్", "పీక్ లెఫ్ట్", "ఎడమకు వంగు", "ఎడమవైపు వంగు", "ఎడమ వంగు", "వంగు ఎడమ",
            "लीन लेफ्ट", "पीक लेफ्ट", "बाएं झुको", "बाएं पीक")
        p("LEANR", "lean right", "peek right", "peak right", "pick right", "peek r",
            "లీన్ రైట్", "పీక్ రైట్", "కుడికి వంగు", "కుడివైపు వంగు", "కుడి వంగు", "వంగు కుడి",
            "लीन राइट", "पीक राइट", "दाएं झुको", "दाएं पीक")

        // ---------------------------------------------------------- look / aim (screen swipe)
        p("AL", "left", "turn left", "look left", "aim left", "edama", "edamavaipu", "baayen", "bayen", "baayi",
            "ఎడమ*", "లెఫ్ట్", "बाएं", "बाईं", "बायीं", "लेफ्ट")
        p("AR", "right", "turn right", "look right", "aim right", "kudi", "kudivaipu", "dayen", "daayen",
            "కుడి*", "రైట్", "दाएं", "दाईं", "दायीं", "राइट")
        p("AU", "up", "look up", "aim up", "paiki", "paina",
            "పైకి", "పైన", "అప్", "ऊपर", "अप", "upar")
        p("AD", "down", "look down", "kindaki", "kinda",
            "కిందకి", "కింద*", "డౌన్", "नीचे", "डाउन", "niche")
        p("TURN", "turn around", "look back", "turn back", "spin", "venakki tiragu",
            "వెనక్కి తిరుగు", "వెనక్కి చూడు", "వెనక్కు తిరుగు", "టర్న్ అరౌండ్", "पीछे मुड़ो", "पीछे देखो", "घूम जाओ")

        // modifiers for look
        p("LITTLE", "little", "a bit", "bit", "slightly", "small", "tiny", "konchem", "kaasta", "chinna", "thoda",
            "కొంచెం", "కొంచం", "కొంచెము", "కాస్త*", "కొద్దిగా", "చిన్న*", "లిటిల్", "थोड़ा", "थोड़ी", "ज़रा", "जरा")
        p("MORE", "more", "a lot", "lot", "full", "big", "huge", "ekkuva", "inka", "baaga", "zyada", "jyada",
            "ఎక్కువ*", "ఇంకా", "బాగా", "పూర్తిగా", "మోర్", "ज्यादा", "ज़्यादा", "पूरा")

        // exact phrases first, then wildcard phrases; longer phrases first inside each group
        phrases.sortWith(
            compareByDescending<Pair<List<String>, String>> { it.first.size }
                .thenBy { pr -> if (pr.first.any { t -> t.endsWith("*") }) 1 else 0 }
        )
    }

    private val aimKeys = setOf("AL", "AR", "AU", "AD", "SAL", "SAR", "SAU", "SAD")

    private fun tokMatch(pat: String, tok: String): Boolean {
        return if (pat.length > 1 && pat.endsWith("*")) tok.startsWith(pat.substring(0, pat.length - 1)) else tok == pat
    }

    fun parse(text: String, partial: Boolean): List<Cmd> {
        val clean = text.lowercase().replace(Regex("[^\\p{L}\\p{M}\\p{N}\\s]"), " ")
        val t = clean.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val keys = ArrayList<String>()
        var i = 0
        while (i < t.size) {
            var matched = false
            for ((ph, key) in phrases) {
                if (i + ph.size <= t.size && ph.indices.all { tokMatch(ph[it], t[i + it]) }) {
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
                "STOPMOVE" -> out.add(Cmd.StopMove())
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
                "CHANGEW" -> out.add(Cmd.ChangeWeapon())
                "W1" -> out.add(Cmd.Tap("W1", "weapon 1"))
                "W2" -> out.add(Cmd.Tap("W2", "weapon 2"))
                "GRENADE" -> out.add(Cmd.Tap("GRENADE", "grenade"))
                "SCOPE" -> out.add(Cmd.Tap("SCOPE", "scope"))
                "PICKUP" -> out.add(Cmd.Tap("PICKUP", "pick up"))
                "VEHICLE" -> out.add(Cmd.Tap("VEHICLE", "vehicle"))
                "SPRINT" -> out.add(Cmd.Tap("SPRINT", "sprint"))
                "MAP" -> out.add(Cmd.Tap("MAP", "map"))
                "BAG" -> out.add(Cmd.Tap("BAG", "bag"))
                "VIEW" -> out.add(Cmd.Tap("VIEW", "view"))
                "LEANL" -> out.add(Cmd.Tap("LEANL", "peek left"))
                "LEANR" -> out.add(Cmd.Tap("LEANR", "peek right"))
                "TURN" -> out.add(Cmd.Turn())
                "HOLSTER" -> out.add(Cmd.Holster())
                "MARK" -> out.add(Cmd.Mark())
                "RUSH" -> out.add(Cmd.Rush())
                "AL", "AR", "AU", "AD", "SAL", "SAR", "SAU", "SAD" -> {
                    var level = 1
                    if (j + 1 < keys.size && !used[j + 1] && (keys[j + 1] == "LITTLE" || keys[j + 1] == "MORE")) {
                        level = if (keys[j + 1] == "LITTLE") 0 else 2
                        used[j + 1] = true
                    } else if (j > 0 && !used[j - 1] && (keys[j - 1] == "LITTLE" || keys[j - 1] == "MORE")) {
                        level = if (keys[j - 1] == "LITTLE") 0 else 2
                        used[j - 1] = true
                    }
                    val fine = k.length == 3
                    val pre = if (fine) "scope " else "look "
                    when (k.last()) {
                        'L' -> out.add(Cmd.Aim(-1, 0, level, pre + "left", fine))
                        'R' -> out.add(Cmd.Aim(1, 0, level, pre + "right", fine))
                        'U' -> out.add(Cmd.Aim(0, -1, level, pre + "up", fine))
                        else -> out.add(Cmd.Aim(0, 1, level, pre + "down", fine))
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
