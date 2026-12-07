# NoJaCalc — 1.1.0 candidata, verifiche del 7 dicembre 2026

Baseline: `nojacalc-1.0.0-source.zip` (220 test JVM adattati PASS, consolidamento della revisione del 3 dicembre). Nuovo ciclo locale, nessun tag o APK. Identità, firma, SDK, dipendenze runtime e tre temi conservati.

## Interventi verificati
- Statistica univariata: aggregazione numerica dei duplicati, frequenze intere senza espansione, mediana a ranghi, moda multipla, media/varianza con somme centrate esatte e arrotondamento finale MC34. Test su valori ordinari, negativi, quasi coincidenti, frequenze elevate e input non validi. Varianza della popolazione, non campionaria. UI, persistenza, grafici e temi ancora da collaudare su Android.
- Studio: candidati di dominio strutturali di grado 1 e 2, anche fattori e potenze, esclusioni frazionarie/irrazionali, punti isolati. Test su (3X−1)/(3X−1), (X²−2)/(X²−2), √(−X²), 1/X⁰. Radici irrazionali sono approssimate; i punti esclusi con limite finito concorde sono candidati a buchi, non un certificato generale. Grafico con simbolo vuoto e indicazione testuale; verifica fisica aperta. Dominio presentato entro i bordi dell'intervallo studiato; altre sezioni dello Studio possono ancora usare notazione di estensione numerica, non prova all'infinito.
- Equazioni: risoluzione diretta dei polinomi riconosciuti fino al grado 2, anche fuori intervallo di ricerca numerica; verifica per sostituzione dei due membri e residuo. Identità provata sui coefficienti nel sottoinsieme supportato, non per funzioni arbitrarie. Non garantita completezza delle radici numeriche generali.
- Forme: protezione del decimale letterale contro riconoscimento euristico di periodici/radicali o frazioni non equivalenti; altre tolleranze ancora da verificare. Protezione precedente contro frazione zero conservata.
- Analisi: risultato di integrale con convergenza incerta non presentato né salvato come valore utilizzabile; overflow dei limiti senza evidenza di segno restituisce indeterminato. Non è un certificatore di convergenza/divergenza.
- Conservate le correzioni precedenti: generazioni indipendenti Analisi/Studio, cancellazione FastEval, controllo risorse bloccante in CI. Baseline 220 test, prova negativa duplicato risorsa PASS (ciclo precedente).

## Ricerca tecnica e didattica
- Chan, Golub, LeVeque, Algorithms for Computing the Sample Variance: Analysis and Recommendations (1983), https://doi.org/10.1080/00031305.1983.10483115 : cancellazione numerica nelle formule a momenti; scelti accumuli centrati esatti BigDecimal con input limitato, non formula a momenti arrotondati. Non importato codice.
- NIST DLMF https://dlmf.nist.gov/3.8 e https://dlmf.nist.gov/3.1 (riferimenti del ciclo precedente): zeri, condizionamento, molteplicità e accuratezza; nessun certificatore generale introdotto.
- Android Views/accessibilità https://developer.android.com/guide/topics/ui/accessibility/views/apps-views : aree touch, testo scalabile, alternative testuali ai grafici; non sostituisce test TalkBack.
- Riferimenti curricolari: D.M. 139/2007 asse matematico, D.M. 211/2010, Direttiva 4/2012 e D.M. 92/2018 allegato 1 (profili comuni professionali); nucleo trasversale di statistica descrittiva, non prova della medesima profondità per ogni indirizzo. Perimetro ristretto deciso dall'autore; distribuzioni, regressioni, quartili/box plot e istogrammi rinviati/esclusi come da MASTER. Nessuna nuova libreria o codice importato.

## Esecuzione
- Test JVM adattati: 235 PASS / 0 FAIL, 15 nuovi rispetto ai 220 della baseline. Kotlin 1.9.0, JDK 21, Linux x86_64; tutti i file engine e test, quattro chiamate `stack.addLast` sostituite con `stack.add` esclusivamente nella copia temporanea di CalculatorEditor.kt per compatibilità con il compilatore locale. Runner riflessivo con annotazioni e asserzioni compatibili JUnit, non JUnit ufficiale. Nessuna modifica alle attese dei test precedenti per nascondere errori. Non comprende esecuzione delle Activity.
- `python3 tools/help_content.py app/src/main/res`: generazione IT/EN completata.
- `python3 tools/check_res.py app/src/main`: OK, exit 0. `python3 tools/unused_strings.py .`: nessuna segnalazione. Parsing XML: 48 file OK. Parsing YAML workflow OK. Controlli statici, non aapt2 né lint.
- `./gradlew --offline testDebugUnitTest`: fallisce prima della build per `UnknownHostException: services.gradle.org` durante il download wrapper 9.5.0. SDK Android non disponibile, nessuna chiave permanente, dispositivo non disponibile. Gradle/JUnit ufficiali, lint, build, firma e APK non verificati.

## Collaudo aperto
- Sul telefono: Statistica con 5 (1), 6 (2), 7 (1) -> n=4, somma=24, media/mediana/moda=6, varianza=0,5; poi dati negativi, duplicati, frequenza zero, righe errate, persistenza, rotazione, copia, entrambe le rappresentazioni, tre temi, font grandi e TalkBack. Testare tastiera nativa, focus e insets. Vecchio schema Statistica non migrato; nuova preferenza statistics_v1 separata.
- Studio: (3X−1)/(3X−1), (X²−2)/(X²−2), √(−X²) e punti vuoti sul grafico, confini dello Studio. Equazioni: X=10000000, X²−5X+6=0 e verifica dei membri. Integrali incerti e limiti overflow; verifica dei testi IT/EN. Ripetere suite ufficiale, build/lint/firma e gate MASTER.
- Audit numerico generale, ottimizzazione basata su benchmark, accessibilità fisica e uniformità UI completa ancora aperti. Non dichiarare stabile. Non pubblicare tag senza gate e autorizzazione.
