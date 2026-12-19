package com.pixelkarma.pkpad

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

private val binaryOperators = assignments + setOf(
    MODULO, "+", "-", "−", "*", "×", "/", "÷", "^", "<", ">", "<=", ">=", "==", "!="
)

internal fun spacedExpression(input: String): String {
    val code = input.substringBefore("//")
    val words = mathTokens(code)
    if (words.isEmpty() || words.size > 200) return input
    val out = StringBuilder()
    var operandExpected = true
    var attachNext = true
    for ((i, word) in words.withIndex()) {
        val unary = operandExpected && (word == "+" || word == "-" || word == "−")
        val call = (word.lowercase() in functions || word == "√") && words.getOrNull(i+1) == "("
        val prefix = operandExpected && word.last() in "$€£¥"
        val postfix = word == ")" || word == "%" || word == "!"
        if (!attachNext && !postfix) out.append(' ')
        out.append(word.trim())
        attachNext = unary || call || prefix || word == "("
        operandExpected = attachNext || word in binaryOperators || word.equals("of", true)
    }
    // Never merge tokens into a different operator, identifier or unit.
    if (mathTokens(out.toString()) != words) return input
    if (input.length > code.length) out.append(' ').append(input.substring(code.length))
    return out.toString()
}

// Only edit the completed row. Keep its saved answer, including historical exchange rates.
internal fun formatEnter(before: TextFieldValue, after: TextFieldValue, lines: List<Line>): Pair<TextFieldValue,List<Line>> {
    val cursor = before.selection.start
    if (!before.selection.collapsed || after.selection != TextRange(cursor + 1) ||
        after.text.length != before.text.length + 1 || after.text.getOrNull(cursor) != '\n' ||
        (cursor < before.text.length && before.text[cursor] != '\n') ||
        after.text.removeRange(cursor,cursor+1) != before.text) return after to lines

    val index = before.text.take(cursor).count { it == '\n' }
    val line = lines[index]
    if (line.raw.isEmpty() && line.error != "No rate") return after to lines
    val formatted = spacedExpression(line.input)
    val delta = formatted.length - line.input.length
    if (formatted == line.input || after.text.length + delta > 64000) return after to lines
    val text = after.text.replaceRange(cursor - line.input.length, cursor, formatted)
    val rows = lines.toMutableList()
    rows[index] = line.copy(input = formatted)
    return TextFieldValue(text, TextRange(cursor + 1 + delta)) to rows
}
