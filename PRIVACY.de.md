# Datenschutzerklärung — Gnitia Recover

*Letzte Aktualisierung: 16. Dezember 2026 · Version 4*

> Dies ist eine Übersetzung. Die ursprüngliche Erklärung ist auf Rumänisch verfasst (`PRIVACY.md`); bei Abweichungen zwischen beiden Fassungen gilt die rumänische Fassung.

## Kurz gesagt
- **Gnitia erhält, sieht und speichert keinerlei Daten.** Alles bleibt auf deinem Telefon.
- Die App **hat keine Internet-Berechtigung**: technisch kann sie nichts irgendwohin senden.
- Keine Werbung, keine Statistiken, keine Konten, keine Drittanbieterdienste.

## 1. Verantwortlich für die Daten
Gnitia Recover ist eine kostenlose Open-Source-App, die **vollständig lokal** funktioniert.
Der Entwickler (Gnitia, www.gnitia.com) erhebt und verarbeitet über die App keine personenbezogenen Daten.
Die gespeicherten Daten befinden sich nur auf deinem Gerät und unterliegen ausschließlich deiner Kontrolle.

## 2. Was auf deinem Telefon gespeichert wird
Nur wenn du die jeweiligen Funktionen einschaltest, und nur für die Apps, die du auswählst:

| Daten | Herkunft | Zweck |
|---|---|---|
| Name des Absenders, Name des Chats, Text und Uhrzeit der Nachricht | die auf deinem Telefon empfangenen Benachrichtigungen | damit du Nachrichten sehen kannst, auch wenn der Absender sie löscht oder bearbeitet |
| An Benachrichtigungen angehängte Bilder | die empfangenen Benachrichtigungen | ebenso |
| Kopien von Fotos, Videos, Sprachnachrichten, Dokumenten und Status | die Medienordner von WhatsApp, WhatsApp Business, Telegram, Viber auf deinem Telefon | damit du sie behältst, auch wenn das Original gelöscht wird |
| Kopien der Dateien aus **zusätzlichen Ordnern**, die du wählst | diese Ordner auf dem Telefon | damit du sie behältst, auch wenn das Original gelöscht wird |
| **Verlauf aller Benachrichtigungen** (Titel, Text, Uhrzeit, App) — *standardmäßig aus* | alle auf dem Telefon empfangenen Benachrichtigungen, von jeder App | damit du eine versehentlich geschlossene Benachrichtigung lesen kannst |
| **SMS und MMS** (Nummer, Text, Datum, empfangen/gesendet; bei MMS auch angehängte Bilder / Videos / Audio) — *standardmäßig aus* | der Nachrichtenspeicher deines Telefons | damit du eine Sicherung hast und sie ins Telefon zurückschreiben kannst |
| SMS, die **nur während** Gnitia Recover Standard-SMS-App ist (bei einer Wiederherstellung), empfangen werden | das Mobilfunknetz, über Android | damit sie nicht verloren gehen: sie werden in den Nachrichtenspeicher des Telefons und in die Sicherung geschrieben |
| **Anrufliste** (Nummer, vom Telefon gespeicherter Name, Datum, Dauer, Art) — *standardmäßig aus* | das Anrufprotokoll des Telefons | ebenso; die Namen erscheinen auch neben den SMS, ohne Zugriff auf die Kontakte |
| Nachrichten, die du mit **Antworten** in der App sendest | du | damit sie im Chat erscheinen |
| Stichwörter, angeheftete / gesperrte / ausgeschlossene Chats, Apps mit ausgeblendeten Benachrichtigungen | du | Funktion dieser Optionen |
| Deine Einstellungen (ausgewählte Apps, PIN, Sprache, Design usw.) | du | Funktion der App |
| Ein aus dem Sicherungspasswort abgeleiteter Schlüssel (PBKDF2), **nicht das Passwort selbst** | du | damit automatische Sicherungen verschlüsselt werden können |

Die App **liest keine** Chats innerhalb anderer Apps, greift nicht auf deine Konten zu und verbindet sich nicht mit den Servern
von WhatsApp, Meta, Telegram usw.

## 3. Verwendete Berechtigungen
- **Zugriff auf Benachrichtigungen** — um die Nachrichten aus den Benachrichtigungen der ausgewählten Apps zu speichern.
- **Zugriff auf alle Dateien** (optional) — um empfangene Mediendateien zu kopieren.
- **Benachrichtigungen** — um dich zu informieren, wenn eine Nachricht gelöscht oder bearbeitet wird, sowie für Stichwort-Hinweise und den Dienststatus.
- **Fingerabdruck / Gesicht** (optional) — um die App zu sperren. Biometrische Daten bleiben im Android-System; die App sieht sie nie.
- **Akku-Optimierung ignorieren** (optional) — damit Android die App nicht beendet.
- **Vordergrunddienst** (optional, standardmäßig aus) — eine dauerhafte Benachrichtigung, die die App aktiv hält.
- **Lesen von SMS und Anrufprotokoll** (optional, nur angefordert, wenn du deren Sicherung einschaltest) und **Schreiben des
  Anrufprotokolls** (nur, wenn du Anrufe wiederherstellen möchtest).
- **Rolle als Standard-SMS-App** und **Empfang von SMS / MMS** (nur, wenn du eine SMS-Wiederherstellung startest und zustimmst) —
  der einzige Weg, auf dem Android das Zurückschreiben von Nachrichten ins Telefon erlaubt. Die App **hat keine Berechtigung, SMS
  zu senden**. Du kannst die Rolle jederzeit zurücknehmen, indem du in den Telefoneinstellungen eine andere SMS-App wählst.
- **Start nach dem Neustart** — nur um die lokalen Prüfungen und das Widget neu zu planen.
- **Antworten auf Benachrichtigungen** — nutzt die Schaltfläche „Antworten“, die die Messaging-App in ihre eigene Benachrichtigung einfügt; kein Zugriff auf dein Konto.

Die App fordert keinen Zugriff auf Internet, Kontakte, Standort, Mikrofon oder Kamera an.

## 4. Wo und wie lange gespeichert wird
- Im privaten Speicher der App auf dem Telefon. Die Daten sind nicht Teil der automatischen Google-Sicherungen.
- So lange, wie du es wählst: „Immer“, 30 Tage, 90 Tage oder 1 Jahr (Einstellungen → Verlauf behalten).
- Eine **Sicherung** wird nur erstellt, wenn du sie anforderst, oder, wenn du die automatische Sicherung einschaltest, regelmäßig
  in dem Ordner deiner Wahl (zum Beispiel einem mit Google Drive synchronisierten Ordner). Die letzten 3 automatischen Sicherungen
  werden aufbewahrt. Ab dort liegt ihre sichere Aufbewahrung in deiner Verantwortung.
- Du kannst Sicherungen mit einem **Passwort** schützen (AES-256-Verschlüsselung mit Integritätsprüfung). Ohne Passwort ist die
  Datei nicht verschlüsselt — bewahre sie sicher auf.
- **Der Export von SMS und Anrufen** in eine Webseite erfolgt nur auf deinen Wunsch, an den Ort deiner Wahl; diese Datei ist nicht verschlüsselt.
- Das Widget auf dem Startbildschirm zeigt die zuletzt gelöschten Nachrichten (nie den Text gesperrter Chats; gar keinen Text,
  wenn eine PIN oder ein Fingerabdruck eingerichtet ist oder du das wählst).

## 5. Löschen der Daten
- Einstellungen → „Gesamten Verlauf löschen“, oder Löschen eines Chats / einer Nachricht / einer Datei / des Benachrichtigungsverlaufs.
- Das Deinstallieren der App löscht endgültig alles, was sie gespeichert hat (anderswo exportierte Sicherungen sind nicht betroffen).

## 6. Daten anderer Personen
Die gespeicherten Nachrichten stammen von anderen Personen. Die App ist **ausschließlich für den persönlichen Gebrauch** bestimmt,
auf deinem eigenen Telefon, für Nachrichten, die du bereits erhalten hast. Eine solche ausschließlich persönliche Nutzung fällt
nicht in den Anwendungsbereich der DSGVO (Art. 2 Abs. 2 Buchst. c der Verordnung (EU) 2016/679). Wenn du die Nachrichten anderer
zu einem anderen Zweck verwendest (sie veröffentlichst, weitergibst, gegen jemanden verwendest), bist du selbst für die Einhaltung
des Gesetzes verantwortlich.

## 7. Mindestalter
Die App ist für Personen ab 16 Jahren bestimmt.

## 8. Deine Rechte
Gnitia besitzt keine Daten über dich und hat daher nichts bereitzustellen, zu berichtigen oder zu löschen: du steuerst alles
direkt in der App. Du hast das Recht, dich bei einer Datenschutzaufsichtsbehörde zu beschweren — in Rumänien bei der ANSPDCP
(www.dataprotection.ro) oder bei der Behörde deines Wohnsitzlandes.

## 9. Änderungen
Wenn sich diese Erklärung ändert, wird die neue Fassung hier veröffentlicht und die App bittet dich, sie erneut zu akzeptieren.

## 10. Kontakt
www.gnitia.com
