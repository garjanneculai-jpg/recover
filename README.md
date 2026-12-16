<p align="center"><img src="docs/logo.png" width="128" alt="Gnitia Recover"></p>

# Gnitia Recover

🇷🇴 Română · 🇬🇧 English · 🇫🇷 Français · 🇮🇹 Italiano · 🇩🇪 Deutsch · 🇪🇸 Español · 🇸🇦 العربية · 🇷🇺 Русский

Aplicație Android **gratuită și open source** care păstrează, **local pe telefonul tău**, mesajele pe care le primești,
ca să le poți revedea chiar dacă expeditorul le **șterge** sau le **modifică**.

> ⚠️ **Folosește aplicația doar pe propriul telefon.** Instalarea pe telefonul altcuiva fără acordul lui, ca să-i citești mesajele,
> este interzisă și poate fi infracțiune (art. 302 Cod penal). Vezi [Termenii](TERMS.md).

## Funcții
- **Mesaje șterse**: textul original rămâne vizibil, marcat cu roșu, cu notificare „🗑 X a șters un mesaj”.
- **Mesaje modificate**: vezi textul de dinainte, cu istoric și notificare.
- **Poze, video, mesaje vocale, documente** primite pe WhatsApp, WhatsApp Business, Telegram, Viber: copiate automat; dacă originalul dispare, copia rămâne.
- **Statusurile WhatsApp** pe care le vezi rămân și după 24 h.
- **Mesaje vocale** ascultate direct în aplicație.
- Alegi aplicațiile urmărite (meniul **Apps**): mesageriile găsite pe telefon sunt bifate automat; poți adăuga orice aplicație.
- **Excluderi**: ignoră grupurile sau anumite conversații.
- **Copie de siguranță** `.zip` și restaurare pe un telefon nou.
- Deblocare cu **amprentă / față** sau cod PIN; curățare automată (30 / 90 / 365 zile).
- **8 limbi** (română, engleză, franceză, italiană, germană, spaniolă, arabă, rusă), alese din aplicație; **temă întunecată**.
- **Ghid de pornire** pas cu pas, cu sfaturi pentru bateria fiecărui producător (Xiaomi, Huawei, Samsung, OPPO, vivo…).
- **Alertă dacă serviciul se oprește** și, opțional, serviciu permanent care ține aplicația pornită.
- **Răspunde din aplicație** (prin butonul „Răspunde” al notificării, cât timp aceasta există).
- **Alerte pe cuvinte cheie**, **statistici** (cine șterge cel mai des, ștergeri pe ore, mesaje pe aplicație).
- **Dosare suplimentare urmărite**, **poze afișate în conversație**, **filtre de căutare** (aplicație, perioadă, doar cu șterse).
- **Widget** cu ultimele mesaje șterse; **conversații fixate și blocate** (text ascuns peste tot, deblocare cu amprenta / codul).
- **Copie automată** zilnică / săptămânală, opțional **criptată AES-256** cu parolă; export **HTML** și **PDF**.
- **Copia SMS-urilor, MMS-urilor (cu poze) și a apelurilor** (oprită implicit): citire în aplicație, export într-o pagină citibilă, inclusă în copia de siguranță / Google Drive.
- **Restaurare pe un telefon nou**: apelurile în jurnalul telefonului, iar SMS-urile și MMS-urile în aplicația de mesaje (Gnitia Recover devine aplicația de mesaje implicită doar pe durata restaurării; nu trimite SMS-uri).
- **Istoricul tuturor notificărilor** (oprit implicit) și **ascunderea notificărilor** aplicațiilor alese.

## Confidențialitate
- **Fără Internet**: aplicația nu are permisiunea de acces la rețea; nicio dată nu părăsește telefonul.
- Fără reclame, fără statistici, fără conturi, fără servicii terțe.
- Detalii: [PRIVACY.md](PRIVACY.md) · [EN](PRIVACY.en.md) · [FR](PRIVACY.fr.md) · [IT](PRIVACY.it.md) · [DE](PRIVACY.de.md) · [ES](PRIVACY.es.md) · [AR](PRIVACY.ar.md) · [RU](PRIVACY.ru.md).

## Instalare
1. Fila **[Releases](../../releases/latest)** → descarcă `GnitiaRecover.apk` pe telefon. *Aceasta este singura sursă oficială.*
2. Deschide fișierul și permite instalarea din această sursă.
3. Acceptă termenii la prima pornire, apoi **Permite accesul la notificări**.
   Pe Android 13+, dacă butonul e gri: Setări → Aplicații → Gnitia Recover → ⋮ → **Permite setările restricționate**.
4. Opțional: **Acces la toate fișierele** (pentru poze și vocale) și **Fără restricții de baterie** (Xiaomi, Huawei, Samsung).

Cerințe: Android 8.0 sau mai nou.

## Limite
Ca orice aplicație de acest tip, nu poate recupera: mesaje primite înainte de instalare, mesaje fără notificare
(conversație deschisă pe ecran sau pusă pe silențios), fișiere nedescărcate, conținut „vizualizare unică”. Nu funcționează pe iPhone.

## Mărci
WhatsApp, Messenger, Instagram, Facebook, TikTok, Telegram, Signal, Viber, Snapchat și celelalte nume de aplicații sunt mărci
ale proprietarilor lor, menționate doar pentru a indica compatibilitatea. **Gnitia Recover nu este afiliată, sponsorizată sau
aprobată de aceștia** și nu le accesează serverele sau conturile: folosește doar funcții publice ale sistemului Android.

## Licență
Cod: [MIT](LICENSE). Numele și logo-ul „Gnitia” nu sunt incluse în licență: versiunile modificate trebuie să folosească alt nume și altă pictogramă.
Componente terțe: [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). Termeni de utilizare: [TERMS.md](TERMS.md) · [EN](TERMS.en.md) · [FR](TERMS.fr.md) · [IT](TERMS.it.md) · [DE](TERMS.de.md) · [ES](TERMS.es.md) · [AR](TERMS.ar.md) · [RU](TERMS.ru.md). Versiunea română prevalează.
Versiunea în limba română a documentelor legale prevalează; traducerile sunt oferite pentru înțelegere.

## Pentru dezvoltatori
- `Listener.kt` — serviciul de notificări: salvează mesajele, detectează ștergerile și modificările.
- `MediaWatch.kt` / `Work.kt` — copiază fișierele media noi și observă ce dispare.
- `Db.kt` — baza de date locală (SQLite). `Backup.kt` — copia `.zip` / `.grb` (criptată), manuală și automată.
- `Lang.kt` — limba aleasă; textele sunt în `res/values*/strings.xml` (8 limbi).
- `Phone.kt` (SMS, MMS și apeluri), `SmsRole.kt` (restaurarea SMS), `Onboard.kt`, `Health.kt`, `Replies.kt`, `RecentWidget.kt`, `Export.kt` — ghidul, verificarea serviciului, răspunsurile, widgetul, exportul.
- `Legal.kt` — acordul de la prima pornire, termeni, licențe.
- `MainActivity.kt` / `ChatActivity.kt` / `Ui.kt` — ecranele (stilul Gnitia, font Manrope).

Fiecare modificare pe `main` compilează o versiune nouă (GitHub Actions) și o publică în Releases.
Semnarea folosește secretele depozitului — vezi [SIGNING.md](SIGNING.md).

### Traduceri
Textele aplicației (8 limbi) se scriu în `tools/i18n/` și se generează cu `python3 tools/i18n/gen.py` — vezi [tools/i18n/README.md](tools/i18n/README.md).
