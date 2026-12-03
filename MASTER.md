# NoJaCalc — documento master per riprendere lo sviluppo

Questo file serve a chi (persona o modello linguistico) riprende lo sviluppo partendo dal codice sorgente.
Va letto per primo, prima di `SVILUPPO.md` (dettagli tecnici) e `README.md` (manuale per chi usa l'app).
Contiene: lo scopo, le regole di lavoro concordate, lo stato del progetto, le decisioni prese e scartate,
le trappole già incontrate e i passi aperti. In fondo c'è un messaggio pronto da incollare per iniziare.

---

## 1. Scopo e pubblico

- **NoJaCalc** (© 2026 Fabio Parri) è una calcolatrice scientifica per Android (Kotlin), libera (GNU GPL 3), **senza librerie**,
  senza Internet, senza pubblicità, senza raccolta di dati e **senza backup**.
- Pubblico: **studenti italiani dalle medie alla fine delle superiori**, con la **matematica minima comune a
  tutti gli indirizzi**. Ogni funzione si giudica su questo, in **ottica paretiana**: si aggiunge solo ciò che
  dà molto valore con poco costo; anche togliere è un'opzione.
- Lingue: italiano (principale) e inglese. Tutti i testi visibili sono in `res/values*/strings.xml` e
  `res/values*/help.xml`.

## 2. Regole di lavoro concordate con l'autore

1. **Rispondere in italiano**, in modo chiaro e conciso; liste numerate quando servono, ma **brevi**: quando
   l'autore chiede "cosa testare", elencare solo le prove delle ultime modifiche, non tutto.
2. A ogni modifica fare **streamlining di UI e codice**: niente duplicazioni, niente codice o stringhe morti,
   interfaccia pulita e professionale. Niente testi di istruzioni sparsi nelle schermate: le spiegazioni
   stanno solo nella guida dell'icona **"?"**.
3. **Consegna**: sorgente completo in uno zip **senza la cartella `.git`** e, se utile, la patch delle sole modifiche. L'autore carica i
   file sul ramo `main` del repository GitHub `fparri/nojacalc`; la compilazione avviene su GitHub Actions.
4. **Verificare prima di consegnare**: test JUnit, controlli delle risorse (vedi §6), coerenza delle traduzioni.
   Gli esempi numerici della guida devono restare veri (`HelpExamplesTest`).
5. Prima di implementare cose grandi o ambigue, proporre e chiedere; per le richieste chiare, procedere.
   L'autore spesso chiede "c'è altro che suggerisci?": rispondere con poche proposte concrete, motivate
   e onesta valutazione costi/benefici (anche "non aggiungerei altro").
6. **Non proporre e non citare il Play Store** (all'autore non interessa per ora).
7. Da altre app si prendono **solo idee, mai codice** (anche se open source).
8. **Nessun riferimento a strumenti o assistenti di intelligenza artificiale nel sorgente.**
9. Non cambiare mai: `applicationId`/pacchetto `io.github.fparri.nojacalc`, l'alias della chiave di firma
   `calcolatrice-lite`, l'assenza di backup (`allowBackup="false"`).

## 3. Stato attuale (versione 1.0, dicembre 2026)

Prima versione ufficiale prevista: **1.0.0** (tag `v1.0.0`, ancora da creare dopo le prove sul telefono).

### Calcolatrice (`MainActivity`)
- Motore in `BigDecimal` a **34 cifre** (mostrate 15), parser proprio, frazioni su due livelli, risultati in
  forma esatta con il chip **Frazioni** (3/4, 2√2, (1 + √5)/2 su due livelli, 3π/4, 1/e), periodici con la barra (0,16̅), DEG/RAD.
- Display con cursore che lampeggia (fermo mentre si scrive, nascosto in fondo), operatori + − × ÷ colorati,
  anteprima del risultato, riga grigia del calcolo precedente: **tocco o pressione lunga su =** per riprenderlo.
- **AC** (o ⌫ tenuto premuto): il display si cancella da sinistra a destra come una lavagnetta magnetica
  (`WipeView`, nessuna barra visibile).
- Pannello scientifico (INV, π, e, x², xʸ, %, ⁿ√, ×10ⁿ, ;, 1/x, VAR) e menu **MATH**: fattori primi del
  risultato, **divisione con resto** (`17 ÷R 5` = 3 resto 2; Ans = quoziente), Periodo, |x|, logaritmo in base b,
  nCr, nPr, MCD, mcm, x!.
- Variabili A, B, C, D, X, Y (VAR, STO).
- **Cronologia** (`ui/HistoryList.kt`): voci divise per giorno (Oggi, Ieri, n giorni fa, data); tocco
  sull'espressione = la riprende, sul risultato = lo inserisce; pressione lunga = Copia/Condividi/Elimina;
  trascinamento a sinistra = elimina. Su schermi ≥ 840 dp sta in un pannello fisso.
- **Numeri copiati**: aprendo l'app entro 1 minuto da una copia in un'altra app, numeri e calcoli del testo
  compaiono come chip in cima al display (`ClipboardNumbers`); date, orari e telefoni esclusi. In qualsiasi
  momento: pressione lunga sul display → **Copia / Incolla** (o Ctrl+V).
- Menu ⋮: Variabili, Formato (Normale, Fix, Sci, **cifre significative**), Scrittura delle frazioni (tasto ▫/▫
  oppure ÷ come Casio), Colori, Schermo sempre acceso, Informazioni.
- Icone in alto con nome alla pressione lunga (tooltip); chip DEG/Frazioni che scorrono se manca spazio.

### Strumenti (icona a nove quadratini: Equazioni, Piano cartesiano, Funzioni, Unità; anche scorciatoie dall'icona)
- **Equazioni e sistemi** (`EquationActivity`): Equaz. (equazione scritta per intero, soluzioni numeriche),
  2° grado (con vertice e forme esatte (1 ± √5)/2), 2×2 e 3×3 (con Cramer), Diseq. (anche sistemi, con
  intervalli), Fratta (con condizione di esistenza), Scomp. (fino al 4° grado, con "In ℝ"). Schede su due righe,
  tutte visibili.
- **Piano cartesiano** (`GeometryActivity`, stesse caselle delle equazioni): una scheda per figura. **Segmento**
  (lunghezza, punto medio, retta AB, asse), **Retta** (r: ax + by + c = 0, con P e s facoltativi: parallela e
  perpendicolare per P, distanza, piede, simmetrico, r ∥ s / r ⊥ s / r ≡ s, intersezione), **Parabola** (vertice,
  fuoco, asse, direttrice, intersezioni con gli assi), **Circonf.** (centro e raggio dall'equazione, o viceversa),
  **Ellisse** e **Iperbole** in forma canonica. Nelle coniche righe facoltative r (secante/tangente/esterna) e P
  (tangente in P o tangenti da P). Per tre punti: sistema 3×3, spiegato nella guida.
- **Funzioni e grafici** (`FunctionActivity`): Tabella, Grafico (f e g, zoom, lettura dei punti, **cursori dei
  parametri A–D** scritti dal menu MATH), Analisi (f(x₀), f′, integrale, limite, zeri, intersezioni),
  **Studio di funzione** (confermato: non proporre di toglierlo).
- **Unità** (`UnitActivity`): 13 grandezze con tutte le unità in tabella (anche quelle scolastiche italiane:
  ha/a/ca, capacità con il volume, t/q…), valore come espressione, fattori esatti, h/min/s e gradi/primi/secondi,
  avviso sotto lo zero assoluto.
- **Caselle** (equazioni, funzioni, convertitore): appena selezionate il valore è evidenziato e il primo numero
  scritto lo sostituisce (`CellInput`); +, ×, ÷, potenze lo continuano.

### Trasversali
- Colori: **Corallo** (predefinito) e **Azzurro**, chiari/scuri secondo il sistema; **Classica** (corpo grafite,
  display LCD, sempre uguale). L'icona dell'app cambia con il colore (tre `activity-alias`).
- Guida "?" in ogni schermata (`ui/Help.kt`), testi generati da `tools/help_content.py`.
- Accessibilità: TalkBack legge le formule a parole (`SpokenMath`), annuncia cancellazioni, risultato, DEG/RAD,
  cronologia cancellata, numeri copiati; cursori regolabili; caratteri grandi supportati.
- Nessun backup né trasferimento dei dati (`allowBackup="false"`, `data_extraction_rules.xml` esclude tutto).

## 4. Architettura in breve

- Cartelle: `app/src/main/java/io/github/fparri/nojacalc/` con `engine/` (logica pura, testata con JUnit, nessuna
  dipendenza da Android) e `ui/` (viste fatte a mano). Elenco file e responsabilità in `SVILUPPO.md`.
- Solo **viste di sistema** (niente Compose, AndroidX, Material Components); layout costruiti in Kotlin.
- **Formato interno delle espressioni** (diverso da quello mostrato, che dipende dalla lingua):
  punto decimale, `*` `/` `-`, `@` = Ans, `R` = divisione con resto (mostrata ÷R), `_` = inizio del periodo,
  marcatori speciali per le frazioni su due livelli (vedi `ExpressionText`). `DisplayFormatter` converte per lo
  schermo, `SpokenMath` per TalkBack.
- Salvataggi in `SharedPreferences`: `calculator`, `calculator_history` (JSON: `e` espressione, `r` risultato,
  `t` ora, `m` resto), `equations`, `geometry`, `functions`, `units`.
- Versioni in `gradle/libs.versions.toml`: AGP 9.3.3 (Kotlin integrato), compileSdk/targetSdk 37, minSdk 26,
  Java 17.

## 5. Compilazione e pubblicazione

- **GitHub Actions** (`.github/workflows/build.yml`) a ogni push su `main`: `testDebugUnitTest`, `lintRelease`,
  `assembleRelease` firmato (secret `LITE_KEYSTORE_BASE64`, `LITE_KEYSTORE_PASSWORD`; alias `calcolatrice-lite`).
  Versione: `1.0.<numero dell'esecuzione>` (il versionCode è il numero dell'esecuzione,
  quindi gli aggiornamenti si installano sopra le prove 1.1.x già fatte).
- Versione ufficiale: tag `vX.Y.Z` (dal sito: Releases → Draft a new release → nuovo tag su `main`). La CI crea
  la Release con l'APK `nojacalc-vX.Y.Z.apk` (o lo aggiunge se la Release esiste già). Il nome mostrato è X.Y.Z.
- In locale, con Android SDK: `./gradlew testDebugUnitTest lintRelease assembleDebug`.

## 6. Verifiche da fare a ogni modifica

1. Test JUnit del motore (`app/src/test/...`, ~200 test): devono passare tutti; aggiungere test per ogni
   nuova logica (vedi i file esistenti come modello).
2. `python3 tools/check_res.py app/src/main`: riferimenti tra risorse, traduzioni it/en allineate, **stringhe
   duplicate** e apostrofi non protetti (entrambi bloccano la build di aapt2).
3. `python3 tools/unused_strings.py .` (con `--remove` le toglie): nessuna stringa inutilizzata.
4. Se cambiano i testi della guida: modificare `tools/help_content.py`, poi
   `python3 tools/help_content.py app/src/main/res`, e aggiornare `HelpExamplesTest` se cambiano gli esempi.
5. Aggiornare `README.md` (per gli utenti) e `SVILUPPO.md` (per chi sviluppa) e questo file se cambiano
   regole, decisioni o stato.

## 7. Trappole già incontrate

- **Regex su Android** (ICU): una `}` letterale va protetta; i quantificatori `{1,3}` vanno bene.
- **minSdk 26**: niente API Java 9+ come `BigInteger.sqrt()` o `BigInteger.TWO` (c'è `isqrt` scritto a mano).
- Una **stringa definita due volte** (anche in file diversi della stessa cartella) fa fallire la build.
- Gli **appunti** si leggono solo con la finestra a fuoco (`onWindowFocusChanged`); leggere prima solo
  `ClipDescription.timestamp` evita l'avviso "ha incollato dagli appunti" di Android 12+.
- `announceForAccessibility` è deprecato in Android 16 ma funziona; usarlo solo con TalkBack attivo.
- Il pacchetto e l'alias della chiave **non si cambiano**: un pacchetto diverso è un'altra app per Android.
- La cronologia sta in un file di preferenze separato (`calculator_history`): non unirlo alle impostazioni.
- I nomi dei `activity-alias` delle icone e le azioni delle scorciatoie dipendono dal pacchetto.
- **Studio di funzione**: un polo che cade tra due campioni (1/(3x−1)²) può dare |f| modesta sui campioni;
  i candidati poli pari non hanno soglia, decide `diverges()`; poi si affinano a 34 cifre, altrimenti le forme
  esatte (1/3, √2) non vengono riconosciute. Lo stesso per i flessi: f″ con Richardson (~22 cifre), altrimenti
  si vedevano 1,73205080757071 invece di √3 e 4,7E−15 invece di 0. Le ricerche numeriche (Equaz.) vanno sempre
  in background, anche quando si riapre la schermata.

## 8. Decisioni prese

- Tolti: statistica, equazione di 3° grado (coperta da Scomp./Equaz.), binomiale e normale, memoria M+/M−,
  SOLVE, formato ENG, colori dinamici di Android 12 (sostituiti da Classica), guida al primo avvio
  (sostituita dall'icona "?"), istruzioni sparse nelle schermate.
- Tenuti/aggiunti su richiesta: Studio di funzione; cifre significative; divisione con resto; convertitore;
  cursori dei parametri; forme esatte con le radici, anche (p + q√r)/s (non le somme di due radicali
  diversi, come sin 15°: costo e rischio troppo alti); tema Classica; numeri copiati come chip; Incolla;
  Piano cartesiano con una scheda per figura (la Retta per due punti è diventata la scheda Segmento).
- Non per ora: scheda Triangolo (lati, area, baricentro, tipo); fasci di rette e di coniche, coniche traslate o
  ruotate, luoghi geometrici.

## 9. Scartati (non riproporre)

Play Store; temi colore oltre ai tre; suoni dei tasti; tasto ± separato; pressione lunga su ( ) per "(−"
(proposta, non scelta); "Annulla" dopo AC; display a 7 segmenti; numeri misti; widget, schermata di blocco,
finestra pop-up; valute, mutuo, mancia, dimensione dei dati; basi numeriche, calcolo tra date, fusi orari,
BMI; matrici, complessi in input, calcolo simbolico, costanti fisiche, gradi sessagesimali come input, coniche
non in forma canonica (vedi §8), formulari di geometria, funzioni iperboliche, gradi centesimali, modalità programmatore;
più di due funzioni nel grafico; funzioni definite dall'utente; "Novità" dopo gli aggiornamenti; backup.
Da un audit esterno: MainActivity non esportata (rischio per le scorciatoie), impostazioni cifrate,
più campioni nello Studio (non risolve i poli tra campioni). Dalla calcolatrice di Windows (sorgente
studiato, solo idee): codominio e periodicità nello Studio, disequazioni in due variabili, curve implicite,
condivisione del grafico come immagine (basta uno screenshot).

## 10. Passi aperti

1. Provare sul telefono le ultime novità (numeri copiati con date/orari, annunci di TalkBack, barre in alto con
   caratteri grandi), poi creare il tag **`v1.0.0`**.
2. Suggerita all'autore: una **prova d'uso con uno studente** (20–30 minuti di compiti veri) per decidere le
   prossime modifiche in base a ciò che serve davvero.

---

## Messaggio da incollare per riprendere lo sviluppo

> Ti passo il codice sorgente di NoJaCalc, una calcolatrice Android per studenti. Leggi prima `MASTER.md`
> (regole di lavoro, stato, decisioni, trappole), poi `SVILUPPO.md` per i dettagli tecnici. Rispetta le
> regole del §2: rispondi in italiano, fai streamlining di UI e codice, niente librerie, verifica con i test e
> con `tools/check_res.py` e `tools/unused_strings.py` prima di consegnare, consegnami lo zip completo (e la
> patch delle modifiche). Non proporre le idee già scartate (§9). Quando hai letto, riassumimi in poche righe
> lo stato del progetto e aspetta la mia richiesta.
