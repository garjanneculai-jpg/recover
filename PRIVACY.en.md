# Privacy policy — Gnitia Recover

*Last updated: 16 December 2026 · Version 4*

> This is a translation. The original policy is written in Romanian (`PRIVACY.md`); if the two versions differ, the Romanian version prevails.

## In short
- **Gnitia receives, sees and keeps no data at all.** Everything stays on your phone.
- The app **has no Internet permission**: technically, it cannot send anything anywhere.
- No ads, no analytics, no accounts, no third-party services.

## 1. Who is responsible for the data
Gnitia Recover is a free, open-source app that works **entirely locally**.
The developer (Gnitia, www.gnitia.com) does not collect or process personal data through the app.
The saved data is only on your device and under your exclusive control.

## 2. What is saved on your phone
Only if you turn the features on, and only for the apps you tick:

| Data | Source | Purpose |
|---|---|---|
| Sender name, conversation name, text and time of the message | notifications received on your phone | so you can see messages even if the sender deletes or edits them |
| Images attached to notifications | notifications received | same |
| Copies of photos, videos, voice messages, documents and statuses | the media folders of WhatsApp, WhatsApp Business, Telegram, Viber on your phone | so you keep them even if the original is deleted |
| Copies of files from **extra folders** you choose | those folders on your phone | so you keep them even if the original is deleted |
| **History of all notifications** (title, text, time, app) — *off by default* | all notifications received on the phone, from any app | so you can read a notification you dismissed by mistake |
| **SMS and MMS** (number, text, date, received/sent; for MMS also the attached pictures / video / audio) — *off by default* | your phone's message store | so you have a backup of them and can put them back into the phone |
| SMS received **only while** Gnitia Recover is the default messaging app (during a restore) | the mobile network, through Android | so they are not lost: they are written to the phone's message store and to the backup |
| **Call history** (number, name saved by the phone, date, duration, type) — *off by default* | the phone's call log | same; the names are also shown next to SMS, without contacts access |
| Messages you send with **Reply** in the app | you | so they appear in the conversation |
| Keywords, pinned / locked / excluded conversations, apps whose notifications are hidden | you | for these options to work |
| Your settings (ticked apps, PIN, language, theme, etc.) | you | for the app to work |
| A key derived from the backup password (PBKDF2), **not the password itself** | you | so automatic backups can be encrypted |

The app **does not read** conversations inside other apps, does not access your accounts and does not connect to the
servers of WhatsApp, Meta, Telegram, etc.

## 3. Permissions used
- **Notification access** — to save messages from the notifications of the ticked apps.
- **All files access** (optional) — to copy the media files you receive.
- **Notifications** — to tell you when a message is deleted or edited, and for keyword and service alerts.
- **Fingerprint / face** (optional) — to lock the app. Biometric data stays in the Android system; the app never sees it.
- **Ignore battery optimisation** (optional) — so Android does not stop the app.
- **Foreground service** (optional, off by default) — a permanent notification that keeps the app running.
- **Reading SMS and the call log** (optional, requested only when you turn on their backup) and **writing the call log**
  (only when you choose to restore calls).
- **Default messaging app role** and **receiving SMS / MMS** (only if you start an SMS restore and accept) — the only way
  Android allows messages to be written back into the phone. The app **has no permission to send SMS**. You can take the
  role back at any time by choosing another messaging app in the phone's Settings.
- **Start after reboot** — only to reschedule the local checks and the widget.
- **Replying to notifications** — uses the "Reply" button the messaging app puts in its own notification; no access to your account.

The app does not ask for Internet, contacts, location, microphone or camera access.

## 4. Where and how long it is kept
- In the app's private storage on the phone. It is not included in Google's automatic backups.
- For as long as you choose: "Always", 30 days, 90 days or 1 year (Settings → Keep history).
- A **backup** is created only when you ask for it or, if you turn on automatic backup, periodically in the folder you
  choose (for example a folder synced with Google Drive). The last 3 automatic backups are kept. From there, keeping them
  safe is your responsibility.
- You can protect backups with a **password** (AES-256 encryption with integrity check). Without a password the file is
  not encrypted — keep it safe.
- **Exporting SMS and calls** to a web page happens only when you ask, to the place you choose; that file is not encrypted.
- The home-screen widget shows the latest deleted messages (never the text of locked conversations; no text at all if a
  PIN or fingerprint is set or if you choose so).

## 5. Deleting the data
- Settings → "Delete the whole history", or delete a conversation / message / file / the notification history.
- Uninstalling the app permanently deletes everything it saved (backups you exported elsewhere are not affected).

## 6. Other people's data
The saved messages come from other people. The app is intended **solely for personal use**, on your own phone, for
messages you have already received. Such purely personal use falls outside the scope of the GDPR (art. 2(2)(c) of
Regulation (EU) 2016/679). If you use other people's messages for any other purpose (you publish them, share them, use
them against someone), you become responsible for complying with the law.

## 7. Minimum age
The app is intended for people aged 16 or over.

## 8. Your rights
Gnitia holds no data about you, so there is nothing to provide, correct or delete: you control everything directly in the
app. You have the right to lodge a complaint with a data protection authority — in Romania the ANSPDCP
(www.dataprotection.ro), or the authority of your country of residence.

## 9. Changes
If this policy changes, the new version will be published here and the app will ask you to accept it again.

## 10. Contact
www.gnitia.com
