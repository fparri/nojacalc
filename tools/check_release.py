#!/usr/bin/env python3
"""Controlli conservativi sul manifest compilato e sul report runtime di Gradle; solo stdlib."""
import argparse
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

PACKAGE = 'io.github.fparri.nojacalc'
A = '{http://schemas.android.com/apk/res/android}'
ALLOWED = {('org.jetbrains.kotlin', n) for n in ('kotlin-stdlib', 'kotlin-stdlib-jdk7', 'kotlin-stdlib-jdk8', 'kotlin-stdlib-common', 'kotlin-stdlib-bom')} | {('org.jetbrains', 'annotations')}


def check_manifest(xml, version, code):
    root = ET.fromstring(xml)
    def require(ok, message):
        if not ok:
            raise ValueError(message)
    require(root.tag == 'manifest' and root.get('package') == PACKAGE, 'Identità APK inattesa')
    require(root.get(A+'versionName') == version and root.get(A+'versionCode') == str(code), 'Versione APK inattesa')
    require(not any(e.tag.startswith('uses-permission') for e in root), 'Permesso nel manifest finale')
    sdk = root.find('uses-sdk')
    require(sdk is not None and sdk.get(A+'minSdkVersion') == '26' and sdk.get(A+'targetSdkVersion') == '37', 'SDK inatteso')
    app = root.find('application')
    require(app is not None and app.get(A+'allowBackup') == 'false', 'Backup non esplicitamente disabilitato')
    require(app.get(A+'enableOnBackInvokedCallback') == 'true', 'Predictive back disabilitato')
    def name(e):
        v = e.get(A+'name', '')
        return PACKAGE+v if v.startswith('.') else v
    expected = {PACKAGE+'.'+n for n in ('MainActivity','IconCoral','IconBlue','IconGraphite')}
    actual = {name(e) for e in app if e.tag in ('activity','activity-alias','service','receiver','provider') and e.get(A+'exported') == 'true'}
    require(expected == actual, 'Componenti esportati inattesi')


def check_dependencies(report):
    if 'releaseRuntimeClasspath' not in report or 'FAILED' in report or 'No dependencies' in report:
        raise ValueError('Report runtime assente, vuoto o risoluzione fallita')
    matches = re.findall(r'(?:\+---|\\---)\s+([^\s:]+):([^\s:]+):', report)
    if not matches or ('org.jetbrains.kotlin','kotlin-stdlib') not in matches:
        raise ValueError('Classpath non riconosciuto: stdlib non trovata')
    extra = set(matches)-ALLOWED
    if extra:
        raise ValueError('Dipendenze non ammesse: '+repr(sorted(extra)))
    # Un progetto o file locale non produce una coordinata Maven: non ignorarlo.
    for line in report.splitlines():
        if re.search(r'(?:\+---|\\---)\s+', line) and not re.search(r'(?:\+---|\\---)\s+[^\s:]+:[^\s:]+:', line):
            raise ValueError('Nodo runtime non riconosciuto: '+line.strip())


def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('--manifest',type=Path); p.add_argument('--dependencies',type=Path)
    p.add_argument('--version'); p.add_argument('--code',type=int)
    args=p.parse_args()
    if not args.manifest and not args.dependencies: p.error('Specificare un report')
    try:
        if args.manifest:
            if not args.version or args.code is None: p.error('Versione e code obbligatori')
            check_manifest(args.manifest.read_text(),args.version,args.code)
        if args.dependencies: check_dependencies(args.dependencies.read_text())
    except (ValueError,OSError,ET.ParseError) as e:
        print('FAIL:',e,file=sys.stderr); return 1
    print('PASS: controllo release');return 0

if __name__ == '__main__': sys.exit(main())
