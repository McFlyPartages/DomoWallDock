package app.walldock

import java.util.Calendar

/**
 * Créneaux de l'écran de veille photos : une liste de créneaux, chacun avec ses jours de la semaine et ses heures.
 * Les photos s'affichent si l'un des créneaux est ouvert.
 * Une plage qui passe minuit (ex. 20:00 → 07:00) appartient au jour où elle commence :
 * « lundi 20:00 → 07:00 » couvre aussi mardi jusqu'à 07:00.
 */
object PhotoSchedule {

    /** Tous les jours, au format ISO (1 = lundi … 7 = dimanche). */
    val ALL_DAYS = listOf("1", "2", "3", "4", "5", "6", "7")

    /** Un créneau : jours ISO (1 = lundi … 7 = dimanche) et heures « HH:mm ». */
    data class Slot(val days: List<String>, val from: String, val to: String)

    const val MAX_SLOTS = 20
    val DEFAULT_SLOT = Slot(ALL_DAYS, "08:00", "22:00")

    fun slotsToJson(slots: List<Slot>): String {
        val array = org.json.JSONArray()
        for (slot in slots) {
            array.put(org.json.JSONObject().put("days", org.json.JSONArray(slot.days)).put("from", slot.from).put("to", slot.to))
        }
        return array.toString()
    }

    /** Liste enregistrée ; les entrées illisibles sont ignorées. */
    fun slotsFromJson(text: String): List<Slot> = try {
        val array = org.json.JSONArray(text)
        (0 until array.length()).mapNotNull { i ->
            val o = array.getJSONObject(i)
            val days = o.getJSONArray("days").let { d -> (0 until d.length()).map { d.getString(it) } }.filter { it in ALL_DAYS }.distinct().sorted()
            val from = o.getString("from")
            val to = o.getString("to")
            if (days.isEmpty() || minutes(from) == null || minutes(to) == null) null else Slot(days, from, to)
        }.take(MAX_SLOTS)
    } catch (e: Exception) {
        emptyList()
    }

    /** « 08:30 », « 8h30 », « 8:3 » → minutes depuis minuit, null si illisible. */
    fun minutes(time: String): Int? {
        val match = Regex("^(\\d{1,2})[:hH](\\d{0,2})$").matchEntire(time.trim()) ?: return null
        val hour = match.groupValues[1].toInt()
        val minute = match.groupValues[2].ifEmpty { "0" }.toInt()
        if (hour > 23 || minute > 59) return null
        return hour * 60 + minute
    }

    /** Vrai si l'un des créneaux est ouvert (liste vide : pas de limite). */
    fun isActive(slots: List<Slot>, dayIso: Int, now: Int): Boolean =
        slots.isEmpty() || slots.any { isActive(it.days, it.from, it.to, dayIso, now) }

    /** [dayIso] : 1 = lundi … 7 = dimanche ; [now] : minutes depuis minuit. */
    fun isActive(days: Collection<String>, from: String, to: String, dayIso: Int, now: Int): Boolean {
        val start = minutes(from) ?: return true
        val end = minutes(to) ?: return true
        if (start == end) return dayIso.toString() in days
        if (start < end) return dayIso.toString() in days && now in start until end
        // Plage de nuit : la fin appartient au jour précédent
        if (now >= start) return dayIso.toString() in days
        if (now < end) return ((dayIso + 5) % 7 + 1).toString() in days
        return false
    }

    /** L'écran suit les créneaux : allumé pendant, éteint hors des créneaux (option). */
    fun controlsScreen(prefs: Prefs) = prefs.photoScheduleEnabled && prefs.photoScreenOffOutside

    /**
     * Nouvel état de l'écran à imposer quand on entre ou sort d'un créneau ; null si rien ne change
     * (premier passage compris : on ne touche pas à l'écran au démarrage, comme la planification de nuit).
     */
    fun screenChange(previousInSlot: Boolean?, inSlot: Boolean): Boolean? =
        if (previousInSlot == null || previousInSlot == inSlot) null else inSlot

    /** Vrai si les photos peuvent s'afficher maintenant (toujours vrai si les créneaux sont désactivés). */
    fun allowedNow(prefs: Prefs, calendar: Calendar = Calendar.getInstance()): Boolean {
        if (!prefs.photoScheduleEnabled) return true
        // Calendar : 1 = dimanche … 7 = samedi
        val dayIso = (calendar.get(Calendar.DAY_OF_WEEK) + 5) % 7 + 1
        val now = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
        return isActive(prefs.photoSlots, dayIso, now)
    }

    /** Noms courts des jours dans la langue de l'appli, dans l'ordre lundi → dimanche. */
    fun dayNames(locale: java.util.Locale): List<Pair<String, String>> {
        val names = java.text.DateFormatSymbols(locale).shortWeekdays // 1 = dimanche
        return ALL_DAYS.map { it to names[(it.toInt() % 7) + 1].trimEnd('.') }
    }
}
