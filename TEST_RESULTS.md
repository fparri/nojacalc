# NoJaCalc 1.9.0 — verifiche del 23 dicembre 2026

Baseline esclusiva: nojacalc-1.8.0-source.zip, SHA-256 `dbda9d9fe9cb3ebd841f7a26443571d2445e78b231d74fd83e6c05f457ada0b0`.

## Interventi
- Espansione di Ans condivisa per editor, cronologia, display e offset; radicali e multipli di π conservati quando presenti nei metadati. Il decimale privo di metadati non viene trasformato euristicamente in periodico durante l'espansione. Ciò non garantisce provenienza esatta dopo la modifica manuale di un decimale approssimato.
- Cursore rimappato quando Ans viene espanso; cancellazione di frazione espansa delegata alla gestione esistente. Copia di espressioni e descrizione di errore coerenti con l'espansione.
- Help IT/EN aggiornato, nessun nuovo comando. Versione locale e prefisso CI 1.9. Firma, manifest, dipendenze e toolchain invariati.

## Verifiche effettive
| Prova | Esito |
|---|---|
| Compilazione motore e test con Kotlin desktop 1.9.0, frontend K2 sperimentale, JVM target 17 | OK |
| Esecuzione riflessiva dei metodi annotati Test con implementazione locale delle asserzioni utilizzate | 286 superati, 0 falliti; non JUnit ufficiale |
| Nuovi test | 5: radicale, π, offset, decimale senza inferenza, precedenza scolastica |
| check_res.py | OK |
| unused_strings.py | Nessuna segnalazione |
| unittest strumenti Python | 4/4 |
| benchmark_android.py --self-test | PASS su dati sintetici, nessuna misura reale |
| Gradle/JUnit ufficiale, compilazione Activity, AAPT2, Lint, firma, APK, collaudo Android | Non eseguiti |

JUnit e SDK Android non disponibili; tentativo di download JUnit/Hamcrest fallito per DNS. Il primo tentativo di compilazione desktop con heap predefinito è fallito per memoria; compilazione successiva riuscita con heap 1500 MB e K2. Il harness temporaneo non fa parte del progetto e non sostituisce la CI. Ripetere `./gradlew testDebugUnitTest lintRelease assembleDebug` su ambiente configurato.

## Roadmap e limiti
Completati interventi mirati 1–5, 9 e aggiornamento documentale, con copertura parziale dei casi di cancellazione/annidamento. Suite esistente copre anche equazioni, disequazioni, grafici, geometria, statistica, unità e analisi; non equivale a audit esaustivo degli algoritmi. Revisione visiva di tutti i moduli, accessibilità fisica, layout adattivi, collegamenti UI tra strumenti e benchmark comparativi Android non completati. Nessun refactoring speculativo o nuova modalità. Restano i limiti numerici e di provenienza STO descritti nel master.

## Fonti consultate nel ciclo
- Oracle Java 17 BigDecimal e MathContext: https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/math/BigDecimal.html — distinzione arrotondamento e valore interno.
- Android Views accessibilità: https://developer.android.com/guide/topics/ui/accessibility/views/apps-views — target 48 dp; nessuna verifica fisica in questo ciclo.
- Riferimenti ministeriali del master mantenuti; verifica ministeriale completa non ripetuta nel ciclo.

## Collaudo richiesto
1. Calcolare √2, toccare il risultato, premere x² e =: 2 esatto.
2. In RAD calcolare π/6, toccare il risultato, verificare che π resti modificabile; usare la forma in sin: 1/2.
3. Modificare frazioni e risultati negativi, controllare cursore, cancellazione e cronologia. Verificare Help, TalkBack e caratteri grandi.
4. CI e installazione sopra 1.8.0 con firma abituale, tutti i gate del MASTER.
