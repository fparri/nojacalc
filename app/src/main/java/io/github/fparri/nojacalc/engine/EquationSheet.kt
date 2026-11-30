package io.github.fparri.nojacalc.engine

import java.math.BigDecimal

/** Tipi di problema, nell'ordine in cui compaiono: numero di righe e di caselle per riga. */
enum class EquationMode(val equations: Int, val coefficients: Int) {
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

    /** Retta per due punti: righe A e B, colonne x e y. */
    LINE(2, 2),
    ;

    val cellCount: Int get() = equations * coefficients
}

sealed interface EquationOutcome {
    /** [determinants]: D, Dx, Dy (e Dz) del metodo di Cramer. */
    data class System(val solution: LinearSolution, val determinants: List<BigDecimal> = emptyList()) : EquationOutcome

    data class Free(val solution: FreeSolution) : EquationOutcome

    /** Retta per A(x₁; y₁) e B(x₂; y₂); [line] è null se i due punti coincidono. */
    data class Line(val points: List<BigDecimal>, val line: LineThroughPoints?) : EquationOutcome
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
    data class Error(val error: CalcError, val cell: Int? = null) : EquationOutcome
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
                values += BigDecimal.ZERO
            } else {
                when (val r = evaluate(expression, AngleUnit.DEGREES)) {
                    is EvalResult.Success -> values += r.value
                    is EvalResult.Failure -> return EquationOutcome.Error(r.error, index)
                }
            }
        }
        return try {
            when (mode) {
                EquationMode.SYSTEM_2, EquationMode.SYSTEM_3 -> {
                    val rows = values.chunked(mode.coefficients)
                    EquationOutcome.System(LinearSystem.solve(rows), Cramer.determinants(rows))
                }
                EquationMode.LINE -> EquationOutcome.Line(values, LineThroughPoints.of(values[0], values[1], values[2], values[3]))
                EquationMode.EQUATION -> computeFree()
                EquationMode.QUADRATIC -> EquationOutcome.Quadratic(
                    QuadraticEquation.solve(values[0], values[1], values[2]),
                    Surds.quadraticRoots(values[0], values[1], values[2]),
                )
                EquationMode.INEQUALITY -> {
                    // La seconda disequazione conta solo se almeno un suo coefficiente è scritto.
                    val cellsOf = cells.getValue(mode)
                    val rows = (0 until mode.equations).filter { r ->
                        r == 0 || (0 until mode.coefficients).any { cellsOf[r * mode.coefficients + it].isNotEmpty() }
                    }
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
                    return EquationOutcome.Error(e.error, index)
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
