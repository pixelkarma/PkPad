package com.pixelkarma.pkpad

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import java.util.Currency

data class Entry(val group: String, val name: String, val detail: String, val example: String, val insert: String = example)

val manual = listOf(
    Entry("Start","A notebook that calculates","Write one expression per line. Press Enter at the end of a calculation to format its spacing and start another line. Blank lines and headings are fine. Use // for comments, especially if a sentence begins with a number.","12 * 4 // four tickets"),
    Entry("Start","Variables","Assign with = and reuse a name below. Each line reads the value from above it. Editing the first line updates later answers. Names are case-sensitive. Function names, keywords and enabled constants are reserved.","price = 80\nprice = price - 25%\nprice * 2"),
    Entry("Start","Running balances","Set a starting value first. Use += to add and -= to subtract. A literal percentage applies to the current balance. These lines give 100, 150 and 120.","balance = 100\nbalance += 50\nbalance -= 20%"),
    Entry("Start","Line references · @","In an empty note, enter the four lines below. Line 3 adds the results of lines 1 and 2 to get 700. Line 4 reads that 700 and returns 70. Tap a previous line number to insert its reference. Blank lines count. References use fixed numbers, so check them after inserting or deleting lines.","500\n200\n@1 + @2\n@3 * 10%"),
    Entry("Math","Percentages","Add or subtract a literal percentage to adjust the amount on the left. The examples give 110, 80 and 30. A percentage on its own is a fraction.","100 + 10%\n100 - 20%\n15% of 200"),
    Entry("Math","Modulo","Put spaces on both sides of % to get the remainder after division. Keep % attached to the number for a percentage.","10 % 2\n11 % 3\n10%"),
    Entry("Math","Order of operations","Parentheses first, then powers, multiplication and division, then addition and subtraction. Type * or × to multiply. Use a decimal point and omit thousands separators in input.","(2 + 3) * 4^2"),
    Entry("Math","Scientific calculations","Tap ƒ to insert a function. Select an expression first to wrap it in the function. Angles default to degrees. Turn that setting off for radians. log uses base 10 and ln uses base e. Factorials accept integers from 0 to 500. Scientific functions use floating-point approximations.","sin(30)\nsqrt(81)\n5!\nlog(1000)"),
    Entry("Math","Comparisons","Use <, >, <=, >=, == or != for a true or false answer. References to comparisons return 1 or 0.","2^10 > 1000"),
    Entry("Convert","Measurements","Put units at the end of the expression. Search the dictionary for symbols or long names. Cups and gallons are US measures. Variables and references reuse the numeric part only. Specify the unit again on the next line.","length = 12 ft to m\nlength * 2 m to cm"),
    *measures.groupBy { it.group }.map { (group, items) ->
        val names = items.joinToString("\n") { it.names.joinToString(" · ") }
        val example = "1 " + items[1].symbol + " to " + items[0].symbol
        Entry("Convert", group, names, example)
    }.toTypedArray(),
    Entry("Notes","History and search","Notes save locally as you type. Tap the title to rename. The back chevron opens history. Tap the search icon to search text, intermediate results or a title. Long press to rename, duplicate, delete or export. Swipe left to delete with Undo. Clear all is permanent.",""),
    Entry("Notes","Saved results","Reopening a note restores the saved answers. Recalculate runs the entire note again with current settings, constants and cached rates. This replaces previous answers. Duplicate a note first to keep both versions.",""),
    Entry("Notes","Keyboard and export","Use 123 for calculator keys or ABC for letters. PkPad letters are the default. Turn off Prefer PkPad A–Z keyboard in Settings to use Android. Tap Shift once for one uppercase letter or twice quickly for Caps Lock. Tap again to unlock. Choose Letters (ABC) to open every note with letters. Tap a result to see the full value. The ⋮ menu offers aligned text for a monospace font, CSV for spreadsheets, or Android sharing. CSV exports values, not executable formulas.","")
)

fun dictionary(o: Options) = buildList {
    for ((k,v) in functions) {
        val arg = when (k) {
            "asin","acos","atan" -> ".5"
            "sin","cos","tan" -> "30"
            "factorial" -> "5"
            else -> "9"
        }
        add(Entry("Functions",k,v,"$k($arg)","$k("))
    }
    val labels = mapOf("g" to "Standard gravity", "pi" to "π · Pi", "phi" to "φ · Golden ratio",
        "gamma" to "Euler–Mascheroni", "e" to "Euler's number")
    for ((k,v) in o.constants) add(Entry("Constants",k,labels[k] ?: "Custom constant","$k = $v",k))
    for ((k,v) in mapOf("+" to "Addition","-" to "Subtraction","*" to "Multiplication","/" to "Division",
        "^" to "Power", "%" to "Percentage", MODULO to "Modulo (remainder)", "!" to "Factorial","@" to "Reference a previous line",
        "=" to "Variable assignment", "+=" to "Add to a variable", "-=" to "Subtract from a variable","of" to "Multiply by", "to" to "Convert", "in" to "Convert or inches",
        "==" to "Equality","!=" to "Inequality","<" to "Less than",">" to "Greater than",
        "<=" to "Less than or equal",">=" to "Greater than or equal")) {
        val example = when (k) {
            "+=","-=" -> "x = 100\nx $k 25"
            "@","=" -> "x = @1"
            MODULO -> "10 % 2"
            "%","!" -> "5$k"
            "to","in" -> "5 ft $k cm"
            "of" -> "5% of 80"
            else -> "5 $k 2"
        }
        add(Entry("Operators",k,v,example,if (k in keywords) " $k " else k))
    }
    for (m in measures) {
        val other = measures.first { it.group == m.group && it != m }
        add(Entry("Units",m.symbol,m.group + " · " + m.names.joinToString(", "),
            "1 "+m.symbol+" to "+other.symbol," "+m.symbol))
    }
    for (code in codes.sorted()) {
        val aliases = o.aliases.filterValues { it == code }.keys
        val other = if (code == "USD") "CAD" else "USD"
        add(Entry("Currencies",code,(listOf(Currency.getInstance(code).displayName) + aliases).joinToString(" · "),
            "100 $code to $other"," $code"))
    }
}

@Composable
fun ReferencePage(m: PadModel) {
    val guide = m.page == Page.Guide
    val entries = remember(m.page,m.settings) { if (guide) manual else dictionary(m.settings) }
    var query by remember(m.page) { mutableStateOf("") }
    var group by remember(m.page) { mutableStateOf("All") }
    val list = rememberLazyListState()
    LaunchedEffect(query,group) { list.scrollToItem(0) }
    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(guide,{m.page = Page.Guide},{Text("Help")})
            FilterChip(!guide,{m.page = Page.Dictionary},{Text("Dictionary")})
        }
        OutlinedTextField(query,{query = it},Modifier.padding(12.dp).fillMaxWidth(),singleLine = true,
            placeholder = { Text(if (guide) "Search the guide" else "Try feet, log or USD") })
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (g in listOf("All")+entries.map {it.group}.distinct())
                FilterChip(group == g,{group = g},{Text(g)})
        }
        LazyColumn(state = list) {
            val shown = entries.filter { (group == "All" || group == it.group) &&
                listOf(it.group,it.name,it.detail,it.example).any { s -> s.contains(query.trim(),true) } }
            if (shown.isEmpty()) item { Text("No matches",Modifier.padding(16.dp)) }
            items(shown) { e ->
                Column(Modifier.padding(horizontal = 18.dp,vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(e.name,Modifier.weight(1f),style = MaterialTheme.typography.titleMedium)
                        if (e.insert.isNotEmpty()) TextButton({
                            if (e.group == "Functions") m.change(insertFunction(m.field,e.name)) else m.insert(e.insert)
                            m.page = Page.Editor
                        }) { Text("Insert") }
                    }
                    Text(e.detail)
                    if (e.example.isNotEmpty()) Text(e.example,Modifier.padding(top = 8.dp),
                        fontFamily = FontFamily.Monospace,color = MaterialTheme.colorScheme.primary)
                }
                HorizontalDivider()
            }
        }
    }
}
