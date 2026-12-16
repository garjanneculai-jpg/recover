# Traducerile aplicației

Toate textele aplicației, în cele 8 limbi (en, ro, fr, it, de, es, ar, ru), sunt scrise aici, nu direct în `strings.xml`.

```bash
python3 tools/i18n/gen.py
```

Comanda rescrie `app/src/main/res/values*/strings.xml`. Pentru un text nou, adaugă un rând `K("cheie", en, ro, fr, it, de, es, ar, ru)`
în ultimul fișier `sN.py` (sau într-unul nou, importat în `gen.py`), apoi rulează comanda.
