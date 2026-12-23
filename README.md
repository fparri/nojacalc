# NoJaCalc

Software libero con licenza [GNU GPL versione 3](LICENSE): puoi usarlo, studiarlo, condividerlo e modificarlo.
Nessuna libreria esterna: solo i componenti di sistema di Android.

Una calcolatrice scientifica per Android, leggera e senza pubblicità, pensata per la matematica di scuola,
principalmente per le scuole superiori italiane, dal primo anno alla maturità (utilizzabile anche alle medie): frazioni e numeri periodici, fattori primi, equazioni, disequazioni e sistemi,
polinomi, piano cartesiano (segmento, retta, parabola, circonferenza, ellisse, iperbole), funzioni e grafici, limiti, derivate
e integrali, oltre alla statistica descrittiva e alle conversioni di unità.
Non chiede nessun permesso e non si collega a Internet: i tuoi calcoli restano sul telefono.

Funziona su **Android 8.0 o successivo**, su telefoni, tablet e Chromebook.

## Installazione

1. Apri la pagina **Releases** di questo repository e scarica il file `nojacalc-X.Y.Z.apk`
   dell'ultima versione.
2. Apri il file sul telefono. Se Android lo chiede, consenti l'installazione di app da questa fonte.
3. Per aggiornare, scarica la nuova versione e installala sopra quella vecchia: cronologia, variabili
   e dati vengono conservati.

## Cosa sa fare

- **Operazioni di base**, parentesi e percentuali, con il risultato che appare in anteprima mentre scrivi.
- **Funzioni scientifiche:** sin, cos, tan e le loro inverse, ln, log, eˣ, 10ˣ, √, x², xʸ, x!, 1/x, π ed e.
- **Menu MATH:** valore assoluto, radice n-esima, logaritmo in qualunque base, combinazioni e disposizioni,
  MCD e mcm, **scomposizione in fattori primi** (360 = 2³ × 3² × 5), **numeri periodici** (0,16̅…) e
  **divisione con resto** (17 ÷R 5 = 3 resto 2).
- **Frazioni esatte e precisione a 34 cifre**: le operazioni razionali conservano il valore esatto entro i limiti del motore, anche con Ans, STO e cronologia. Angoli notevoli, multipli di π, radicali compatibili e alcune radici/logaritmi conservano anche la forma esatta quando dimostrabile. Le funzioni scientifiche usano l’aritmetica decimale quando necessario. Derivate, integrali, limiti e studio di
  funzione sono calcoli numerici e lo dicono (vedi [Precisione](#precisione)).
- **Statistica descrittiva:** dati singoli o frequenze, media, mediana, moda, campo di variazione, varianza e deviazione standard della popolazione, tabelle e diagrammi.
- **Variabili** A, B, C, D, X e Y, per riusare i risultati nei problemi a più passaggi.
- **Notazione scientifica** con il tasto **×10ⁿ**: 6,02×10²³ si scrive `6,02` **×10ⁿ** `23`.
- **Risultati in forma esatta o in decimale:** frazioni, radici, multipli di π e potenze di e (√8 = `2√2`, sin 60° = `√3/2`),
  con le frazioni scritte su due livelli, e formato dei numeri a scelta: normale, decimali fissi, notazione
  scientifica o cifre significative.
- **Display su una riga:** le cifre si rimpiccioliscono man mano che l'espressione si allunga.
- **Cursore:** tocca l'espressione per correggerla in qualunque punto; il cursore lampeggia (resta fermo mentre
  scrivi e con le animazioni di Android disattivate). Gli operatori + − × ÷ hanno il colore dell'app.
- **Riprendi il calcolo:** tocca la riga grigia del calcolo precedente, o tieni premuto **=**, e l'espressione
  torna modificabile.
- **Equazioni scritte per intero** come sul libro (`3(x − 2) = x/2 + 1`), anche fratte, irrazionali ed
  esponenziali, senza portarle prima in forma normale.
- **Equazioni e sistemi:** equazioni di secondo grado e sistemi lineari a 2 e 3 incognite, con i
  determinanti del metodo di Cramer.
- **Scomposizione dei polinomi** fino al quarto grado: raccoglimento, Ruffini, prodotto di trinomi
  (`2x³ + 10x² + 6x − 18 = 2(x − 1)(x + 3)²`).
- **Disequazioni:** di primo e secondo grado, fratte, e sistemi fino a tre disequazioni, con le soluzioni
  scritte come a scuola.
- **Funzioni e grafici:** una o due funzioni insieme, tabella dei valori, grafico da esplorare con le dita,
  derivata in un punto, integrale definito, zeri e punti d'intersezione in un intervallo, **limiti** (da
  destra, da sinistra, a ±∞) e lo **studio di
  funzione** (dominio, simmetrie, segno, crescenza, massimi e minimi, concavità e flessi, asintoti).
- **Piano cartesiano:** segmento (lunghezza, punto medio, asse), retta (con un punto e una seconda retta:
  parallela e perpendicolare per un punto, distanza, posizione reciproca, intersezione), parabola (vertice,
  fuoco, asse, direttrice), circonferenza (centro e raggio, oppure l'equazione), ellisse e iperbole; per le
  coniche anche retta secante, tangente o esterna e le tangenti da un punto.
- **Cursori dei parametri:** nel grafico, se f o g usano A, B, C o D, un cursore per ciascuno li fa variare
  e il grafico si muove insieme.
- **Convertitore di unità** per lunghezza, area (con ettari, are e centiare), volume e capacità, massa,
  tempo, velocità, temperatura, angoli, densità, pressione, energia, potenza e prefissi SI.
- **Gradi e radianti**, con valori esatti per gli angoli notevoli (sin 180° = 0; tan 90° non è definita).
- **Tutto resta salvato:** il calcolo in corso, la cronologia degli ultimi 100 calcoli (divisa per giorno:
  Oggi, Ieri, 3 giorni fa…), le variabili, le tabelle.
- **Numeri scritti come nella tua lingua** (1.234,5 in italiano, 1,234.5 in inglese) ed esponenti
  in apice (3², 10⁻³).
- **Tre scelte di colori:** **corallo** e **azzurro**, chiari o scuri secondo il tema del telefono, e
  **Classica**, come una calcolatrice vera (corpo grafite, display LCD, AC arancione), sempre uguale.
  L'icona dell'app segue il colore scelto (con Classica è grigio grafite).
- **Guida sempre a portata:** l'icona **?** mostra una spiegazione breve della scheda attiva, con esempi. Per approfondire tocca **Guida della sezione**.
- **Caselle facili da correggere:** quando selezioni una casella, il primo numero che scrivi sostituisce quello
  che c'era (evidenziato); +, ×, ÷ e le potenze invece lo continuano.
- **Layout adattivo:** sugli schermi ampi la cronologia resta visibile a fianco; sui telefoni, se il display ha spazio sufficiente, si apre nel display mantenendo la tastiera. Altrimenti si apre un dialogo.
- **Italiano e inglese**. Da Android 13 puoi scegliere la lingua solo per questa app dalle impostazioni.
- **Accessibile con TalkBack:** ogni tasto ha una descrizione e i risultati vengono letti a parole
  ("3 quarti", "x al quadrato", "6,02 per 10 alla 23").

**Editor:** vicino al cursore vengono evidenziate le parentesi corrispondenti quando riconoscibili. Dopo il calcolo, un errore sintattico può indicare il punto problematico, se il parser lo identifica. Gli appunti riconoscono anche numeri in notazione scientifica isolati.

## Come si usa

| Per… | Fai così |
|---|---|
| Vedere le funzioni scientifiche | In verticale tocca la freccia accanto alla prima riga di funzioni. Gira il telefono per averle tutte insieme al tastierino. |
| Usare le funzioni inverse (sin⁻¹, cos⁻¹, tan⁻¹, eˣ, 10ˣ) | Tocca **INV**. |
| Passare da gradi a radianti | Tocca **DEG** (o **RAD**) in alto a sinistra. |
| Aprire e chiudere le parentesi | Il tasto **( )** capisce da solo se aprire o chiudere. Le parentesi lasciate aperte vengono chiuse al momento del calcolo. |
| Correggere l'espressione | Tocca il punto da correggere: compare il cursore. ⌫ cancella il carattere prima del cursore e i tasti scrivono lì. Se l'espressione è più lunga dello schermo, i **…** indicano la parte nascosta: toccali per spostarti. |
| Continuare dal risultato | Dopo **=** premi un operatore: il calcolo riparte dal risultato. Se digiti un numero, ne inizi uno nuovo. |
| Vedere il risultato in forma esatta | Tocca **Frazioni** in alto (compare il segno di spunta): 1 ÷ 3 = `1/3`, √8 = `2√2`, sin⁻¹(1) in radianti = `π/2`. Toccalo di nuovo per tornare ai decimali. |
| Scrivere un numero in notazione scientifica | Scrivi la mantissa, tocca **×10ⁿ** e poi l'esponente (il segno meno con **−**): `1,6` **×10ⁿ** `−19`. |
| Usare le altre funzioni (nCr, MCD, log in base b…) | Tocca **MATH** e scegli la funzione. Se ha più valori, separali con il tasto **;**: `nCr(10; 3)`. |
| Cambiare il formato dei numeri | Tocca **⋮ → Formato dei numeri** (vedi [Formato dei numeri](#formato-dei-numeri)). |
| Cambiare i colori | Tocca **⋮ → Colori**: corallo, azzurro o Classica. Cambia anche l'icona dell'app: su alcuni telefoni sparisce dalla Home e va riaggiunta dall'elenco delle app. |
| Correggere l'ultimo calcolo | Tocca la riga grigia sopra il risultato, oppure tieni premuto **=**: l'espressione torna modificabile. |
| Riusare un calcolo precedente | Tocca l'icona della cronologia in alto a destra. Tocca l'**espressione** per modificarla (per i calcoli trigonometrici recupera anche DEG/RAD, se noto), il **risultato** per inserirlo nel calcolo. Tieni premuto per **Copia**, **Condividi** o **Elimina**; trascina una voce verso sinistra per eliminarla. |
| Aprire equazioni, funzioni, statistica e unità | Tocca l'icona degli **strumenti** (i nove quadratini) in alto a destra. Per gli altri strumenti già dotati di scorciatoia, puoi anche tenere premuta l'icona dell'app sulla schermata Home. |
| Cambiare le impostazioni (variabili, formato, frazioni, colori) | Tocca **⋮** in alto a destra. |
| Tenere lo schermo acceso | **⋮ → Schermo sempre acceso** (spento all'inizio): utile durante una verifica o un compito lungo. |
| Copiare il risultato | Tieni premuto sul display → **Copia**. |
| Cancellare tutto | Tocca **AC**, oppure tieni premuto ⌫: il display si cancella da sinistra a destra, come una lavagnetta magnetica. |
| Leggere la guida | Tocca l'icona **?** in alto: si apre la spiegazione breve della scheda attiva, con esempi; puoi consultare anche la guida della sezione. |
| Sapere a cosa serve un'icona | Tienila premuta: compare il suo nome. |
| Usare un numero copiato | Copia un testo in un'altra app (un messaggio, un PDF, il registro) e apri NoJaCalc entro un minuto: in cima al display compaiono i numeri e i calcoli trovati, da toccare per inserirli. Date, orari e numeri di telefono si saltano. Più tardi: tieni premuto sul display → **Incolla** (o `Ctrl + V`). |

### Percentuali

Il tasto **%** funziona come sulle calcolatrici tascabili:

- `200 + 10%` = **220** (aggiunge il 10% di 200)
- `200 − 10%` = **180** (toglie il 10% di 200)
- `50 × 10%` = **5** (il 10% di 50)
- `10%` da solo = **0,1**

### Funzioni del menu MATH

Tocca **MATH** (nel pannello delle funzioni scientifiche) e scegli una funzione: viene scritta nel calcolo.
Quando servono più valori, separali con il tasto **;**.

| Funzione | Esempio | Risultato |
|---|---|---|
| Valore assoluto | `abs(3 − 10)` | 7 |
| Radice n-esima | `ⁿ√(3; 8)`, `ⁿ√(3; −27)` | 2, −3 |
| Logaritmo in base b | `log(2; 8)` | 3 |
| Combinazioni semplici | `nCr(10; 3)` | 120 |
| Disposizioni semplici | `nPr(10; 3)` | 720 |
| Massimo comune divisore | `MCD(12; 18; 27)` | 3 |
| Minimo comune multiplo | `mcm(4; 6; 10)` | 60 |
| Divisione con resto | `17 ÷R 5`, `40 ÷R 6` | 3 resto 2, 6 resto 4 |

La **divisione con resto** vuole numeri interi, il dividendo maggiore o uguale a 0 e il divisore maggiore di 0;
può comparire una volta sola nel calcolo (a sinistra e a destra puoi scrivere espressioni: `(2 + 7) ÷R 2`).
Dopo, Ans è il quoziente.

In cima al menu ci sono anche due voci che non sono funzioni:

- **Fattori primi** (`2³ × 3² × 5`): scompone il risultato in fattori primi, come il tasto FACT delle Casio.
  Se il calcolo non è ancora fatto, prima lo calcola. Funziona con gli interi da 2 a 10¹⁵; sotto compare il
  numero scomposto, oppure "numero primo". Un tasto qualsiasi torna al numero.
- **Periodo** (`0,16̅`): le cifre che scrivi dopo sono il periodo. Per 0,16̅ scrivi `0,1`, **Periodo**, `6`.
  Il numero vale esattamente la sua frazione generatrice: con **Frazioni** attivo vedi `1/6`, e 3 × 0,3̅ fa 1.

### Numeri periodici

In decimale (chip **Frazioni** spento) i risultati periodici si scrivono con il periodo segnato: 1 ÷ 3 = `0,3̅`,
1 ÷ 6 = `0,16̅`, 2 ÷ 7 = `0,2̅8̅5̅7̅1̅4̅`. Succede quando il valore è una frazione e tutte le cifre (parte intera,
antiperiodo e periodo) stanno in 15; altrimenti il numero resta decimale (1 ÷ 17 ha un periodo di 16 cifre).

### Forma esatta

Con **Frazioni** attivo i risultati compaiono, quando è possibile, in forma esatta: frazioni (`11/12`),
radici (`2√2`, `√6/3`), un intero più una radice (`1/(√3 − 1)` = `(1 + √3)/2`, tan 15° = `2 − √3`, scritti
su due livelli), multipli di π (`3π/4`) e potenze di e (`1/e`, `2/e²`, utili nello studio di funzione).
Le frazioni ottenute con calcoli razionali sono ridotte esattamente entro i limiti del motore. Con il chip Frazioni attivo, una radice diretta come √8 mostra 2√2 con uguaglianza quando la forma è verificata dal quadrato. Le altre forme riconosciute dal valore a 34 cifre possono essere approssimate. Il display distingue = e ≈, anche quando il decimale mostrato è arrotondato (per esempio 1 ÷ 17). Nei calcoli già salvati dalle versioni precedenti la provenienza esatta può essere sconosciuta.
Restano decimali le somme di radici diverse (√2 + √3, sin 15° = (√6 − √2)/4) e, nella tabella delle funzioni,
le forme con un intero più una radice (troppo larghe per le colonne).

Sullo schermo le frazioni si scrivono come sul quaderno, con il numeratore sopra la linea di frazione e il
denominatore sotto (anche `√3/2`, `3π/4` e le parti immaginarie). Quando le copi diventano testo su una riga:
`3/4`.

### Scrivere le frazioni

Anche mentre scrivi le frazioni stanno su due livelli. Ci sono due modi, da scegliere in
**⋮ → Scrittura delle frazioni**:

| Modo | Come si scrive ¾ + 1 |
|---|---|
| **Tasto ▫/▫** (predefinito) | **▫/▫**, `3`, **▶**, `4`, **▶**, `+ 1`. Il tasto ÷ resta la divisione su una riga; % si sposta nel pannello scientifico e x! nel menu MATH. |
| **Tasto ÷, come sulle Casio** | `3` **÷** `4` `+ 1`. Il ÷ prende come numeratore quello che hai appena scritto (un numero, una parentesi, una potenza…) e porta il cursore nel denominatore. Si scrive come su una riga: un operatore dopo il denominatore esce dalla frazione (2 ÷ 3 ÷ 4 = (2/3)/4, 2 ÷ 3 + 1 = 2/3 + 1), una potenza resta dentro (2 ÷ 3² = 2/9). |

- Quando c'è una frazione, accanto all'anteprima compaiono le frecce **◀ ▶** per spostarsi: da numeratore
  a denominatore e fuori dalla frazione. Una parte ancora vuota si vede come un riquadro.
- Le frazioni si possono mettere una dentro l'altra e contenere qualunque espressione.
- **⌫** subito dopo una frazione entra nel denominatore; all'inizio del denominatore torna al numeratore;
  una frazione vuota sparisce.
- Nella cronologia e quando copi, le frazioni si scrivono su una riga: `3/4`, `(1+2)/5`.

### Radice quadrata

**√** si applica al numero o alla parentesi che la segue: `√9 + 16` fa 3 + 16 = 19. Per la radice di
un'espressione usa le parentesi: `√(9 + 16)` = 5.

## Variabili

Il tasto **VAR** si trova nell'ultima riga delle funzioni scientifiche.

- **VAR** mostra le variabili A, B, C, D, X e Y con i loro valori. Tocca una variabile per inserirla
  nel calcolo (per esempio `2 × A`); tocca **STO** accanto a una variabile per salvarci il risultato.
  Se c'è un calcolo non ancora fatto, STO lo calcola prima.
- Le variabili non ancora usate valgono 0, e restano salvate anche chiudendo l'app.
- Equazioni e funzioni possono salvare i loro risultati nelle stesse variabili.

Non c'è la variabile E: sulla tastiera fisica la E maiuscola scrive ×10ⁿ.

Per trovare la X che rende zero un'espressione usa **Funzioni e grafici**: scrivi l'espressione come
f(x) e leggi gli zeri nella vista **Analisi**, che li mostra anche sul grafico.

## Formato dei numeri

Tocca **⋮ → Formato dei numeri** per scegliere come vengono mostrati i risultati:

| Formato | Esempio con 1234,5678 | Quando serve |
|---|---|---|
| Normale (**NORM**) | 1.234,5678 | Uso di tutti i giorni: fino a 15 cifre. |
| Decimali fissi (**FIX**) | FIX 2: 1.234,57 | Soldi, misure: sempre lo stesso numero di decimali. |
| Notazione scientifica (**SCI**) | SCI 3: 1,23×10³ | Numeri molto grandi o molto piccoli, con le cifre che ti servono. |
| Cifre significative (**SIG**) | SIG 3: 1.230 | Fisica e chimica: 9,8066 diventa 9,81 e 0,0012345 diventa 0,00123. |

Il formato cambia solo come vedi il risultato: i calcoli continuano a usare tutte le cifre.
Vale anche per l'anteprima, la cronologia e le altre schermate.

### Precisione

Frazioni, decimali finiti e periodici rimangono razionali esatti tramite numeratori e denominatori interi fino a 4096 bit ciascuno, nelle operazioni supportate. Se necessario si usa il calcolo decimale a 34 cifre significative; a schermo ne vedi normalmente al massimo 15. Il simbolo ≈ indica un valore mostrato arrotondato o una forma riconosciuta numericamente. Per esempio 1 ÷ 3 × 3 − 1 dà esattamente 0, anche dopo aver usato Ans. L’anteprima può essere omessa per espressioni costose: premi = per calcolarle in background. Per annullare, tocca Annulla o premi nuovamente =. Oltre questo limite, o per numeri molto piccoli, si passa alla notazione
scientifica (per esempio `1,5×10²⁰`). La calcolatrice gestisce numeri fino a 10⁹⁹⁹⁹. Copiando un
risultato in notazione scientifica si ottiene la forma con la E (`1,5E20`), che le altre app capiscono.

Non tutto però è un calcolo diretto: alcune parti usano metodi numerici, con una precisione diversa.

| Dove | Come | Precisione |
|---|---|---|
| Calcolatrice | razionali esatti entro limiti, in alternativa calcolo decimale | esatta o 34 cifre |
| Equazioni di 2° grado, sistemi, disequazioni, piano cartesiano | calcolo diretto | 34 cifre |
| Scomposizione dei polinomi, fattori primi, numeri periodici | calcolo esatto con numeri interi | esatta |
| Equazioni scritte per intero | ricerca degli zeri tra −10⁶ e 10⁶, poi raffinamento | 34 cifre per ogni soluzione trovata; fuori da quell'intervallo non si cerca |
| Zeri e intersezioni | ricerca su 1000 punti, poi raffinamento | 34 cifre per ogni zero trovato; in rari casi due zeri vicinissimi tra loro possono sfuggire |
| Derivata in un punto | differenze con estrapolazione | circa 20 cifre |
| Integrale definito | quadratura adattiva | circa 20 cifre; **≈** se non converge |
| Limiti | valori sempre più vicini, con estrapolazione | sempre **≈**; "da verificare" o "non determinabile" se converge troppo lentamente |
| Studio di funzione | campionamento su 800 punti, poi raffinamento | vedi i segni ≈ e "da verificare" nello [studio](#studio-di-funzione) |
| Grafici | 15 cifre (double), un punto per pixel | quanto basta per lo schermo |

### Messaggi di errore

| Messaggio | Significato |
|---|---|
| Impossibile dividere per zero | Hai diviso per zero, per esempio `5 ÷ 0`. |
| Risultato non definito | L'operazione non ha un risultato reale, per esempio `√−4`, `ln 0` o `tan 90°`. |
| Numero troppo grande | Il risultato supera 10⁹⁹⁹⁹, per esempio `5000!`. |
| Espressione non valida | Manca qualcosa, per esempio un numero dopo un operatore. |
| Espressione troppo complessa | Troppe parentesi o frazioni una dentro l'altra (più di 150 livelli, o 6 frazioni). |
| ÷R vuole numeri interi | Nella divisione con resto un numero non è intero, il dividendo è negativo o il divisore non è positivo. |
| Servono coefficienti razionali | Nella scomposizione un coefficiente non è un intero o una frazione, per esempio `√2`. |

## Equazioni e sistemi

Tocca l'icona degli **strumenti** in alto → **Equazioni e sistemi**, oppure tieni premuta l'icona dell'app
e scegli **Equazioni**.

1. Scegli il tipo di problema: **Equaz.** per un'equazione scritta per intero, equazione di **2° grado**,
   sistema **2×2** o **3×3**, **Diseq.** e **Fratta** per le disequazioni, **Scomp.** per scomporre un
   polinomio. I tipi sono su due righe, tutti visibili.
   In alto vedi la forma dell'equazione (per esempio `ax + by = c`) e le lettere sopra la tabella
   ti dicono dove va ogni coefficiente.
2. Scrivi i coefficienti. Tocca una casella per selezionarla, oppure passa alla precedente o alla
   successiva con **◀** e **▶**. Il valore della casella selezionata è evidenziato: il primo numero che scrivi
   lo sostituisce, mentre +, ×, ÷ e le potenze lo continuano. Una casella vuota vale 0. Puoi scrivere anche frazioni ed espressioni,
   come `1 ÷ 3`, `−√2` o `2π`.
3. Premi **=** per risolvere.

| Problema | Cosa ottieni |
|---|---|
| Sistema 2×2 o 3×3 | I valori di x, y (e z), oppure "Nessuna soluzione" o "Infinite soluzioni"; sotto, i determinanti D, Dx, Dy (e Dz) del metodo di Cramer. |
| 2° grado, due soluzioni reali | x₁ e x₂, dalla più grande alla più piccola. Con **Frazioni** attivo, le soluzioni irrazionali in forma esatta, x = (1 ± √5)/2, con i valori approssimati sotto. |
| 2° grado, Δ = 0 | La soluzione doppia. |
| 2° grado, Δ < 0 | Le due soluzioni complesse, nella forma `a + bi` e `a − bi` (in forma esatta: `(−1 + i√3)/2`). |
| a = 0 | L'equazione di grado inferiore che resta. |

Per le equazioni di secondo grado viene mostrato anche il vertice della parabola, cioè il punto di
minimo (se a > 0) o di massimo (se a < 0). Per il terzo e il quarto grado usa **Scomp.** (Ruffini) oppure
**Equaz.**

### Equazioni scritte per intero

Con **Equaz.** scrivi i due membri come sul libro, con il tasto **x**: a sinistra il primo membro, a destra il
secondo (vuoto vale 0). Premi **=**. Non serve portare l'equazione in forma normale.

| Equazione | Soluzioni |
|---|---|
| 3(x − 2) = x/2 − 1 | x = 2 |
| x² + x = 6 | x₁ = −3, x₂ = 2 |
| x/(x − 1) = 1/(x − 1) | nessuna soluzione reale (x = 1 non è accettabile) |
| √(x + 3) = x − 3 | x = 6 |
| 2ˣ = 8 | x = 3 |
| 2(x + 1) = 2x + 2 | identità: vera per ogni x |

- Per i polinomi riconosciuti di grado al massimo 2 si usa il metodo diretto; altrimenti le soluzioni si cercano **numericamente** tra −1 000 000 e 1 000 000 e si raffinano a 34 cifre; quelle "belle"
  escono in forma esatta (`x = √2`, `x = 3/4`). È un modo per **controllare** il risultato, non i passaggi.
- La ricerca può non trovare tutte le soluzioni; «nessuna soluzione reale trovata» non dimostra che non esistano. Le identità polinomiali supportate sono controllate sui coefficienti; negli altri casi i campioni concordi indicano solo una possibile identità. Le soluzioni fuori dal dominio devono essere escluse.
- Al massimo 20 soluzioni: con le equazioni goniometriche (sin x = 1/2) si vedono le più vicine a 0. Gli angoli
  sono in gradi.
- Per seno, coseno, logaritmi e le altre funzioni usa **MATH**.

## Piano cartesiano

Tocca l'icona degli **strumenti** in alto → **Piano cartesiano**, oppure tieni premuta l'icona dell'app e scegli
**Piano**. C'è una scheda per figura; le caselle funzionano come nelle equazioni e **=** calcola.

| Scheda | Cosa scrivi | Cosa ottieni |
|---|---|---|
| **Segmento** | A e B | lunghezza AB, punto medio M, retta AB (esplicita e implicita), asse del segmento |
| **Retta** | r: ax + by + c = 0; facoltativi il punto P e la retta s | pendenza e intersezioni con gli assi; con P: parallela e perpendicolare per P, distanza d(P, r), piede H e simmetrico P′; con s: r ∥ s (con la distanza), r ⊥ s, r ≡ s e l'intersezione |
| **Parabola** | y = ax² + bx + c | vertice V, fuoco F, asse, direttrice, intersezioni con gli assi, concavità |
| **Circonf.** | x² + y² + ax + by + c = 0, oppure centro e raggio | centro C e raggio r, oppure l'equazione |
| **Ellisse** | a² e b² di x²/a² + y²/b² = 1 | semiassi, vertici, fuochi, eccentricità |
| **Iperbole** | a², b² e ±1 di x²/a² − y²/b² = ±1 | semiassi, vertici, fuochi, asintoti, eccentricità |

Nelle quattro coniche ci sono due righe facoltative: la **retta r** (ax + by + c = 0), per sapere se è
secante, tangente o esterna e i punti in comune, e il **punto P**, per la tangente in P se P sta sulla curva
oppure le tangenti da P (t₁, t₂) con i punti di tangenza (T₁, T₂). La parabola o la circonferenza per tre punti
si trovano con il sistema 3×3 delle Equazioni (la guida "?" mostra come scriverlo).

Esempi:

| Dati | Risultati |
|---|---|
| Segmento A(1; 3), B(3; 7) | AB = 2√5, M = (2; 5), y = 2x + 1, asse: y = −½x + 6 |
| Retta x − 2y + 3 = 0, P(1; 0) | parallela y = ½x − ½, perpendicolare y = −2x + 2, d(P, r) = 4√5/5, H = (1/5; 8/5), P′ = (−3/5; 16/5) |
| Parabola y = x² − 4x + 3 | V = (2; −1), F = (2; −3/4), asse x = 2, direttrice y = −5/4, ∩ asse x: (1; 0) e (3; 0) |
| Circonferenza x² + y² − 4x + 6y − 3 = 0 | C = (2; −3), r = 4 |
| Parabola y = x² e P(0; −1) | t₁: y = −2x − 1, T₁ = (−1; 1); t₂: y = 2x − 1, T₂ = (1; 1) |
| Ellisse x²/25 + y²/9 = 1 | a = 5, b = 3, vertici (±5; 0) (0; ±3), fuochi (±4; 0), e = 4/5 |
| Iperbole x²/9 − y²/16 = 1 | vertici (±3; 0), fuochi (±5; 0), asintoti y = ±4/3 x, e = 5/3 |

Una retta s si scrive come r: per y = 2x − 1 i coefficienti sono a = 2, b = −1, c = −1. Le righe di P e s
restano in grigio finché sono vuote e non contano. Tocca i risultati per salvarne uno in una variabile.

### Disequazioni

Con **Diseq.** risolvi disequazioni del tipo ax² + bx + c > 0 (con a = 0 sono di primo grado).

- Tocca il **segno** a destra della riga per cambiarlo: >, ≥, <, ≤.
- La **seconda e la terza riga sono facoltative** (finché sono vuote restano in disparte): se le compili,
  ottieni le soluzioni comuni a tutte le disequazioni scritte (sistema di due o tre).
- Le soluzioni compaiono come a scuola, per esempio `x < −1 ∨ x > 3`, `−√2 < x < √2` o `x ≠ 2`,
  e sotto come intervalli: `]−∞; −1[ ∪ ]3; +∞[`. Con **Frazioni** attivo anche gli estremi irrazionali sono
  esatti: x² − x − 1 > 0 dà `x < (1 − √5)/2 ∨ x > (1 + √5)/2`.

| Disequazione | Soluzioni |
|---|---|
| x² − 2x − 3 > 0 | x < −1 ∨ x > 3 |
| x² − 4x + 4 > 0 | x ≠ 2 |
| x² + 1 > 0 | ∀x ∈ ℝ |
| x² + 1 < 0 | Nessuna soluzione |
| sistema: x² − 2x − 3 ≥ 0 e x − 5 ≤ 0 | x ≤ −1 ∨ 3 ≤ x ≤ 5 |
| sistema: x > 0, x − 5 < 0, x² − 4 ≥ 0 | 2 ≤ x < 5 |

### Disequazioni fratte

Con **Fratta** risolvi N(x) / D(x) > 0 (o ≥, <, ≤), con numeratore e denominatore di primo o secondo grado.
Nella riga **N(x)** scrivi i coefficienti del numeratore, in **D(x)** quelli del denominatore (sotto x², x e 1).

- Il segno della frazione è il prodotto dei segni di numeratore e denominatore.
- Gli zeri del denominatore non sono mai soluzioni, anche con ≥ o ≤: sopra le soluzioni compare la
  **condizione di esistenza** (per esempio `x ≠ −2`).

| Disequazione | Soluzioni |
|---|---|
| (x − 1)/(x + 2) ≥ 0 | x < −2 ∨ x ≥ 1 |
| (x + 3)/(x² − 4) < 0 | x < −3 ∨ −2 < x < 2 |
| (x² − 1)/(x − 1) > 0 | −1 < x < 1 ∨ x > 1 |
| 1/(x² + 1) > 0 | ∀x ∈ ℝ |

### Scomposizione dei polinomi

Con **Scomp.** scomponi in fattori un polinomio ax⁴ + bx³ + cx² + dx + e: lascia vuote le caselle dei gradi
che non servono (per x² − 1 scrivi solo c = 1 ed e = −1). I coefficienti possono essere anche frazioni.

L'app fa quello che faresti a mano, nell'ordine: **raccoglimento totale** (anche dei denominatori),
**raccoglimento di x**, **regola di Ruffini** con le radici razionali p/q e, per il quarto grado senza radici
razionali, prodotto di **due trinomi** a coefficienti interi. Sopra vedi il polinomio scritto per esteso,
sotto la scomposizione; i fattori ripetuti hanno l'esponente.

| Polinomio | Scomposizione |
|---|---|
| x² − 1 | (x + 1)(x − 1) |
| 2x³ + 10x² + 6x − 18 | 2(x + 3)²(x − 1) |
| 6x² + x − 2 | (3x + 2)(2x − 1) |
| x⁴ − 4x³ + 6x² − 4x + 1 | (x − 1)⁴ |
| x⁴ + x² + 1 | (x² − x + 1)(x² + x + 1) |
| x³ + x | x(x² + 1) |
| ½x − ½ | 1/2(x − 1) |
| x² + x + 1 | non si scompone in ℚ |

Sotto la scomposizione trovi le **radici razionali** (toccale per salvarne una in una variabile) e cosa
succede in ℝ ai fattori rimasti: con Δ < 0 non si scompongono neanche lì, altrimenti, con **Frazioni** attivo,
compare la scomposizione con le radici (In ℝ: x² − 2 = (x − √2)(x + √2)).

**Forma esatta o decimali:** il chip **Frazioni** in alto a destra passa dai risultati in forma esatta
(`x = −3/4`, `x = √2`, `x = −1/2 + (√3/2)i`) a quelli decimali (`x = −0,75`) e viceversa.

Altre cose utili:

- **Tocca i risultati** per salvarne uno in una variabile (A, B, X…) e usarlo poi nella calcolatrice.
- **AC** cancella la casella selezionata; tenendolo premuto cancelli tutta la tabella.
- I coefficienti restano salvati anche se chiudi la schermata o l'app.
- Tieni premuto sui risultati per copiarli.

## Funzioni e grafici

Tocca l'icona degli **strumenti** in alto → **Funzioni e grafici**, oppure tieni premuta l'icona dell'app e
scegli **Funzioni**.

In alto scrivi la funzione `f(x) =` usando il tasto **x**. Se vuoi confrontarla con un'altra, scrivila
nella casella `g(x) =` (è facoltativa). Sotto scegli una delle quattro viste:

| Vista | Cosa ottieni |
|---|---|
| **Tabella** | I valori di f(x) (e di g(x)) a partire da x = **da**, con il **passo** scelto (per esempio da −5 con passo 0,5). Dove la funzione non è definita compare "non def.". Tocca una riga per selezionare quel punto nel Grafico. |
| **Grafico** | Il grafico di f, e quello di g tratteggiato, con i punti d'incontro cerchiati. **Tocca o trascina vicino a una curva** per seguire il punto e leggerne le coordinate; trascina lo spazio libero per spostare il piano, avvicina due dita per ingrandire. Il **doppio tocco** o **Ripristina vista** riportano alla finestra iniziale. Le azioni accessibili e le frecce della tastiera spostano il punto. |
| **Analisi** | Imposta il punto x₀ e l’intervallo a, b, scegli il verso del limite, poi premi **Calcola**: ottieni f(x₀), la derivata f′(x₀), l'integrale da a a b, il limite, gli zeri di f tra a e b e, se c'è g, i punti d'intersezione dei due grafici tra a e b. |
| **Studio** | Scegli l’intervallo di studio e premi **Calcola** per dominio, segno, crescenza, concavità, estremi e asintoti. |

- **Cursori dei parametri:** nel **Grafico**, se f o g contengono A, B, C o D (si scrivono da **MATH**, in cima al
  menu; per esempio f = Ax² + B),
  sotto compare un cursore per ognuno, da −10 a 10 a passi di 0,1. Trascinalo e il grafico cambia subito;
  tocca il valore per scriverne uno preciso (anche fuori da −10…10). Il valore resta salvato nella variabile;
  analisi e studio si ricalcolano quando lasci il cursore. Con TalkBack si regola scorrendo su e giù.
- **Tastiera** in alto nasconde o mostra i tasti per lasciare spazio a grafici e risultati. Tocca una casella per riaprire i tasti; in Analisi e Studio Calcola rimane disponibile anche con la tastiera nascosta. Le impostazioni possono disporsi su una seconda riga in finestre strette.
- **RAD/DEG** in alto sceglie radianti o gradi; per i grafici delle funzioni goniometriche si usano di solito i radianti.
- **Frazioni** in alto mostra i risultati in forma esatta: ∫₀¹ (x² + x + 3) dx = `23/6`, zeri come `√2`.
- Con g puoi risolvere graficamente equazioni e disequazioni: per x² = x + 2 scrivi f = x², g = x + 2
  e leggi le intersezioni (−1; 1) e (2; 4).
- **◀** e **▶** passano da una casella all'altra; **AC** cancella la casella, tenendolo premuto ricominci da capo.
- L’integrale viene mostrato solo quando il criterio numerico di convergenza è soddisfatto; in caso contrario compare «Convergenza non accertata». La convergenza numerica non è una dimostrazione matematica.
- La derivata dei polinomi riconosciuti è calcolata dai coefficienti, negli altri casi numericamente: dove la funzione ha uno spigolo (come |x| in 0) compare "non derivabile".
- Gli integrali funzionano anche con estremi difficili, come ∫₀¹ 1/√x dx = 2. Se il criterio di convergenza non è soddisfatto
  (come ∫₀¹ 1/x dx), viene mostrato un avviso senza valore numerico utilizzabile.
- Gli zeri mostrati sono al massimo 20: se ce ne sono di più (come per sin x su un intervallo lungo) compare
  un avviso; restringi l'intervallo per vederli tutti.
- Tocca i risultati dell'analisi per salvarne uno in una variabile.
- Se cambi la funzione mentre un calcolo lungo è in corso, il calcolo vecchio si interrompe subito.

### Limiti

Nella vista **Analisi**, imposta x₀ nella sezione Punto (valore, derivata e limite). Tocca **Limite** per aprire il menu e scegli `x → x₀` (bilaterale), `x → x₀⁻` (da sinistra), `x → x₀⁺` (da destra), `x → +∞` o `x → −∞`. Premi **Calcola**: tutte le operazioni dell’Analisi vengono eseguite insieme. Per integrale, zeri e intersezioni usa l’intervallo a, b. Scorri il foglio per consultare i risultati.

| Esempio | Risultato |
|---|---|
| sin(x)/x per x → 0 | ≈ 1 |
| (sin x − x)/x³ per x → 0 | ≈ −1/6 |
| 1/x per x → 0 | da sinistra −∞, da destra +∞: il limite non esiste |
| ln x per x → 0⁺ | −∞ (da verificare: cresce lentamente) |
| sin(1/x) per x → 0 | non esiste, la funzione oscilla |
| 1 − 1/ln x per x → +∞ | non determinabile: converge troppo lentamente |

Il limite è calcolato numericamente (valori di f sempre più vicini a x₀, a 34 cifre, con estrapolazione):
per questo c'è sempre **≈**, e **da verificare** quando la convergenza è lenta. Quando è così lenta che
i valori calcolati non bastano per decidere, l'app scrive **non determinabile** invece di tirare a indovinare.
Serve per controllare un limite fatto a mano, non al posto del procedimento.

### Studio di funzione

Nella vista **Studio** scegli l'intervallo (da −10 a 10 se non lo cambi) e premi **Calcola**. In qualche secondo
ottieni, nell'ordine del quaderno: dominio, simmetrie (pari o dispari), intersezioni con gli assi, segno,
dove la funzione cresce e decresce con massimi e minimi, concavità e flessi, asintoti. Nel **Grafico** i
punti trovati vengono segnati: massimi e minimi pieni, flessi vuoti, asintoti tratteggiati.

Lo studio è numerico, quindi ogni parte dice quanto è affidabile:

| Segno | Significa | Parti |
|---|---|---|
| nessuno | controllo strutturale limitato | dominio dei polinomi riconosciuti |
| **≈** | ricerca numerica, non garantita né completa | altri domini, simmetrie, intersezioni, segno, crescenza, estremi, concavità, flessi, asintoti verticali |
| **da verificare** (in rosso) | stimato con valori di x molto grandi: confermalo con i limiti | asintoti orizzontali e obliqui |

- Lo studio guarda solo l'intervallo scelto: −∞ e +∞ nei risultati indicano i suoi estremi.
- I valori "belli" escono in forma esatta, come nel resto dell'app (`x = √3`, `(1; −2)`).
- Le simmetrie si possono decidere solo con un intervallo simmetrico rispetto a 0.

## Convertitore di unità

Tocca l'icona degli **strumenti** in alto → **Unità**, oppure tieni premuta l'icona dell'app e scegli **Unità**.

1. In alto scegli la grandezza: lunghezza, area, volume e capacità, massa, tempo, velocità, temperatura,
   angoli, densità, pressione, energia, potenza o prefissi SI.
2. Scrivi il valore con il tastierino: anche un'espressione, come `3/4`, `2 + 0,5` o `1,5 ×10ⁿ 6`.
   **=** sostituisce l'espressione con il suo valore.
3. La tabella mostra subito il valore in **tutte le unità**. Tocca un'unità per farla diventare quella di
   partenza (evidenziata).

- Ci sono tutti i multipli e sottomultipli che si usano a scuola, anche al quadrato e al cubo (km² … mm²,
  km³ … mm³), le misure agrarie (ha, a, ca) e la capacità insieme al volume: 1 dm³ = 1 L, 1 cm³ = 1 mL.
- La massa va dalla tonnellata e dal quintale al milligrammo; il tempo dalle settimane ai millisecondi, e
  sotto compare anche come sull'orologio (`= 1 h 2 min 5 s`). Gli angoli in gradi decimali si leggono anche
  in gradi, primi e secondi (`= 12° 30′ 15″`).
- Le unità anglosassoni (miglio, iarda, piede, pollice, libbra, oncia, °F) sono in fondo alla tabella.
- I fattori di conversione sono esatti; i numeri molto grandi o molto piccoli si scrivono con ×10ⁿ.
- Una temperatura sotto lo zero assoluto (−273,15 °C) non esiste: al posto dei numeri compare un avviso.

## Statistica descrittiva

Apri **Strumenti → Statistica**. Inserisci un valore per riga, con frequenza 1 per ogni dato singolo oppure la frequenza assoluta (intera, non negativa). Premi **Calcola**. Le tre schede Risultati, Frequenze e Grafico permettono di alternare le viste; **Copia** esporta il riepilogo testuale negli appunti solo su richiesta. Esempio: 5 (1), 6 (2), 7 (1) → n=4, somma=24, media=6, mediana=6, moda=6, varianza=0,5 e deviazione standard≈0,70710678. La media ponderata per frequenze è quella dei dati ripetuti.

La varianza usa il divisore n (popolazione), non n−1. I duplicati vengono aggregati; se più valori distinti hanno tutti la stessa frequenza non è indicata una moda prevalente. Nella tabella: xᵢ = valore, nᵢ = frequenza assoluta, fᵢ = nᵢ/n, % = 100·nᵢ/n, Nᵢ = somma progressiva delle frequenze in ordine dei valori. La riga finale riporta i totali; scorri orizzontalmente se necessario. Diagramma a barre delle frequenze assolute e circolare delle percentuali (fino a 12 valori distinti). Limiti: 200 righe, frequenza max 10⁹ per riga, valori letterali con punto o virgola o E scientifica; nessuna formula nei campi Statistica. Dati locali, niente distribuzioni o regressioni. I calcoli sono arrotondati a 34 cifre e visualizzati secondo il formato scelto.


## Tastiera fisica

Con una tastiera collegata (Bluetooth, tablet, Chromebook) puoi scrivere direttamente nella calcolatrice:

| Tasto | Funzione |
|---|---|
| `0`–`9`, `.` o `,` | cifre e virgola |
| `;` | separatore tra i valori delle funzioni (`nCr(10;3)`) |
| `+` `-` `*` `/` `^` | operazioni (anche `x` per ×, `:` per ÷) |
| `%` `!` `(` `)` | percentuale, fattoriale, parentesi |
| `Invio` o `=` | risultato |
| `Backspace` | cancella il carattere prima del cursore |
| `Esc` o `Canc` | cancella tutto |
| `←` `→`, `Home` `Fine` | spostano il cursore |
| `A` `B` `C` `D` `X` `Y` (maiuscole) | variabili |
| `s` `c` `t` | sin, cos, tan (con INV attivo: le inverse) |
| `l` `g` | ln, log (con INV attivo: eˣ, 10ˣ) |
| `r` `p` `e` | √, π, e |
| `Ctrl + C` | copia il risultato |
| `Ctrl + V` | incolla un numero copiato |

Nelle schermate di equazioni e funzioni: **Tab** passa alla casella successiva (**Maiusc + Tab**
alla precedente) e **Invio** calcola. Nella schermata delle funzioni e nelle equazioni scritte per intero `x` scrive la variabile X
(per moltiplicare usa `*`).

## Privacy

Le stesse informazioni sono in **⋮ → Informazioni**. L'app non richiede permessi, non usa Internet e non raccoglie dati. Calcoli, variabili e dati sono
salvati solo sul telefono: l'app è esclusa dal backup di Android e dal trasferimento a un telefono nuovo,
quindi nessun dato esce dal telefono, nemmeno verso il tuo account Google.

## Licenza

Copyright © 2026 Fabio Parri. Questo programma è software libero: puoi ridistribuirlo e/o modificarlo
secondo i termini della GNU General Public License, versione 3, pubblicata dalla Free Software Foundation.
È distribuito nella speranza che sia utile, ma SENZA ALCUNA GARANZIA. Il testo completo è nel file [LICENSE](LICENSE).
