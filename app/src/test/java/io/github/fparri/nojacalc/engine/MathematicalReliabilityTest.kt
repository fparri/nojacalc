package io.github.fparri.nojacalc.engine

import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal

class MathematicalReliabilityTest {
    private fun eval(text: String, unit: AngleUnit = AngleUnit.DEGREES) =
        evaluateDetailed(text,unit) as EvalResult.Success
    private fun fraction(text: String, expected: String, unit: AngleUnit = AngleUnit.DEGREES) =
        assertEquals(text, expected,RationalMath.encode(eval(text,unit).exact))
    private fun relative(text: String, expected: String) {
        val reference=BigDecimal(expected)
        val actual=eval(text).value
        assertTrue("$text = $actual",actual.subtract(reference).abs() < reference.abs().multiply(BigDecimal("1E-29")))
        assertNull(eval(text).exact)
    }

    @Test fun nearQuadrants() {
        relative("sin(180+1E-31)","-1.745329251994329576923690768488613E-33")
        relative("tan(90+1E-29)","-5.729577951308232087679815481410517E30")
        relative("sin(180+1E-100)","-1.745329251994329576923690768488613E-102")
        fraction("sin(180)","0/1")
        assertEquals(CalcError.UNDEFINED,(evaluateDetailed("tan(90)") as EvalResult.Failure).error)
        assertEquals(CalcError.UNDEFINED,(evaluateDetailed("tan(π/2)",AngleUnit.RADIANS) as EvalResult.Failure).error)
    }

    @Test fun schoolProvenance() {
        fraction("sin(30)","1/2")
        fraction("cos(60)","1/2")
        fraction("tan(45)","1/1")
        fraction("sin(-30)","-1/2")
        fraction("sin(390)","1/2")
        fraction("cos(π/3)","1/2",AngleUnit.RADIANS)
        fraction("sin(π/6)","1/2",AngleUnit.RADIANS)
        fraction("√2*√2","2/1")
        fraction("√2-√2","0/1")
        fraction("(√2)^2","2/1")
        fraction("√8/√2","2/1")
        fraction("root(3;-8)","-2/1")
        fraction("root(-3;8)","1/2")
        fraction("root(3;8/27)","2/3")
        fraction("log(2;8)","3/1")
        fraction("log(8;2)","1/3")
        assertNull(eval("log(2;3)").exact)
        assertNull(eval("root(3;2)").exact)
        assertNull(eval("sin(31)").exact)
        assertNull(eval("sin(31)").rootOf)
        assertEquals("8/1",RationalMath.encode(eval("√2+√2").rootOf))
        assertEquals("3/4",RationalMath.encode(eval("sin(60)").rootOf))
        assertEquals("3/2",RationalMath.encode(eval("3π/2").piMultiple))
        assertEquals("0/1",RationalMath.encode(eval("π-π").exact))
        val formatter=SolutionFormatter(DisplayFormatter())
        assertTrue(formatter.calculator(eval("-√2"),true).second)
        assertTrue(formatter.calculator(eval("3π/2"),true).second)
        assertFalse(formatter.calculator(eval("3π/2"),false).second)
    }

    @Test fun historyAndAsyncSnapshot() {
        val session=CalculatorSession(deferredPreview=true)
        session.editExpression("sin(30)")
        val old=session.completionRequest()
        session.toggleAngleUnit()
        assertNull(session.acceptCompletion(old,old.compute()))
        session.toggleAngleUnit()
        val current=session.completionRequest()
        assertEquals(true,session.acceptCompletion(current,current.compute()))
        assertEquals(1,session.history.size)
        assertNull(session.acceptCompletion(current,current.compute()))
        assertEquals(AngleUnit.DEGREES, session.history.first().angle)
        session.toggleAngleUnit()
        session.editHistory(session.history.first())
        assertEquals(AngleUnit.DEGREES,session.angleUnit)

        session.editExpression("√2")
        session.onKey(CalcKey.Equals)
        val entry=session.history.first()
        session.onKey(CalcKey.Clear)
        session.useHistoryValue(entry)
        session.editExpression("@^2")
        session.onKey(CalcKey.Equals)
        assertEquals("2/1",RationalMath.encode(session.calc.ansExact))
        session.editExpression("π/6")
        session.onKey(CalcKey.Equals)
        val pi=session.history.first()
        assertEquals(pi.piMultiple,RationalMath.restorePi(RationalMath.encode(pi.piMultiple),pi.raw!!.toBigDecimal()))
        session.toggleAngleUnit()
        session.editExpression("sin(@)")
        session.onKey(CalcKey.Equals)
        assertEquals("1/2",RationalMath.encode(session.calc.ansExact))
        assertNull(RationalMath.restorePi("1/6",BigDecimal.ZERO))
        session.editHistory(entry)
        assertEquals(AngleUnit.RADIANS,session.angleUnit)
    }

    @Test fun newHelpExamples() {
        fraction("sin(30)","1/2")
        fraction("3/4*12","9/1")
        fraction("√(3^2+4^2)","5/1")
        fraction("2^2","4/1")
        val unit=Units.convert(Quantity.LENGTH,BigDecimal("2.5"),Units.find(Quantity.LENGTH,"km")!!,Units.find(Quantity.LENGTH,"m")!!) as Conversion.Value
        assertEquals(0,unit.value.compareTo(BigDecimal("2500")))
    }
}
