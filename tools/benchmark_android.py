#!/usr/bin/env python3
"""Misure locali Android tramite ADB, senza root o dipendenze Python. Non installa APK."""
import argparse
import datetime
import json
from pathlib import Path
import re
import shutil
import statistics
import subprocess
import sys

PACKAGE = 'io.github.fparri.nojacalc'
COMPONENT = PACKAGE + '/.MainActivity'


def timing(text):
    fields = dict(re.findall(r'^\s*(TotalTime|WaitTime):\s*(\d+)\s*$', text, re.M))
    if not re.search(r'^Status:\s*ok\s*$', text, re.M) or 'TotalTime' not in fields:
        raise ValueError('Avvio non confermato da am start -W')
    return {k: int(v) for k, v in fields.items()}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--serial', help='Seriale dispositivo ADB, se più dispositivi collegati')
    parser.add_argument('--runs', type=int, default=7, help='Ripetizioni avvio a processo fermato (1–30)')
    parser.add_argument('--frames', action='store_true', help='Azzera contatori gfxinfo, esegui manualmente esercizi, poi leggi riepilogo')
    parser.add_argument('--self-test', action='store_true', help='Verifica sintetica del parser, non misura Android')
    parser.add_argument('--json', type=Path, help='Salva le misure e il contesto in JSON locale')
    parser.add_argument('--scenario', default='', help='Descrizione della prova (font, temperatura, esercizi, impostazioni)')
    args = parser.parse_args()
    if args.self_test:
        assert timing('Status: ok\nTotalTime: 450\nWaitTime: 480\n') == {'TotalTime': 450, 'WaitTime': 480}
        try:
            timing('Error: Activity not started')
        except ValueError:
            print('PASS: parser timing (dati sintetici)'); return 0
        raise AssertionError('Errore non rilevato')
    if not 1 <= args.runs <= 30: parser.error('--runs deve essere tra 1 e 30')
    if not shutil.which('adb'): parser.error('adb non disponibile; installare Android Platform Tools sul PC')
    prefix = ['adb'] + (['-s', args.serial] if args.serial else [])
    def adb(*cmd):
        return subprocess.check_output(prefix + list(cmd), text=True, timeout=60, stderr=subprocess.STDOUT)
    try:
        if adb('get-state').strip() != 'device': raise ValueError('Dispositivo non autorizzato o non collegato')
        version = [x.strip() for x in adb('shell', 'dumpsys', 'package', PACKAGE).splitlines() if re.search(r'\bversion(Name|Code)=', x)]
        if not version: raise ValueError('NoJaCalc non installata o versione non rilevata')
        print('Versione installata:', '\n'.join(version))
        record = {'schema': 1, 'timestamp_utc': datetime.datetime.now(datetime.timezone.utc).isoformat(),
                  'package': PACKAGE, 'version': version, 'scenario': args.scenario,
                  'model': adb('shell','getprop','ro.product.model').strip(),
                  'android': adb('shell','getprop','ro.build.version.release').strip(),
                  'api': adb('shell','getprop','ro.build.version.sdk').strip(),
                  'display': adb('shell','wm','size').strip(), 'density': adb('shell','wm','density').strip(),
                  'font_scale': adb('shell','settings','get','system','font_scale').strip()}
        if args.frames:
            adb('shell', 'dumpsys', 'gfxinfo', PACKAGE, 'reset')
            input('Esegui ora gli stessi esercizi per ogni versione; premi Invio per acquisire i contatori: ')
            result = adb('shell', 'dumpsys', 'gfxinfo', PACKAGE)
            counters = [line.strip() for line in result.splitlines() if re.match(r'^\s*(Total frames rendered|Janky frames|\d+th percentile|Number Missed Vsync|Number Slow)', line)]
            if not counters: raise ValueError('Nessun contatore HWUI riconosciuto')
            print('\n'.join(counters)); record.update(mode='frames', counters=counters)
            print('Contatori HWUI, non misure di accuratezza matematica né di ogni frame.')
        else:
            values = []; samples = []
            for i in range(args.runs):
                adb('shell', 'am', 'force-stop', PACKAGE)
                t = timing(adb('shell', 'am', 'start', '-W', '-n', COMPONENT))
                values.append(t['TotalTime']); samples.append(t); print(f'{i+1}: {t}')
            print(f'TotalTime ms: mediana={statistics.median(values)}, min={min(values)}, max={max(values)}')
            record.update(mode='process_stopped_start', samples=samples, median_ms=statistics.median(values), min_ms=min(values), max_ms=max(values))
            print('Processo fermato, cache del sistema non svuotata; non equivale a benchmark strumentato.')
        if args.json:
            args.json.write_text(json.dumps(record, ensure_ascii=False, indent=2)+'\n', encoding='utf-8')
        return 0
    except (subprocess.SubprocessError, ValueError, EOFError, OSError) as exc:
        print(f'Misura non completata: {exc}', file=sys.stderr); return 1


if __name__ == '__main__':
    sys.exit(main())
