# Note di sviluppo

Informazioni per chi mantiene il progetto. Il [README](README.md) è rivolto a chi usa l'app; per riprendere
lo sviluppo (regole di lavoro, decisioni, passi aperti) si parte da [MASTER.md](MASTER.md).

## Tecnologie

Licenza GNU GPL versione 3 (file `LICENSE`).

Il nome dell'app è **NoJaCalc** (`app_name`, uguale in tutte le lingue) e il pacchetto è
`io.github.fparri.nojacalc` (`applicationId` e `namespace` in `app/build.gradle.kts`, nello stile
`io.github.<utente>.<app>` che Play Store e F-Droid usano per riconoscere il proprietario). Le versioni fino
alla 1.0.16 avevano il pacchetto `io.github.calcolatrice`: per Android sono un'altra app, che resta installata
accanto e non passa i suoi dati. **Da qui in poi il pacchetto non va più cambiato**, altrimenti gli
aggiornamenti non si installano sopra la versione precedente. Le azioni delle scorciatoie
(`io.github.fparri.nojacalc.action.*`) e i nomi degli `activity-alias` dipendono dal pacchetto.

- Kotlin, senza librerie: solo le API di sistema di Android (niente Jetpack Compose, AndroidX o Material Components).
  L'unica dipendenza è la libreria standard di Kotlin, ridotta da R8 alle poche funzioni usate.
- Android Gradle Plugin 9.3.3 con Kotlin integrato, Gradle 9.5.0, JDK 17+ (la CI usa il 21).
- `compileSdk`/`targetSdk` 37, `minSdk` 26 (Android 8.0). Le versioni sono in `gradle/libs.versions.toml`.

## Struttura

```
.github/workflows/build.yml        Test, compilazione, firma e Release su GitHub Actions
gradle/libs.versions.toml          Versioni di plugin e librerie
app/build.gradle.kts               Configurazione dell'app e della firma
app/src/main/java/io/github/fparri/nojacalc/
├── MainActivity.kt                Calcolatrice: display con cursore, menu, variabili, salvataggio
├── EquationActivity.kt            Equazioni, sistemi, disequazioni, polinomi: caselle e risultati; in fondo
│                                  GeometryActivity, il Piano cartesiano con le stesse caselle
├── FunctionActivity.kt            Funzioni e grafici: tabella selezionabile, grafico tracciabile, analisi e studio
├── UnitActivity.kt                Convertitore di unità: grandezze, valore (anche un'espressione), tabella di tutte le unità
├── SheetActivity.kt               Base delle schermate con caselle: impostazione, layout, strumenti, copia, tastiera fisica
├── engine/                        Motore di calcolo (Kotlin puro, senza Android)
│   ├── Evaluator.kt               Tokenizer, albero dell'espressione (parser) e valutazione a 34 cifre
│   ├── MathSupport.kt             Potenze, radici, fattoriale, trigonometria e logaritmi a 34 cifre
│   ├── BigMath.kt                 exp, ln, sin/cos, atan, √, erfc in BigDecimal a 50 cifre
│   ├── MoreMath.kt                Menu MATH: radice n-esima, log in base b, nCr, nPr, MCD, mcm
│   ├── PrimeFactors.kt            Scomposizione in fattori primi di un intero (fino a 10¹⁵)
│   ├── IntegerDivision.kt         Divisione con resto (÷R): quoziente e resto di due interi
│   ├── Units.kt                   Grandezze e unità del convertitore, fattori esatti, temperature, ore/minuti/secondi
│   ├── ClipboardNumbers.kt        Numeri e calcoli dentro un testo copiato (1.234,50 €, 3 × (2 + 1))
│   ├── CellInput.kt               Scrittura nelle caselle: il primo valore sostituisce quello della casella selezionata
│   ├── HistoryDays.kt             Giorni di calendario tra un calcolo della cronologia e oggi
│   ├── Surds.kt                   Radici esatte delle equazioni di 2° grado: (p ± q√r)/s, testo e fattori
│   ├── ExactForms.kt              Frazioni e forme esatte dei risultati: p/q, (p/q)·√r, (p/q)·π, (p/q)·eⁿ
│   ├── Inequalities.kt            Disequazioni di 1° e 2° grado e fratte, insiemi di intervalli, sistemi, testo delle soluzioni
│   ├── FastEval.kt                Valutazione in double dello stesso albero, per i grafici
│   ├── FunctionAnalysis.kt        Derivata, integrale, zeri e tabella di f(X) a 34 cifre
│   ├── FunctionSheet.kt           Stato della schermata funzioni (caselle, vista, analisi, studio)
│   ├── GraphInteraction.kt        Hit-test delle curve e associazione del punto alle righe della tabella
│   ├── FunctionStudy.kt           Studio di funzione numerico con l'affidabilità di ogni risultato
│   ├── FunctionLimits.kt          Limiti numerici (lati, ±∞) con estrapolazione di Richardson e Aitken
│   ├── TextWindow.kt              Parte di un testo da mostrare su una riga troppo corta
│   ├── FractionText.kt            Posizione delle frazioni nel testo di un risultato esatto
│   ├── CalculatorEditor.kt        Regole di inserimento dei tasti e cursore
│   ├── CalculatorSession.kt       Stato della calcolatrice: cronologia, variabili, anteprima
│   ├── Solver.kt                  Risolutore numerico (zeri delle funzioni): Newton smorzato e cambi di segno
│   ├── Formatting.kt              Formati NORM/FIX/SCI/SIG, testo per lo schermo, apici e ×10ⁿ, posizioni, testo dei risultati
│   ├── SpokenMath.kt              Formule lette a parole per TalkBack ("3 quarti", "x al quadrato"), it/en
│   ├── Equations.kt               Sistemi lineari e 2° grado
│   ├── MoreEquations.kt           Equazioni scritte per intero, retta per due punti, determinanti di Cramer
│   ├── EquationSheet.kt           Stato delle schermate a caselle (celle, righe facoltative, selezione, risultato)
│   ├── Geometry.kt                Piano cartesiano: segmento, retta (con P e s), coniche, retta-conica, tangenti
│   └── Factoring.kt               Scomposizione dei polinomi fino al 4° grado (raccoglimenti, Ruffini, trinomi)
└── ui/
    ├── Theme.kt                   Colori (corallo, azzurro, Classica con il display LCD), tema delle finestre, icona sulla Home
    ├── KeyButton.kt               Tasto disegnato a mano, con cambio di forma alla pressione
    ├── SpringInterpolator.kt      Animazione a molla (Material 3 Expressive) senza AndroidX
    ├── Chip.kt                    Chip di Material 3 (DEG/RAD, Frazioni)
    ├── StudyText.kt               Testo dello studio di funzione, con i segni di affidabilità
    ├── CalculatorStore.kt         Salvataggio della calcolatrice (calcolo in corso, cronologia a parte, angoli, variabili)
    ├── Keys.kt                    Definizione dei tasti e delle azioni
    ├── KeyPad.kt                  Costruzione di righe e griglie di tasti, tastiera fisica
    ├── Settings.kt                Formato dei numeri e variabili, condivisi tra le schermate
    ├── Dialogs.kt                 Dialoghi "salva in una variabile", "formato dei numeri" e menu MATH
    ├── FitTextView.kt             Testo su una riga che si rimpicciolisce fino a una dimensione minima
    ├── FractionSpan.kt            Frazione disegnata su due livelli (numeratore, linea, denominatore)
    ├── GraphView.kt               Grafico disegnato a mano: assi, griglia, tracciamento, pan, zoom e accessibilità
    ├── ParameterSliders.kt        Cursori dei parametri A–D sotto il grafico, regolabili anche con TalkBack
    ├── CursorBlinker.kt           Cursore lampeggiante: fermo mentre si scrive, spento senza animazioni
    ├── SwipeToDelete.kt           Voce della cronologia da eliminare trascinandola a sinistra
    ├── Help.kt                    Guida dell'icona "?": scheda attiva e guida della sezione (testi in res/values*/help.xml)
    ├── HistoryList.kt             Cronologia: dialogo e pannello fisso, voci per giorno, menu, eliminazione
    ├── WipeView.kt                Cancellazione di AC come su una lavagnetta magnetica
    └── ViewUtils.kt               Edge-to-edge, insets, sfondi e altre utilità condivise
app/src/main/res/                  Testi (it/en), colori, icone, tema di sistema
app/src/test/                      Test unitari del motore di calcolo
tools/make_icon.py                 Genera le icone corallo, azzurra e grafite e le anteprime dalla stessa geometria
tools/help_content.py              Testi della guida "?" (genera res/values*/help.xml)
tools/check_res.py                 Controlla risorse, traduzioni, stringhe doppie e apostrofi senza aapt2
tools/unused_strings.py            Elenca (con --remove toglie) le stringhe non usate
```

### Formato interno delle espressioni

L'editor costruisce un testo che `ExpressionParser` trasforma in un albero (`Expr`), valutato a ogni tasto
per l'anteprima. Le regole (precedenze, percentuali, moltiplicazione implicita) stanno solo nel parser:
lo stesso albero si valuta a 34 cifre (`Evaluation`) o in double per i grafici (`FastEval`), e zeri,
integrali e tabelle lo analizzano una volta sola. Formato del testo:

- numeri con il punto decimale, eventualmente `1.5E-7` (il tasto ×10ⁿ scrive la E; dentro l'esponente
  l'editor accetta solo cifre e il meno; sullo schermo diventa `1,5×10⁻⁷`, negli appunti resta la E); operatori `+ - * / ^`; postfissi `!` e `%`
- `π`, `e`, `@` (risultato precedente, a piena precisione), `√` prefisso, funzioni `sin(` `asin(` `ln(` `log(` ecc.
- frazioni su due livelli `{numeratore~denominatore}`, anche annidate: il parser le legge come un operando
  (un quoziente tra parentesi) e chiude da sé le parentesi rimaste aperte in una delle due parti
- funzioni con più argomenti separati da `;`: `log(b;x)`, `root(n;x)`, `ncr(n;k)`, `npr(n;k)`, `gcd(a;b;…)`,
  `lcm(a;b;…)`, `binp(n;p;k)`, `binc(n;p;k)`, `normc(a;b)` e `normc(a;b;μ;σ)`, più `abs(`. Il numero di argomenti
  ammesso è in `Tokenizer.ARITY`; l'editor accetta `;` solo dentro una funzione che ne prevede più d'uno.
  A schermo i nomi interni diventano `nCr(`, `ⁿ√(`…, e in italiano `MCD(` e `mcm(` (`localFunctionNames`).
- numeri periodici `0.1_6`: le cifre dopo `_` (`ExpressionText.PERIOD`) sono il periodo. Il tokenizer li legge
  con la regola della frazione generatrice ((abc − ab)/(10^|b|·(10^|c| − 1)), `Tokenizer.periodic`), quindi sono
  esatti; sullo schermo `_` non si vede e ogni cifra del periodo è seguita da U+0305 (linea sopra), che
  `PeriodSpan` disegna come una linea continua. `ResultFormatter.periodic` fa il contrario per i risultati
  (frazione riconosciuta, lunghezza del periodo = ordine di 10 modulo il denominatore senza 2 e 5, al massimo
  15 cifre in tutto); lo usano `SolutionFormatter.value` in decimale, la cronologia e Ans quando lo si modifica.
- variabili `A B C D X Y` (lettere maiuscole); manca la `E`, che indica l'esponente
- la moltiplicazione implicita è sempre scritta esplicitamente dall'editor (`2π` → `2*π`)

Il cursore (`CalculatorState.cursor`, null = in fondo) divide l'espressione in due: le regole
dell'editor lavorano sul testo prima del cursore e quello dopo resta invariato. Quando il cursore non
è in fondo l'espressione non contiene `@` (viene sostituito dal suo valore appena si sposta il cursore).
`DisplayFormatter.layout` restituisce, oltre al testo, la posizione a schermo di ogni carattere interno:
serve per disegnare il cursore e per spostarlo toccando il display.

Regole di precedenza da tenere presenti: `-2^2 = -4`, `2^3^2 = 2^9`, `√` si applica solo all'operando
che segue (`√9! = (√9)!`), e dopo `+`/`−` una percentuale semplice si riferisce al valore precedente
(`200+10% = 220`).

Limiti di sicurezza: il parser conta la profondità di annidamento (`ExpressionParser.MAX_DEPTH = 150`
livelli di operandi: parentesi, segni, √, frazioni) e oltre lancia `TOO_COMPLEX` invece di esaurire lo stack;
l'editor non apre più di `ExpressionText.MAX_FRACTION_DEPTH = 6` frazioni una dentro l'altra.

Il motore mantiene il percorso BigDecimal a 34 cifre e, nella valutazione delle espressioni, conserva un razionale quando provabile. Il percorso numerico ripetuto di Analisi/Studio e il campionamento grafico conservano le proprie precisioni. Le funzioni di `BigMath` lavorano a 50 cifre e
arrotondano il risultato: π con la formula di Machin, eˣ dimezzando l'argomento (serie di Taylor e
quadrati successivi), ln con passi di Halley su eˣ, seno e coseno riducendo l'angolo a [−π/4, π/4],
arcotangente dimezzando l'angolo. Le potenze non intere sono `e^(y·ln x)`; `e^x` usa direttamente
l'esponenziale. Il percorso numerico RAD legacy dei campioni conserva tolleranze dedicate; nella calcolatrice i multipli provati di π usano identità, in DEG il quadrante si riduce prima della conversione. Il motore interattivo non azzera indiscriminatamente i valori piccoli; RAD misti vicino ai poli restano soggetti alla precisione finita.
I test in `PrecisionTest` confrontano i risultati con valori di riferimento calcolati a 40 cifre.

### Aritmetica razionale e provenienza (1.8)

`RationalMath` normalizza con MCD, positivo il denominatore. Conversione da decimale finito, periodo originale conservato nel token/AST, operazioni razionali (denominatore/numeratore fino a 4096 bit), percentuali, potenze intere, radici perfette. I prodotti incrociati cancellano fattori prima di moltiplicare; le potenze controllano la crescita prima di allocare. I risultati oltre il limite proseguono in BigDecimal senza affermazione di esattezza. ProvenMath conserva ±√q e qπ nelle operazioni locali dimostrabili, anche per radicali compatibili, rapporti, quadrati, angoli notevoli, indici di radice fino a 32 e logaritmi razionali verificati tramite potenze. Non è un CAS; resta il fallback decimale. 0^0=1 è la convenzione già esistente. Fattoriale con BigInteger e arrotondamento finale; combinatoria/MCD/mcm conservano il razionale quando il risultato intero è provato nei limiti descritti dal codice.

`EvalResult.Success` nel percorso `evaluateDetailed` porta valore e metadati opzionali. `CalculatorState` conserva Ans, `CalculatorSession` le variabili e la cronologia; JSON originario invariato per i campi esistenti, nuovi campi opzionali con verifica di coerenza: ansPiMultiple e, per la cronologia, a/root/pi oltre a v/q. La modalità angolare viene recuperata per espressioni trigonometriche con dato noto. STO conserva i razionali, non ancora i metadati non razionali. Richiamo di una frazione in una espressione usa la forma interna a due livelli quando serve. Le altre attività salvano il loro valore numerico senza attribuirgli arbitrariamente una frazione. Il valore della vecchia cronologia resta leggibile. Il calcolo esplicito richiamato dalla cronologia è ancora modificabile.

`SolutionFormatter.calculator` distingue uguaglianza e approssimazione rispetto alla rappresentazione visualizzata. Il periodico deriva dal razionale quando noto. Riconoscimenti numerici senza prova restano approssimati, senza modifiche al perimetro di studio/analisi.

`EvaluationBudget` limita nodi/iterazioni, controlla il tempo monotono dell'anteprima e l'interruzione cooperativa. L'Activity usa un worker singolo con snapshot e revisione, scarta aggiornamenti superati e annulla alla pausa/distruzione. Anche = usa il worker: CompletionRequest cattura espressione, revisione, angoli, variabili e metadati; solo l'esito ancora corrente è accettato una volta e salvato nella cronologia. Lo stato è annullabile con il tocco o un altro =; modifica/pausa invalidano il lavoro. STO e fattori primi possono richiedere prima la valutazione asincrona, ma non garantiscono un limite assoluto di durata. Il limite di 40 ms è cooperativo, non garantisce l'interruzione di una singola chiamata Java. Parser posiziona intervalli AST con IdentityHashMap, report per divisore nullo e funzioni non definite. La UI mappa gli offset anche quando Ans viene espanso e mantiene l'errore visibile nelle espressioni lunghe; TalkBack annuncia l'errore e il tratto, se noto.

### Menu MATH

- **Radice n-esima e log in base b**: `exp(ln x / n)` e `ln x / ln b` a 50 cifre; se il risultato è "tondo"
  (³√8, log₂ 8) si verifica elevando a potenza e si restituisce il valore esatto.
- **nCr e nPr**: prodotto esatto con `BigInteger`; prima si stima la grandezza (somma dei logaritmi dei fattori)
  per dare "Numero troppo grande" senza calcolare numeri enormi.
- **Fattori primi** (voce del menu MATH della calcolatrice, `PadAction.PrimeFactors`): `PrimeFactors.of` divide
  per 2, 3 e poi per i numeri 6k ± 1 fino a √n; interi da 2 a 10¹⁵ (al più circa 3·10⁷ divisioni). La
  scomposizione resta sul display finché non si tocca il calcolo.

### Forme esatte

`ExactForms` riconosce dal valore a 34 cifre: frazioni (frazioni continue, come prima), radicali (x² è una frazione
a/b → √(a·b)/b, poi si portano fuori i quadrati), multipli di π (x/π è una frazione) e potenze di e con
n = ±1, ±2, ±3 (x/eⁿ è una frazione con termini fino a 100: 1/e, 2/e², per lo studio di funzione). La tolleranza è quella delle
frazioni (10⁻²⁰ relativa). Per il percorso calcolatrice con espressione disponibile si riconferma la forma ricostruita a 10⁻³⁰ relativa; anche il riconoscimento di periodici è più prudente. Non è una prova simbolica.
Le forme (p + q√r)/s si trovano cercando A·x² + B·x + C = 0 con 1 ≤ A ≤ 144, |B| ≤ 500 e C l'intero più vicino:
prima in double (circa 1,5 ms nel caso peggiore), poi la conferma a 34 cifre e la scrittura con
`Surds.integerRoots`/`SurdText`. Si saltano i numeri con al massimo 20 decimali (scritti a mano, quindi non
irrazionali) e le celle della tabella delle funzioni (`compound = false`: troppe celle e colonne strette).
`FractionText` mette su due livelli anche i numeratori con più termini tra parentesi, `(1 + √5)/2`.
Restano fuori le somme di radicali diversi (servirebbero relazioni di 4° grado, PSLQ).

Nelle equazioni le forme (p ± q√r)/s non si riconoscono dal valore ma si **calcolano dai coefficienti**
(`Surds`): con a, b, c razionali si moltiplica per il mcm dei denominatori, Δ = b² − 4ac si scompone in k²·r
(r senza quadrati: divisione per tentativi fino a 10⁶, poi il resto si controlla con la radice intera) e si
semplifica per il MCD di −b, k e 2a. Le radici (`Surd`) servono alle soluzioni di 2° grado, agli estremi
di Diseq. e Fratta (`exactValue` confronta il valore con tolleranza 10⁻²⁵ relativa) e alla nota "In ℝ" di
Scomp. (`SurdText.factor`: (x − √2), (x − (1 + √5)/2)). Solo con Δ fino a 10²⁴; con Δ quadrato perfetto
le radici sono razionali e restano a `ExactForms`.

### Divisione con resto, cifre significative

`17 ÷R 5`: nel formato interno l'operatore è `R` (`IntegerDivision.OPERATOR`, mostrato come ÷R). Può comparire
una volta sola e fuori dalle parentesi; `CalculatorEditor.equals` lo gestisce prima del parser: i due lati
si valutano come espressioni, devono essere interi (esattamente se razionali; tolleranza a 20 decimali per valori senza provenienza), dividendo ≥ 0 e divisore
> 0 (altrimenti `CalcError.REMAINDER`). Lo stato ha `remainder`: Ans è il quoziente, il display e TalkBack
dicono "3 resto 2", la cronologia salva il resto in `m`.

`NumberFormat.Sig(n)` arrotonda a n cifre significative (1–15) con HALF_UP e toglie gli zeri finali, poi
usa il formato normale (notazione scientifica oltre 10¹⁵ e sotto 10⁻⁹).

### Disequazioni

`Inequalities.solve` prende le radici da `QuadraticEquation` e controlla il segno del polinomio in un punto interno
di ogni tratto; le radici stesse soddisfano solo ≥ e ≤. Il risultato è un insieme di intervalli disgiunti
(`SolutionSet`), e un sistema (fino a tre righe, `EquationMode.INEQUALITY`) è l'intersezione degli insiemi.
Le fratte (`EquationMode.RATIONAL`, riga 0 numeratore e riga 1 denominatore, verso salvato all'indice
`RATIONAL_RELATION`) usano lo stesso `fromRoots`: radici di numeratore e denominatore insieme (un fattore comune
conta una volta sola), segno = prodotto dei due segni, e gli zeri del denominatore esclusi anche con ≥ e ≤;
`RationalSolution.excluded` dà la condizione di esistenza mostrata sopra le soluzioni. `InequalityText` lo scrive in forma algebrica
(`x < −1 ∨ x > 3`, `x ≠ 2`) e come intervalli, all'italiana (`]−∞; −1[`) o all'inglese (`(−∞, −1)`).

### Funzioni e grafici

- **Grafico**: `FastEval` valuta in `double` lo stesso albero usato per il calcolo a 34 cifre
  (un test confronta i due su molte espressioni). Il grafico campiona un punto per pixel; una curva si spezza
  quando tra due punti vicini c'è un salto grande e il punto di mezzo non sta tra i due (asintoti).
  `GraphInteraction.nearestVisibleCurvePoint` cerca, soltanto al `ACTION_DOWN`, il campione visibile più vicino
  al dito entro 24 dp; il costo è limitato alla fascia di hit-test e alle due funzioni. Se il gesto parte vicino
  a f/g, il trascinamento aggiorna x del punto; se parte nello spazio libero, `GestureDetector` sposta il piano.
  `ScaleGestureDetector` conserva il pinch e il doppio tocco ripristina la vista. Il trascinamento annuncia il
  valore solo al rilascio, non a ogni frame. Toccare una riga della tabella imposta la stessa x nel grafico;
  trascinare il grafico aggiorna il punto selezionato (x arrotondata a 10 cifre significative) e il riepilogo nella tabella. Una riga viene evidenziata
  soltanto se x coincide esattamente con il suo campione; altrimenti si mostra il punto esatto e si porta la
  tabella vicino al campione più prossimo, senza fingere che coincidano. `Ripristina vista` cancella la selezione.
  `GraphView` espone azioni accessibili personalizzate Punto precedente/successivo e frecce DPAD; il passo è
  quello della tabella, se rappresentabile in `double`, altrimenti un passo visibile relativo alla finestra.
  Il tocco confermato passa da `performClick()` per generare l'evento standard della View; le righe della
  tabella sono un singolo nodo accessibile con descrizione completa, non tre celle duplicate.
  La ricerca hit-test ignora valori non finiti e rami fuori dalla finestra: non seleziona il tratto nascosto di un polo.
  Tutta la geometria di hit-test e l'associazione esatto/più vicino sono in `GraphInteraction`, testabile senza Android.
- **Derivata**: differenze centrali con due passi di estrapolazione di Richardson (errore ~h⁶). Prima si confrontano
  derivata destra e sinistra: se sono diverse la funzione non è derivabile (|x| in 0) e si mostra un errore.
- **Integrale**: Gauss–Legendre a 20 punti adattivo; la stima deve stabilizzarsi sia per f sia per |f|
  (così ∫₋₁¹ 1/x non risulta 0). Se non basta si usa la quadratura tanh-sinh, che gestisce le singolarità agli estremi
  (√x, 1/√x, ln x in 0); se nemmeno questa converge il risultato è segnato come approssimato.
- **Zeri**: 1000 campioni in double per trovare i cambi di segno, poi raffinamento a 34 cifre
  (`NumericSolver.rootBetween`); i minimi di |f| vicini a zero si verificano con il risolutore (zeri doppi).
- **Seconda funzione g** (facoltativa): la tabella ha una colonna in più, il grafico la disegna tratteggiata
  con i punti d'incontro cerchiati (cambi di segno di f − g in double, affinati per bisezione) e il tracciamento
  considera entrambe le curve, mostrando f e g alla stessa x. L'analisi
  aggiunge le intersezioni in [a, b], cioè gli zeri di `(f)-(g)` calcolati come quelli di f.
- L'analisi e lo studio girano in un thread separato su una copia del foglio: il risultato si mostra solo se
  nel frattempo non è cambiato nulla. Ogni modifica mette `FunctionSheet.cancelled = true` sulla copia in corso;
  `UserFunction.at` lo controlla a ogni valutazione e lancia `Cancelled`, così il calcolo vecchio si ferma
  subito invece di occupare il processore fino alla fine.
- **Zeri**: `FunctionAnalysis.findZeros` unisce tre ricerche (cambi di segno, minimi di |f| vicini a zero e
  tratti monotoni tra i punti stazionari stimati in double, dove due zeri vicini con lo stesso segno ai campioni
  si separano) e ne restituisce al più 20, con `truncated` se ce n'erano di più.
- **Cursori dei parametri** (`ParameterSliders`): uno per ogni variabile A–D presente in f o g, da −10 a 10 a
  passi di 0,1 (200 passi di `SeekBar`); scrivendo un valore più grande l'intervallo si allarga di potenze di 10.
  Il valore va subito nella variabile (`Settings.storeVariable`). Mentre si trascina si ricompila solo
  `FastEval` e si ridisegna; al rilascio (o a ogni passo con TalkBack e tastiera, che non hanno un rilascio)
  analisi e studio vengono invalidati e ricalcolati. La chiave del grafico comprende i valori dei parametri.

### Convertitore di unità

`Units` elenca per ogni `Quantity` le unità con il fattore verso l'unità di base, scelta perché tutti i fattori
siano decimali finiti: metro, m², litro (= dm³, così volume e capacità stanno nella stessa tabella), grammo,
secondo, **km/h** (1 m/s = 3,6 km/h esatto), **secondo d'arco** (1° = 3600″; solo il radiante, 648000/π, è
approssimato a 34 cifre), kg/m³, pascal, joule, watt, 1 per i prefissi. La conversione è
`valore · fattore(da) / fattore(a)` a 34 cifre. La temperatura passa per i gradi Celsius con lo spostamento
dello zero; sotto 0 K il risultato è `Conversion.BelowAbsoluteZero`. `hoursMinutesSeconds` e
`degreesMinutesSeconds` scompongono in base 60 (arrotondando a 6 decimali). I nomi delle unità sono nel motore
in italiano e inglese, come le parole di `SpokenMath`. Il valore è un'espressione (`CalculatorEditor` come
nelle caselle); toccando un'unità il valore convertito diventa il nuovo valore di partenza.

### Limiti

`FunctionLimits.limit(f, x0, side)` calcola f in x₀ ± h con h = H/2ᵏ (24 passi, 34 cifre; per ±∞ x = ±1/h)
e guarda gli ultimi 12 valori: differenze che si riducono → converge (Richardson su h, h², …, oppure Δ² di
Aitken se l'errore va come √h, tenendo la stima più coerente; le cifre su cui le stime concordano decidono
l'arrotondamento e una frazione con denominatore ≤ 1000 entro quella precisione viene presa esatta); |f| che
cresce sempre con lo stesso segno → ±∞ (veloce: ≈, lenta come ln: da verificare); overflow senza evidenza sufficiente → Undetermined; oscillazioni
che si smorzano (x·sin(1/x)) → valore da verificare; altrimenti non esiste. Se |f| cresce ma il rapporto tra
valori successivi resta sotto 0,97 (crescita più lenta di ln), o se f è monotona e lentissima, il risultato è
`Undetermined` ("non determinabile"): meglio dire che non si sa che dare un valore sbagliato. Il risultato
non è mai "certo". Le soglie usano la scala dei campioni anziché un pavimento unitario; i piccoli valori nonzero sono preservati. La convergenza rimane euristica.

### Studio di funzione

`FunctionStudy.study(f, a, b)` campiona f su 800 punti con il calcolo veloce e raffina a 34 cifre:

- **dominio**: confini dove f smette di essere definita (bisezione su "definita/non definita") e poli, cioè
  cambi di segno senza zero (bisezione sul segno) o massimi altissimi di |f| (poli di ordine pari), confermati
  se |f| cresce avvicinandosi (`diverges`, che conta anche l'overflow: e^(1/x)). `PolynomialCheck` aggiunge candidati affini e quadratici (denominatori, radici, logaritmi, potenze), con esclusioni strutturali per i denominatori anche se la radice arrotondata rende finita la valutazione, anche per buchi senza asintoto e domini stretti;
- **simmetrie**: f(−x) = ±f(x) su 24 punti a 34 cifre;
- **zeri e segno**: `FunctionAnalysis.zeros`, poi il segno in un punto interno di ogni tratto;
- **crescenza**: cambi di segno della derivata stimata in double, confermati con `FunctionAnalysis.derivative`
  e raffinati con il risolutore; uno spigolo (|x| in 0) si trova per bisezione. I confini del dominio e i poli
  non sono mai punti stazionari;
- **concavità**: lo stesso con f″ (differenze centrali con estrapolazione di Richardson su h, h/2, h/4,
  circa 22 cifre corrette: abbastanza perché i flessi escano esatti, x = √3, y = −5/9);
- **asintoti**: verticali nei poli e nei confini dove f esplode; orizzontali e obliqui con x = ±10⁶, ±10⁹,
  ±10¹²: stabilità relativa di m e q o decadimento rapido; per quozienti polinomiali riconosciuti, termini principali ricavati dai coefficienti. Una retta non è asintoto di sé stessa. Le stime generali sono `Reliability.RISKY`.

Gli insiemi usano −∞ e +∞ per i tratti che arrivano agli estremi dell'intervallo. `StudyText` scrive il
risultato con i segni di affidabilità; il grafico disegna i punti (`GraphView.StudyMarks`) finché non cambiano
la funzione o i parametri. Il controllo strutturale limitato dei polinomi distingue il dominio dagli altri risultati, che restano numerici. Il segno è campionato all’interno dei tratti effettivi. Analisi e Studio hanno generazioni indipendenti; l’invalidazione cancella entrambi e anche FastEval controlla la cancellazione.

### Display su una riga

Il display principale è un `FitTextView`: una riga sola, con il testo che si rimpicciolisce tra 72 e 30 sp
(48 e 24 in orizzontale). Se l'espressione non ci sta nemmeno alla dimensione minima, `TextWindow` sceglie
la parte da mostrare attorno al cursore (o alla fine), con "…" ai bordi; la finestra resta ferma finché
il cursore si sposta al suo interno. `windowShift` riporta i tocchi sul display alla posizione nel testo completo.

Il testo parte subito alla dimensione massima (`setSizeRange`), così la prima misura dell'altezza è giusta;
quando cambia la larghezza la nuova dimensione si applica dopo il layout in corso. Le misure usano
`Layout.getDesiredWidth`, che tiene conto degli span. Con `fitsHeight` (display principale, altezza fissata
dal layout) il testo si rimpicciolisce anche quando una frazione su due livelli non starebbe in altezza.

### Frazioni su due livelli

Con la forma esatta attiva, `FractionText.find` trova nel testo del risultato le frazioni (`3/4`, `√3/2`,
`3π/4`, `(√3/2)i` senza le parentesi, separatori delle migliaia compresi) e `stackedFractions` le copre con un
`FractionSpan`: un `ReplacementSpan` che disegna numeratore e denominatore al 70% della dimensione, centrati
sulla linea di frazione all'altezza del segno meno, e allarga la riga quanto serve (`getSize` modifica le
metriche). Il testo sotto gli span non cambia: copia e TalkBack restano quelli di prima. Si usa nel display e
nell'anteprima della calcolatrice, nei risultati di equazioni e disequazioni, nella tabella e nell'analisi
delle funzioni.

Anche l'espressione in scrittura può contenere frazioni (`{3~4}`). L'editor inserisce e cancella i tre segni
sempre insieme: il tasto ▫/▫ (`CalcKey.Fraction`) mette `{~}` col cursore nel numeratore; in modalità "come
Casio" (`divisionMakesFraction`, impostazione `division_makes_fraction`) ÷ racchiude l'operando prima del
cursore (`ExpressionText.operandStart`) e porta il cursore nel denominatore. ⌫ dopo `}` o `~` sposta il
cursore dentro invece di cancellare; `{~}` vuota sparisce. Parentesi e `;` contano solo nella parte in cui si
scrive (`ExpressionText.slotStart`). Sullo schermo `mathSpans` copre ogni frazione con un `FractionSpan`
che contiene numeratore e denominatore come testi con span, disegnati da `MathText` (frazioni annidate più
piccole, cursore colorato, riquadro per le parti vuote). Il taglio del display su una riga non spezza mai una
frazione (`FractionText.outside`). Cronologia, appunti e TalkBack usano il testo su una riga
(`FractionText.linearize`: `3/4`, `(1+2)/5`).

### Equazioni e sistemi

- **Sistemi lineari** (`LinearSystem`): eliminazione di Gauss con pivot parziale a 34 cifre, dopo aver
  normalizzato righe e colonne (coefficiente massimo 1 in ognuna): così la soglia di zero non dipende dalla
  scala dei dati e 10¹⁵x = 10¹⁵ con 10⁻¹⁵y = 2·10⁻¹⁵ si risolve. Un pivot o un termine noto residuo sotto 10⁻²⁵
  conta come zero: così `1/3`, che a 34 cifre non è un terzo esatto, non fa sembrare risolubile un sistema singolare.
  Funziona per n qualsiasi; l'interfaccia offre 2 e 3 incognite.
- **Secondo grado** (`QuadraticEquation`): Δ è calcolato esatto e poi ripulito dagli stessi residui;
  le radici reali usano la formula stabile (`q = −(b + sgn(b)·√Δ)/2`, `x₁ = q/a`, `x₂ = c/q`), che non perde
  cifre quando b² ≫ 4ac: per questo le radici non vengono mai azzerate perché piccole rispetto all'altra
  (x² − 10²⁶x + 1 ha radici 10²⁶ e 10⁻²⁶). Con `a = 0` si risolve l'equazione di primo grado.
- **Frazioni** (`Fractions`): il risultato decimale viene riconosciuto con le frazioni continue, con
  denominatore fino a 1 000 000 e numeratore fino a 12 cifre; altrimenti resta decimale. Un nonzero non può essere riconosciuto come frazione zero. `ExactForms` riconosce anche le forme con radicali supportate; `Surds` deriva le radici del secondo grado dai coefficienti razionalizzati. Il riconoscimento numerico non è una dimostrazione di esattezza.
- **Scomposizione** (`Factoring`): i coefficienti diventano frazioni (`Fractions.toFraction`; con √2 o π si
  segnala la cella), poi tutto si fa con `BigInteger`: mcm dei denominatori e MCD dei numeratori (costante
  davanti, primo coefficiente positivo), potenze di x, radici razionali s/t con s | termine noto e t | primo
  coefficiente (se i candidati sono più di 40 000 si provano solo quelli vicini alle radici reali trovate con
  Durand–Kerner in double), divisione esatta a ogni radice. Un quarto grado senza radici razionali si prova
  come prodotto di due trinomi: le coppie di radici complesse (Durand–Kerner) danno i candidati
  a x² + b x + c con a | primo coefficiente, verificati con la divisione esatta. Il numerico propone, la
  divisione esatta decide: il risultato non può essere sbagliato, al più incompleto. Termini oltre 10¹²
  (dopo aver tolto i denominatori) danno `TOO_COMPLEX`. `FactorText` scrive `2(x + 3)²(x − 1)`.
- **Equazioni scritte per intero** (`FreeEquation`, modalità `EQUATION`): si cercano gli zeri di
  `(primo membro)-(secondo membro)` con `FunctionAnalysis.findZeros` su tratti che si allargano da 0
  ([−10, 10], poi ±[10, 100], … fino a ±10⁶) e ci si ferma appena le soluzioni sono più di 20 (sin x = 1/2):
  si mostrano le 20 più vicine a 0. `PolynomialCheck` controlla i coefficienti con aritmetica decimale esatta, grado massimo 12 e limite di 256 cifre/scala. Per il grado 0–2 supportato calcola direttamente le radici reali con discriminante esatto e formula stabile; la UI mostra il valore dei membri e del residuo di sostituzione. Se il controllo non è applicabile, almeno 5 campioni definiti tutti esattamente zero indicano solo `PossibleIdentity`. Nessuna soluzione trovata non è prova di impossibilità. Gli zeri di sin x = 1/2 costano meno di 0,2 s; la ricerca gira comunque in un thread su
  una copia del foglio, interrotta (`EquationSheet.cancelled`, `Cancelled`) se si tocca un altro tasto. Una
  cella scritta male viene segnalata prima di risolvere (`ExpressionParser.parse` su ogni membro).
- **Piano cartesiano** (`GeometryActivity`, sottoclasse di `EquationActivity` con `group = GEOMETRY`, file
  `geometry`): le modalità `SEGMENT`, `STRAIGHT_LINE`, `PARABOLA`, `CIRCLE`, `ELLIPSE`, `HYPERBOLA` di
  `EquationMode` hanno `ModeGroup.GEOMETRY`, e ogni schermata mostra solo le schede del suo gruppo (fino a quattro
  in una riga, altrimenti due righe: 4 + 3, 3 + 3). Tabella e risultati stanno in un'unica `ScrollView`. Le righe possono avere lunghezze diverse (`rowSizes`: la retta ha r con a, b, c; P con x, y; s con
  a, b, c); `EquationSheet.rowUsed` dice quali righe facoltative contano (disequazioni 2 e 3, P e s, centro e
  raggio della circonferenza). I calcoli sono in `Geometry`: distanza punto-retta |ax₀ + by₀ + c|/√(a² + b²),
  piede H = P − (ax₀ + by₀ + c)/(a² + b²)·(a; b), simmetrico 2H − P, parallele se ab′ − a′b = 0 (coincidenti se
  anche la distanza è 0), perpendicolari se aa′ + bb′ = 0, parabola con V = (−b/2a; −Δ/4a), F = (−b/2a; (1 − Δ)/4a),
  direttrice y = −(1 + Δ)/4a, circonferenza con C = (−a/2; −b/2) e r² = a²/4 + b²/4 − c, ellisse e iperbole in
  forma canonica (si scrivono a² e b²; nell'iperbole il secondo membro k, 1 se vuoto: `EquationMode.emptyValue`).
  Le quattro coniche diventano una `Conic` A·x² + B·y² + D·x + E·y + F = 0 senza termine in xy, e su questa si
  lavora in un modo solo: **retta e conica** sostituendo y = mx + q (o x = k), con un'equazione di 2° grado
  (secante, tangente se Δ = 0, esterna; un punto solo se il coefficiente di x² si annulla, parallela all'asse o a
  un asintoto); **tangenti da P**: se P sta sulla curva la tangente è perpendicolare al gradiente
  (2Ax₀ + D; 2By₀ + E), altrimenti Δ(m) della retta y − y₀ = m(x − x₀) è di 2° grado in m (i termini in m³ e m⁴
  si annullano) e si ricava da Δ(0), Δ(1), Δ(−1); le verticali x = x₀ si provano a parte. Le righe r e P sono
  facoltative, come P ed s nella retta. Le forme esatte (2√5, 3√5/5, ±√3/2) le riconosce `ExactForms` dal valore.
- **Retta per due punti** (`LineThroughPoints`, scheda Segmento): m e q, x = k se i due x coincidono, null se
  coincidono i punti. La forma implicita (y₂ − y₁)x + (x₁ − x₂)y + (x₂y₁ − x₁y₂) = 0 si calcola con le
  frazioni delle coordinate, moltiplicate per l'mcm dei denominatori, e si divide per l'MCD.
- **Determinanti** (`Cramer`): D e Dx, Dy, Dz sostituendo una colonna con i termini noti (regola di Sarrus per
  il 3×3); sotto 10⁻²⁵ rispetto ai prodotti valgono 0, come nell'eliminazione di Gauss.
- **Coefficienti**: ogni cella è un'espressione modificata con `CalculatorEditor`, quindi segue le stesse
  regole della calcolatrice. Le celle sono salvate in `SharedPreferences` (file `equations`).

### Risolutore numerico

Il tasto SOLVE è stato tolto (gli zeri si leggono nella schermata Funzioni), ma `NumericSolver` resta:
lo usano gli zeri e le intersezioni dell'analisi. Cerca uno zero dell'espressione nella variabile X: prima il metodo di Newton con
derivata numerica e passo smorzato (si dimezza finché |f| non diminuisce), poi, se non converge,
cerca un cambio di segno allontanandosi dal valore iniziale a passi che raddoppiano (fino a circa 10⁴⁰)
e lo restringe alternando bisezione e secante. Un cambio di segno attraverso un polo (come 1/X)
viene scartato controllando |f| alla fine. Se un valore più "pulito" (intero, o con meno cifre) va bene
almeno quanto, si usa quello.

- Se la derivata numerica risulta zero perché f è enorme rispetto al passo (X − 10²⁵ vicino a 0),
  il passo cresce finché la differenza diventa visibile.
- Uno zero senza cambio di segno è accettato solo se |f| è al livello del rumore di arrotondamento:
  10⁻³¹ volte il più grande termine sommato nell'espressione (`Evaluation.magnitude`). Così `(X − 1)² + 10⁻³⁰`
  non ha soluzioni, mentre `(X − 1)²` e `sin(X) − 1` sì.

### Dati salvati

| File `SharedPreferences` | Contenuto |
|---|---|
| `calculator` | calcolo in corso (con il resto di ÷R), unità angolare, formato dei numeri, variabili, frazioni sì/no, colori, schermo acceso |
| `calculator_history` | cronologia in JSON: `e` espressione, `r` risultato, `t` ora in millisecondi (0 nelle voci delle versioni precedenti, mostrate sotto "Prima"), `m` resto di ÷R; opzionali `v` valore, `q` frazione, `a` angoli, `root` radicando, `pi` coefficiente di π |
| `equations` | coefficienti di ogni modalità, segni delle disequazioni, modalità scelta, frazioni sì/no |
| `functions` | funzioni f e g, parametri di tabella e analisi, vista scelta, gradi o radianti |
| `units` | grandezza scelta, valore scritto, unità di partenza di ogni grandezza |

**Nessun backup**: `android:allowBackup="false"` esclude l'app dal backup sul cloud (e, fino ad Android 11,
da ogni trasferimento); da Android 12 `data_extraction_rules.xml` esclude tutti i domini anche dal passaggio
diretto a un telefono nuovo, che `allowBackup` da solo non blocca. Non rimettere `allowBackup="true"`.

### Colori e tema

`ui/Theme.kt` raccoglie i colori. `ColorTheme` è la scelta dell'utente (⋮ → Colori, salvata in
`calculator`): **corallo** (predefinito) e **azzurro** sono tavolozze chiare e scure in `Schemes`;
**Classica** (`Schemes.classic`) imita una calcolatrice vera ed è uguale in modalità chiara e scura: corpo
#2A2C30, display LCD #C7CFBD con bordo #8E9784 e cifre #1F2419, tasti delle cifre #3B3E44, operatori #50545B,
AC e ⌫ #E2702D, = #D9DAD4, chip e INV #F2C230. Il vecchio valore salvato "system" (colori dinamici, tolti)
diventa Classica, che ha la stessa icona grafite. `ColorScheme` ha anche i ruoli del display (`display`,
`onDisplay`, `displayOutline`: con il bordo il display è un riquadro LCD), `symbol` per + − × ÷ nelle
espressioni (`operatorSpans`), `equals` e `backspaceAsClear`. `Palette` espone i ruoli usati dalle schermate.
Ogni schermata chiama `applyColorTheme()` prima di `super.onCreate()`: imposta uno dei temi
`Theme.NoJaCalc.Coral/.Blue/.Classic`, che danno sfondo della finestra e accento di dialoghi e menu.
Cambiando colori `MainActivity` si ricrea; le altre schermate li leggono all'apertura.

Stile Material 3 Expressive, senza librerie: tasti a pillola che si squadrano quando li premi e tornano
tondi con una molla (`SpringInterpolator`), vibrazione di conferma su "=" (da Android 11), chip per DEG/RAD e
Frazioni (`Chip`), contenitori tonali con angoli di 28 dp per pannello scientifico e risultati.

### Icona

Tre icone adattive (`mipmap-anydpi-v26/ic_launcher.xml` corallo, `ic_launcher_blue.xml` azzurra e
`ic_launcher_graphite.xml` grafite, sufficienti
con minSdk 26) a tre livelli vettoriali di 108 dp: sfondo con un gradiente leggero
(`drawable/ic_launcher[_blue|_graphite]_background.xml`), primo piano con i quattro tasti + − × = in una griglia di 48 dp
(`ic_launcher[_blue|_graphite]_foreground.xml`) e livello monocromatico comune per le icone a tema di Android 13+
(`ic_launcher_monochrome.xml`). Tutto il disegno sta nel cerchio della zona sicura di 66 dp, quindi nessuna
maschera del launcher lo taglia; niente ombre né forme ritagliate a mano. I file si rigenerano con
`python3 tools/make_icon.py app/src/main/res <cartella>`, che salva nella cartella anche le anteprime SVG.
L'icona da 512 px per il Play Store non fa parte dell'APK: si esporta dalle stesse anteprime.

L'icona sulla Home segue i colori scelti. `MainActivity` non compare da sola tra le app: il manifest dichiara
tre `activity-alias` (`.IconCoral`, attivo, `.IconBlue` e `.IconGraphite`, spenti), ognuno con la sua icona e le
sue scorciatoie (`shortcuts.xml`, `shortcuts_blue.xml`, `shortcuts_graphite.xml`). L'icona grafite è quella
di Classica. `LauncherIcon.apply` accende quello giusto e spegne l'altro con
`setComponentEnabledSetting(…, DONT_KILL_APP)`, prima il nuovo, così l'app non resta mai senza icona. Su alcuni
launcher l'icona sparisce dalla Home e va riaggiunta, e l'app può chiudersi un attimo: per questo, prima di
cambiare icona, un dialogo avvisa.

### Tablet, pieghevoli e accessibilità

- Da 840 dp di larghezza (classe "expanded" di Material 3) la calcolatrice mostra la cronologia in un pannello
  fisso a destra se la finestra è sufficientemente alta; altrimenti pannello integrato nel display (almeno 220 dp) o dialogo. LayoutPolicy usa dp di finestra, non modello.
- TalkBack legge le formule a parole: display, anteprima, risultati di equazioni e funzioni hanno
  come `contentDescription` il testo di `SpokenMath.describe` nella lingua del telefono.
- Le azioni nascoste dei gesti hanno sempre un'alternativa: le voci della cronologia hanno Copia, Condividi ed
  Elimina anche nel menu delle azioni di TalkBack (`R.id.action_*`), oltre a pressione lunga e trascinamento;
  i cursori dei parametri sono `SeekBar` con la `stateDescription` "A = 2,5"; la riga del calcolo precedente
  dice "tocca due volte per modificare il calcolo"; nella guida i titoli delle sezioni sono intestazioni.
- Animazioni (cursore lampeggiante, cancellazione di AC) solo se
  `ValueAnimator.areAnimatorsEnabled()`: con le animazioni di Android disattivate restano ferme.

### Scorciatoie dell'icona

`res/xml/shortcuts.xml` (e le varianti azzurra e grafite) definisce le scorciatoie "Equazioni", "Funzioni" e
"Unità". Aprono `MainActivity`
(l'unica schermata esportata) con un'azione, e `MainActivity` passa alla schermata richiesta.
**Se cambi `applicationId`, aggiorna anche `targetPackage` nei tre file delle scorciatoie.**

### Calcolatrice: cronologia, guida, menu, caselle

- **Riprendere un calcolo**: `CalculatorSession.editLast()` (tocco sulla riga grigia, `PadAction.EditLast` sulla
  pressione lunga di =) e `editExpression()` (tocco sull'espressione di una voce) rimettono l'espressione
  nell'editor con il cursore in fondo; Ans resta quello di prima. Il tocco sul risultato inserisce il valore.
- **Numeri copiati**: in `onWindowFocusChanged` (prima gli appunti non si possono leggere) si guarda solo
  `ClipDescription.timestamp`, che non fa comparire l'avviso "ha incollato dagli appunti" di Android 12+. Se la
  copia è nuova (`Settings.lastClipTime`) e ha meno di un minuto, si legge il testo e `ClipboardNumbers` ne
  estrae fino a 4 valori: prima i calcoli (calcolabili dal motore), poi i numeri, con i separatori interpretati
  (con punto e virgola l'ultimo è il decimale; ripetuto o seguito da tre cifre e diverso da quello del telefono
  è delle migliaia; spazi solo a gruppi di tre). Prima si tolgono date (30/11/2026, 2026-11-30), orari con i
  due punti attaccati (23:40; `12 : 4` resta una divisione) e numeri di telefono (con il + o a gruppi irregolari
  di almeno 9 cifre). I chip stanno in cima al display e spariscono dopo l'uso, con
  = o AC e uscendo dall'app; `copyText` segna come già visto quello che copia l'app stessa.
  `CalculatorSession.insertCopied` mette un calcolo come espressione da modificare (display vuoto) o tra parentesi.
  **Incolla** (pressione lunga sul display, o Ctrl+V) legge gli appunti a richiesta, senza limite di tempo: con
  un solo valore lo inserisce subito, con più valori mostra gli stessi chip.
- **TalkBack**: oltre all'anteprima (regione "live") si annunciano il carattere tolto da ⌫ ("5 cancellato"),
  AC ("Cancellato tutto"), il risultato dopo = ("Uguale 6"), DEG/RAD, la cronologia cancellata e i numeri copiati
  proposti. `announceForAccessibility` è deprecato in Android 16 ma funziona; si usa solo con TalkBack attivo.
- **Cronologia**: ogni voce ha l'ora (`HistoryEntry.time`, da un orologio sostituibile nei test); `HistoryDays`
  conta i giorni di calendario nel fuso del telefono (Oggi, Ieri, 2–6 giorni fa, poi la data). Pressione lunga:
  menu Copia, Condividi (`ACTION_SEND`), Elimina; `SwipeToDelete` intercetta solo i trascinamenti orizzontali
  verso sinistra, così lo scorrimento verticale e i tocchi restano all'elenco.
- **AC** (e ⌫ tenuto premuto): se c'è qualcosa da cancellare, `WipeView` fotografa il display prima che si svuoti
  e la taglia da sinistra a destra, come su una lavagnetta magnetica: a destra del punto raggiunto resta la
  fotografia (su uno sfondo pieno, così il display nuovo non si vede in trasparenza), a sinistra il display già
  vuoto. 450 ms con decelerazione.
- **Cursore**: `CursorBlinker` ridisegna il display ogni 530 ms con il cursore trasparente o colorato; ogni
  `render()` lo riaccende e lo ferma per 500 ms. Il cursore compare solo quando non è in fondo.
- **Guida** (`HelpTopic`, `showHelp`): il pulsante ? apre esempi essenziali della scheda e operazione attiva; «Guida della sezione» apre solo il relativo approfondimento. Non ci sono tutorial al primo avvio o spiegazioni sparse; testi IT/EN generati da `tools/help_content.py`. Verifiche numeriche in `HelpExamplesTest` e `MathematicalReliabilityTest`.
- **Barre in alto**: `naturalWidth()` misura i chip con testo, spunta e padding; `LayoutPolicy.toolbarFits` confronta il budget con le icone da 48 dp e i margini. Se insufficiente, le azioni e i chip occupano due righe; scorrimento orizzontale come fallback per finestre o font estremi. I titoli usano 22 sp e possono andare su due righe (tre nei fogli con font scale ≥1,3), senza autosize a 12 sp. I tasti con la sola icona mantengono `tooltipText`.
- **Spazi e campi**: `UiMetrics` (8 dp, 16 dp, 48 dp, 18/16 sp). `SheetActivity.scaffold` assegna alla tastiera fino al 53% dell’altezza misurata, con preferenza per righe numeriche da 48 dp; l’editor usa lo spazio residuo. In orizzontale `sheetSideBySide` considera lo spazio dei fogli indipendentemente dalla cronologia. In Funzioni, `attachBody` sposta i campi condivisi solo al cambio scheda; Analisi/Studio scorrono, Tabella/Grafico conservano pannelli a peso. Chip Tastiera, Calcola al posto di = in Analisi/Studio e pulsante equivalente solo quando il tastierino è nascosto; `PopupMenu` nativo per i cinque versi, `FunctionSheet.limitSide` non più ciclico. `revealResult` porta in vista l’inizio dei risultati, `revealSelected` il campo scelto. Statistica: separazione righe/colonne, azioni arrotondate, frequenze più compatte e IME chiuso dopo calcolo esplicito riuscito. Non è stato collaudato il rendering Android.
- **Caselle** (`CellInput`): la casella appena selezionata (tocco, ◀ ▶, dopo =) è "nuova" e il suo testo è
  evidenziato come una selezione (`replaceableText`). Il primo tasto che inizia un valore (cifra, virgola, −,
  funzione, costante, parentesi, variabile) lo sostituisce; +, ×, ÷, potenze, %, ! lo continuano; ⌫ toglie
  l'ultimo carattere. Vale per equazioni, funzioni e il valore del convertitore.
- **Menu ⋮**: Variabili, Formato, Scrittura delle frazioni, Colori, Schermo sempre acceso (`FLAG_KEEP_SCREEN_ON`,
  applicato in tutte le schermate), Informazioni (versione, licenza, privacy).

## Compilare in locale

```bash
./gradlew testDebugUnitTest   # test unitari
./gradlew lintRelease         # controllo statico (report in app/build/reports/)
./gradlew assembleDebug       # APK di debug
./gradlew assembleRelease     # APK di release (firmato con la chiave di debug se non c'è un keystore)
```

Oppure apri la cartella in Android Studio (File → Open).

## Compilazione automatica (GitHub Actions)

Il workflow **Build APK** parte:

- a ogni push sul branch `main`;
- a ogni tag che inizia con `v` (per esempio `v1.2.0`): in questo caso crea anche una Release con l'APK e lo ZIP sorgente allegati;
- a mano, da Actions → Build APK → **Run workflow**.

Esegue il controllo bloccante di risorse/traduzioni, i test e Android Lint (il report HTML resta tra gli artifact; gli errori fermano la build),
compila l'APK di release, verifica che sia firmato con il certificato atteso e lo carica come artifact (`nojacalc-<versione>-SIGNED`). Il `versionCode` è il numero dell'esecuzione;
il `versionName` è il nome del tag senza la v iniziale, oppure `1.0.<numero esecuzione>`.

La firma usa **solo la chiave permanente**: se i Secrets non sono configurati, il workflow si ferma
con un errore invece di produrre un APK firmato con una chiave diversa.

### Configurare la chiave di firma

Serve una volta sola.

1. Crea il keystore (formato PKCS12, con questo alias):
   ```bash
   keytool -genkeypair -v -keystore calcolatrice-lite.p12 -storetype PKCS12 \
     -alias calcolatrice-lite -keyalg RSA -keysize 4096 -validity 10000
   ```
   In PKCS12 la password della chiave coincide con quella del keystore.
   **Conserva il file e la password in un posto sicuro:** senza, non potrai più pubblicare aggiornamenti
   installabili sopra le versioni esistenti.

2. Convertilo in Base64:
   - macOS / Linux: `base64 -i calcolatrice-lite.p12 | tr -d '\n' > keystore.txt`
   - Windows (PowerShell): `[Convert]::ToBase64String([IO.File]::ReadAllBytes("calcolatrice-lite.p12")) > keystore.txt`

3. In GitHub → **Settings** → **Secrets and variables** → **Actions** crea due secret:

   | Nome | Valore |
   |---|---|
   | `LITE_KEYSTORE_BASE64` | il contenuto di `keystore.txt` |
   | `LITE_KEYSTORE_PASSWORD` | la password del keystore |

Non caricare mai il keystore o `keystore.txt` nel repository: il `.gitignore` esclude già `*.p12`, `*.jks`,
`*.keystore` e `keystore.txt`.

### Pubblicare una versione

Le compilazioni normali hanno la versione `1.8.<numero dell'esecuzione>`. Per una versione ufficiale si crea un
tag che comincia con `v`: la compilazione usa il numero del tag (senza la v) e pubblica una Release con `nojacalc-X.Y.Z.apk` e `nojacalc-X.Y.Z-source.zip` (sorgente del commit del tag).

```bash
git tag v1.8.0
git push origin v1.8.0
```

Dal sito: **Releases → Draft a new release → Choose a tag**, scrivi `v1.8.0`, scegli **Create new tag on publish**
con target `main`, poi **Publish release**. Dopo qualche minuto l'APK firmato `nojacalc-1.8.0.apk` e lo ZIP sorgente `nojacalc-1.8.0-source.zip` compaiono tra i file della Release.
La 1.8.0 è candidata locale (provenienza estesa, trigonometria, cronologia, calcolo esplicito asincrono e Help contestuale), non una release stabile attestata. Eseguire i comandi di pubblicazione soltanto dopo i gate del MASTER e l’autorizzazione dell’autore. Per le versioni successive, allineare la versione locale in Gradle e la serie delle compilazioni normali in `.github/workflows/build.yml`.

## Personalizzare

- **Nome del pacchetto:** `applicationId` in `app/build.gradle.kts` (e `targetPackage` in `res/xml/shortcuts.xml`). Va deciso prima di distribuire l'app.
- **Nome dell'app:** `app/src/main/res/values-it/strings.xml` (italiano) e `values/strings.xml` (inglese).
- **Colori:** le tavolozze corallo e azzurra sono in `ui/Theme.kt` (`Schemes`), i colori delle finestre e dei
  dialoghi in `res/values*/colors.xml` (le cartelle `-v31` contengono i colori dinamici di Android 12+).

## Statistica scolastica

`Statistics.kt`: aggregazione ordinata per valore numerico; conteggi `Long`, max 200 righe e 10⁹ frequenze per riga, input decimale limitato. Media/varianza: somme centrate BigDecimal esatte, con d=x−min, S=Σfd, Q=Σfd², varianza=(nQ−S²)/n²; divisioni finali MC34, radice tramite MathSupport. Questa scelta evita cancellazione di somme già arrotondate; i limiti prevengono allocazioni eccessive. Mediana tramite ranghi cumulati senza espansione. Frequenze e testi localizzati. `StatisticsActivity` usa SheetActivity, native EditText e Canvas per grafici (barre + torta fino a 12 valori), alternative testuali e stato locale `statistics_v1`. Vecchio schema non migrato; rimossa cancellazione automatica delle vecchie preferenze dalla MainActivity. Tastiera Android e gestione IME/insets API30+; collaudo su dispositivo aperto.

Consolidamento: `FunctionStudy` registra `holes` quando due limiti finiti concordano; grafico disegna pallini vuoti e testo indica stime. Intervalli di dominio e altre sezioni dello Studio delimitati dal campo studiato; nessuna deduzione automatica del comportamento a infinito dai bordi finiti. `SolutionFormatter.value(literal=...)` tutela decimali letterali nella calcolatrice; gli altri riconoscitori rimangono euristici. Integrale non convergente al criterio numerico: stima interna mantenuta per diagnostica/test, in UI non esposta né memorizzabile. Limiti con overflow senza segno: Undetermined.

### Editor, UI e misure (serie 1.4–1.5)

`EditorHints` riconosce le coppie di parentesi anche con contesti di frazione; gli intervalli del parser sono opzionali e non vengono inventati per errori generali. La mappa del display traduce gli indici quando applicabile; le espressioni con Ans espanso o frazioni complesse possono non mostrare l’evidenziazione. Cache delle due varianti del cursore: evita ripetere parte della formattazione, non elimina ogni ridisegno. `LayoutPolicy` centralizza le dimensioni in dp e le soglie; `KeyButton` può recuperare dimensioni del testo dopo resize; `SheetActivity` condivide il pannello scientifico; Statistica usa schede orizzontali. `UnitActivity` riutilizza la valutazione dell’input. I limiti costanti piccoli sono preservati; non è una prova generale di convergenza. Per misurare l’avvio e i frame su un dispositivo, vedere `python3 tools/benchmark_android.py --help`. Nessuna misurazione reale senza adb/dispositivo.

Navigazione Indietro: su API 33+ il callback nativo viene registrato solo all’apertura della cronologia integrata e rimosso alla chiusura, anche in onPause. Su API 26–32 il fallback `onBackPressed()` chiude il pannello o delega al sistema. La guardia SDK e la soppressione Lint locale `GestureBackNavigation` documentano questa compatibilità; manifest predictive back attivo, Lint globale invariato. Verificare su dispositivo gesto e tasto, due ritorni consecutivi, riapertura, cambio schermata e dialogo di fallback. Riferimento: https://developer.android.com/guide/navigation/custom-back/predictive-back-gesture.

### Affidabilità numerica e gate (1.4.0)

`UserFunction` conserva il polinomio riconosciuto quando disponibile (grado massimo 12, precisione dei coefficienti 256, scala fino a ±1024). Derivata diretta per polinomi, confronto Richardson laterale relativo per altri casi; zeri affini/quadratici diretti. Analisi/Studio verificano fino a 64 campioni Double sospetti con BigDecimal, non i pixel del grafico. Poli, parità, coordinate y e asintoti usano criteri relativi; restano limiti di campionamento, underflow e pulizia di alcune coordinate x. Vedere `ReliabilityAuditTest` e TEST_RESULTS.

`LayoutPolicy` sottrae margini (32 dp), cronologia (340 dp) e gap (24 dp) prima di scegliere tastiera affiancata; precedenza all’area di calcolo. Parentesi evidenziate anche in grassetto nella calcolatrice; menu esplicito del limite e voci variabili con target preferenziale di 48 dp. Statistica: `TableLayout` in `HorizontalScrollView`, simboli e intestazioni accessibili, totale e pulsanti nativi uniformati; IME tramite inset su API 30+, fallback resize precedente. Validazione fisica ancora aperta.

CI: test e lint prima della chiave, report diagnostici anche in caso di errore, gate `check_release.py` sul classpath runtime e manifest decodificato tramite apkanalyzer; fixture positive/negative `python3 -m unittest discover -s tools -p 'test_*.py'`. APK e sorgente dello stesso commit con SHA256SUMS.txt e BUILD_INFO.txt; verifica checksum prima di pubblicare. Nessuna modifica alla firma. Benchmark: `python3 tools/benchmark_android.py --runs 7 --json avvio.json --scenario "stesse condizioni"` e `--frames --json frame.json`. JSON locale, modello/OS/font/risoluzione e misure; nessuna telemetria. Non confondere avvio dopo force-stop con cache fredda del sistema. Confronti reali ancora da eseguire.
