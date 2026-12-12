package app.walldock

import java.util.Calendar

/**
 * Créneaux de l'écran de veille photos : certains jours de la semaine, entre deux heures.
 * Une plage qui passe minuit (ex. 20:00 → 07:00) appartient au jour où elle commence :
 * « lundi 20:00 → 07:00 » couvre aussi mardi jusqu'à 07:00.
 */
object PhotoSchedule {

    /** Tous les jours, au format ISO (1 = lundi … 7 = dimanche). */
    val ALL_DAYS = listOf("1", "2", "3", "4", "5", "6", "7")

    /** « 08:30 », « 8h30 », « 8:3 » → minutes depuis minuit, null si illisible. */
    fun minutes(time: String): Int? {
        val match = Regex("^(\\d{1,2})[:hH](\\d{0,2})$").matchEntire(time.trim()) ?: return null
        val hour = match.groupValues[1].toInt()
        val minute = match.groupValues[2].ifEmpty { "0" }.toInt()
        if (hour > 23 || minute > 59) return null
        return hour * 60 + minute
    }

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

    /** Vrai si les photos peuvent s'afficher maintenant (toujours vrai si les créneaux sont désactivés). */
    fun allowedNow(prefs: Prefs, calendar: Calendar = Calendar.getInstance()): Boolean {
        if (!prefs.photoScheduleEnabled) return true
        // Calendar : 1 = dimanche … 7 = samedi
        val dayIso = (calendar.get(Calendar.DAY_OF_WEEK) + 5) % 7 + 1
        val now = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
        return isActive(prefs.photoDays, prefs.photoFrom, prefs.photoTo, dayIso, now)
    }

    /** Noms courts des jours dans la langue de l'appli, dans l'ordre lundi → dimanche. */
    fun dayNames(locale: java.util.Locale): List<Pair<String, String>> {
        val names = java.text.DateFormatSymbols(locale).shortWeekdays // 1 = dimanche
        return ALL_DAYS.map { it to names[(it.toInt() % 7) + 1].trimEnd('.') }
    }
}
