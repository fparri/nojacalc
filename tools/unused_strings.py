"""Elenca (e con --remove toglie) le stringhe non usate da codice o XML."""
import re, sys, pathlib
root = pathlib.Path(sys.argv[1])
res = root / 'app/src/main/res'
code = ''
for p in list((root/'app/src/main/java').rglob('*.kt')) + list(res.rglob('*.xml')) + [root/'app/src/main/AndroidManifest.xml']:
    if p.parent.name.startswith('values') and p.name == 'strings.xml':
        continue
    code += p.read_text()
names = re.findall(r'<string name="([^"]+)"', (res/'values/strings.xml').read_text())
unused = [n for n in names if not re.search(r'(R\.string\.%s\b|@string/%s\b)' % (n, n), code)]
print('\n'.join(unused))
if '--remove' in sys.argv:
    for f in res.glob('values*/strings.xml'):
        s = f.read_text()
        for n in unused:
            s = re.sub(r'\n[ \t]*<string name="%s"[^>]*>.*?</string>' % re.escape(n), '', s, flags=re.S)
        f.write_text(s)
