package com.pixelkarma.pkpad

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Test

class LineFormatTest {
    @Test fun normalizesExpressions() {
        mapOf("a=5" to "a = 5", "b  +=2*-3" to "b += 2 * -3",
            "p−=30%" to "p −= 30%", "x=-1e-3+sin(-2)" to "x = -1e-3 + sin(-2)",
            "@1>=@2" to "@1 >= @2", "a=(2+3)^2 // x=y" to "a = (2 + 3) ^ 2 // x=y",
            "  90km/h    to   m/s " to "90 km/h to m/s",
            "price= US$  25   to cad" to "price = US$25 to cad",
            "a= sqrt ( ( 3 +4 ) *  2 )" to "a = sqrt((3 + 4) * 2)",
            "n=5 !+ 20 % of - 100" to "n = 5! + 20% of -100",
            "10  %   //  keep  this" to "10% //  keep  this").forEach { (input,expected) ->
            assertEquals(expected,spacedExpression(input))
            assertEquals(expected,spacedExpression(expected))
        }
    }

    @Test fun formattingPreservesExamplesAndAnswers() {
        val options = Options(rates = mapOf("CAD" to "1.4"))
        for (example in manual.map { it.example } + sample + functions.keys.map { "x= $it ( 1 )" }) {
            val original = calculate(example, options)
            val formatted = original.joinToString("\n") { if (it.raw.isEmpty()) it.input else spacedExpression(it.input) }
            val after = calculate(formatted, options)
            assertEquals(original.map { it.copy(input = "") },after.map { it.copy(input = "") })
        }
    }

    @Test fun enterKeepsSavedAnswerAndMovesCursor() {
        val text = "a=5\nx=a*2 usd to cad"
        val saved = calculate(text, Options(rates = mapOf("CAD" to "1.4")))
        val before = TextFieldValue(text,TextRange(text.length))
        val after = TextFieldValue(text+"\n",TextRange(text.length+1))
        val (edited,rows) = formatEnter(before,after,calculate(after.text,previous = saved))
        assertEquals("a=5\nx = a * 2 usd to cad\n",edited.text)
        assertEquals(TextRange(edited.text.length),edited.selection)
        assertEquals(edited.text,Note(1,lines = rows).text)
        assertEquals("14 CAD",rows[1].display)
    }

    @Test fun leaveProseAndMidLineEditsAlone() {
        for ((text,pos) in listOf("check-in" to 8,"a=55" to 3)) {
            val before = TextFieldValue(text,TextRange(pos))
            val after = TextFieldValue(text.replaceRange(pos,pos,"\n"),TextRange(pos+1))
            assertEquals(after,formatEnter(before,after,calculate(after.text)).first)
        }
    }
}

class ModuloTest {
    @Test fun percentAndRemainderStayDistinct() {
        for ((input,answer) in mapOf("10 % 2" to "0", "11  %   3" to "2", "x=2+11 % 3*4" to "10",
            "10%" to "0.1", "100+10%" to "110", "10 % of 30" to "3", "15 % (2+2)" to "3")) {
            assertEquals(input,answer,calculate(input).single().display)
            assertEquals(input,answer,calculate(spacedExpression(input)).single().display)
        }
        assertEquals("x = 11 % 3",spacedExpression("x=11  %  3"))
        assertEquals("Invalid",calculate("1 % 0").single().error)
    }
}
