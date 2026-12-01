package io.github.fparri.nojacalc.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class ClipboardNumbersTest {
    private fun it(text: String) = ClipboardNumbers.extract(text, ',')

    @Test
    fun numbersWrittenByPeople() {
        assertEquals(listOf("1234.5"), it("Totale: 1.234,50 €"))
        assertEquals(listOf("1234.5"), it("Total: 1,234.50 $"))
        assertEquals(listOf("2.5"), it("2,5 kg"))
        assertEquals(listOf("2.5"), it("2.5 kg")) // un solo punto senza tre cifre dopo: decimale
        assertEquals(listOf("1234"), it("1.234 abitanti"))
        assertEquals(listOf("1234567"), it("1.234.567"))
        assertEquals(listOf("1234567"), it("1 234 567"))
        assertEquals(listOf("-5"), it("temperatura −5 °C"))
        assertEquals(listOf("12", "7"), it("pagina 12, esercizio 7"))
    }

    @Test
    fun formulasFirst() {
        assertEquals(listOf("3*(2+1)", "3", "2", "1"), it("Calcola 3 × (2 + 1)"))
        assertEquals(listOf("12/4", "12", "4"), it("12 : 4"))
        assertEquals("3.5*2", it("3,5 x 2 =")[0])
    }

    @Test
    fun nothingUseful() {
        assertEquals(emptyList<String>(), it("ciao a tutti"))
        assertEquals(listOf("1", "2", "3", "4"), it("1 2 3 4 5 6"))
    }

    @Test
    fun englishPhone() {
        assertEquals(listOf("1.234"), ClipboardNumbers.extract("1.234", '.'))
        assertEquals(listOf("1234"), ClipboardNumbers.extract("1,234", '.'))
    }

    @Test
    fun datesTimesAndPhonesAreSkipped() {
        assertEquals(emptyList<String>(), it("Verifica il 30/11/2026"))
        assertEquals(emptyList<String>(), it("scadenza 2026-11-30"))
        assertEquals(emptyList<String>(), it("ore 23:40"))
        assertEquals(emptyList<String>(), it("chiamami al +39 347 123 4567"))
        assertEquals(emptyList<String>(), it("347 123 4567"))
        assertEquals(emptyList<String>(), it("02-1234-5678"))
        assertEquals(listOf("3*4", "3", "4"), it("dalle 8:30 alle 10:15, poi 3 × 4"))
        // Restano: frazioni, divisioni con i due punti staccati, migliaia con gli spazi.
        assertEquals(listOf("3/4", "3", "4"), it("3/4"))
        assertEquals(listOf("12/4", "12", "4"), it("12 : 4"))
        assertEquals(listOf("1234567"), it("1 234 567 abitanti"))
    }
}
