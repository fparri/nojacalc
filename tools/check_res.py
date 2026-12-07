"""Controlla i riferimenti tra risorse (manifest e XML) e le traduzioni, senza aapt2."""
import os, re, sys, xml.etree.ElementTree as ET
main = sys.argv[1]
res = os.path.join(main, 'res')
defined = {}
strings = {}
problems = []
seen = {}
for d in os.listdir(res):
    base = d.split("-")[0]; p = os.path.join(res, d)
    if not os.path.isdir(p): continue
    for f in os.listdir(p):
        name = os.path.splitext(f)[0]
        if base == 'values':
            for e in ET.parse(os.path.join(p, f)).getroot():
                tag = e.tag if e.tag != 'item' else e.get('type')
                # Lo stesso nome due volte nella stessa cartella (anche in file diversi) blocca aapt2.
                key = (d, tag, e.get('name'))
                if key in seen: problems.append(f'{d}/{f}: {tag}/{e.get("name")} definito due volte (anche in {seen[key]})')
                seen[key] = f
                defined.setdefault(tag, set()).add(e.get('name'))
                if tag == 'string':
                    strings.setdefault(d, {})[e.get('name')] = e.get('translatable') != 'false'
        else:
            defined.setdefault(base, set()).add(name)
files = [os.path.join(main, 'AndroidManifest.xml')] + [os.path.join(r, f) for r, _, fs in os.walk(res) for f in fs if f.endswith('.xml')]
for path in files:
    text = open(path).read()
    for kind, name in re.findall(r'@(color|drawable|mipmap|style|string|xml|dimen)/([A-Za-z0-9_.]+)', text):
        if name not in defined.get(kind, set()):
            problems.append(f'{path}: @{kind}/{name} non definito')
# Apostrofi non protetti: aapt2 li rifiuta.
for d in os.listdir(res):
    f = os.path.join(res, d, 'strings.xml')
    if not os.path.exists(f): continue
    for name, value in re.findall(r'<string name="([^"]+)"[^>]*>(.*?)</string>', open(f).read(), re.S):
        if not (value.startswith('"') and value.endswith('"')) and re.search(r"(?<!\\)'", value):
            problems.append(f'{d}/strings.xml: apostrofo senza \\ in {name}')
default = strings.get('values', {})
for loc, table in strings.items():
    if loc == 'values': continue
    for name in table:
        if name not in default: problems.append(f'{loc}: {name} non esiste in values')
        elif not default[name]: problems.append(f'{loc}: {name} è translatable=false in values')
    for name, tr in default.items():
        if tr and name not in table: problems.append(f'{loc}: manca la traduzione di {name}')
print('\n'.join(problems) or 'OK risorse')

sys.exit(1 if problems else 0)
