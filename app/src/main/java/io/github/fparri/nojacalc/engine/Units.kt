package io.github.fparri.nojacalc.engine

import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import java.math.RoundingMode

/** Le grandezze del convertitore, nell'ordine in cui compaiono. */
enum class Quantity {
    LENGTH, AREA, VOLUME, MASS, TIME, SPEED, TEMPERATURE, ANGLE, DENSITY, PRESSURE, ENERGY, POWER, PREFIX
}

/**
 * Un'unità di misura: quanto vale nell'unità di base della sua grandezza ([factor]), con i nomi
 * in italiano e in inglese. I fattori sono esatti (decimali finiti), tranne il radiante che contiene π.
 * @property imperial unità anglosassone (miglio, libbra, °F…), mostrata dopo quelle del sistema metrico.
 */
class MeasureUnit(
    val id: String,
    val symbol: String,
    val italian: String,
    val english: String,
    val factor: BigDecimal,
    val imperial: Boolean = false,
    /** Simbolo in inglese, se diverso (giorno: g / d). */
    private val englishSymbol: String = symbol,
) {
    fun name(language: String) = if (language == "it") italian else english

    fun symbol(language: String) = if (language == "it") symbol else englishSymbol
}

/** Esito di una conversione: il valore, oppure una temperatura sotto lo zero assoluto. */
sealed interface Conversion {
    data class Value(val value: BigDecimal) : Conversion
    data object BelowAbsoluteZero : Conversion
}

object Units {
    private val MC = MathContext(34, RoundingMode.HALF_EVEN)

    private fun u(id: String, symbol: String, it: String, en: String, factor: String, imperial: Boolean = false, enSymbol: String = symbol) =
        MeasureUnit(id, symbol, it, en, BigDecimal(factor), imperial, enSymbol)

    /** Radiante in secondi d'arco: 648000/π. */
    private val RADIAN = BigDecimal(648000).divide(MathSupport.PI, MC)

    private val table: Map<Quantity, List<MeasureUnit>> = mapOf(
        // Base: metro.
        Quantity.LENGTH to listOf(
            u("km", "km", "chilometro", "kilometre", "1000"),
            u("hm", "hm", "ettometro", "hectometre", "100"),
            u("dam", "dam", "decametro", "decametre", "10"),
            u("m", "m", "metro", "metre", "1"),
            u("dm", "dm", "decimetro", "decimetre", "0.1"),
            u("cm", "cm", "centimetro", "centimetre", "0.01"),
            u("mm", "mm", "millimetro", "millimetre", "0.001"),
            u("um", "µm", "micrometro", "micrometre", "1E-6"),
            u("nm", "nm", "nanometro", "nanometre", "1E-9"),
            u("mi", "mi", "miglio", "mile", "1609.344", imperial = true),
            u("yd", "yd", "iarda", "yard", "0.9144", imperial = true),
            u("ft", "ft", "piede", "foot", "0.3048", imperial = true),
            u("in", "in", "pollice", "inch", "0.0254", imperial = true),
        ),
        // Base: metro quadrato. Le misure agrarie sono ettometro, decametro e metro quadrato.
        Quantity.AREA to listOf(
            u("km2", "km²", "chilometro quadrato", "square kilometre", "1E6"),
            u("hm2", "hm²", "ettometro quadrato", "square hectometre", "1E4"),
            u("ha", "ha", "ettaro", "hectare", "1E4"),
            u("dam2", "dam²", "decametro quadrato", "square decametre", "100"),
            u("a", "a", "ara", "are", "100"),
            u("m2", "m²", "metro quadrato", "square metre", "1"),
            u("ca", "ca", "centiara", "centiare", "1"),
            u("dm2", "dm²", "decimetro quadrato", "square decimetre", "0.01"),
            u("cm2", "cm²", "centimetro quadrato", "square centimetre", "1E-4"),
            u("mm2", "mm²", "millimetro quadrato", "square millimetre", "1E-6"),
        ),
        // Base: litro = decimetro cubo. Volume e capacità insieme: 1 dm³ = 1 L, 1 cm³ = 1 mL.
        Quantity.VOLUME to listOf(
            u("km3", "km³", "chilometro cubo", "cubic kilometre", "1E12"),
            u("hm3", "hm³", "ettometro cubo", "cubic hectometre", "1E9"),
            u("dam3", "dam³", "decametro cubo", "cubic decametre", "1E6"),
            u("m3", "m³", "metro cubo", "cubic metre", "1000"),
            u("hl", "hL", "ettolitro", "hectolitre", "100"),
            u("dal", "daL", "decalitro", "decalitre", "10"),
            u("dm3", "dm³", "decimetro cubo", "cubic decimetre", "1"),
            u("l", "L", "litro", "litre", "1"),
            u("dl", "dL", "decilitro", "decilitre", "0.1"),
            u("cl", "cL", "centilitro", "centilitre", "0.01"),
            u("cm3", "cm³", "centimetro cubo", "cubic centimetre", "0.001"),
            u("ml", "mL", "millilitro", "millilitre", "0.001"),
            u("mm3", "mm³", "millimetro cubo", "cubic millimetre", "1E-6"),
        ),
        // Base: grammo.
        Quantity.MASS to listOf(
            u("t", "t", "tonnellata", "tonne", "1E6"),
            u("q", "q", "quintale", "quintal", "1E5"),
            u("kg", "kg", "chilogrammo", "kilogram", "1000"),
            u("hg", "hg", "ettogrammo", "hectogram", "100"),
            u("dag", "dag", "decagrammo", "decagram", "10"),
            u("g", "g", "grammo", "gram", "1"),
            u("dg", "dg", "decigrammo", "decigram", "0.1"),
            u("cg", "cg", "centigrammo", "centigram", "0.01"),
            u("mg", "mg", "milligrammo", "milligram", "0.001"),
            u("lb", "lb", "libbra", "pound", "453.59237", imperial = true),
            u("oz", "oz", "oncia", "ounce", "28.349523125", imperial = true),
        ),
        // Base: secondo.
        Quantity.TIME to listOf(
            u("wk", "sett", "settimana", "week", "604800", enSymbol = "wk"),
            u("d", "g", "giorno", "day", "86400", enSymbol = "d"),
            u("h", "h", "ora", "hour", "3600"),
            u("min", "min", "minuto", "minute", "60"),
            u("s", "s", "secondo", "second", "1"),
            u("ms", "ms", "millisecondo", "millisecond", "0.001"),
        ),
        // Base: chilometro orario (così tutti i fattori sono decimali finiti: 1 m/s = 3,6 km/h).
        Quantity.SPEED to listOf(
            u("kmh", "km/h", "chilometri all'ora", "kilometres per hour", "1"),
            u("ms", "m/s", "metri al secondo", "metres per second", "3.6"),
            u("mmin", "m/min", "metri al minuto", "metres per minute", "0.06"),
            u("kms", "km/s", "chilometri al secondo", "kilometres per second", "3600"),
        ),
        // Base: grado Celsius (conversione con lo spostamento dello zero, vedi convert).
        Quantity.TEMPERATURE to listOf(
            u("c", "°C", "grado Celsius", "degree Celsius", "1"),
            u("k", "K", "kelvin", "kelvin", "1"),
            u("f", "°F", "grado Fahrenheit", "degree Fahrenheit", "1", imperial = true),
        ),
        // Base: secondo d'arco.
        Quantity.ANGLE to listOf(
            u("turn", "giro", "angolo giro", "full turn", "1296000", enSymbol = "turn"),
            u("deg", "°", "grado", "degree", "3600"),
            u("arcmin", "′", "primo", "arcminute", "60"),
            u("arcsec", "″", "secondo", "arcsecond", "1"),
            MeasureUnit("rad", "rad", "radiante", "radian", RADIAN),
        ),
        // Base: chilogrammo al metro cubo (= grammo al litro).
        Quantity.DENSITY to listOf(
            u("kgm3", "kg/m³", "chilogrammi al metro cubo", "kilograms per cubic metre", "1"),
            u("gl", "g/L", "grammi al litro", "grams per litre", "1"),
            u("kgdm3", "kg/dm³", "chilogrammi al decimetro cubo", "kilograms per cubic decimetre", "1000"),
            u("kgl", "kg/L", "chilogrammi al litro", "kilograms per litre", "1000"),
            u("gcm3", "g/cm³", "grammi al centimetro cubo", "grams per cubic centimetre", "1000"),
            u("gml", "g/mL", "grammi al millilitro", "grams per millilitre", "1000"),
        ),
        // Base: pascal.
        Quantity.PRESSURE to listOf(
            u("pa", "Pa", "pascal", "pascal", "1"),
            u("hpa", "hPa", "ettopascal", "hectopascal", "100"),
            u("kpa", "kPa", "chilopascal", "kilopascal", "1000"),
            u("mpa", "MPa", "megapascal", "megapascal", "1E6"),
            u("bar", "bar", "bar", "bar", "1E5"),
            u("mbar", "mbar", "millibar", "millibar", "100"),
            u("atm", "atm", "atmosfera", "atmosphere", "101325"),
            u("mmhg", "mmHg", "millimetro di mercurio", "millimetre of mercury", "133.322387415"),
        ),
        // Base: joule.
        Quantity.ENERGY to listOf(
            u("j", "J", "joule", "joule", "1"),
            u("kj", "kJ", "chilojoule", "kilojoule", "1000"),
            u("mj", "MJ", "megajoule", "megajoule", "1E6"),
            u("wh", "Wh", "wattora", "watt-hour", "3600"),
            u("kwh", "kWh", "chilowattora", "kilowatt-hour", "3.6E6"),
            u("cal", "cal", "caloria", "calorie", "4.184"),
            u("kcal", "kcal", "chilocaloria", "kilocalorie", "4184"),
            u("ev", "eV", "elettronvolt", "electronvolt", "1.602176634E-19"),
        ),
        // Base: watt.
        Quantity.POWER to listOf(
            u("gw", "GW", "gigawatt", "gigawatt", "1E9"),
            u("mw", "MW", "megawatt", "megawatt", "1E6"),
            u("kw", "kW", "chilowatt", "kilowatt", "1000"),
            u("w", "W", "watt", "watt", "1"),
            u("mlw", "mW", "milliwatt", "milliwatt", "0.001"),
            u("cv", "CV", "cavallo vapore", "metric horsepower", "735.49875"),
        ),
        // Prefissi del Sistema Internazionale, da giga a nano.
        Quantity.PREFIX to listOf(
            u("giga", "G", "giga", "giga", "1E9"),
            u("mega", "M", "mega", "mega", "1E6"),
            u("kilo", "k", "chilo", "kilo", "1000"),
            u("hecto", "h", "etto", "hecto", "100"),
            u("deca", "da", "deca", "deca", "10"),
            u("one", "–", "unità", "unit", "1"),
            u("deci", "d", "deci", "deci", "0.1"),
            u("centi", "c", "centi", "centi", "0.01"),
            u("milli", "m", "milli", "milli", "0.001"),
            u("micro", "µ", "micro", "micro", "1E-6"),
            u("nano", "n", "nano", "nano", "1E-9"),
        ),
    )

    fun of(quantity: Quantity): List<MeasureUnit> = table.getValue(quantity)

    fun find(quantity: Quantity, id: String?): MeasureUnit? = of(quantity).firstOrNull { it.id == id }

    /** Unità di partenza proposta per ogni grandezza. */
    fun default(quantity: Quantity): MeasureUnit = when (quantity) {
        Quantity.LENGTH -> find(quantity, "m")
        Quantity.AREA -> find(quantity, "m2")
        Quantity.VOLUME -> find(quantity, "l")
        Quantity.MASS -> find(quantity, "kg")
        Quantity.TIME -> find(quantity, "h")
        Quantity.SPEED -> find(quantity, "kmh")
        Quantity.TEMPERATURE -> find(quantity, "c")
        Quantity.ANGLE -> find(quantity, "deg")
        Quantity.DENSITY -> find(quantity, "gcm3")
        Quantity.PRESSURE -> find(quantity, "atm")
        Quantity.ENERGY -> find(quantity, "kcal")
        Quantity.POWER -> find(quantity, "kw")
        Quantity.PREFIX -> find(quantity, "kilo")
    }!!

    private val KELVIN_OFFSET = BigDecimal("273.15")
    private val NINE_FIFTHS = BigDecimal("1.8")
    private val THIRTY_TWO = BigDecimal(32)

    /** [value] espresso in [from] convertito in [to], della stessa grandezza [quantity]. */
    fun convert(quantity: Quantity, value: BigDecimal, from: MeasureUnit, to: MeasureUnit): Conversion {
        if (quantity == Quantity.TEMPERATURE) {
            val celsius = when (from.id) {
                "k" -> value - KELVIN_OFFSET
                "f" -> (value - THIRTY_TWO).divide(NINE_FIFTHS, MC)
                else -> value
            }
            // Sotto lo zero assoluto (0 K) la temperatura non esiste.
            if (celsius + KELVIN_OFFSET < BigDecimal.ZERO) return Conversion.BelowAbsoluteZero
            val result = when (to.id) {
                "k" -> celsius + KELVIN_OFFSET
                "f" -> celsius * NINE_FIFTHS + THIRTY_TWO
                else -> celsius
            }
            return Conversion.Value(result.round(MC))
        }
        if (from === to) return Conversion.Value(value)
        return Conversion.Value(value.multiply(from.factor).divide(to.factor, MC))
    }

    /**
     * Durata in secondi scomposta come sull'orologio: (ore, minuti, secondi). I secondi possono avere
     * decimali; null per le durate negative o troppo grandi per essere utili (oltre un milione di ore).
     */
    fun hoursMinutesSeconds(seconds: BigDecimal): Triple<BigInteger, Int, BigDecimal>? = sexagesimal(seconds)

    /** Angolo in secondi d'arco scomposto in gradi, primi e secondi (12° 30′ 15″). */
    fun degreesMinutesSeconds(arcseconds: BigDecimal): Triple<BigInteger, Int, BigDecimal>? = sexagesimal(arcseconds)

    private fun sexagesimal(total: BigDecimal): Triple<BigInteger, Int, BigDecimal>? {
        if (total.signum() < 0 || total >= BigDecimal("3.6E9")) return null
        // Arrotondato a 6 decimali: 0,1 h = 6 min, non 5 min 59,999… s.
        val rounded = total.setScale(6, RoundingMode.HALF_EVEN)
        val units = rounded.toBigInteger()
        val (big, rest) = units.divideAndRemainder(BigInteger.valueOf(3600))
        val (minutes, wholeSeconds) = rest.divideAndRemainder(BigInteger.valueOf(60))
        val seconds = BigDecimal(wholeSeconds).add(rounded.subtract(BigDecimal(units))).stripTrailingZeros()
        return Triple(big, minutes.toInt(), if (seconds.signum() == 0) BigDecimal.ZERO else seconds)
    }
}
