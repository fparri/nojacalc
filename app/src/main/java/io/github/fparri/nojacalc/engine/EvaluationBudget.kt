package io.github.fparri.nojacalc.engine

/** Controlli cooperativi tra nodi. Non è un timer hard real-time per una singola operazione BigInteger. */
internal class EvaluationBudget(
    private val maxSteps: Int,
    private val timeoutNanos: Long = 0,
    private val now: () -> Long = System::nanoTime,
) {
    private val start = now()
    private var steps = 0

    fun check() {
        if (Thread.currentThread().isInterrupted || ++steps > maxSteps ||
            (timeoutNanos > 0 && now() - start >= timeoutNanos)) throw CalcException(CalcError.TOO_COMPLEX)
    }

    companion object {
        fun preview() = EvaluationBudget(1024, 40_000_000)
        fun explicit() = EvaluationBudget(100_000)
    }
}
