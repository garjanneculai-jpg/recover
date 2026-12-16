# Politica de confidențialitate — Gnitia Recover

*Ultima actualizare: 16 decembrie 2026 · Versiunea 4*

> Versiunea originală este cea în limba română; traducerile (engleză, franceză, italiană, germană, spaniolă, arabă, rusă) se află în fișierele `PRIVACY.<limbă>.md`. În caz de diferențe, prevalează versiunea română.

## Pe scurt
- **Gnitia nu primește, nu vede și nu păstrează niciun fel de date.** Totul rămâne pe telefonul tău.
- Aplicația **nu are permisiunea de acces la Internet**: tehnic, nu poate trimite nimic nicăieri.
- Fără reclame, fără statistici, fără conturi, fără servicii terțe.

## 1. Cine răspunde de date
Gnitia Recover este o aplicație gratuită, open source, care funcționează **exclusiv local**.
Dezvoltatorul (Gnitia, www.gnitia.com) nu colectează și nu prelucrează date personale prin aplicație.
Datele salvate se află doar pe dispozitivul tău și sunt sub controlul tău exclusiv.

## 2. Ce date sunt salvate pe telefonul tău
Doar dacă activezi funcțiile respective și doar pentru aplicațiile pe care le bifezi:

| Date | De unde | De ce |
|---|---|---|
| Numele expeditorului, numele conversației, textul și ora mesajului | notificările primite pe telefonul tău | ca să vezi mesajele chiar dacă expeditorul le șterge sau le modifică |
| Imaginile atașate notificărilor | notificările primite | idem |
| Copii ale pozelor, video-urilor, mesajelor vocale, documentelor și statusurilor | dosarele media ale WhatsApp, WhatsApp Business, Telegram, Viber de pe telefonul tău | ca să le păstrezi chiar dacă originalul este șters |
| Copii ale fișierelor din **dosarele suplimentare** alese de tine | dosarele respective de pe telefon | ca să le păstrezi chiar dacă originalul este șters |
| **Istoricul tuturor notificărilor** (titlu, text, oră, aplicație) — *oprit implicit* | toate notificările primite pe telefon, de la orice aplicație | ca să poți citi o notificare închisă din greșeală |
| **SMS-urile și MMS-urile** (număr, text, dată, primit/trimis; pentru MMS și pozele / video / audio atașate) — *oprit implicit* | baza de mesaje a telefonului tău | ca să ai o copie de siguranță a lor și să le poți pune înapoi în telefon |
| SMS-urile primite **doar cât timp** Gnitia Recover este aplicația de mesaje implicită (în timpul restaurării) | rețeaua mobilă, prin Android | ca să nu se piardă: sunt scrise în baza de mesaje a telefonului și în copie |
| **Istoricul de apeluri** (număr, numele salvat de telefon, dată, durată, tip) — *oprit implicit* | jurnalul de apeluri al telefonului | idem; numele apar și lângă SMS-uri, fără acces la agendă |
| Mesajele pe care le trimiți cu **Răspunde** din aplicație | tu | ca să apară în conversație |
| Cuvintele cheie, conversațiile fixate / blocate / excluse, aplicațiile cu notificări ascunse | tu | funcționarea acestor opțiuni |
| Setările tale (aplicații bifate, cod PIN, limbă, temă etc.) | tu | funcționarea aplicației |
| Cheia derivată din parola copiilor (PBKDF2), **nu parola însăși** | tu | ca să poată fi făcute copii automate criptate |

Aplicația **nu citește** conversațiile din interiorul altor aplicații, nu accesează conturile tale, nu se conectează la serverele WhatsApp, Meta, Telegram etc.

## 3. Permisiuni folosite
- **Acces la notificări** — pentru a salva mesajele din notificările aplicațiilor bifate.
- **Acces la toate fișierele** (opțional) — pentru a copia fișierele media primite.
- **Notificări** — pentru a te anunța când un mesaj e șters sau modificat, pentru alertele pe cuvinte și pentru starea serviciului.
- **Amprentă / față** (opțional) — pentru a bloca aplicația. Datele biometrice rămân în sistemul Android; aplicația nu le vede.
- **Ignorarea optimizării bateriei** (opțional) — ca Android să nu oprească aplicația.
- **Serviciu în prim-plan** (opțional, oprit implicit) — o notificare permanentă care ține aplicația pornită.
- **Citirea SMS-urilor și a jurnalului de apeluri** (opțional, cerute doar când pornești copia lor) și **scrierea jurnalului de apeluri** (doar când alegi să restaurezi apelurile).
- **Rolul de aplicație de mesaje implicită** și **primirea SMS / MMS** (doar dacă pornești restaurarea SMS-urilor și accepți) — singura cale prin care Android permite scrierea mesajelor înapoi în telefon. Aplicația **nu are permisiunea de a trimite SMS-uri**. Rolul îl poți lua înapoi oricând alegând altă aplicație de mesaje în Setările telefonului.
- **Pornire după repornirea telefonului** — doar pentru a reprograma verificările locale și widgetul.
- **Răspuns la notificări** — folosește butonul „Răspunde” pe care aplicația de mesagerie îl pune în propria notificare; nu are acces la contul tău.

Aplicația nu cere acces la Internet, la agendă (contacte), la locație, la microfon sau la cameră.

## 4. Unde și cât timp sunt păstrate
- În memoria privată a aplicației, pe telefon. Nu intră în copiile de rezervă automate Google.
- Cât timp alegi tu: „Mereu”, 30 zile, 90 zile sau 1 an (Setări → Păstrează istoricul).
- **Copia de siguranță** se creează doar când o ceri tu sau, dacă activezi copia automată, periodic, în dosarul ales de tine (de exemplu un dosar sincronizat cu Google Drive). Se păstrează ultimele 3 copii automate. De acolo, răspunderea pentru păstrarea lor îți aparține.
- Poți proteja copiile cu o **parolă** (criptare AES-256 cu verificarea integrității). Fără parolă, fișierul nu este criptat — păstrează-l în siguranță.
- **Exportul SMS-urilor și al apelurilor** într-o pagină web se face doar când îl ceri, în locul ales de tine; fișierul nu este criptat.
- Widgetul de pe ecranul principal afișează ultimele mesaje șterse (fără textul conversațiilor blocate; fără niciun text dacă ai cod PIN sau amprentă ori dacă alegi asta).

## 5. Ștergerea datelor
- Setări → „Șterge tot istoricul”, sau ștergerea unei conversații / a unui mesaj / a unui fișier / a istoricului notificărilor.
- Dezinstalarea aplicației șterge definitiv tot ce a salvat (copiile exportate în altă parte nu sunt afectate).

## 6. Datele altor persoane
Mesajele salvate provin de la alte persoane. Aplicația este destinată **exclusiv uzului personal**, pe propriul telefon,
pentru mesaje pe care le-ai primit deja. O astfel de utilizare pur personală este în afara domeniului GDPR
(art. 2 alin. (2) lit. c) din Regulamentul (UE) 2016/679). Dacă folosești mesajele altora în alt scop
(le publici, le distribui, le folosești împotriva cuiva), devii tu responsabil de respectarea legii.

## 7. Vârsta minimă
Aplicația este destinată persoanelor de cel puțin 16 ani.

## 8. Drepturile tale
Gnitia nu deține date despre tine, deci nu are ce să-ți ofere, să corecteze sau să șteargă: tu controlezi totul direct din aplicație.
Ai dreptul să depui o plângere la Autoritatea Națională de Supraveghere a Prelucrării Datelor cu Caracter Personal (www.dataprotection.ro).

## 9. Modificări
Dacă politica se schimbă, versiunea nouă va fi publicată aici și aplicația îți va cere să o accepți din nou.

## 10. Contact
www.gnitia.com

---

### English summary
Gnitia Recover works **entirely offline**: it has no Internet permission, no ads, no analytics, no accounts.
It stores, **only on your phone**, copies of the notifications (sender, chat name, text, time, attached images) of the apps
you select, and optionally copies of received media files. The developer receives no data at all.
Optional features (off unless you turn them on): a history of all notifications, extra watched folders, SMS/MMS and call-log backup and restore (restoring SMS makes the app the default messaging app only temporarily; it never sends SMS), automatic backups
(optionally AES-256 encrypted), a home-screen widget and a keep-alive notification.
Delete everything at any time from Settings, or by uninstalling the app. For personal use only, on your own device, age 16+.
The full English text is in `PRIVACY.en.md` (also available in French, Italian, German, Spanish, Arabic and Russian); the Romanian version prevails.
