package com.pixelkarma.pkpad

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Test

class KeyboardTest {
    @Test fun lettersAreComplete() {
        val keys = letterRows.joinToString("")
        assertEquals(('a'..'z').toList(), keys.filter { it.isLetter() }.toList().sorted())
    }

    @Test fun backspaceHandlesCursorSelectionAndUnicode() {
        fun check(text: String, selection: TextRange, expected: String, cursor: Int) {
            val result = erase(TextFieldValue(text, selection))
            assertEquals(expected,result.text)
            assertEquals(TextRange(cursor),result.selection)
        }
        check("usd", TextRange(0), "usd", 0)
        check("usdd", TextRange(3), "usd", 2)
        check("usd to cad", TextRange(6,3), "usd cad", 3)
        check("a😀b", TextRange(3), "ab", 1)
    }
}

class ShiftTest {
    @Test fun singleTapShiftsOneLetter() {
        val once = Shift.Lower.tap(false)
        assertEquals(Shift.Once,once)
        assertEquals(Shift.Lower,once.afterLetter())
        assertEquals(Shift.Lower,once.tap(false))
    }

    @Test fun doubleTapLocksUntilTappedAgain() {
        val locked = Shift.Lower.tap(false).tap(true)
        assertEquals(Shift.Locked,locked.afterLetter().afterLetter().afterLetter())
        assertEquals(Shift.Lower,locked.tap(false))
    }
}

class FunctionInsertionTest {
    @Test fun emptyArgumentPlacesCursorBetweenParentheses() {
        for (name in functions.keys) {
            val result = insertFunction(TextFieldValue("a=+1",TextRange(2)),name)
            assertEquals("a=$name()+1",result.text)
            assertEquals(TextRange(3+name.length),result.selection)
        }
    }

    @Test fun wrapSelectionInEitherDirection() {
        for (range in listOf(TextRange(2,5),TextRange(5,2))) {
            val result = insertFunction(TextFieldValue("x=2+3*4",range),"sqrt")
            assertEquals("x=sqrt(2+3)*4",result.text)
            assertEquals(TextRange(11),result.selection)
        }
    }

    @Test fun digitsAreOnTop() = assertEquals("1234567890",letterRows.first())
}
