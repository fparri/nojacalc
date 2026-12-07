package io.github.fparri.nojacalc.engine
import java.math.BigDecimal
import org.junit.Assert.*
import org.junit.Test
class StatisticsTest {
 private fun row(x:String,f:Long=1)=Statistics.Observation(BigDecimal(x),f)
 private fun eq(x:String,y:BigDecimal)=assertEquals(0,BigDecimal(x).compareTo(y))
 @Test fun schoolExample(){val r=Statistics.calculate(listOf(row("5"),row("6",2),row("7")));assertEquals(4L,r.count);eq("24",r.sum);eq("6",r.mean);eq("6",r.median);eq("6",r.modes.single());eq("0.5",r.variance);eq("2",r.range);eq("5",r.minimum);eq("7",r.maximum);eq("50",r.frequencies[1].percent);eq("0.5",r.frequencies[1].relative);assertEquals(3L,r.frequencies[1].cumulative);assertTrue(r.deviation.subtract(BigDecimal("0.7071067811865475244008443621048490")).abs()<BigDecimal("1E-33"))}
 @Test fun duplicates(){val r=Statistics.calculate(listOf(row("-2.0"),row("-2.00",2),row("4"),row("999",0)));assertEquals(2,r.frequencies.size);eq("-0.5",r.mean);eq("-2",r.median);eq("6.75",r.variance);assertEquals(3L,r.frequencies.first().count)}
 @Test fun modes(){val r=Statistics.calculate(listOf(row("1",2),row("2"),row("4",2),row("8")));eq("3",r.median);assertEquals(listOf("1","4"),r.modes.map{it.toPlainString()})}
 @Test fun constant(){val r=Statistics.calculate(listOf(row("-12",5)));eq("0",r.variance);eq("0",r.deviation);eq("-12",r.modes.single());assertTrue(Statistics.calculate(listOf(row("1"),row("2"))).modes.isEmpty())}
 @Test fun cancellation(){val r=Statistics.calculate(listOf(row("100000000000000000000000000000000000000000001"),row("100000000000000000000000000000000000000000003")));eq("1",r.variance);eq("1",r.deviation);eq("2",r.range)}
 @Test fun hugeFrequencies(){val r=Statistics.calculate(List(200){row(if(it%2==0) "-1" else "1",1_000_000_000)});assertEquals(200_000_000_000L,r.count);eq("0",r.mean);eq("1",r.variance);assertEquals(r.count,r.frequencies.last().cumulative)}
 @Test fun input(){eq("-0.125",Statistics.parseValue("−0,125")!!);eq("1000",Statistics.parseValue("1E3")!!);for(x in listOf("","1,2.3","NaN","1E999999999","2/3"))assertNull(Statistics.parseValue(x));for(r in listOf(emptyList(),listOf(row("1",0)),listOf(row("1",-1)),listOf(row("1",1_000_000_001))))assertTrue(runCatching{Statistics.calculate(r)}.exceptionOrNull() is IllegalArgumentException)}
}
