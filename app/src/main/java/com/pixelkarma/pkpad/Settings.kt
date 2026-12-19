package com.pixelkarma.pkpad

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowRight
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

import kotlin.math.roundToInt

@Composable
private fun Toggle(label: String, value: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp),verticalAlignment = Alignment.CenterVertically) {
        Text(label,Modifier.weight(1f))
        Switch(value,change)
    }
}

@Composable
private fun Amount(label: String, value: Int, range: IntRange, preview: Boolean = false, change: (Int) -> Unit) {
    Text("$label  ·  $value",Modifier.padding(top = 10.dp),
        fontSize = if (preview) value.sp else MaterialTheme.typography.bodyLarge.fontSize,
        fontFamily = if (preview) FontFamily.Monospace else null)
    Slider(value.toFloat(), { change(it.roundToInt()) },valueRange = range.first.toFloat()..range.last.toFloat(),
        steps = range.last - range.first - 1)
}

@Composable
fun Settings(m: PadModel, palette: Palette) {
    val o = m.settings
    val prefs = m.prefs
    var refresh by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
        @Composable fun flag(label: String,key: String) {
            Toggle(label,remember(refresh) {prefs.getBoolean(key,true)}) {
                prefs.edit().putBoolean(key,it).apply()
                refresh++
            }
        }
        when (m.page) {
            Page.Settings -> {
                for (page in listOf(Page.Themes,Page.Constants,Page.Currency)) {
                    TextButton({m.page = page},Modifier.fillMaxWidth()) {
                        Text(page.name,Modifier.weight(1f),fontSize = 17.sp)
                        Icon(Icons.Filled.KeyboardArrowRight, null, Modifier.size(32.dp))
                    }
                }
                HorizontalDivider()
                Amount("Decimal places",o.digits,0..20) { m.configure(o.copy(digits = it)) }
                Toggle("Thousands separators",o.grouping) {m.configure(o.copy(grouping = it))}
                Toggle("Angles in degrees",o.degrees) {m.configure(o.copy(degrees = it))}
                Text("To update an existing note with these settings, open it and choose ⋮ → Recalculate.",
                    style = MaterialTheme.typography.bodySmall)
                HorizontalDivider(Modifier.padding(vertical = 12.dp))
                Amount("Editor font size",remember(refresh){prefs.getInt("font",16)},12..24, preview = true) {
                    prefs.edit().putInt("font",it).apply(); refresh++
                }
                ResultWidthPreview(m, palette, remember(refresh) { prefs.getInt("font",16) },
                    remember(refresh) { prefs.getBoolean("numbers",true) })
                flag("Line numbers","numbers")
                flag("Highlight current line","highlight")
                HorizontalDivider(Modifier.padding(vertical = 12.dp))
                Toggle("Prefer PkPad A–Z keyboard",m.preferLetters) {
                    m.preferLetters = it
                    prefs.edit().putBoolean("preferLetters",it).apply()
                }
                Toggle("Keyboard haptics",m.keyboardHaptics) {
                    m.keyboardHaptics = it
                    prefs.edit().putBoolean("keyboardHaptics",it).apply()
                }
                Text("Keyboard on opening a note",Modifier.padding(top = 12.dp))
                for (mode in listOf("Standard","Calculator","Remember last")) {
                    Row(Modifier.fillMaxWidth().clickable {
                        m.keyboardMode = mode
                        prefs.edit().putString("keyboardMode",mode).apply()
                        m.keypad = m.preferredKeypad()
                    }.heightIn(min = 48.dp),verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(m.keyboardMode == mode, onClick = null)
                        Text(if (mode == "Standard") "Letters (ABC)" else mode,Modifier.padding(start = 12.dp))
                    }
                }
            }
            Page.Currency -> {
                var choose by remember { mutableStateOf(false) }
                if (choose) Prompt("Default currency code",o.defaultCode,{choose = false}) {
                    if (it.uppercase() in codes) m.configure(o.copy(defaultCode = it.uppercase()))
                    else m.message = "Enter a currency code such as CAD"
                }
                TextButton({choose = true}) {Text("Default currency  ·  "+o.defaultCode)}
                Text("Use “100 USD to” for the default currency. Add or edit the $ alias below to change the dollar symbol.")
                flag("Automatically refresh when needed","auto")
                Amount("Hours between requests",remember(refresh){prefs.getInt("hours",24)},1..48) {
                    prefs.edit().putInt("hours",it).apply(); refresh++
                }
                LaunchedEffect(Unit) { m.refreshIfDue() }
                Text("Frankfurter  ·  "+if (m.updated == 0L) "No saved rates" else date(m.updated))
                Text(m.rateStatus,style = MaterialTheme.typography.bodySmall)
                o.rateFor(o.defaultCode)?.let { Text("1 USD = $it "+o.defaultCode) }
                OutlinedButton({m.refresh()},enabled = !m.fetching) {
                    Text(if (m.fetching) "Updating…" else "Refresh rates")
                }
                Text("Tap a row to edit. Swipe left to delete.",style = MaterialTheme.typography.bodySmall)
                Entries(m, ListKind.Aliases)
                Text("Manual rates override downloaded rates until deleted. Enter the value of 1 USD.",
                    style = MaterialTheme.typography.bodySmall,modifier = Modifier.padding(top = 16.dp))
                Entries(m, ListKind.Rates)
            }
            else -> {
                Text("Tap a constant to edit. Swipe left to delete.",style = MaterialTheme.typography.bodySmall)
                Entries(m, ListKind.Constants)
            }
        }
    }
}

private enum class ListKind(val title: String) {
    Aliases("Currency aliases"), Rates("Manual rates"), Constants("Custom constants")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Entries(m: PadModel, kind: ListKind) {
    val o = m.settings
    val currency = kind == ListKind.Aliases
    val rate = kind == ListKind.Rates
    val entries = when (kind) {
        ListKind.Aliases -> o.aliases
        ListKind.Rates -> o.manualRates
        ListKind.Constants -> o.constants
    }
    var editing by remember { mutableStateOf<String?>(null) }
    val title = kind.title
    fun applyMap(map: Map<String,String>) {
        m.configure(when (kind) {
            ListKind.Aliases -> o.copy(aliases = map)
            ListKind.Rates -> o.copy(manualRates = map)
            ListKind.Constants -> o.copy(constants = map)
        })
        editing = null
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (kind != ListKind.Constants) Text(title,Modifier.weight(1f),color = MaterialTheme.colorScheme.primary)
        else Spacer(Modifier.weight(1f))
        TextButton({editing = ""}) {Text("+ Add")}
    }
    entries.entries.forEachIndexed { index, (k,v) ->
        key(k) {
            val swipe = rememberSwipeToDismissBoxState()
            LaunchedEffect(swipe.currentValue) {
                if (swipe.currentValue == SwipeToDismissBoxValue.EndToStart) applyMap(entries - k)
            }
            SwipeToDismissBox(swipe, enableDismissFromStartToEnd = false, backgroundContent = {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer).padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterEnd) {
                    Text("Delete",color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }) {
                val colors = MaterialTheme.colorScheme
                val stripe = androidx.compose.ui.graphics.lerp(colors.surface,colors.onSurface,.055f)
                Row(Modifier.fillMaxWidth().background(if (index % 2 == 0) stripe else colors.surface)
                    .clickable { editing = k }.heightIn(min = 52.dp).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(k,Modifier.weight(1f),fontFamily = FontFamily.Monospace,color = colors.primary)
                    Text(v,Modifier.weight(2f,fill = false),maxLines = 1,overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    editing?.let { key ->
        var name by remember {mutableStateOf(key)}
        var value by remember {mutableStateOf(entries[key].orEmpty())}
        val k = if (currency || rate) name.trim().uppercase() else name.trim()
        val v = if (currency) value.trim().uppercase() else value.trim()
        val valid = (key == k || k !in entries) && if (currency)
            token.matches(k) && k.lowercase() !in units && k !in codes && v in codes &&
                (validName(k) || k.matches(Regex("[A-Z]*[$€£¥]")))
        else if (rate) k in codes && k != "USD" && v.toBigDecimalOrNull()?.let {
            it.signum() > 0 && it.scale() in -30..30 && it.precision() <= 35
        } == true
        else validName(k) && v.removeSuffix("%").toBigDecimalOrNull()?.let {
            it.scale() in -100..100 && it.precision() <= 50
        } == true
        AlertDialog(onDismissRequest = {editing = null},title = {Text(title)},text = {
            Column {
                OutlinedTextField(name,{name = it},label = {Text(if (currency) "Symbol or alias" else if (rate) "Currency code" else "Name")},singleLine = true)
                OutlinedTextField(value,{value = it},label = {Text(if (currency) "Currency code" else if (rate) "Value of 1 USD" else "Number or percentage")},singleLine = true)
                if (!valid && v.isNotBlank()) Text("Check the name and value. Names must be unique.")
                if (key.isNotBlank()) TextButton({applyMap(entries - key)}) { Text("Delete") }
            }
        },confirmButton = {TextButton({applyMap((if (key == k) entries else entries - key) + (k to v))},enabled = valid) {Text("Save")}},
            dismissButton = {TextButton({editing = null}) {Text("Cancel")}})
    }
}
