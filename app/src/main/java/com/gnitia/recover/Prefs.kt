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

    private fun bool(k: String, d: Boolean) = sp.getBoolean(k, d)
    private fun setB(k: String, v: Boolean) = sp.edit().putBoolean(k, v).apply()
    private fun set(k: String) = sp.getStringSet(k, emptySet())?.toSet() ?: emptySet()
    private fun setS(k: String, v: Set<String>) = sp.edit().putStringSet(k, v).apply()
    private fun str(k: String) = sp.getString(k, "") ?: ""
    private fun setStr(k: String, v: String) = sp.edit().putString(k, v).apply()

    /** Limba aleasă în aplicație ("" = limba telefonului). */
    var lang: String get() = str("lang"); set(v) = setStr("lang", v)
    /** 0 = ca telefonul, 1 = luminoasă, 2 = întunecată. */
    var theme: Int get() = sp.getInt("theme", 0); set(v) = sp.edit().putInt("theme", v).apply()

    var onboarded: Boolean get() = bool("onboarded", false); set(v) = setB("onboarded", v)
    var onboardStep: Int get() = sp.getInt("onboardStep", 0); set(v) = sp.edit().putInt("onboardStep", v).apply()

    /** Cuvinte care declanșează o alertă. */
    var keywords: Set<String> get() = set("keywords"); set(v) = setS("keywords", v)
    /** Conversații fixate sus / blocate („pachet␁nume”). */
    var pinned: Set<String> get() = set("pinned"); set(v) = setS("pinned", v)
    var locked: Set<String> get() = set("locked"); set(v) = setS("locked", v)
    fun isLocked(pkg: String, convo: String) = key(pkg, convo) in locked
    /** Dosare suplimentare urmărite (căi absolute). */
    var folders: Set<String> get() = set("folders"); set(v) = setS("folders", v)
    /** Aplicații ale căror notificări sunt ascunse după ce sunt salvate. */
    var blocked: Set<String> get() = set("blocked"); set(v) = setS("blocked", v)
    /** Istoricul tuturor notificărilor (oprit implicit). */
    var allNotifs: Boolean get() = bool("allNotifs", false); set(v) = setB("allNotifs", v)

    var keepAlive: Boolean get() = bool("keepAlive", false); set(v) = setB("keepAlive", v)
    var healthAlerts: Boolean get() = bool("healthAlerts", true); set(v) = setB("healthAlerts", v)
    var healthPending: Long get() = sp.getLong("healthPending", 0); set(v) = sp.edit().putLong("healthPending", v).apply()

    var widgetPrivate: Boolean get() = bool("widgetPrivate", false); set(v) = setB("widgetPrivate", v)

    /** Copie automată: dosarul ales (URI), la câte zile (0 = oprită), ultima copie. */
    var backupTree: String get() = str("backupTree"); set(v) = setStr("backupTree", v)
    var backupEvery: Int get() = sp.getInt("backupEvery", 0); set(v) = sp.edit().putInt("backupEvery", v).apply()
    var lastBackup: Long get() = sp.getLong("lastBackup", 0); set(v) = sp.edit().putLong("lastBackup", v).apply()
    /** Cheia derivată din parola copiilor (nu parola însăși). */
    var bkSalt: String get() = str("bkSalt"); set(v) = setStr("bkSalt", v)
    var bkKey: String get() = str("bkKey"); set(v) = setStr("bkKey", v)

    /** Copia SMS-urilor și a apelurilor (oprită implicit). */
    var smsBackup: Boolean get() = bool("smsBackup", false); set(v) = setB("smsBackup", v)
    var callsBackup: Boolean get() = bool("callsBackup", false); set(v) = setB("callsBackup", v)
    var lastSmsSync: Long get() = sp.getLong("lastSmsSync", 0); set(v) = sp.edit().putLong("lastSmsSync", v).apply()
    var lastCallSync: Long get() = sp.getLong("lastCallSync", 0); set(v) = sp.edit().putLong("lastCallSync", v).apply()
    var lastMmsSync: Long get() = sp.getLong("lastMmsSync", 0); set(v) = sp.edit().putLong("lastMmsSync", v).apply()
    /** Aplicația de mesaje implicită de dinainte de restaurare, ca să o putem propune înapoi. */
    var smsPrevDefault: String get() = sp.getString("smsPrevDefault", "") ?: ""; set(v) = sp.edit().putString("smsPrevDefault", v).apply()
}
