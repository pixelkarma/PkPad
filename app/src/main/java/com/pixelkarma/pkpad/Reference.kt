package com.pixelkarma.pkpad

import java.math.BigDecimal
import java.math.MathContext
import java.util.Currency

val mc = MathContext.DECIMAL128

data class Measure(val group: String, val names: List<String>, val factor: BigDecimal) {
    val symbol get() = names.first()
}

val measures = buildList {
    fun group(name: String, definitions: String) {
        for (entry in definitions.split(";")) {
            val (scale, aliases) = entry.split(":")
            add(Measure(name, aliases.split(" "), scale.toBigDecimal()))
        }
    }
    group("Length", "1:m meter meters metre metres;0.01:cm centimeter centimeters;0.001:mm millimeter millimeters;1000:km kilometer kilometers kilometre kilometres;0.0254:in inch inches;0.3048:ft foot feet;0.9144:yd yard yards;1609.344:mi mile miles;1852:nmi;1e-6:µm micron microns;1e-9:nm nanometer;9.4607304725808e15:ly lightyear")
    group("Mass", "1:kg kilogram kilograms;0.001:g gram grams;1e-6:mg milligram milligrams;0.45359237:lb lbs pound pounds;0.028349523125:oz ounce ounces;1000:tonne tonnes;6.35029318:st stone;0.0002:ct carat")
    group("Temperature", "1:°C c celsius;1:°F f fahrenheit;1:K kelvin")
    group("Area", "1:m² m2 sqm;0.0001:cm² cm2;1000000:km² km2;0.09290304:ft² ft2 sqft;0.00064516:in² in2;4046.8564224:acre acres;10000:ha hectare hectares;2589988.110336:mi² mi2")
    group("Volume · US", "1:L liter liters litre litres;0.001:mL milliliter milliliters cc;1000:m³ m3;3.785411784:gal gallon gallons;0.946352946:qt quart quarts;0.473176473:pt pint pints;0.2365882365:cup cups;0.01478676478125:tbsp tablespoon tablespoons;0.00492892159375:tsp teaspoon teaspoons;0.0295735295625:floz;4.54609:impgal")
    group("Time", "1:s sec second seconds;0.001:ms millisecond milliseconds;60:min minute minutes;3600:h hr hrs hour hours;86400:d day days;604800:wk week weeks;31536000:yr year years")
    group("Speed", "1:km/h kph kmh;3.6:m/s mps;1.609344:mph;1.852:kn knot knots;1.09728:ft/s")
    group("Energy", "1:J joule joules;1000:kJ;4.184:cal calorie;4184:kcal;3600:Wh;3600000:kWh")
    group("Power", "1:W watt watts;1000:kW;745.699872:hp horsepower")
    group("Pressure", "1:Pa pascal;1000:kPa;100000:bar;101325:atm;6894.757293:psi")
    group("Angle", "1:deg degrees degree °;57.29577951308232:rad radians radian;360:turn turns")
    group("Data", "0.125:bit bits;1:B byte bytes;1000:KB;1e6:MB;1e9:GB;1e12:TB;1e15:PB;1024:KiB;1048576:MiB;1073741824:GiB;1099511627776:TiB")
}
val units = measures.flatMap { m -> m.names.map { it.lowercase() to m } }.toMap()

fun convert(n: BigDecimal, from: Measure, to: Measure): BigDecimal {
    require(from.group == to.group)
    if (from.group != "Temperature") return n.multiply(from.factor, mc).divide(to.factor, mc)
    val offset = BigDecimal("273.15")
    val ratio = BigDecimal("1.8")
    val c = when (from.symbol) {
        "°F" -> (n - 32.toBigDecimal()).divide(ratio, mc)
        "K" -> n - offset
        else -> n
    }
    return when (to.symbol) {
        "°F" -> c * ratio + 32.toBigDecimal()
        "K" -> c + offset
        else -> c
    }
}

val functions = mapOf(
    "sin" to "Sine", "cos" to "Cosine", "tan" to "Tangent",
    "asin" to "Inverse sine", "acos" to "Inverse cosine", "atan" to "Inverse tangent",
    "sqrt" to "Square root", "cbrt" to "Cube root", "abs" to "Absolute value",
    "ln" to "Natural logarithm", "log" to "Base 10 logarithm", "exp" to "Euler's number raised to x",
    "round" to "Nearest integer", "floor" to "Round down", "ceil" to "Round up",
    "factorial" to "Product of integers from 1 to x"
)
val initialConstants = mapOf("pi" to "3.141592653589793238462643383279503", "e" to "2.718281828459045235360287471352662",
    "phi" to "1.618033988749894848204586834365638", "g" to "9.80665", "gamma" to "0.5772156649015328606065120900824024")
val keywords = setOf("to", "in", "of", "true", "false")
val codes by lazy { Currency.getAvailableCurrencies().map { it.currencyCode }.toSet() }
val identifier = Regex("[a-zA-Z_][a-zA-Z_0-9]*")
fun validName(s: String) = identifier.matches(s) && s.lowercase() !in functions && s.lowercase() !in keywords
val sample = """balance = 0
bonus = 2500
balance += bonus
balance -= 30%

rent = 1200
balance -= rent
groceries = 300
balance -= groceries
gas = 100
balance -= gas

savings = balance
check_engine_light = savings
savings -= check_engine_light"""
