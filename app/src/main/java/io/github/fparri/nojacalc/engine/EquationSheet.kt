package io.github.fparri.nojacalc.engine

import java.math.BigDecimal

/** Le due schermate che usano le caselle dei coefficienti: Equazioni e sistemi, Piano cartesiano. */
enum class ModeGroup { ALGEBRA, GEOMETRY }

/**
 * Tipi di problema, nell'ordine in cui compaiono: numero di righe e di caselle per riga ([rowSizes] se le righe
 * non sono tutte uguali, come nella retta: r con a, b, c; P con x, y; s con a, b, c).
 */
enum class EquationMode(
    val equations: Int,
    val coefficients: Int,
    val group: ModeGroup = ModeGroup.ALGEBRA,
    sizes: List<Int>? = null,
) {
    /** Equazione scritta per intero: primo membro = secondo membro, in x. */
    EQUATION(1, 2),

    /** ax² + bx + c = 0. */
    QUADRATIC(1, 3),

    /** ax + by = c, due equazioni. */
    SYSTEM_2(2, 3),

    /** ax + by + cz = d, tre equazioni. */
    SYSTEM_3(3, 4),

    /** ax² + bx + c ⋚ 0; la seconda e la terza riga, se compilate, formano un sistema. */
    INEQUALITY(3, 3),

    /** Disequazione fratta (ax² + bx + c) / (dx² + ex + f) ⋚ 0: prima riga numeratore, seconda denominatore. */
    RATIONAL(2, 3),

    /** Scomposizione di ax⁴ + bx³ + cx² + dx + e (i gradi più alti si lasciano vuoti). */
    FACTOR(1, 5),

    /** Segmento AB: righe A e B, colonne x e y. */
    SEGMENT(2, 2, ModeGroup.GEOMETRY),

    /** Retta r: ax + by + c = 0; facoltativi un punto P(x; y) e una seconda retta s. */
    STRAIGHT_LINE(3, 3, ModeGroup.GEOMETRY, listOf(3, 2, 3)),

    /** Parabola y = ax² + bx + c; facoltative una retta r e un punto P (come tutte le coniche). */
    PARABOLA(3, 3, ModeGroup.GEOMETRY, listOf(3, 3, 2)),

    /** Circonferenza: x² + y² + ax + by + c = 0, oppure centro (xC; yC) e raggio; poi r e P. */
    CIRCLE(4, 3, ModeGroup.GEOMETRY, listOf(3, 3, 3, 2)),

    /** Ellisse x²/a² + y²/b² = 1 (si scrivono a² e b²); poi r e P. */
    ELLIPSE(3, 3, ModeGroup.GEOMETRY, listOf(2, 3, 2)),

    /** Iperbole x²/a² − y²/b² = ±1 (a², b² e il secondo membro, 1 se vuoto); poi r e P. */
    HYPERBOLA(3, 3, ModeGroup.GEOMETRY, listOf(3, 3, 2)),
    ;

    val rowSizes: List<Int> = sizes ?: List(equations) { coefficients }

    val cellCount: Int get() = rowSizes.sum()

    /** Indice della prima casella della riga [row]. */
    fun rowStart(row: Int): Int = rowSizes.take(row).sum()

    /** Il valore di una casella vuota: 0, tranne il secondo membro dell'iperbole, che vale 1. */
    fun emptyValue(index: Int): BigDecimal = if (this == HYPERBOLA && index == 2) BigDecimal.ONE else BigDecimal.ZERO

    /** Riga e colonna della casella [index]. */
    fun position(index: Int): Pair<Int, Int> {
        var rest = index
        rowSizes.forEachIndexed { row, size ->
            if (rest < size) return row to rest
            rest -= size
        }
        return rowSizes.lastIndex to rest
    }
}

sealed interface EquationOutcome {
    /** [determinants]: D, Dx, Dy (e Dz) del metodo di Cramer. */
    data class System(val solution: LinearSolution, val determinants: List<BigDecimal> = emptyList()) : EquationOutcome

    data class Free(val solution: FreeSolution) : EquationOutcome

    /** Segmento A(x₁; y₁) B(x₂; y₂) e retta AB; [line] e [segment] sono null se i due punti coincidono. */
    data class Line(val points: List<BigDecimal>, val line: LineThroughPoints?, val segment: Segment?) : EquationOutcome

    /** Retta r, con il punto P e la seconda retta s se sono stati scritti. */
    data class Straight(
        val r: StraightLine,
        val point: Point? = null,
        val withPoint: PointAndLine? = null,
        val s: StraightLine? = null,
        val withLine: TwoLines? = null,
    ) : EquationOutcome

    /** Con una conica: la posizione della retta r e le tangenti da P, se sono stati scritti. */
    data class ConicExtras(val line: LineMeetsConic? = null, val tangents: Tangents? = null)

    data class ParabolaOutcome(val parabola: Parabola, val extras: ConicExtras = ConicExtras()) : EquationOutcome

    /** Circonferenza dall'equazione ([fromEquation]) e/o da centro e raggio ([fromCenter]). */
    data class CircleOutcome(val fromEquation: Circle?, val fromCenter: Circle?, val extras: ConicExtras = ConicExtras()) : EquationOutcome

    data class EllipseOutcome(val ellipse: Ellipse, val extras: ConicExtras = ConicExtras()) : EquationOutcome

    data class HyperbolaOutcome(val hyperbola: Hyperbola, val extras: ConicExtras = ConicExtras()) : EquationOutcome

    /** I dati non descrivono la figura (a = b = 0 nella retta, a = 0 nella parabola, raggio ≤ 0): [cell] è la casella da correggere. */
    data class NotAFigure(val cell: Int) : EquationOutcome
    /** [exact]: le due radici con le radici quadrate, (1 + √5)/2 e (1 − √5)/2, se Δ non è un quadrato. */
    data class Quadratic(val solution: QuadraticSolution, val exact: Pair<Surd, Surd>? = null) : EquationOutcome

    /**
     * Soluzioni di una disequazione o di un sistema di [count] disequazioni; [excluded] sono gli zeri del
     * denominatore di una disequazione fratta (condizione di esistenza).
     */
    data class Inequality(
        val solution: SolutionSet,
        val count: Int = 1,
        val excluded: List<BigDecimal> = emptyList(),
        /** Forme esatte degli estremi irrazionali, da mostrare al posto dei decimali. */
        val surds: List<Surd> = emptyList(),
    ) : EquationOutcome {
        val system: Boolean get() = count > 1
    }

    /** Scomposizione in fattori del polinomio [coefficients] (dal grado più alto, quelli iniziali nulli tolti). */
    data class Factored(val coefficients: List<BigDecimal>, val factorization: Factorization) : EquationOutcome

    /** Errore nel calcolo; [cell] è il coefficiente che non si riesce a calcolare, se è quello il problema. */
    data class Error(val error: CalcError, val cell: Int? = null, val range: IntRange? = null) : EquationOutcome
}

/**
 * Stato della schermata equazioni, indipendente da Android: la tabella dei coefficienti di ogni
 * modalità, la cella selezionata e l'ultimo risultato. Ogni cella è una piccola espressione
 * (`1/3`, `√2`, `-π`…) modificata con le stesse regole della calcolatrice.
 */
class EquationSheet(
    mode: EquationMode = EquationMode.SYSTEM_2,
    cells: Map<EquationMode, List<String>> = emptyMap(),
    relations: List<Relation> = emptyList(),
) {
    var mode: EquationMode = mode
        private set
    var selected: Int = 0
        private set(value) {
            field = value
            fresh = true
        }

    /** La casella selezionata non è ancora stata toccata: il primo valore scritto ne prende il posto ([CellInput]). */
    var fresh = true
        private set
    var outcome: EquationOutcome? = null
        private set

    /** Messo a true da un altro thread interrompe la risoluzione di un'equazione scritta per intero. */
    @Volatile
    var cancelled = false

    private val cells: Map<EquationMode, MutableList<String>> = EquationMode.entries.associateWith { m ->
        MutableList(m.cellCount) { i -> cells[m]?.getOrNull(i).orEmpty() }
    }

    /**
     * Verso di ogni disequazione: le righe della modalità [EquationMode.INEQUALITY], poi quello della
     * disequazione fratta (indice [RATIONAL_RELATION]).
     */
    private val relations: MutableList<Relation> =
        MutableList(EquationMode.INEQUALITY.equations + 1) { relations.getOrNull(it) ?: Relation.GREATER }

    fun relation(row: Int): Relation = relations[row]

    fun relations(): List<Relation> = relations.toList()

    /** Tocco sul segno di una disequazione: > ≥ < ≤. */
    fun cycleRelation(row: Int) {
        relations[row] = relations[row].next()
        outcome = null
    }

    /** Espressioni delle celle (vuoto = 0), riga per riga. */
    fun expressions(m: EquationMode = mode): List<String> = cells.getValue(m).toList()

    fun setMode(m: EquationMode) {
        if (m == mode) return
        mode = m
        selected = 0
        outcome = null
    }

    fun select(index: Int) {
        require(index in 0 until mode.cellCount)
        selected = index
    }

    fun next() {
        selected = (selected + 1) % mode.cellCount
    }

    fun previous() {
        selected = (selected - 1 + mode.cellCount) % mode.cellCount
    }

    /** Applica un tasto alla cella selezionata; "=" risolve. */
    fun onKey(key: CalcKey) {
        if (key == CalcKey.Equals) {
            solve()
            return
        }
        val list = cells.getValue(mode)
        list[selected] = CellInput.apply(list[selected], key, fresh)
        fresh = false
        outcome = null
    }

    /** Svuota tutti i coefficienti della modalità corrente. */
    fun clearAll() {
        cells.getValue(mode).fill("")
        selected = 0
        outcome = null
    }

    /** Mostra un risultato calcolato su una copia del foglio (in background). */
    fun show(result: EquationOutcome) {
        fresh = true
        if (result is EquationOutcome.Error && result.cell != null) selected = result.cell
        outcome = result
    }

    fun solve(): EquationOutcome {
        fresh = true // dopo =, il prossimo valore scritto sostituisce quello della casella
        val result = compute()
        if (result is EquationOutcome.Error && result.cell != null) selected = result.cell
        outcome = result
        return result
    }

    private fun compute(): EquationOutcome {
        if (mode == EquationMode.EQUATION) return computeFree()
        val values = ArrayList<BigDecimal>(mode.cellCount)
        cells.getValue(mode).forEachIndexed { index, expression ->
            if (expression.isEmpty()) {
                values += mode.emptyValue(index)
            } else {
                when (val r = evaluate(expression, AngleUnit.DEGREES)) {
                    is EvalResult.Success -> values += r.value
                    is EvalResult.Failure -> return EquationOutcome.Error(r.error, index, r.range)
                }
            }
        }
        return try {
            when (mode) {
                EquationMode.SYSTEM_2, EquationMode.SYSTEM_3 -> {
                    val rows = values.chunked(mode.coefficients)
                    EquationOutcome.System(LinearSystem.solve(rows), Cramer.determinants(rows))
                }
                EquationMode.SEGMENT -> EquationOutcome.Line(
                    values,
                    LineThroughPoints.of(values[0], values[1], values[2], values[3]),
                    Geometry.segment(Point(values[0], values[1]), Point(values[2], values[3])),
                )
                EquationMode.STRAIGHT_LINE -> straightLine(values)
                EquationMode.PARABOLA -> {
                    val (a, b, c) = values
                    val parabola = Geometry.parabola(a, b, c) ?: return EquationOutcome.NotAFigure(0)
                    withConic(Geometry.parabolaConic(a, b, c), values, 1) { EquationOutcome.ParabolaOutcome(parabola, it) }
                }
                EquationMode.CIRCLE -> {
                    val fromCenter = if (rowUsed(1)) {
                        Geometry.circle(Point(values[3], values[4]), values[5]) ?: return EquationOutcome.NotAFigure(5)
                    } else {
                        null
                    }
                    val fromEquation = if (rowUsed(0)) Geometry.circle(values[0], values[1], values[2]) else null
                    // r e P si riferiscono alla circonferenza dell'equazione, se è reale, altrimenti a quella data dal centro.
                    val circle = fromEquation?.takeIf { it.radius != null } ?: fromCenter
                    withConic(circle?.let(Geometry::circleConic), values, 2) { EquationOutcome.CircleOutcome(fromEquation, fromCenter, it) }
                }
                EquationMode.ELLIPSE -> {
                    val (a2, b2) = values
                    val ellipse = Geometry.ellipse(a2, b2) ?: return EquationOutcome.NotAFigure(if (a2.signum() <= 0) 0 else 1)
                    withConic(Geometry.ellipseConic(a2, b2), values, 1) { EquationOutcome.EllipseOutcome(ellipse, it) }
                }
                EquationMode.HYPERBOLA -> {
                    val (a2, b2, k) = values
                    val hyperbola = Geometry.hyperbola(a2, b2, k) ?: return EquationOutcome.NotAFigure(
                        when {
                            a2.signum() <= 0 -> 0
                            b2.signum() <= 0 -> 1
                            else -> 2
                        },
                    )
                    withConic(Geometry.hyperbolaConic(a2, b2, k), values, 1) { EquationOutcome.HyperbolaOutcome(hyperbola, it) }
                }
                EquationMode.EQUATION -> computeFree()
                EquationMode.QUADRATIC -> EquationOutcome.Quadratic(
                    QuadraticEquation.solve(values[0], values[1], values[2]),
                    Surds.quadraticRoots(values[0], values[1], values[2]),
                )
                EquationMode.INEQUALITY -> {
                    val rows = (0 until mode.equations).filter(::rowUsed)
                    val sets = rows.map { r ->
                        val (a, b, c) = values.subList(r * 3, r * 3 + 3)
                        Inequalities.solve(a, b, c, relations[r])
                    }
                    EquationOutcome.Inequality(
                        sets.reduce(Inequalities::intersect),
                        count = rows.size,
                        surds = rows.flatMap { r -> surdsOf(values.subList(r * 3, r * 3 + 3)) },
                    )
                }
                EquationMode.FACTOR -> when (val r = Factoring.factor(values)) {
                    is FactoringOutcome.Factored ->
                        EquationOutcome.Factored(values.dropWhile { it.signum() == 0 }, r.factorization)
                    is FactoringOutcome.NotRational -> EquationOutcome.Error(CalcError.NOT_RATIONAL, r.cell)
                }
                EquationMode.RATIONAL -> {
                    val r = Inequalities.solveRational(values.subList(0, 3), values.subList(3, 6), relations[RATIONAL_RELATION])
                    EquationOutcome.Inequality(
                        r.solution,
                        excluded = r.excluded,
                        surds = surdsOf(values.subList(0, 3)) + surdsOf(values.subList(3, 6)),
                    )
                }
            }
        } catch (e: CalcException) {
            EquationOutcome.Error(e.error)
        } catch (e: ArithmeticException) {
            EquationOutcome.Error(CalcError.OVERFLOW)
        }
    }

    /**
     * Le righe facoltative contano solo se almeno una casella è scritta: la seconda e la terza disequazione,
     * il punto P e la retta s. Nella circonferenza conta l'equazione, oppure centro e raggio se sono scritti
     * solo quelli.
     */
    fun rowUsed(row: Int): Boolean {
        fun written(r: Int) = (0 until mode.rowSizes[r]).any { cells.getValue(mode)[mode.rowStart(r) + it].isNotEmpty() }
        return when (mode) {
            EquationMode.INEQUALITY, EquationMode.STRAIGHT_LINE, EquationMode.PARABOLA,
            EquationMode.ELLIPSE, EquationMode.HYPERBOLA,
            -> row == 0 || written(row)
            EquationMode.CIRCLE -> written(row) || (row == 0 && !written(1))
            else -> true
        }
    }

    /**
     * La retta r (riga [lineRow]) e il punto P (la riga dopo) di una conica, se sono scritti: posizione
     * reciproca e tangenti. Senza [conic] (circonferenza non reale) restano vuoti.
     */
    private fun withConic(
        conic: Conic?,
        values: List<BigDecimal>,
        lineRow: Int,
        build: (EquationOutcome.ConicExtras) -> EquationOutcome,
    ): EquationOutcome {
        val l = mode.rowStart(lineRow)
        val r = if (rowUsed(lineRow)) Geometry.line(values[l], values[l + 1], values[l + 2]) ?: return EquationOutcome.NotAFigure(l) else null
        val p0 = mode.rowStart(lineRow + 1)
        val p = if (rowUsed(lineRow + 1)) Point(values[p0], values[p0 + 1]) else null
        if (conic == null) return build(EquationOutcome.ConicExtras())
        return build(EquationOutcome.ConicExtras(r?.let { Geometry.lineAndConic(conic, it) }, p?.let { Geometry.tangents(conic, it) }))
    }

    private fun straightLine(values: List<BigDecimal>): EquationOutcome {
        val r = Geometry.line(values[0], values[1], values[2]) ?: return EquationOutcome.NotAFigure(0)
        val point = if (rowUsed(1)) Point(values[3], values[4]) else null
        val s = if (rowUsed(2)) Geometry.line(values[5], values[6], values[7]) ?: return EquationOutcome.NotAFigure(5) else null
        return EquationOutcome.Straight(r, point, point?.let { Geometry.pointAndLine(it, r) }, s, s?.let { Geometry.twoLines(r, it) })
    }

    /** Le radici irrazionali reali di ax² + bx + c, in forma esatta. */
    private fun surdsOf(abc: List<BigDecimal>): List<Surd> =
        Surds.quadraticRoots(abc[0], abc[1], abc[2])?.toList()?.filter { !it.imaginary }.orEmpty()

    /** I due membri sono espressioni in x: prima si controlla che siano scritti bene, poi si risolve. */
    private fun computeFree(): EquationOutcome {
        val (left, right) = cells.getValue(EquationMode.EQUATION)
        listOf(left, right).forEachIndexed { index, expression ->
            if (expression.isNotEmpty()) {
                try {
                    ExpressionParser.parse(expression)
                } catch (e: CalcException) {
                    return EquationOutcome.Error(e.error, index, e.range)
                }
            }
        }
        if (left.isEmpty() && right.isEmpty()) return EquationOutcome.Error(CalcError.SYNTAX, 0)
        return try {
            EquationOutcome.Free(FreeEquation.solve(left, right, AngleUnit.DEGREES) { cancelled })
        } catch (e: CalcException) {
            EquationOutcome.Error(e.error)
        } catch (e: ArithmeticException) {
            EquationOutcome.Error(CalcError.OVERFLOW)
        }
    }

    companion object {
        /** Posizione del verso della disequazione fratta in [relations]. */
        const val RATIONAL_RELATION = 3
    }
}
