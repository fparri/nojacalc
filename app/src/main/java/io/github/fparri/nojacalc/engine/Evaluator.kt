package io.github.fparri.nojacalc.engine

import java.math.BigDecimal

/** Unità di misura degli angoli per le funzioni trigonometriche. */
enum class AngleUnit { DEGREES, RADIANS }

/** Errori che possono emergere dalla valutazione di un'espressione. */
/** Errori di calcolo. [TOO_COMPLEX]: troppi livelli annidati (parentesi, frazioni, funzioni). */
enum class CalcError { DIVISION_BY_ZERO, UNDEFINED, OVERFLOW, SYNTAX, NO_SOLUTION, TOO_COMPLEX, NOT_RATIONAL, REMAINDER }

/**
 * Variabili utilizzabili nelle espressioni, come sulle calcolatrici scientifiche.
 * Manca la E, che nel formato interno indica l'esponente (1.5E-7).
 */
const val VARIABLES = "ABCDXY"

sealed interface EvalResult {
    data class Success(val value: BigDecimal, val exact: Fraction? = null, val rootOf: Fraction? = null, val piMultiple: Fraction? = null) : EvalResult
    data class Failure(val error: CalcError, val range: IntRange? = null) : EvalResult
}

internal class CalcException(val error: CalcError, val range: IntRange? = null) : RuntimeException(error.name)

/**
 * Valuta un'espressione nel formato interno della calcolatrice.
 *
 * Formato interno:
 * - numeri con il punto come separatore decimale, eventualmente in notazione `1.5E-7`
 * - operatori `+ - * / ^`, postfissi `!` (fattoriale) e `%` (diviso 100)
 * - costanti `π`, `e` e `@` (risultato precedente, "Ans"); variabili `A B C D X Y M` (valore 0 se non definite)
 * - `√` (radice quadrata, prefisso) e funzioni `sin( cos( tan( asin( acos( atan( ln( log(`
 * - funzioni con più argomenti separati da `;`: `log(b;x)` (logaritmo in base b), `root(n;x)`, `ncr(n;k)`,
 *   `npr(n;k)`, `gcd(a;b;…)` e `lcm(a;b;…)`;
 *   inoltre `abs(`
 *
 * `√` si applica solo all'operando che lo segue: `√9! = (√9)!`, `√4^2 = (√4)^2`.
 * Dopo `+` o `−` la percentuale si riferisce al valore precedente, come sulle calcolatrici
 * tascabili: `200+10% = 220`, `200−10% = 180`; altrove `%` divide per 100 (`50×10% = 5`).
 *
 * Le parentesi lasciate aperte vengono chiuse automaticamente.
 * La moltiplicazione implicita è supportata: `2π`, `3(4+1)`, `2sin(30)`.
 */
fun evaluate(
    expression: String,
    angleUnit: AngleUnit = AngleUnit.DEGREES,
    ans: BigDecimal? = null,
    variables: Map<Char, BigDecimal> = emptyMap(),
): EvalResult = when (val r = evaluateDetailed(expression, angleUnit, ans, variables)) {
    is EvalResult.Success -> EvalResult.Success(r.value)
    is EvalResult.Failure -> r
}

/** Lo stesso parser, con provenienza razionale opzionale per i risultati interattivi. */
internal fun evaluateDetailed(
    expression: String,
    angleUnit: AngleUnit = AngleUnit.DEGREES,
    ans: BigDecimal? = null,
    variables: Map<Char, BigDecimal> = emptyMap(),
    ansExact: Fraction? = null,
    variableExact: Map<Char, Fraction> = emptyMap(),
    budget: EvaluationBudget = EvaluationBudget.explicit(),
    ansRootOf: Fraction? = null,
    ansPiMultiple: Fraction? = null,
): EvalResult = try {
    budget.check()
    val locations = java.util.IdentityHashMap<Expr, IntRange>()
    val root = ExpressionParser.parse(expression, locations)
    val evaluation = Evaluation(angleUnit, ans, variables, true, ansExact, variableExact, locations, budget, ansRootOf, ansPiMultiple)
    evaluation.detailed(root)
} catch (e: CalcException) {
    EvalResult.Failure(e.error, e.range)
} catch (e: ArithmeticException) {
    EvalResult.Failure(CalcError.OVERFLOW)
} catch (e: NumberFormatException) {
    EvalResult.Failure(CalcError.UNDEFINED)
}

internal sealed interface Token {
    data class Number(val value: BigDecimal, val periodic: String? = null) : Token
    data class Operator(val symbol: Char) : Token
    data class Postfix(val symbol: Char) : Token
    data class Function(val name: String) : Token
    data class Constant(val symbol: Char) : Token
    data class Variable(val name: Char) : Token
    data object OpenParen : Token
    data object CloseParen : Token
    data object Separator : Token
    data object Sqrt : Token
    /** Frazione scritta su due livelli: `{` numeratore `~` denominatore `}`. */
    data object FractionOpen : Token
    data object FractionBar : Token
    data object FractionClose : Token
}

internal object Tokenizer {
    /** Nomi delle funzioni, dal più lungo al più corto (così "asin" ha la precedenza su "sin"). */
    val FUNCTIONS = listOf(
        "asin", "acos", "atan", "root",
        "sin", "cos", "tan", "abs", "ncr", "npr", "gcd", "lcm", "log", "ln",
    )

    /** Numero di argomenti ammessi da ogni funzione. */
    val ARITY: Map<String, IntRange> = FUNCTIONS.associateWith { name ->
        when (name) {
            "log" -> 1..2
            "root", "ncr", "npr" -> 2..2
            "gcd", "lcm" -> 2..Int.MAX_VALUE
            else -> 1..1
        }
    }

    /** Funzioni che accettano più di un argomento: dopo di esse il tasto `;` è attivo. */
    val MULTI_ARGUMENT: Set<String> = ARITY.filterValues { it.last > 1 }.keys

    /**
     * Valore di un numero periodico `a.b_c` (antiperiodo b, periodo c): (abc − ab) / (10^|b| · (10^|c| − 1)),
     * la regola della frazione generatrice. Senza cifre di periodo vale a.b.
     */
    fun periodic(text: String): BigDecimal {
        val (base, period) = text.split(ExpressionText.PERIOD)
        val plain = base.toBigDecimalOrNull() ?: throw CalcException(CalcError.SYNTAX)
        if (period.isEmpty()) return plain
        val dot = base.indexOf('.')
        if (dot < 0) throw CalcException(CalcError.SYNTAX)
        val integer = base.substring(0, dot)
        val pre = base.substring(dot + 1)
        val all = java.math.BigInteger((integer + pre + period).ifEmpty { "0" })
        val head = java.math.BigInteger((integer + pre).ifEmpty { "0" })
        val denominator = java.math.BigInteger.TEN.pow(pre.length) * (java.math.BigInteger.TEN.pow(period.length) - java.math.BigInteger.ONE)
        return BigDecimal(all - head).divide(BigDecimal(denominator), MathSupport.MC)
    }

    fun tokenize(input: String, ranges: MutableList<IntRange>? = null): List<Token> {
        if (input.length > 10_000) throw CalcException(CalcError.TOO_COMPLEX)
        val tokens = mutableListOf<Token>()
        var i = 0
        while (i < input.length) {
            if (tokens.size >= 512) throw CalcException(CalcError.TOO_COMPLEX)
            val c = input[i]
            val previousCount = tokens.size
            when {
                c.isDigit() || c == '.' -> {
                    val start = i
                    while (i < input.length && (input[i].isDigit() || input[i] == '.')) i++
                    if (i < input.length && input[i] == ExpressionText.PERIOD) {
                        i++
                        while (i < input.length && input[i].isDigit()) i++
                        tokens += try { Token.Number(periodic(input.substring(start, i)), input.substring(start, i)) } catch (e: CalcException) { throw CalcException(e.error, start until i) }
                        ranges?.add(start until i)
                        continue
                    }
                    if (i < input.length && input[i] == 'E') {
                        i++
                        if (i < input.length && input[i] == '-') i++
                        while (i < input.length && input[i].isDigit()) i++
                    }
                    val value = input.substring(start, i).toBigDecimalOrNull()
                        ?: throw CalcException(CalcError.SYNTAX, start until i)
                    if (value.signum() != 0 && kotlin.math.abs(value.precision().toLong() - value.scale().toLong() - 1) > 20_000)
                        throw CalcException(CalcError.OVERFLOW, start until i)
                    tokens += Token.Number(value)
                    ranges?.add(start until i)
                    continue
                }
                c in "+-*/^" -> tokens += Token.Operator(c)
                c == '!' || c == '%' -> tokens += Token.Postfix(c)
                c == '(' -> tokens += Token.OpenParen
                c == ')' -> tokens += Token.CloseParen
                c == ';' -> tokens += Token.Separator
                c == ExpressionText.FRACTION_OPEN -> tokens += Token.FractionOpen
                c == ExpressionText.FRACTION_BAR -> tokens += Token.FractionBar
                c == ExpressionText.FRACTION_CLOSE -> tokens += Token.FractionClose
                c == '√' -> tokens += Token.Sqrt
                c == 'π' || c == '@' -> tokens += Token.Constant(c)
                c in VARIABLES -> tokens += Token.Variable(c)
                c.isLetter() -> {
                    val name = FUNCTIONS.firstOrNull { input.startsWith("$it(", i) }
                    if (name != null) {
                        tokens += Token.Function(name)
                        ranges?.add(i until i + name.length + 1)
                        i += name.length + 1
                        continue
                    }
                    if (c == 'e') tokens += Token.Constant('e') else throw CalcException(CalcError.SYNTAX, i..i)
                }
                c.isWhitespace() -> Unit
                else -> throw CalcException(CalcError.SYNTAX, i..i)
            }
            if (tokens.size != previousCount) ranges?.add(i..i)
            i++
        }
        if (tokens.isEmpty()) throw CalcException(CalcError.SYNTAX)
        return tokens
    }
}

/**
 * Albero di un'espressione: si costruisce una volta ([ExpressionParser]) e si valuta tante volte,
 * a 34 cifre ([Evaluation]) o in double per i grafici ([FastEval]). Le regole di precedenza,
 * delle percentuali e della moltiplicazione implicita stanno solo nel parser.
 */
internal sealed interface Expr {
    data class Num(val value: BigDecimal, val periodic: String? = null) : Expr

    /** `π`, `e` oppure `@` (risultato precedente). */
    data class Const(val symbol: Char) : Expr
    data class Var(val name: Char) : Expr
    data class Neg(val operand: Expr) : Expr

    /** a ± b; con [percentOfLeft] b è una percentuale di a (`200 + 10%` = 200 + 200·10/100). */
    data class Sum(val left: Expr, val right: Expr, val subtract: Boolean, val percentOfLeft: Boolean) : Expr
    data class Product(val left: Expr, val right: Expr) : Expr
    data class Quotient(val left: Expr, val right: Expr) : Expr
    data class Power(val base: Expr, val exponent: Expr) : Expr
    data class Factorial(val operand: Expr) : Expr
    data class Percent(val operand: Expr) : Expr
    data class Sqrt(val operand: Expr) : Expr
    data class Call(val name: String, val args: List<Expr>) : Expr
}

/** True se l'espressione contiene la variabile [name] (SOLVE ha bisogno della X). */
internal fun Expr.uses(name: Char): Boolean = when (this) {
    is Expr.Var -> this.name == name
    is Expr.Num, is Expr.Const -> false
    is Expr.Neg -> operand.uses(name)
    is Expr.Sum -> left.uses(name) || right.uses(name)
    is Expr.Product -> left.uses(name) || right.uses(name)
    is Expr.Quotient -> left.uses(name) || right.uses(name)
    is Expr.Power -> base.uses(name) || exponent.uses(name)
    is Expr.Factorial -> operand.uses(name)
    is Expr.Percent -> operand.uses(name)
    is Expr.Sqrt -> operand.uses(name)
    is Expr.Call -> args.any { it.uses(name) }
}

/**
 * Analisi sintattica (discesa ricorsiva):
 *
 *     espressione := termine (('+' | '-') termine)*
 *     termine     := unario (('*' | '/') unario | unario)*      moltiplicazione implicita
 *     unario      := ('-' | '+') unario | potenza
 *     potenza     := postfisso ('^' unario)?                    associativa a destra: 2^3^2 = 2^9
 *     postfisso   := primario ('!' | '%')*
 *     primario    := numero | costante | variabile | '(' espressione ')' | funzione | '√' operando
 *
 * Le parentesi lasciate aperte vengono chiuse alla fine.
 */
internal class ExpressionParser private constructor(private val tokens: List<Token>, private val ranges: List<IntRange> = emptyList(), private val locations: MutableMap<Expr, IntRange>? = null) {
    private var pos = 0

    /** True se l'ultimo postfisso letto è `%`. */
    private var postfixWasPercent = false

    /** True se l'ultimo termine letto è una percentuale semplice (es. `10%`). */
    private var termIsPercent = false

    companion object {
        /** Annidamento massimo: molto più di quanto serva a mano, molto meno di quanto regga lo stack. */
        const val MAX_DEPTH = 150

        fun parse(text: String, locations: MutableMap<Expr, IntRange>? = null): Expr {
            val ranges = mutableListOf<IntRange>()
            return parse(Tokenizer.tokenize(text, ranges), ranges, locations)
        }

        fun parse(tokens: List<Token>, ranges: List<IntRange> = emptyList(), locations: MutableMap<Expr, IntRange>? = null): Expr {
            val parser = ExpressionParser(tokens, ranges, locations)
            val root = parser.expression()
            if (parser.pos != tokens.size) throw CalcException(CalcError.SYNTAX, ranges.getOrNull(parser.pos))
            return root
        }
    }

    private fun peek(): Token? = tokens.getOrNull(pos)
    private fun next(): Token? = tokens.getOrNull(pos++)
    private fun isOperator(t: Token?, symbol: Char) = t is Token.Operator && t.symbol == symbol

    private fun located(start: Int, expression: Expr): Expr {
        val a = ranges.getOrNull(start)
        val b = ranges.getOrNull(pos - 1)
        if (a != null && b != null && a.first <= b.last) locations?.put(expression, a.first..b.last)
        return expression
    }

    private fun expression(): Expr {
        val start = pos
        var left = term()
        while (true) {
            val t = peek()
            if (!isOperator(t, '+') && !isOperator(t, '-')) return left
            pos++
            val right = term()
            left = located(start, Expr.Sum(left, right, subtract = isOperator(t, '-'), percentOfLeft = termIsPercent))
        }
    }

    private fun term(): Expr {
        val start = pos
        var left = unary()
        var percent = postfixWasPercent
        while (true) {
            val t = peek()
            left = when {
                isOperator(t, '*') -> {
                    pos++
                    Expr.Product(left, unary())
                }
                isOperator(t, '/') -> {
                    pos++
                    Expr.Quotient(left, unary())
                }
                t != null && startsOperand(t) -> Expr.Product(left, unary())
                else -> {
                    termIsPercent = percent
                    return left
                }
            }
            left = located(start, left)
            percent = false
        }
    }

    private fun startsOperand(t: Token) = t is Token.Number || t is Token.Constant || t is Token.Variable ||
        t is Token.Function || t == Token.OpenParen || t == Token.Sqrt || t == Token.FractionOpen

    /** Livelli di annidamento aperti: ogni ricorsione del parser passa di qui. */
    private var depth = 0

    private fun unary(): Expr {
        val start = pos
        // Oltre un certo annidamento ci si ferma con un errore invece di esaurire lo stack (crash).
        if (++depth > MAX_DEPTH) throw CalcException(CalcError.TOO_COMPLEX)
        try {
            val t = peek()
            if (isOperator(t, '-')) {
                pos++
                return located(start, Expr.Neg(unary()))
            }
            if (isOperator(t, '+')) {
                pos++
                return unary()
            }
            return located(start, power())
        } finally {
            depth--
        }
    }

    private fun power(): Expr {
        val base = postfix()
        if (!isOperator(peek(), '^')) return base
        pos++
        val exponent = unary()
        postfixWasPercent = false
        return Expr.Power(base, exponent)
    }

    private fun postfix(): Expr {
        val start = pos
        var value = primary()
        var percent = false
        while (true) {
            val t = peek() as? Token.Postfix ?: break
            pos++
            percent = t.symbol == '%'
            value = located(start, if (percent) Expr.Percent(value) else Expr.Factorial(value))
        }
        postfixWasPercent = percent
        return value
    }

    private fun primary(): Expr {
        val start = pos
        return located(start, when (val t = next()) {
        is Token.Number -> Expr.Num(t.value, t.periodic)
        is Token.Constant -> Expr.Const(t.symbol)
        is Token.Variable -> Expr.Var(t.name)
        Token.OpenParen -> expression().also { expectCloseParen() }
        is Token.Function -> {
            val args = mutableListOf(expression())
            while (peek() == Token.Separator) {
                pos++
                args += expression()
            }
            expectCloseParen()
            val arity = Tokenizer.ARITY.getValue(t.name)
            if (args.size !in arity) throw CalcException(CalcError.SYNTAX)
            Expr.Call(t.name, args)
        }
        Token.Sqrt -> Expr.Sqrt(sqrtOperand())
        Token.FractionOpen -> {
            val numerator = expression()
            if (next() != Token.FractionBar) throw CalcException(CalcError.SYNTAX)
            val denominator = expression()
            if (next() != Token.FractionClose) throw CalcException(CalcError.SYNTAX)
            Expr.Quotient(numerator, denominator)
        }
        else -> throw CalcException(CalcError.SYNTAX, ranges.getOrNull(pos - 1))
        })
    }

    /** Operando di √: solo il numero, la costante o il blocco tra parentesi che lo segue. */
    private fun sqrtOperand(): Expr {
        if (++depth > MAX_DEPTH) throw CalcException(CalcError.TOO_COMPLEX)
        try {
        val t = peek()
        if (isOperator(t, '-')) {
            pos++
            return Expr.Neg(sqrtOperand())
        }
        if (isOperator(t, '+')) {
            pos++
            return sqrtOperand()
        }
        return primary()
        } finally { depth-- }
    }

    /**
     * Accetta ')' oppure la fine dell'espressione o di una parte di frazione: le parentesi lasciate
     * aperte si chiudono da sole, come alla fine del calcolo.
     */
    private fun expectCloseParen() {
        when (peek()) {
            Token.CloseParen -> pos++
            null, Token.FractionBar, Token.FractionClose -> Unit
            else -> throw CalcException(CalcError.SYNTAX, ranges.getOrNull(pos))
        }
    }
}

/**
 * Valutazione a 34 cifre di un [Expr]. Gli errori (divisione per zero, dominio, numeri troppo grandi)
 * escono come [CalcException].
 */
internal class Evaluation(
    private val angleUnit: AngleUnit,
    private val ans: BigDecimal?,
    private val variables: Map<Char, BigDecimal> = emptyMap(),
    private val trackExact: Boolean = false,
    private val ansExact: Fraction? = null,
    private val variableExact: Map<Char, Fraction> = emptyMap(),
    private val locations: Map<Expr, IntRange> = emptyMap(),
    private val budget: EvaluationBudget? = null,
    private val ansRootOf: Fraction? = null,
    private val ansPiMultiple: Fraction? = null,
) {
    private val mc = MathSupport.MC

    /**
     * Il più grande valore assoluto sommato o sottratto durante il calcolo. Dà la scala del rumore
     * di arrotondamento: un risultato più piccolo di circa 10⁻³² volte questo valore non si distingue da zero.
     */
    var magnitude: BigDecimal = BigDecimal.ZERO
        private set

    private data class Number(val decimal: BigDecimal, val exact: Fraction? = null, val rootOf: Fraction? = null, val pi: Fraction? = null)

    fun result(root: Expr): BigDecimal = detailed(root).value

    fun detailed(root: Expr): EvalResult.Success {
        val number = number(root)
        val checked = MathSupport.checked(number.decimal)
        val value = if (checked.signum() == 0) BigDecimal.ZERO else checked.round(mc).stripTrailingZeros()
        return EvalResult.Success(value, number.exact, number.rootOf, number.pi)
    }

    fun value(e: Expr): BigDecimal = number(e).decimal

    private fun exact(f: Fraction?, fallback: () -> BigDecimal): Number =
        if (f != null) Number(MathSupport.checked(RationalMath.value(f)), f)
        else Number(MathSupport.checked(fallback()))

    private fun both(a: Number, b: Number, operation: (Fraction, Fraction) -> Fraction?): Fraction? =
        if (a.exact != null && b.exact != null) operation(a.exact, b.exact) else null

    private fun root(q: Fraction, sign: Int): Number {
        if (sign == 0) return Number(BigDecimal.ZERO, RationalMath.ZERO)
        val f = RationalMath.sqrt(q)?.let { if (sign < 0) RationalMath.negate(it) else it }
        if (f != null) return exact(f) { error("radicale razionale") }
        val value = MathSupport.sqrt(RationalMath.value(q))
        return Number(if (sign < 0) value.negate() else value, rootOf=q)
    }

    private fun pi(q: Fraction): Number = if (q.numerator.signum()==0) Number(BigDecimal.ZERO,RationalMath.ZERO)
        else Number(ProvenMath.piValue(q), pi=q)

    private fun square(a: Number): Fraction? = a.rootOf ?: a.exact?.let(ProvenMath::square)

    private fun sumProof(a: Number, b: Number, subtract: Boolean): Number? {
        val sign = if (subtract) -1 else 1
        if (a.pi != null && b.pi != null) return RationalMath.add(a.pi,b.pi,subtract)?.let(::pi)
        if (a.exact == RationalMath.ZERO) return if (subtract) negate(b) else b
        if (b.exact == RationalMath.ZERO) return a
        if (a.rootOf != null && b.rootOf != null) {
            val ratio = RationalMath.divide(b.rootOf,a.rootOf)?.let(RationalMath::sqrt) ?: return null
            val signed = if (a.decimal.signum()*b.decimal.signum()*sign<0) RationalMath.negate(ratio) else ratio
            val factor=RationalMath.add(RationalMath.ONE,signed) ?: return null
            val q=ProvenMath.square(factor)?.let { RationalMath.multiply(a.rootOf,it) } ?: return null
            return root(q,a.decimal.signum()*factor.numerator.signum())
        }
        return null
    }

    private fun negate(a: Number) = a.copy(decimal=a.decimal.negate(),
        exact=a.exact?.let(RationalMath::negate), pi=a.pi?.let(RationalMath::negate))

    private fun productProof(a: Number, b: Number, divide: Boolean): Number? {
        fun op(x: Fraction,y: Fraction)=if (divide) RationalMath.divide(x,y) else RationalMath.multiply(x,y)
        if (a.pi!=null && b.exact!=null) return op(a.pi,b.exact)?.let(::pi)
        if (!divide && b.pi!=null && a.exact!=null) return op(a.exact,b.pi)?.let(::pi)
        if (divide && a.pi!=null && b.pi!=null) return op(a.pi,b.pi)?.let { exact(it) { error("rapporto π") } }
        if (a.rootOf==null && b.rootOf==null) return null
        val x=square(a) ?: return null
        val y=square(b) ?: return null
        return op(x,y)?.let { root(it,a.decimal.signum()*b.decimal.signum()) }
    }

    private fun trigProof(name: String, a: Number): Number? {
        val angle = if (angleUnit == AngleUnit.DEGREES) a.exact
            else a.pi?.let { RationalMath.multiply(it,Fraction(java.math.BigInteger.valueOf(180),java.math.BigInteger.ONE)) }
        if (angle!=null) {
            ProvenMath.trig(name,angle)?.let { proof ->
                return proof.exact?.let { exact(it) { error("valore trigonometrico") } } ?: root(proof.root!!,proof.sign)
            }
            // Riduzione esatta prima di convertire in decimale: evita la cancellazione vicino a 90°.
            val reduced=ProvenMath.degrees(angle)
            if (reduced!=null) {
                val n=reduced.numerator; val d=reduced.denominator
                val quarter=d*java.math.BigInteger.valueOf(90)
                val quadrant=(n+quarter/ java.math.BigInteger.valueOf(2))/quarter
                val delta=BigDecimal(n-quadrant*quarter).divide(BigDecimal(d),BigMath.WORK)
                return Number(MathSupport.trigOffset(name,quadrant.toInt(),delta))
            }
        }
        return null
    }

    private fun number(e: Expr): Number {
        budget?.check()
        try {
            val result = compute(e)
            budget?.check()
            return result
        } catch (ex: CalcException) {
            if (ex.range != null || ex.error == CalcError.TOO_COMPLEX) throw ex
            val location = if (ex.error == CalcError.DIVISION_BY_ZERO && e is Expr.Quotient)
                locations[e.right] ?: locations[e] else locations[e]
            throw CalcException(ex.error, location)
        }
    }

    private fun compute(e: Expr): Number = when (e) {
        is Expr.Num -> {
            val f = if (!trackExact) null else if (e.periodic != null)
                RationalMath.periodic(e.periodic) else RationalMath.decimal(e.value)
            Number(if (f != null && e.periodic != null) RationalMath.value(f) else e.value, f)
        }
        is Expr.Const -> when (e.symbol) {
            'π' -> if (trackExact) pi(RationalMath.ONE) else Number(MathSupport.PI)
            'e' -> Number(MathSupport.E)
            else -> Number(ans ?: throw CalcException(CalcError.SYNTAX), if (trackExact) ansExact else null, if (trackExact) ansRootOf else null, if (trackExact) ansPiMultiple else null)
        }
        is Expr.Var -> Number(variables[e.name] ?: BigDecimal.ZERO,
            if (!trackExact) null else variableExact[e.name] ?: if (e.name !in variables) RationalMath.ZERO else null)
        is Expr.Neg -> negate(number(e.operand))
        is Expr.Sum -> {
            val left = number(e.left)
            var right = number(e.right)
            if (e.percentOfLeft) {
                val r = right
                right = productProof(left,r,false) ?: exact(both(left, r, RationalMath::multiply)) { left.decimal.multiply(r.decimal, mc) }
            }
            magnitude = magnitude.max(left.decimal.abs()).max(right.decimal.abs())
            sumProof(left,right,e.subtract) ?: exact(both(left, right) { a, b -> RationalMath.add(a, b, e.subtract) }) {
                if (e.subtract) left.decimal.subtract(right.decimal, mc) else left.decimal.add(right.decimal, mc)
            }
        }
        is Expr.Product -> {
            val a = number(e.left); val b = number(e.right)
            productProof(a,b,false) ?: exact(both(a, b, RationalMath::multiply)) { a.decimal.multiply(b.decimal, mc) }
        }
        is Expr.Quotient -> {
            val a = number(e.left); val b = number(e.right)
            if (b.decimal.signum() == 0) throw CalcException(CalcError.DIVISION_BY_ZERO)
            productProof(a,b,true) ?: exact(both(a, b, RationalMath::divide)) { a.decimal.divide(b.decimal, mc) }
        }
        is Expr.Power -> {
            val a = number(e.base); val b = number(e.exponent)
            if (a.decimal.signum() < 0 && b.exact != null && b.exact.denominator != java.math.BigInteger.ONE)
                throw CalcException(CalcError.UNDEFINED)
            val squarePower = if (a.rootOf != null && b.exact != null && b.exact.denominator == java.math.BigInteger.ONE &&
                !b.exact.numerator.testBit(0)) RationalMath.power(a.rootOf, Fraction(b.exact.numerator.shiftRight(1),java.math.BigInteger.ONE)) else null
            exact(squarePower ?: both(a, b, RationalMath::power)) { MathSupport.power(a.decimal, b.decimal) }
        }
        is Expr.Factorial -> {
            val a = number(e.operand)
            if (a.exact != null && a.exact.denominator != java.math.BigInteger.ONE) throw CalcException(CalcError.UNDEFINED)
            val integer = MathSupport.factorialInteger(a.decimal, budget)
            val f = if (a.exact?.denominator == java.math.BigInteger.ONE)
                RationalMath.of(integer, java.math.BigInteger.ONE) else null
            exact(f) { BigDecimal(integer).round(mc) }
        }
        is Expr.Percent -> {
            val a = number(e.operand)
            exact(a.exact?.let { RationalMath.divide(it, RationalMath.HUNDRED) }) { a.decimal.divide(BigDecimal(100), mc) }
        }
        is Expr.Sqrt -> {
            val a = number(e.operand)
            if (a.exact != null && a.exact.numerator.signum() >= 0)
                root(a.exact, a.exact.numerator.signum())
            else exact(null) { MathSupport.sqrt(a.decimal) }
        }
        is Expr.Call -> {
            val args = e.args.map(::number)
            if (e.name == "abs") {
                val a = args[0]
                if (a.decimal.signum()<0) negate(a) else a
            } else {
                val integerFunction = e.name in setOf("gcd", "lcm", "ncr", "npr")
                if (integerFunction && args.any { it.exact != null && it.exact.denominator != java.math.BigInteger.ONE })
                    throw CalcException(CalcError.UNDEFINED)
                val values = args.map { if (integerFunction && it.exact != null) BigDecimal(it.exact.numerator) else it.decimal }
                val trig = if (e.name in setOf("sin","cos","tan")) trigProof(e.name,args[0]) else null
                val perfectRoot = if (e.name == "root" && args[0].exact != null && args[1].exact != null)
                    ProvenMath.root(args[0].exact!!,args[1].exact!!) else null
                if (trig != null) trig else if (perfectRoot != null) exact(perfectRoot) { error("radice perfetta") } else {
                val computed = call(e.name, values)
                // MCD calcola l'intero esatto, e per i risultati piccoli anche le operazioni combinatorie
                // e mcm non hanno subito arrotondamento (meno di 34 cifre significative).
                val proved = if (integerFunction && args.all { it.exact != null } &&
                    (e.name == "gcd" || MathSupport.exponentOf(computed) < 33)) RationalMath.decimal(computed) else null
                val logarithm = when {
                    e.name == "log" && args.size == 2 && args[0].exact != null && args[1].exact != null -> ProvenMath.logarithm(args[0].exact!!,args[1].exact!!,computed)
                    e.name == "log" && args.size == 1 && args[0].exact != null -> ProvenMath.logarithm(RationalMath.decimal(BigDecimal.TEN)!!,args[0].exact!!,computed)
                    e.name == "ln" && args[0].exact == RationalMath.ONE -> RationalMath.ZERO
                    else -> null
                }
                exact(proved ?: logarithm) { computed }
                }
            }
        }
    }

    private fun call(name: String, args: List<BigDecimal>): BigDecimal {
        val x = args[0]
        return when (name) {
            "sin", "cos", "tan" -> MathSupport.trig(name, x, angleUnit, preciseRadians = trackExact)
            "asin", "acos", "atan" -> MathSupport.inverseTrig(name, x, angleUnit)
            "ln" -> MathSupport.logarithm(name, x)
            "log" -> if (args.size == 1) MathSupport.logarithm(name, x) else MoreMath.logBase(x, args[1])
            "abs" -> x.abs()
            "root" -> MoreMath.root(x, args[1])
            "ncr" -> MoreMath.combinations(x, args[1], budget)
            "npr" -> MoreMath.permutations(x, args[1], budget)
            "gcd" -> MoreMath.gcd(args)
            "lcm" -> MoreMath.lcm(args)
            else -> throw CalcException(CalcError.SYNTAX)
        }
    }
}
