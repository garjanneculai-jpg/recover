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
        "com.google.android.apps.messaging" to "Google Messages",
        "com.samsung.android.messaging" to "Samsung Messages",
        "com.discord" to "Discord",
        "com.skype.raider" to "Skype",
        "com.microsoft.teams" to "Teams",
        "jp.naver.line.android" to "LINE",
        "com.tencent.mm" to "WeChat",
        "com.imo.android.imoim" to "imo",
        "com.twitter.android" to "X (Twitter)",
        "com.linkedin.android" to "LinkedIn",
    )

    /** Textul pe care îl pun aplicațiile în locul unui mesaj șters (în mai multe limbi). */
    private val deleted = listOf(
        // English
        "this message was deleted", "you deleted this message", "this message has been deleted", "message deleted",
        "unsent a message", "removed a message", "deleted a message",
        // Română
        "acest mesaj a fost șters", "acest mesaj a fost sters", "ai șters acest mesaj", "mesaj șters",
        "a anulat trimiterea unui mesaj", "a anulat trimiterea", "a eliminat un mesaj", "a șters un mesaj", "a retras un mesaj",
        // Français
        "ce message a été supprimé", "vous avez supprimé ce message", "message supprimé",
        "a annulé l'envoi d'un message", "a annulé l’envoi d’un message", "a retiré un message", "a supprimé un message",
        // Italiano
        "questo messaggio è stato eliminato", "hai eliminato questo messaggio", "messaggio eliminato",
        "ha annullato l'invio di un messaggio", "ha annullato l’invio di un messaggio", "ha rimosso un messaggio",
        // Deutsch
        "diese nachricht wurde gelöscht", "du hast diese nachricht gelöscht", "nachricht gelöscht",
        "hat das senden einer nachricht rückgängig gemacht", "hat eine nachricht zurückgezogen", "hat eine nachricht entfernt",
        // Español
        "este mensaje fue eliminado", "se eliminó este mensaje", "eliminaste este mensaje", "mensaje eliminado",
        "anuló el envío de un mensaje", "eliminó un mensaje",
        // Português
        "esta mensagem foi apagada", "você apagou esta mensagem", "apagou uma mensagem", "cancelou o envio de uma mensagem",
        // العربية
        "تم حذف هذه الرسالة", "لقد حذفت هذه الرسالة", "حذفت هذه الرسالة", "ألغى إرسال رسالة", "ألغت إرسال رسالة", "حذف رسالة",
        // Русский
        "это сообщение удалено", "данное сообщение удалено", "вы удалили это сообщение", "сообщение удалено",
        "отменил отправку сообщения", "отменила отправку сообщения", "удалил сообщение", "удалила сообщение",
        // Nederlands, Türkçe
        "dit bericht is verwijderd", "bu mesaj silindi",
    )

    fun isDeletedNotice(text: String): Boolean {
        val t = text.lowercase().trim().trimEnd('.', '!', '。').trim()
        // Exact textul sau „Nume a anulat trimiterea unui mesaj” (dar nu un mesaj normal care conține fraza).
        return t.length < 80 && deleted.any { t == it || t.endsWith(" $it") || t.startsWith("$it ") }
    }

    private val noise = listOf(
        Regex("^\\d+\\s+(\\S+\\s+)?(messages?|mesaje|messaggi|nachrichten|mensajes|mensagens|сообщени\\w*|رسائل|رسالة)",
            RegexOption.IGNORE_CASE),
        Regex("^(رسائل|رسالة)\\s+(جديدة\\s+)?\\d+"),
        Regex("\\d+ (new )?(messages?|mesaje|messaggi|nachrichten|mensajes|mensagens|сообщени\\w*) (from|de la|din|de|da|von|aus|от|из) \\d+",
            RegexOption.IGNORE_CASE),
        Regex("^(checking for new messages|se caută mesaje noi|recherche de nouveaux messages|ricerca di nuovi messaggi|" +
            "suche nach neuen nachrichten|buscando mensajes nuevos|проверка новых сообщений)", RegexOption.IGNORE_CASE),
        Regex("^(incoming|missed|ongoing) (voice |video )?call", RegexOption.IGNORE_CASE),
        Regex("^apel (vocal |video )?(de intrare|pierdut|în desfășurare|primit)", RegexOption.IGNORE_CASE),
        Regex("^(appel (vocal |vidéo )?(entrant|manqué|en cours)|chiamata (vocale |video )?(in arrivo|persa|in corso)|" +
            "(eingehender|verpasster|laufender) (sprach|video)?anruf|llamada (de voz |de video )?(entrante|perdida|en curso)|" +
            "(входящий|пропущенный) (видео)?звонок|مكالمة (صوتية |فيديو )?(واردة|فائتة|جارية))", RegexOption.IGNORE_CASE),
        Regex("(web is currently active|backup in progress|copie de rezervă|is typing|scrie\\.\\.\\.|est en train d'écrire|" +
            "sta scrivendo|schreibt\\.\\.\\.|está escribiendo|печатает|يكتب)", RegexOption.IGNORE_CASE),
    )

    fun isNoise(text: String) = noise.any { it.containsMatchIn(text) }

    /** „Grup (3 mesaje)” → „Grup”. */
    fun cleanTitle(s: String) = s.replace(Regex("\\s*\\(\\d+ [^)]*\\)\\s*$"), "")
        .replace(Regex("\\s*·\\s*\\d+ [^·]*$"), "").trim()
}
