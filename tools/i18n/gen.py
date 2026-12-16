"""Generează res/values*/strings.xml în cele 8 limbi ale aplicației.

Folosire (din rădăcina depozitului):  python3 tools/i18n/gen.py
Textele stau în s1.py … s7.py: K("cheie", en, ro, fr, it, de, es, ar, ru). Pluralele în s5.py (P).
Un K(...) cu aceeași cheie, într-un fișier de mai târziu, înlocuiește textul vechi.
"""
import sys, os
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import s1, s2, s3, s4, s5, s6, s7
from s1 import S
P = s5.P
langs = ["en", "ro", "fr", "it", "de", "es", "ar", "ru"]
res = sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "..", "..", "app", "src", "main", "res")
def esc(t):
    t = t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    t = t.replace("\\", "\\\\").replace("'", "\\'").replace('"', '\\"')
    if t[:1] in ("@", "?"): t = "\\" + t
    return t
for i, l in enumerate(langs):
    d = os.path.join(res, "values" if l == "en" else "values-" + l)
    os.makedirs(d, exist_ok=True)
    out = ['<?xml version="1.0" encoding="utf-8"?>', '<!-- Generat: textele aplicației în ' + l + ' -->', "<resources>"]
    for k, v in S.items():
        if k == "app_name":
            if l == "en": out.append('    <string name="app_name" translatable="false">Gnitia Recover</string>')
            continue
        fmt = ' formatted="false"' if ("%" in v[i] and "$" not in v[i]) else ""
        out.append(f'    <string name="{k}"{fmt}>{esc(v[i])}</string>')
    for k, per in P.items():
        out.append(f'    <plurals name="{k}">')
        for q, t in per[l].items():
            out.append(f'        <item quantity="{q}">{esc(t)}</item>')
        out.append("    </plurals>")
    out.append("</resources>")
    open(os.path.join(d, "strings.xml"), "w").write("\n".join(out) + "\n")
print(len(S), "strings x", len(langs))
