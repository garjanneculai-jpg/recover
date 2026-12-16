# Informativa sulla privacy — Gnitia Recover

*Ultimo aggiornamento: 16 dicembre 2026 · Versione 4*

> Questa è una traduzione. L'informativa originale è redatta in rumeno (`PRIVACY.md`); in caso di differenze tra le due versioni, prevale la versione rumena.

## In breve
- **Gnitia non riceve, non vede e non conserva alcun dato.** Tutto resta sul tuo telefono.
- L'app **non ha l'autorizzazione di accesso a Internet**: tecnicamente non può inviare nulla da nessuna parte.
- Niente pubblicità, niente statistiche, niente account, niente servizi di terze parti.

## 1. Chi è responsabile dei dati
Gnitia Recover è un'app gratuita e open source che funziona **interamente in locale**.
Lo sviluppatore (Gnitia, www.gnitia.com) non raccoglie né tratta dati personali tramite l'app.
I dati salvati si trovano solo sul tuo dispositivo e sono sotto il tuo controllo esclusivo.

## 2. Cosa viene salvato sul telefono
Solo se attivi le relative funzioni e solo per le app che selezioni:

| Dati | Origine | Scopo |
|---|---|---|
| Nome del mittente, nome della chat, testo e ora del messaggio | le notifiche ricevute sul tuo telefono | per vedere i messaggi anche se il mittente li elimina o li modifica |
| Immagini allegate alle notifiche | le notifiche ricevute | idem |
| Copie di foto, video, messaggi vocali, documenti e stati | le cartelle multimediali di WhatsApp, WhatsApp Business, Telegram, Viber sul tuo telefono | per conservarli anche se l'originale viene eliminato |
| Copie dei file delle **cartelle aggiuntive** da te scelte | quelle cartelle sul telefono | per conservarli anche se l'originale viene eliminato |
| **Cronologia di tutte le notifiche** (titolo, testo, ora, app) — *disattivata per impostazione predefinita* | tutte le notifiche ricevute sul telefono, da qualsiasi app | per rileggere una notifica chiusa per errore |
| **SMS e MMS** (numero, testo, data, ricevuto/inviato; per gli MMS anche foto / video / audio allegati) — *disattivato per impostazione predefinita* | l'archivio messaggi del telefono | per averne un backup e poterli rimettere nel telefono |
| SMS ricevuti **solo mentre** Gnitia Recover è l'app messaggi predefinita (durante un ripristino) | la rete mobile, tramite Android | per non perderli: vengono scritti nell'archivio messaggi del telefono e nel backup |
| **Cronologia chiamate** (numero, nome salvato dal telefono, data, durata, tipo) — *disattivata per impostazione predefinita* | il registro chiamate del telefono | idem; i nomi compaiono anche accanto agli SMS, senza accesso alla rubrica |
| Messaggi che invii con **Rispondi** nell'app | tu | per mostrarli nella chat |
| Parole chiave, chat fissate / bloccate / escluse, app con notifiche nascoste | tu | funzionamento di queste opzioni |
| Le tue impostazioni (app selezionate, PIN, lingua, tema, ecc.) | tu | funzionamento dell'app |
| Una chiave derivata dalla password dei backup (PBKDF2), **non la password stessa** | tu | per poter cifrare i backup automatici |

L'app **non legge** le chat all'interno di altre app, non accede ai tuoi account e non si collega ai server di WhatsApp, Meta, Telegram, ecc.

## 3. Autorizzazioni usate
- **Accesso alle notifiche** — per salvare i messaggi dalle notifiche delle app selezionate.
- **Accesso a tutti i file** (facoltativo) — per copiare i file multimediali ricevuti.
- **Notifiche** — per avvisarti quando un messaggio viene eliminato o modificato, e per gli avvisi su parole chiave e sullo stato del servizio.
- **Impronta / volto** (facoltativo) — per bloccare l'app. I dati biometrici restano nel sistema Android; l'app non li vede mai.
- **Ignorare l'ottimizzazione della batteria** (facoltativo) — perché Android non chiuda l'app.
- **Servizio in primo piano** (facoltativo, disattivato per impostazione predefinita) — una notifica permanente che mantiene attiva l'app.
- **Lettura di SMS e registro chiamate** (facoltativa, richiesta solo quando attivi il loro backup) e **scrittura del registro
  chiamate** (solo quando scegli di ripristinare le chiamate).
- **Ruolo di app messaggi predefinita** e **ricezione di SMS / MMS** (solo se avvii un ripristino degli SMS e accetti) — l'unico
  modo in cui Android consente di riscrivere i messaggi nel telefono. L'app **non ha l'autorizzazione di inviare SMS**. Puoi
  riprendere il ruolo in qualsiasi momento scegliendo un'altra app messaggi nelle Impostazioni del telefono.
- **Avvio dopo il riavvio** — solo per riprogrammare i controlli locali e il widget.
- **Risposta alle notifiche** — usa il pulsante «Rispondi» che l'app di messaggistica inserisce nella propria notifica; nessun accesso al tuo account.

L'app non chiede l'accesso a Internet, alla rubrica, alla posizione, al microfono o alla fotocamera.

## 4. Dove e per quanto tempo vengono conservati
- Nella memoria privata dell'app, sul telefono. Non sono inclusi nei backup automatici di Google.
- Per il tempo che scegli: «Sempre», 30 giorni, 90 giorni o 1 anno (Impostazioni → Conserva la cronologia).
- Un **backup** viene creato solo quando lo chiedi o, se attivi il backup automatico, periodicamente nella cartella che scegli
  (ad esempio una cartella sincronizzata con Google Drive). Vengono conservati gli ultimi 3 backup automatici. Da lì, la loro
  custodia è sotto la tua responsabilità.
- Puoi proteggere i backup con una **password** (cifratura AES-256 con verifica dell'integrità). Senza password il file non è cifrato — conservalo al sicuro.
- **L'esportazione di SMS e chiamate** in una pagina web avviene solo quando la chiedi, nel luogo che scegli; quel file non è cifrato.
- Il widget della schermata iniziale mostra gli ultimi messaggi eliminati (mai il testo delle chat bloccate; nessun testo se è
  impostato un PIN o l'impronta, o se lo scegli tu).

## 5. Cancellazione dei dati
- Impostazioni → «Elimina tutta la cronologia», oppure eliminazione di una chat / un messaggio / un file / della cronologia delle notifiche.
- La disinstallazione dell'app cancella definitivamente tutto ciò che ha salvato (i backup esportati altrove non sono interessati).

## 6. Dati di altre persone
I messaggi salvati provengono da altre persone. L'app è destinata **esclusivamente all'uso personale**, sul tuo telefono, per
messaggi che hai già ricevuto. Un uso puramente personale di questo tipo non rientra nell'ambito di applicazione del GDPR
(art. 2, paragrafo 2, lettera c), del Regolamento (UE) 2016/679). Se usi i messaggi altrui per altri scopi (li pubblichi, li
condividi, li usi contro qualcuno), diventi tu responsabile del rispetto della legge.

## 7. Età minima
L'app è destinata a persone di almeno 16 anni.

## 8. I tuoi diritti
Gnitia non detiene dati su di te, quindi non ha nulla da fornirti, correggere o cancellare: controlli tutto direttamente
dall'app. Hai il diritto di presentare un reclamo a un'autorità di protezione dei dati — in Romania l'ANSPDCP
(www.dataprotection.ro), in Italia il Garante per la protezione dei dati personali, o l'autorità del tuo paese di residenza.

## 9. Modifiche
Se questa informativa cambia, la nuova versione sarà pubblicata qui e l'app ti chiederà di accettarla di nuovo.

## 10. Contatto
www.gnitia.com
