package com.gnitia.recover

import android.content.Context

/** Setările aplicației (păstrate privat pe telefon). */
class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("recover", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = sp.getBoolean("enabled", true)
        set(v) = sp.edit().putBoolean("enabled", v).apply()

    /** Pachetele bifate (aplicațiile urmărite). */
    var apps: Set<String>
        get() = sp.getStringSet("apps", emptySet())?.toSet() ?: emptySet()
        set(v) = sp.edit().putStringSet("apps", v).apply()

    /** Aplicațiile cunoscute deja văzute pe telefon (ca să bifăm automat doar cele noi). */
    var seenKnown: Set<String>
        get() = sp.getStringSet("seenKnown", emptySet())?.toSet() ?: emptySet()
        set(v) = sp.edit().putStringSet("seenKnown", v).apply()

    fun setApp(pkg: String, on: Boolean) { apps = if (on) apps + pkg else apps - pkg }

    var notifyDeleted: Boolean
        get() = sp.getBoolean("notifyDeleted", true)
        set(v) = sp.edit().putBoolean("notifyDeleted", v).apply()

    var saveMedia: Boolean
        get() = sp.getBoolean("saveMedia", true)
        set(v) = sp.edit().putBoolean("saveMedia", v).apply()

    var saveStatuses: Boolean
        get() = sp.getBoolean("saveStatuses", true)
        set(v) = sp.edit().putBoolean("saveStatuses", v).apply()

    /** Fișierele mai mari de atât (MB) nu se copiază. */
    var maxMediaMb: Int
        get() = sp.getInt("maxMediaMb", 50)
        set(v) = sp.edit().putInt("maxMediaMb", v).apply()

    /** 0 = păstrează mereu. */
    var keepDays: Int
        get() = sp.getInt("keepDays", 0)
        set(v) = sp.edit().putInt("keepDays", v).apply()

    /** Cod PIN la deschiderea aplicației (gol = fără). */
    var pin: String
        get() = sp.getString("pin", "") ?: ""
        set(v) = sp.edit().putString("pin", v).apply()

    var notifyEdited: Boolean
        get() = sp.getBoolean("notifyEdited", true)
        set(v) = sp.edit().putBoolean("notifyEdited", v).apply()

    /** Amprentă / față la deschidere. */
    var bio: Boolean
        get() = sp.getBoolean("bio", false)
        set(v) = sp.edit().putBoolean("bio", v).apply()

    var ignoreGroups: Boolean
        get() = sp.getBoolean("ignoreGroups", false)
        set(v) = sp.edit().putBoolean("ignoreGroups", v).apply()

    /** Conversații care nu se mai salvează („pachet␁nume”). */
    var excluded: Set<String>
        get() = sp.getStringSet("excluded", emptySet())?.toSet() ?: emptySet()
        set(v) = sp.edit().putStringSet("excluded", v).apply()

    fun isExcluded(pkg: String, convo: String) = key(pkg, convo) in excluded

    companion object {
        fun key(pkg: String, convo: String) = "$pkg\u0001$convo"
        fun split(k: String) = k.substringBefore('\u0001') to k.substringAfter('\u0001')
    }

    /** Versiunea termenilor acceptată (0 = încă neacceptați). */
    var termsVersion: Int
        get() = sp.getInt("termsVersion", 0)
        set(v) = sp.edit().putInt("termsVersion", v).apply()

    var showAllApps: Boolean
        get() = sp.getBoolean("showAllApps", false)
        set(v) = sp.edit().putBoolean("showAllApps", v).apply()

    var lastScan: Long
        get() = sp.getLong("lastScan", 0)
        set(v) = sp.edit().putLong("lastScan", v).apply()
}
