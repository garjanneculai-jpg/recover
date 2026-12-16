package com.gnitia.recover

/** Aplicațiile de mesagerie cunoscute (bifate automat dacă sunt instalate) și frazele lor. */
object Known {
    val apps = linkedMapOf(
        "com.whatsapp" to "WhatsApp",
        "com.whatsapp.w4b" to "WhatsApp Business",
        "com.facebook.orca" to "Messenger",
        "com.facebook.mlite" to "Messenger Lite",
        "com.instagram.android" to "Instagram",
        "com.instagram.lite" to "Instagram Lite",
        "com.zhiliaoapp.musically" to "TikTok",
        "com.ss.android.ugc.trill" to "TikTok",
        "com.zhiliaoapp.musically.go" to "TikTok Lite",
        "org.telegram.messenger" to "Telegram",
        "org.telegram.messenger.web" to "Telegram",
        "org.thunderdog.challegram" to "Telegram X",
        "org.thoughtcrime.securesms" to "Signal",
        "com.viber.voip" to "Viber",
        "com.snapchat.android" to "Snapchat",
        "com.facebook.katana" to "Facebook",
        "com.facebook.lite" to "Facebook Lite",
        "com.google.android.apps.messaging" to "Mesaje (Google)",
        "com.samsung.android.messaging" to "Mesaje Samsung",
        "com.discord" to "Discord",
        "com.skype.raider" to "Skype",
        "com.microsoft.teams" to "Teams",
        "jp.naver.line.android" to "LINE",
        "com.tencent.mm" to "WeChat",
        "com.imo.android.imoim" to "imo",
        "com.twitter.android" to "X (Twitter)",
        "com.linkedin.android" to "LinkedIn",
    )

    /** Textul pe care îl pun aplicațiile în locul unui mesaj șters. */
    private val deleted = listOf(
        "this message was deleted", "acest mesaj a fost șters", "acest mesaj a fost sters",
        "ce message a été supprimé", "message supprimé",
        "este mensaje fue eliminado", "se eliminó este mensaje", "esta mensagem foi apagada",
        "questo messaggio è stato eliminato", "diese nachricht wurde gelöscht",
        "dit bericht is verwijderd", "bu mesaj silindi", "это сообщение удалено",
        "unsent a message", "a anulat trimiterea unui mesaj", "a anulat trimiterea",
        "removed a message", "a eliminat un mesaj", "deleted a message", "a șters un mesaj",
        "a retras un mesaj", "a annulé l'envoi d'un message",
    )

    fun isDeletedNotice(text: String): Boolean {
        val t = text.lowercase().trim().trimEnd('.', '!').trim()
        // Exact textul sau „Nume a anulat trimiterea unui mesaj” (dar nu un mesaj normal care conține fraza).
        return t.length < 70 && deleted.any { t == it || t.endsWith(" $it") || t.startsWith("$it ") }
    }

    private val noise = listOf(
        Regex("^\\d+ (new )?(messages?|mesaje( noi)?|nouveaux messages)", RegexOption.IGNORE_CASE),
        Regex("\\d+ (messages?|mesaje) (from|de la|din) \\d+ (chats?|conversa)", RegexOption.IGNORE_CASE),
        Regex("^(checking for new messages|se caută mesaje noi|recherche de nouveaux messages)", RegexOption.IGNORE_CASE),
        Regex("^(incoming|missed|ongoing) (voice |video )?call", RegexOption.IGNORE_CASE),
        Regex("^apel (vocal |video )?(de intrare|pierdut|în desfășurare|primit)", RegexOption.IGNORE_CASE),
        Regex("(web is currently active|backup in progress|copie de rezervă|is typing|scrie\\.\\.\\.)", RegexOption.IGNORE_CASE),
    )

    fun isNoise(text: String) = noise.any { it.containsMatchIn(text) }

    /** „Grup (3 mesaje)” → „Grup”. */
    fun cleanTitle(s: String) = s.replace(Regex("\\s*\\(\\d+ [^)]*\\)\\s*$"), "")
        .replace(Regex("\\s*·\\s*\\d+ [^·]*$"), "").trim()
}
