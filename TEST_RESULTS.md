# NoJaCalc — 1.3.0 candidata, verifiche dell’11 dicembre 2026

Baseline: `nojacalc-1.1.0-source.zip` (235 test JVM adattati PASS). Aggiornamento cumulativo, non due release pubblicate. Identità, firma, SDK, tre temi e perimetro scolastico invariati.

## Ciclo attuale
- 243 PASS / 0 FAIL, 8 nuovi casi (`EditorHintsTest`, `RoadmapTest`). Runner riflessivo con annotazioni e asserzioni compatibili JUnit, Kotlin 1.9.0, JDK locale, Linux x86_64. Eseguito sul sorgente engine consegnato, non sulla UI. Quattro `ArrayDeque.addLast` sostituite da `add` nel sorgente, equivalenti nell’inserimento in coda, per compatibilità del compilatore; un test preesistente sul token E aggiornato per verificare anche la posizione nota dell’errore. Nessuna aspettativa matematica indebolita. Non JUnit ufficiale.
- Editor: coppie di parentesi, frazioni annidate, errori localizzati solo quando noti, stato errore cancellato alla modifica. Limiti parser 512 token e 10000 caratteri. Mappa display ed evidenziazione Android da collaudare; alcune rappresentazioni complesse non consentono mappatura.
- Limiti: costanti piccole preservate, confronto relativo fra lati; non risolve il problema generale della convergenza. Studio: intervalli mostrati con confini del campo analizzato, senza infinita estensione implicita. Audit generale di forme esatte, zeri e integrali aperto.
- UI: sans-serif, layoutPolicy condivisa, tasti che recuperano dimensione al resize, pannello strumenti unificato, schede Statistica, focus e touch target quando lo spazio lo consente. Layout compatto può avere righe sotto 48 dp; verificare effettive aree touch, font 200%, tastiera, rotazione e multi-window. Nessun collaudo Android.
- Cronologia integrata su display ≥220 dp, pannello laterale per finestre ampie, fallback dialogo; cache cursore delle due varianti, cache valutazione Unità. Nessuna accelerazione misurata. Appunti scientifici: solo contenuto interamente riconoscibile; non generalizzare a testo misto.
- `tools/benchmark_android.py --self-test`: PASS parser sintetico; nessuna misurazione su dispositivo. Usare --runs 7 e --frames su ciascuna versione nelle medesime condizioni; annotare dispositivo/OS, temperatura, impostazioni, font e sequenza operazioni. Avvio a processo fermato, non cache fredda completa; gfxinfo non misura ogni sorgente di rendering.
- `help_content.py`, `check_res.py`, `unused_strings.py`: PASS; controllo XML/YAML e ZIP eseguito in confezionamento. Non aapt2 o lint.
- `bash gradlew --offline testDebugUnitTest`: download Gradle 9.5.0 fallito (`UnknownHostException: services.gradle.org`). SDK, adb, dispositivo e firma permanente non disponibili. Build ufficiale, lint, firma e APK non verificati.

## Ricerca tecnica
- Android Views adattive: https://developer.android.com/develop/ui/views/layout/responsive-adaptive-design-with-views ; classi finestra https://developer.android.com/develop/ui/compose/layouts/adaptive/use-window-size-classes (principi, non import Compose).
- Span pubblici: https://developer.android.com/develop/ui/views/text-and-emoji/spans ; mapping sorgente/display da conservare. Accessibilità: https://developer.android.com/guide/topics/ui/accessibility/views/apps-views ; https://developer.android.com/about/versions/14/features#non-linear-font-scaling (font 200%, conversioni SP non lineari).
- Misure: https://developer.android.com/topic/performance/vitals/launch-time ; https://developer.android.com/tools/dumpsys (contatori e limiti). Non introdotti benchmark runtime.
- NIST DLMF https://dlmf.nist.gov/3.8 e https://dlmf.nist.gov/3.9 : radici e limiti della convergenza numerica; nessun certificatore generale. Non importato codice esterno.
- Riferimenti precedenti conservati: Chan/Golub/LeVeque (1983), https://doi.org/10.1080/00031305.1983.10483115 ; D.M. 139/2007, 211/2010, Direttiva 4/2012 e D.M. 92/2018, nucleo scolastico trasversale. Nessuna estensione specialistica.

## Baseline 1.1.0 (evidenze precedenti)
- Statistica univariata: aggregazione numerica dei duplicati, frequenze intere senza espansione, mediana a ranghi, moda multipla, media/varianza con somme centrate esatte e arrotondamento finale MC34. Test su valori ordinari, negativi, quasi coincidenti, frequenze elevate e input non validi. Varianza della popolazione, non campionaria. UI, persistenza, grafici e temi ancora da collaudare su Android.
- Studio: candidati di dominio strutturali di grado 1 e 2, anche fattori e potenze, esclusioni frazionarie/irrazionali, punti isolati. Test su (3X−1)/(3X−1), (X²−2)/(X²−2), √(−X²), 1/X⁰. Radici irrazionali sono approssimate; i punti esclusi con limite finito concorde sono candidati a buchi, non un certificato generale. Grafico con simbolo vuoto e indicazione testuale; verifica fisica aperta. Dominio presentato entro i bordi dell'intervallo studiato; altre sezioni dello Studio possono ancora usare notazione di estensione numerica, non prova all'infinito.
- Equazioni: risoluzione diretta dei polinomi riconosciuti fino al grado 2, anche fuori intervallo di ricerca numerica; verifica per sostituzione dei due membri e residuo. Identità provata sui coefficienti nel sottoinsieme supportato, non per funzioni arbitrarie. Non garantita completezza delle radici numeriche generali.
- Forme: protezione del decimale letterale contro riconoscimento euristico di periodici/radicali o frazioni non equivalenti; altre tolleranze ancora da verificare. Protezione precedente contro frazione zero conservata.
- Analisi: risultato di integrale con convergenza incerta non presentato né salvato come valore utilizzabile; overflow dei limiti senza evidenza di segno restituisce indeterminato. Non è un certificatore di convergenza/divergenza.
- Conservate le correzioni precedenti: generazioni indipendenti Analisi/Studio, cancellazione FastEval, controllo risorse bloccante in CI. Baseline 220 test, prova negativa duplicato risorsa PASS (ciclo precedente).

## Gate ancora aperti
- Compilare e testare ufficialmente; lint e firma; aggiornamento con persistenza e identità immutate.
- Telefono: tre temi, parentesi e sintassi, frazioni/Ans, font grandi, rotazione, tastiera fisica e TalkBack; confrontare cronologia compatta/ampia, ripristino focus e back; verificare Statistica, grafici, schede e IME; Analisi/Studio concorrenti, annullamento e limiti.
- Profilare avvio, digitazione, cursore, grafici e memoria; confrontare con 1.1.0. Verificare usabilità con studenti. Non dichiarare stabile, non pubblicare tag, non presumere miglioramenti quantitativi.
