package com.pixelkarma.pkpad

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.*

data class Options(
    val digits: Int = 10, val grouping: Boolean = true, val degrees: Boolean = true,
    val constants: Map<String, String> = initialConstants, val rates: Map<String, String> = emptyMap(),
    val manualRates: Map<String, String> = emptyMap(),
    val aliases: Map<String, String> = mapOf("$" to "CAD", "US$" to "USD", "CA$" to "CAD", "€" to "EUR", "£" to "GBP", "¥" to "JPY"),
    val defaultCode: String = "CAD"
)

fun Options.rateFor(code: String) = if (code == "USD") "1" else manualRates[code] ?: rates[code]

data class Line(val input: String, val raw: String = "", val suffix: String = "", val display: String = "",
                val error: String = "") {
    val assignment by lazy {
        assignmentPattern.find(input)?.groupValues?.get(1)?.takeIf(::validName)
    }
}

val assignments = setOf("=", "+=", "-=", "−=")
private val assignmentPattern = Regex("""^\s*([a-zA-Z_][a-zA-Z_0-9]*)\s*[+−-]?=(?!=)""")
val token = Regex("""\d+(?:\.\d*)?(?:[Ee][+-]?\d+)?|\.\d+|@\d+|(?:km|ft|m)/s|km/h|°[CFcf]?|[a-zA-Z_µ]+\x24|[a-zA-Z_µ][a-zA-Z_0-9²³]*|[+−-]=|<=|>=|==|!=|\S""")
// A spaced percent between operands is an infix operator. Keep postfix percentages distinct.
internal const val MODULO = " % "
internal fun mathTokens(code: String): List<String> {
    val parts = token.findAll(code).take(201).toList()
    return parts.mapIndexed { i, match ->
        val pos = match.range.first
        val next = parts.getOrNull(i + 1)?.value
        if (match.value == "%" && pos > 0 && code[pos-1].isWhitespace() &&
            code.getOrNull(pos+1)?.isWhitespace() == true && next != null &&
            !next.equals("of",true) && next != ")") MODULO else match.value
    }
}

private val rounding = RoundingMode.HALF_UP

fun format(n: BigDecimal, settings: Options): String {
    val s = n.setScale(settings.digits, rounding).stripTrailingZeros().toPlainString()
    if (!settings.grouping) return s
    val whole = s.substringBefore('.')
    return whole.takeWhile { it == '-' } + whole.removePrefix("-").reversed().chunked(3)
        .joinToString(",").reversed() + s.drop(whole.length)
}

private fun factorial(n: BigDecimal): BigDecimal {
    val k = n.intValueExact()
    require(k in 0..500)
    return (2..k).fold(BigDecimal.ONE) { a, b -> a * b.toBigDecimal() }
}

private fun function(name: String, n: BigDecimal, degrees: Boolean): BigDecimal {
    val x = n.toDouble()
    val a = if (degrees) Math.toRadians(x) else x
    fun angle(v: Double) = if (degrees) Math.toDegrees(v) else v
    return when (name) {
        "sin" -> sin(a)
        "cos" -> cos(a)
        "tan" -> { require(abs(cos(a)) > 1e-15); tan(a) }
        "asin" -> angle(asin(x))
        "acos" -> angle(acos(x))
        "atan" -> angle(atan(x))
        "sqrt" -> sqrt(x)
        "cbrt" -> Math.cbrt(x)
        "ln" -> ln(x)
        "log" -> log10(x)
        "exp" -> exp(x)
        "factorial" -> return factorial(n)
        "abs" -> return n.abs()
        "round" -> return n.setScale(0, rounding)
        "floor" -> return n.setScale(0, RoundingMode.FLOOR)
        "ceil" -> return n.setScale(0, RoundingMode.CEILING)
        else -> error("Unknown function")
    }.toBigDecimal()
}

private class MissingRate : Exception()
private class Unknown : Exception()
private fun bounded(n: BigDecimal): BigDecimal {
    require(n.scale() in -1500..1500 && n.precision() <= 1600)
    return n
}

private class Parser(val t: List<String>, val vars: Map<String, BigDecimal>, val o: Options) {
    var pos = 0
    val next get() = t.getOrNull(pos).orEmpty()
    fun take() = t[pos++]
    fun eat(s: String): Boolean {
        if (!next.equals(s, true)) return false
        pos++
        return true
    }
    private fun atom(): BigDecimal {
        val word = take()
        val name = word.lowercase()
        val n = when {
            name == "-" || name == "−" -> -power()
            name == "+" -> power()
            name == "(" || name in functions || name == "√" -> {
                if (name != "(") require(eat("("))
                val v = sum()
                require(eat(")"))
                if (name == "(") v else function(if (name == "√") "sqrt" else name, v, o.degrees)
            }
            word.first().isDigit() || word.startsWith('.') -> bounded(word.toBigDecimal())
            else -> vars[word] ?: throw Unknown()
        }
        return when {
            eat("!") -> factorial(n)
            eat("%") -> n.movePointLeft(2)
            else -> n
        }
    }
    private fun power(): BigDecimal {
        val v = atom()
        if (!eat("^")) return v
        val e = power()
        require(e.abs() <= 1000.toBigDecimal())
        return bounded(if (e.stripTrailingZeros().scale() <= 0) v.pow(e.intValueExact(), mc)
            else v.toDouble().pow(e.toDouble()).toBigDecimal())
    }
    private fun product(): BigDecimal {
        var v = power()
        while (true) v = bounded(when {
            eat("*") || eat("×") || eat("of") -> v.multiply(power(), mc)
            eat(MODULO) -> v.remainder(power())
            eat("/") || eat("÷") -> v.divide(power(), mc)
            else -> return v
        })
    }
    private fun sum(): BigDecimal {
        var v = product()
        while (next in listOf("+", "-", "−")) {
            val add = take() == "+"
            val start = pos
            var delta = product()
            if (t[pos - 1] == "%" && pos - start == 2) delta = v.multiply(delta, mc)
            v = bounded(if (add) v + delta else v - delta)
        }
        return v
    }
    fun code(s: String): String? = o.aliases[s.uppercase()] ?: s.uppercase().takeIf { it in codes }
    fun rate(code: String) = o.rateFor(code)?.toBigDecimal() ?: throw MissingRate()

    fun parse(input: String): Line {
        val prefix = if (next.uppercase() in o.aliases && next.lastOrNull() in listOf('$','€','£','¥')) code(take()) else null
        var v = sum()
        var suffix = ""
        if (next in listOf("<", ">", "<=", ">=", "==", "!=")) {
            val op = take()
            val diff = v.compareTo(sum())
            require(pos == t.size)
            val yes = when (op) {
                "<" -> diff < 0
                ">" -> diff > 0
                "<=" -> diff <= 0
                ">=" -> diff >= 0
                "==" -> diff == 0
                else -> diff != 0
            }
            return Line(input, if (yes) "1" else "0", "bool", yes.toString())
        }
        if (next.isNotEmpty() || prefix != null) {
            val src = prefix ?: take()
            val convertTo = eat("to") || eat("in")
            val from = units[src.lowercase()]
            if (from != null && prefix == null) {
                val to = if (convertTo) requireNotNull(units[take().lowercase()]) else from
                v = convert(v, from, to)
                suffix = to.symbol
            } else {
                val a = code(src) ?: throw Unknown()
                val b = when {
                    convertTo && pos == t.size -> o.defaultCode
                    convertTo -> requireNotNull(code(take()))
                    else -> a
                }
                if (a != b) v = v.multiply(rate(b), mc).divide(rate(a), mc)
                suffix = b
            }
        }
        require(pos == t.size)
        return Line(input, bounded(v).toString(), suffix, format(v, o) + if (suffix.isBlank()) "" else " $suffix")
    }
}

fun calculate(text: String, o: Options = Options(), previous: List<Line> = emptyList()): List<Line> {
    val vars = mutableMapOf<String, BigDecimal>()
    for ((name, value) in o.constants) {
        val n = value.removeSuffix("%").toBigDecimal()
        vars[name] = if (value.endsWith('%')) n.movePointLeft(2) else n
    }
    vars["pi"]?.let { vars["π"] = it }
    vars["phi"]?.let { vars["φ"] = it }
    // Match unchanged trailing rows after insertions. References remain absolute.
    val inputs = text.lines()
    val shift = inputs.size - previous.size
    var tail = inputs.size
    if (shift != 0) {
        while (tail > 0 && previous.getOrNull(tail - 1 - shift)?.input == inputs[tail-1]) tail--
    }
    val dirty = mutableSetOf<String>()
    return inputs.mapIndexed { index, input ->
        val old = previous.getOrNull(if (index >= tail) index - shift else index)
        val original = previous.getOrNull(index)
        if (index == tail && shift < 0) {
            for (removed in previous.subList(tail, tail-shift)) removed.assignment?.let { dirty.add(it) }
        }
        val expr = input.substringBefore("//").trim()
        val tokens = if (old?.input == input && dirty.isEmpty()) emptyList()
            else mathTokens(expr)
        val op = tokens.getOrNull(1)
        val assignment = op in assignments
        val compound = assignment && op != "="
        val rhs = if (assignment) tokens.drop(2) else tokens
        val result = when {
            old?.input == input && rhs.none { it in dirty } && !(compound && tokens[0] in dirty) -> old
            expr.isBlank() -> Line(input)
            tokens.size > 200 -> Line(input, error = "Too long")
            assignment && (!validName(tokens[0]) || tokens[0] in o.constants) -> Line(input, error = "Reserved")
            else -> try {
                val parsed = Parser(rhs, vars, o).parse(input)
                if (!compound) parsed else {
                    val balance = vars[tokens[0]] ?: throw Unknown()
                    require(parsed.suffix != "bool")
                    val amount = parsed.raw.toBigDecimal()
                    val delta = if (rhs.size == 2 && rhs.last() == "%") balance.multiply(amount, mc) else amount
                    val total = bounded(if (op == "+=") balance + delta else balance - delta)
                    val label = if (parsed.suffix.isEmpty()) "" else " " + parsed.suffix
                    parsed.copy(raw = total.toString(), display = format(total, o) + label)
                }
            } catch (_: MissingRate) {
                Line(input, error = "No rate")
            } catch (_: Unknown) {
                Line(input, error = if (assignment || expr.startsWith('@')) "Unknown" else "")
            } catch (_: Exception) {
                Line(input, error = "Invalid")
            }
        }
        val ref = "@"+(index + 1)
        if (original?.raw != result.raw) dirty.add(ref)
        if (old?.raw != result.raw || old?.assignment != result.assignment) {
            old?.assignment?.let { dirty.add(it) }
            result.assignment?.let { dirty.add(it) }
        }
        if (result.raw.isNotEmpty()) {
            val value = result.raw.toBigDecimal()
            vars[ref] = value
            result.assignment?.let { vars[it] = value }
        }
        result
    }
}
