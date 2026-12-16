# Gnitia Recover

Aplicație Android care păstrează mesajele **șterse** de alții pe WhatsApp, Messenger, Instagram, TikTok, Telegram, Signal, Viber, Snapchat etc.

- Salvează fiecare mesaj primit, din notificare, chiar în momentul în care ajunge.
- Când cineva îl șterge („Acest mesaj a fost șters” / „a anulat trimiterea unui mesaj”), tu vezi **textul original**, marcat cu roșu.
- **Notificare imediată**: „🗑 Ion a șters un mesaj: …”.
- **Poze, video, mesaje vocale, documente** (WhatsApp, WhatsApp Business, Telegram, Viber): copiate automat; dacă originalul dispare, copia rămâne și e marcată „ȘTERS”.
- **Statusurile WhatsApp** pe care le vezi rămân și după 24 h.
- Alegi tu aplicațiile: la instalare bifează singură mesageriile găsite pe telefon; poți bifa **orice** aplicație („Arată toate aplicațiile”).
- **Mesaje modificate**: vezi textul de dinainte (cu istoric și notificare).
- **Mesaje vocale** ascultate direct în aplicație (și în conversație, lângă mesajul „🎤”).
- **Excluderi**: ignoră grupurile sau anumite conversații.
- **Copie de siguranță** `.zip` (mesaje + fișiere) și restaurare pe un telefon nou.
- Deblocare cu **amprentă / față** sau cod PIN.
- Conversații cu căutare, filtru „doar șterse”, export text, curățare automată (30/90/365 zile).
- Totul rămâne **doar pe telefonul tău** (nicio conexiune la internet).

## Instalare
1. Fila **Releases** → ultima versiune → descarcă `GnitiaRecover.apk` pe telefon.
2. Deschide fișierul și permite instalarea din această sursă.
3. În aplicație: **Permite accesul la notificări** → activează Gnitia Recover.
   Pe Android 13+, dacă butonul e gri: Setări → Aplicații → Gnitia Recover → ⋮ → **Permite setările restricționate**, apoi din nou.
4. **Permite salvarea pozelor și vocalelor** → „Acces la toate fișierele” → activează.
5. Setări → **Fără restricții de baterie** (important pe Xiaomi, Huawei, Samsung).

Fiecare modificare pe `main` compilează o versiune nouă (GitHub Actions) și o pune în Releases.
Se instalează peste cea veche fără să pierzi mesajele salvate.

## Limite (valabile pentru orice aplicație de acest tip)
- Nu recuperează mesaje șterse **înainte** de instalare.
- Nu vede mesajele dintr-un chat pe care îl ai deschis pe ecran (atunci nu apare notificare) sau dintr-un chat pus pe „silențios” fără notificări.
- Pozele/vocalele se salvează doar dacă aplicația de mesagerie le descarcă (descărcare automată pornită).
- Nu merge pe iPhone.

## Cum funcționează
- `Listener.kt`: serviciul de notificări — salvează mesajele și detectează ștergerile.
- `MediaWatch.kt` / `Work.kt`: copiază fișierele noi din dosarele WhatsApp/Telegram și observă ce dispare.
- `Db.kt`: baza de date locală (SQLite).
- `MainActivity.kt` / `ChatActivity.kt` / `Ui.kt`: ecranele în stilul Gnitia (font Manrope).
