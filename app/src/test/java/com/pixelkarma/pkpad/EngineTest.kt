package com.pixelkarma.pkpad

import org.junit.Assert.*
import org.junit.Test

class EngineTest {
    @Test fun checkbook() {
        assertEquals(listOf("0","2,500","2,500","1,750","1,200","550","300","250","100","150","150","150","0"),
            calculate(sample).filter { it.input.isNotBlank() }.map { it.display })
    }
    @Test fun compoundAssignments() {
        val text = "x = 100\nx+=10%\nx -= 2 + 3\nx −= 5\nx"
        val old = calculate(text)
        assertEquals(listOf("100","110","105","100","100"),old.map { it.display })
        assertEquals("210",calculate(text.replace("100","200"),previous = old).last().display)
        assertEquals("Unknown",calculate("x += 3").single().error)
        assertEquals("Reserved",calculate("sin -= 1").single().error)
    }
    @Test fun expressions() {
        mapOf("100 + 10%" to "110", "200 - 20%" to "160", "20% of 50" to "10",
            "2^3^2" to "512", "-2^2" to "-4", "sin(30)" to "0.5", "5!" to "120",
            "sqrt(81) + log(100)" to "11", "0.1 + 0.2" to "0.3", "2 < 3" to "true",
            "1 ft to in" to "12 in", "32 F to C" to "0 °C", "1 GiB to MiB" to "1,024 MiB",
            "90 km/h to m/s" to "25 m/s", "1/3" to "0.3333333333").forEach { (s, expected) ->
            assertEquals(s, expected, calculate(s).single().display)
        }
        assertEquals("Reserved", calculate("sin = 1").single().error)
        assertTrue(calculate("1 / 0").single().error.isNotBlank())
    }
    @Test fun dependencies() {
        val text = "t = 500\np = t × .7\np = p - 30\np usd to cad\n@3 + @1"
        val old = calculate(text, Options(rates = mapOf("CAD" to "1.38816")))
        assertEquals("444.2112 CAD", old[3].display)
        assertEquals("820", old.last().display)
        assertEquals(old[3], calculate(text + "\ncomment", previous = old)[3])
        val changed = calculate(text.replace("500","100"), previous = old)
        assertEquals("140", changed.last().display)
        assertEquals("No rate", changed[3].error)
    }
}

class NoteTest {
    @Test fun conversions() {
        val o = Options(rates = mapOf("CAD" to "1.25"), digits = 2)
        assertEquals("125 CAD", calculate("100 USD to",o).single().display)
        assertEquals("80 USD", calculate("$100 to usd",o).single().display)
        assertEquals("125 CAD", calculate("US$100 to CA$",o).single().display)
        assertEquals("0.33", calculate("1/3",o).single().display)
        assertEquals("1", calculate("x=1/3\nx*3",o).last().display)
        for (unit in measures) for (alias in unit.names) {
            val r = calculate("1 $alias to "+unit.symbol).single()
            assertEquals(alias,"1 "+unit.symbol,r.display)
        }
    }
    @Test fun insertedLines() {
        val o = Options(rates = mapOf("CAD" to "1.25"))
        val old = calculate("a = 5\n100 usd to cad\n@1",o)
        val shifted = calculate("7\na = 5\n100 usd to cad\n@1", previous = old)
        assertEquals("125 CAD",shifted[2].display)
        assertEquals("7",shifted[3].display)
        assertEquals("Unknown",calculate("x = a",previous = calculate("a = 5\nx = a")).single().error)
    }
    @Test fun historyAndExport() {
        val n = Note(1,"Test",calculate("x = 1500\n@1 * 3\nA note"))
        assertEquals("4,500",n.result)
        assertEquals(0,n.match("1500"))
        assertEquals(1,n.match("4500"))
        assertEquals(2,n.match("NOTE"))
        assertTrue(n.export(true).contains("\"'@1 * 3\",\"4,500\""))
        assertTrue(n.export(false).contains("x = 1500  1,500"))
        assertEquals(n.result,n.copy(title = "").heading)
    }
}

class EditingTest {
    @Test fun incrementalMatchesFreshEvaluation() {
        val random = kotlin.random.Random(28)
        val choices = listOf("a=2","a=5","b=a*3","b=1","a=b+1","@1","@2 + @3","a+b","b","a","","notes","a=0")
        val text = mutableListOf<String>()
        var old = emptyList<Line>()
        repeat(500) {
            when {
                text.isEmpty() || random.nextInt(3)==0 -> text.add(random.nextInt(text.size+1),choices.random(random))
                random.nextBoolean() -> text.removeAt(random.nextInt(text.size))
                else -> text[random.nextInt(text.size)] = choices.random(random)
            }
            val input = text.joinToString("\n")
            val result = calculate(input,previous = old)
            assertEquals(old.map { it.input }.toString(),calculate(input),result)
            old = result
        }
    }
    @Test fun guideExamplesAreValid() {
        for (entry in manual) for (l in calculate(entry.example,Options(rates = mapOf("CAD" to "1.4")))) {
            assertEquals(l.input,"",l.error)
            if (l.input.isNotBlank()) assertTrue(l.input,l.display.isNotEmpty())
        }
    }
}

class PreferenceTest {
    @Test fun editableConstants() {
        val edited = Options(constants = mapOf("pi" to "3", "tax" to "5%"))
        assertEquals("6",calculate("π * 2",edited).single().display)
        assertEquals("5",calculate("100 * tax",edited).single().display)
        assertEquals("7",calculate("pi = 7",edited.copy(constants = emptyMap())).single().display)
    }
    @Test fun manualRatesTakePriorityUntilRemoved() {
        val custom = Options(rates = mapOf("CAD" to "1.3"),manualRates = mapOf("CAD" to "1.5","EUR" to "0.75"))
        assertEquals("150 CAD",calculate("100 usd to cad",custom).single().display)
        assertEquals("200 CAD",calculate("€100 to cad",custom).single().display)
        assertEquals("130 CAD",calculate("100 usd to cad",custom.copy(manualRates = emptyMap())).single().display)
        assertEquals("No rate",calculate("100 usd to cad").single().error)
    }
    @Test fun guideListsEveryMeasurement() {
        val groups = manual.filter { it.group == "Convert" }.associateBy { it.name }
        assertEquals(measures.map { it.group }.toSet() + "Measurements",groups.keys)
        for (m in measures) assertTrue(groups.getValue(m.group).detail.lines().contains(m.names.joinToString(" · ")))
    }
}
