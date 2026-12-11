#!/usr/bin/env python3
"""Misure locali Android tramite ADB, senza root o dipendenze Python. Non installa APK."""
import argparse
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
        print('Versione installata:', '\n'.join(x.strip() for x in adb('shell', 'dumpsys', 'package', PACKAGE).splitlines() if re.search(r'\bversion(Name|Code)=', x)))
        if args.frames:
            adb('shell', 'dumpsys', 'gfxinfo', PACKAGE, 'reset')
            input('Esegui ora gli stessi esercizi per ogni versione; premi Invio per acquisire i contatori: ')
            result = adb('shell', 'dumpsys', 'gfxinfo', PACKAGE)
            for line in result.splitlines():
                if re.match(r'^\s*(Total frames rendered|Janky frames|\d+th percentile|Number Missed Vsync|Number Slow)', line): print(line.strip())
            print('Contatori HWUI, non misure di accuratezza matematica né di ogni frame.')
        else:
            values = []
            for i in range(args.runs):
                adb('shell', 'am', 'force-stop', PACKAGE)
                t = timing(adb('shell', 'am', 'start', '-W', '-n', COMPONENT))
                values.append(t['TotalTime']); print(f'{i+1}: {t}')
            print(f'TotalTime ms: mediana={statistics.median(values)}, min={min(values)}, max={max(values)}')
            print('Processo fermato, cache del sistema non svuotata; non equivale a benchmark strumentato.')
        return 0
    except (subprocess.SubprocessError, ValueError, EOFError) as exc:
        print(f'Misura non completata: {exc}', file=sys.stderr); return 1


if __name__ == '__main__':
    sys.exit(main())
