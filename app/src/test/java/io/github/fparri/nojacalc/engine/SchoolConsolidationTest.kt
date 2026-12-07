package io.github.fparri.nojacalc.engine
import java.math.BigDecimal
import org.junit.Assert.*
import org.junit.Test
class SchoolConsolidationTest {
 private fun study(e:String)=FunctionStudy.study(UserFunction(e,AngleUnit.RADIANS),BigDecimal("-10"),BigDecimal("10"))
 @Test fun fractionalHole(){val s=study("(3X-1)/(3X-1)");assertEquals(2,s.domain.intervals.size);assertFalse(s.domain.intervals[0].high!!.closed);assertTrue(s.domain.intervals[0].high!!.value.subtract(BigDecimal.ONE.divide(BigDecimal(3),MathSupport.MC)).abs()<BigDecimal("1E-32"));assertEquals(1,s.holes.size);assertTrue(s.vertical.isEmpty())}
 @Test fun irrationalHoles(){val s=study("(X^2-2)/(X^2-2)");assertEquals(3,s.domain.intervals.size);assertEquals(2,s.holes.size);assertTrue(s.vertical.isEmpty());assertFalse(s.domain.intervals[1].low!!.closed);assertFalse(s.domain.intervals[1].high!!.closed)}
 @Test fun isolatedDomain(){val i=study("√(-X^2)").domain.intervals.single();assertTrue(i.low!!.closed&&i.high!!.closed);assertEquals(0,i.low!!.value.signum());assertEquals(0,i.high!!.value.signum())}
 @Test fun zeroPowerNotExcluded(){assertTrue(study("1/X^0").domain.isAll)}
 @Test fun polynomialOutsideSearchRange(){val r=FreeEquation.solve("X","10000000",AngleUnit.DEGREES) as FreeSolution.Roots;assertTrue(r.structural);assertEquals(0,BigDecimal("10000000").compareTo(r.roots.single()));val(l,b)=r.checks.single();assertEquals(0,l!!.compareTo(b!!))}
 @Test fun quadraticDirectAndConstant(){val r=FreeEquation.solve("X^2-5X+6","0",AngleUnit.DEGREES) as FreeSolution.Roots;assertTrue(r.structural);assertEquals(listOf("2","3"),r.roots.map{it.toPlainString()});val no=FreeEquation.solve("1","2",AngleUnit.DEGREES) as FreeSolution.Roots;assertTrue(no.structural&&no.roots.isEmpty())}
 @Test fun literalDoesNotBecomePeriodOrRadical(){
     val formatter=SolutionFormatter(DisplayFormatter('.', ','))
     val x=BigDecimal("0.333333333333333333334")
     assertFalse(formatter.value(x,true,literal=x.toPlainString()).contains("/"))
     assertFalse(formatter.value(x,false,literal=x.toPlainString()).contains("\u0305"))
     assertEquals("3/4",formatter.value(BigDecimal("0.75"),true,literal="0.75"))
 }
 @Test fun overflowWithoutSignDoesNotInventInfinity(){
     val f=UserFunction("-e^(1000000000+X)",AngleUnit.RADIANS)
     assertEquals(LimitResult.Undetermined,FunctionLimits.limit(f,BigDecimal.ZERO,LimitSide.RIGHT))
 }
}
