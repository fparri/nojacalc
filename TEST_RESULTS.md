# NoJaCalc 1.8.0 — verifiche e limiti

Data: 21 dicembre 2026. **Candidata sorgente, non una release stabile o un APK verificato.**

## Baseline e decisioni

- Sorgente di partenza: nojacalc-1.7.0-source.zip, SHA-256 `5eff159eddf629dbc9bf4e29b2d422622e9e9af46d42267fc7874a2c8b658914`.
- Analisi statica di Calcolatrice Google 10.0 (APK SHA-256 `8455208176598f1f23dad4e0e995b464df3c34f6195f4e3b67751a1aaa003b71`), disassemblaggio/decompilazione parziale del DEX: spunti su provenienza numerica, precisione, esecuzione differita e modalità angolare. Nessuna prova dinamica dell'APK di riferimento e nessun riutilizzo di codice, grafica, risorse o librerie del prodotto.
- Implementazione indipendente, limitata al motore e alle funzioni esistenti: quadranti DEG, dimostrazioni locali dei risultati, cronologia DEG/RAD, cancellazione e coerenza dei completamenti, guida per scheda, selezione unità leggibile. Nessun CAS, nuovo modulo, dipendenza runtime, permesso, cambio di applicationId o di chiave. Tre temi preservati; verifica visiva reale ancora aperta.
- Convenzione preesistente 0^0=1 mantenuta. Nessuna affermazione di precisione arbitraria o di soluzione simbolica generale. Non aggiunti profili prestazionali senza misure su telefono.

## Prove automatiche sull'ultima revisione

| Prova | Risultato |
|---|---|
| JUnit 4.13.2, compilazione diretta Kotlin/JVM 17 di tutto il motore e dei test originali/nuovi | **281 test superati**, 2,71 s di esecuzione JUnit; nessuna attesa preesistente alterata |
| AAPT2 SDK Build Tools 37.0.0, compile + link | **OK**, risorse IT/EN; manifest temporaneo con package come generato normalmente da AGP |
| Compilazione diretta di tutte le classi Kotlin dell'app, con android.jar SDK 37 e R.java generato | **OK**, un warning preesistente Chip.kt, isChecked deprecato |
| python tools/check_res.py app/src/main | OK |
| python tools/unused_strings.py . | Nessuna stringa segnalata |
| python -m unittest discover -s tools -p 'test_*.py' | 4 test superati |
| python tools/benchmark_android.py --self-test | PASS del parser con dati sintetici, non misura Android |
| Gradle ufficiale: testDebugUnitTest lintRelease assembleDebug | **Non completato**: plugin com.android.application 9.3.3 non risolto dai repository nell'ambiente locale |
| Release firmata, verifica certificato, installazione, rendering, accessibilità reale, prestazioni Android | **Non eseguiti** |

Compilazioni dirette non equivalenti ad AGP, D8/R8, Lint, verifica API minSdk o APK installabile. Non emessi APK, tag o release. Toolchain progetto non modificata: AGP 9.3.3, Gradle wrapper 9.5.0, SDK compile/target 37, minimo 26; Java target 17 e CI JDK21.

Per ripetere su GitHub CI o con SDK/JDK/repository funzionanti: `./gradlew testDebugUnitTest lintRelease assembleDebug`. La CI esegue ulteriori gate e assembleRelease con firma permanente; non pubblicare prima dei controlli. Per riprodurre le prove dirette con Kotlin compiler, JUnit 4.13.2 e Hamcrest 1.3: compilare tutti i file .kt in app/src/main/java/io/github/fparri/nojacalc/engine e app/src/test con -jvm-target 17, -cp junit.jar:hamcrest.jar, -include-runtime -d tests.jar, quindi eseguire org.junit.runner.JUnitCore con tutte le classi *Test nel package io.github.fparri.nojacalc.engine. Per la verifica UI statica, generare R.java con AAPT2 compile/link, min 26 target 37, e compilare tutti i .kt di app/src/main/java, includendo il R.java come sorgente e android.jar nel classpath.

## Regressioni mirate

- Baseline: sin(180+1E-31) in DEG produceva 0, tan(90+1E-29) errore UNDEFINED. Candidata: rispettivamente −1,745329251994329576923690768488613·10⁻³³ e −5,729577951308232087679815481410517·10³⁰, verificati con tolleranza relativa 10⁻²⁹. sin(180)=0 e tan(90) resta non definita. sin(π/6)=1/2 in RAD. Test estesi a segni, periodicità, angoli razionali e perturbazioni minuscole.
- √2×√2=2, √2−√2=0, √8/√2=2, radice cubica di −8=−2, log in base 2 di 8=3, log in base 8 di 2=1/3; sin(31°), log in base 2 di 3 e radice cubica di 2 non ricevono metadati razionali arbitrari.
- π/6 conservato in Ans e nella cronologia, recupero di radicale e quadrato; rigetto metadato π incoerente. Completamento obsoleto o duplicato rifiutato, richiamo di espressione trigonometrica ripristina modalità nota; richiamo non trigonometrico non cambia modalità.
- Guida: frazione di una quantità, Pitagora, angolo notevole e conversione km/m; mantenuti tutti i test preesistenti di Help, grafici, analisi, studio, equazioni, statistica, unità, layout e motore.
- Il limite di 4096 bit sui razionali e limiti di ricerca restano. RAD con espressioni miste estremamente vicine ai poli non è risolto in generale; la precisione interna a 34 cifre può essere insufficiente per cancellazioni estreme. Campioni numerici RAD di Analisi/Studio mantengono tolleranze dedicate. STO conserva valore e frazione; non conserva ancora la provenienza di radicali/π. La cronologia recupera singole voci valide quando l'array JSON è parseabile, non ricostruisce un JSON totalmente corrotto. I budget sono cooperativi; non garantiscono la durata di singole operazioni Java, né della fattorizzazione.

## Misura esplorativa JVM desktop

Confronto 1.7.0 / 1.8.0 durante il ciclo, stesso harness: 13 espressioni comuni (frazioni, percentuale, radicali, sin/cos/tan, logaritmo, radice n-esima, potenza), 300 ripetizioni di warmup, 5 campioni di 3900 valutazioni, processi separati. Mediana baseline 118,923 ms, candidata 87,920 ms. Valori individuali baseline: 139,677 / 127,294 / 118,923 / 106,827 / 118,577 ms; candidata: 111,825 / 101,153 / 87,920 / 73,421 / 71,400 ms. Misura preliminare del percorso evaluate, soggetta a JIT/rumore di runtime; non attribuibile all'intera app e non ripetuta dopo l'ultima microcorrezione delle forme provate. Nessuna promessa di guadagno su Android.

## Collaudo breve per l'autore

1. Calcolatrice in DEG: sin(30) mostra 1/2; √2×√2 mostra 2. In RAD: sin(π/6) mostra 1/2. Passa a DEG, richiama dalla cronologia quest'ultima espressione e verifica RAD; un'espressione senza trigonometria non deve cambiare modalità.
2. Calcolo ordinario con =, seguito subito da modifica o AC: non deve apparire il vecchio risultato. Se un calcolo dura abbastanza da mostrare Annulla, toccalo: il risultato annullato non deve finire in cronologia. Non è necessario costruire espressioni estreme.
3. Funzioni: apri ? su Analisi e poi Grafico; la guida deve cambiare e l'approfondimento deve rimanere nella sezione Funzioni. Verifica anche Sistemi 3×3, Statistica e Unità.
4. Unità: inserisci 2,5 km, seleziona m (2500), controlla che la nuova unità di partenza sia evidente. Ripeti dopo ingrandimento caratteri e rotazione; controlla i margini.
5. Aggiorna sopra l'app precedente con la firma abituale: cronologia, tema, Ans e variabili devono rimanere; esegui le regressioni già previste da MASTER su back, grafico e tutti i moduli.

## Fonti consultate

Google Research, Hans-J. Boehm, *Small Data: Computing Correct Calculator Arithmetic*: https://research.google/pubs/small-data-computing-correct-calculator-arithmetic/ ; *Towards an API for the Real Numbers*: https://research.google/pubs/towards-an-api-for-the-real-numbers/ . Entrambi riferimenti concettuali, non implementazioni riutilizzate. Non si introduce l'aritmetica costruttiva generale: costi e perimetro non giustificati.
NIST DLMF §4.21 e §4.45: https://dlmf.nist.gov/4.21 ; https://dlmf.nist.gov/4.45 (identità, riduzione argomenti e metodi numerici).
Android: https://developer.android.com/develop/background-work/background-tasks/asynchronous/java-threads (esecuzione in background e gestione UI; API native esistenti).
Riferimenti permanenti didattici, di accessibilità, sicurezza e licenze in MASTER. Nessuna nuova funzionalità curricolare aggiunta: gli esempi d'uso sono riferiti alle funzioni già approvate per gli studenti delle superiori.
