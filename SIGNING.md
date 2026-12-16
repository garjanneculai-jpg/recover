# Semnarea APK-ului (pentru proprietarul depozitului)

Cheia de semnare **nu** se află în depozit. GitHub Actions o ia din două secrete ale depozitului:

| Secret | Conținut |
|---|---|
| `RECOVER_KEYSTORE` | fișierul `.jks`, codat în base64 (un singur rând) |
| `RECOVER_KEYSTORE_PASSWORD` | parola cheii |

Adăugare: depozit → **Settings** → **Secrets and variables** → **Actions** → **New repository secret**.

Păstrează fișierul `.jks` și parola într-un loc sigur (de exemplu un manager de parole).
Dacă le pierzi, nu mai poți publica actualizări care se instalează peste versiunea existentă.
Dacă cineva le obține, poate publica o falsă actualizare: nu le pune niciodată în depozit.
