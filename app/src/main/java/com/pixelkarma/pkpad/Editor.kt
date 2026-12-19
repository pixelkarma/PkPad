package com.pixelkarma.pkpad

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.InterceptPlatformTextInput
import kotlinx.coroutines.awaitCancellation
import kotlin.math.ceil

fun highlight(text: String, p: Palette, o: Options) = buildAnnotatedString {
    append(text)
    val declared = mutableSetOf<String>()
    var offset = 0
    for (line in text.lines()) {
        val code = line.substringBefore("//")
        val tokens = token.findAll(code).toList()
        val first = tokens.firstOrNull()?.value.orEmpty()
        if (tokens.getOrNull(1)?.value in assignments) declared += first
        val math = first in declared || first in o.constants || first.lowercase() in functions ||
            first.firstOrNull()?.isLetter() != true || first in listOf("π","φ")
        if (math) tokens.forEachIndexed { i, part ->
            val word = part.value
            val key = word.lowercase()
            val color = when {
                word.startsWith("@") -> androidx.compose.ui.graphics.lerp(p.unit,p.variable,.5f)
                word.first().isDigit() || word.startsWith(".") -> p.number
                key in functions && (tokens.getOrNull(i+1)?.value == "(" || i == 0) -> p.function
                key in keywords && !(key == "in" && i == tokens.lastIndex) -> p.boolean
                i > 0 && key in units && tokens[i-1].value !in listOf("+","-","*","/","=","(") -> p.unit
                word in o.constants || word in listOf("π","φ") -> p.constant
                word in declared -> p.variable
                word.uppercase() in codes || word.uppercase() in o.aliases -> p.currency
                word.first().isLetter() -> p.variable
                else -> p.operator
            }
            addStyle(SpanStyle(color = color, textDecoration = if (word.startsWith("@")) TextDecoration.Underline else null),
                offset + part.range.first, offset + part.range.last + 1)
        }
        if (code.length < line.length)
            addStyle(SpanStyle(color = p.ink.copy(.7f)),offset+code.length,offset+line.length)
        offset += line.length + 1
    }
}

@Composable
fun Editor(m: PadModel, p: Palette) {
    val view = androidx.compose.ui.platform.LocalView.current
    val keyFeedback: () -> Unit = {
        if (m.keyboardHaptics) view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
    }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val size = m.prefs.getInt("font",16).sp
    val height = size * 1.8f
    val density = LocalDensity.current
    val row = with(density) { ceil(height.toPx()).toDp() }
    val vertical = rememberScrollState()
    val horizontal = rememberScrollState()
    val field = m.field
    val current = field.text.take(field.selection.end).count { it == '\n' }
    val numbers = m.prefs.getBoolean("numbers",true)
    val gutter = if (numbers) 38.dp else 6.dp
    val style = TextStyle(fontSize = size, fontFamily = FontFamily.Monospace, lineHeight = height,
        color = p.ink, platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center,LineHeightStyle.Trim.None))
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var viewport by remember { mutableIntStateOf(0) }
    var width by remember { mutableIntStateOf(0) }
    var full by remember { mutableStateOf("") }
    if (full.isNotEmpty()) AlertDialog(onDismissRequest = {full = ""},
        text = { androidx.compose.foundation.text.selection.SelectionContainer { Text(full) } },
        confirmButton = {TextButton({full = ""}) {Text("Close")}})
    val custom = m.keypad || m.preferLetters
    LaunchedEffect(m.note.id,custom) {
        focus.requestFocus()
        if (custom) keyboard?.hide() else keyboard?.show()
    }
    LaunchedEffect(field.selection, layout, viewport, width) {
        val result = layout ?: return@LaunchedEffect
        if (result.layoutInput.text.text != field.text) return@LaunchedEffect
        val cursor = result.getCursorRect(field.selection.end)
        if (cursor.bottom > vertical.value + viewport) vertical.scrollTo((cursor.bottom - viewport).toInt()+8)
        else if (cursor.top < vertical.value) vertical.scrollTo(cursor.top.toInt())
        if (cursor.left > horizontal.value + width - 10) horizontal.scrollTo((cursor.left - width).toInt()+12)
        else if (cursor.left < horizontal.value) horizontal.scrollTo(cursor.left.toInt())
    }
    Column(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().onSizeChanged { viewport = it.height }) {
            val results = maxWidth * (m.prefs.getInt("column",34) / 100f)
            val minHeight = maxHeight
            val inputWidth = maxWidth - gutter - results - 1.dp
            val lines = m.note.lines
            Box(Modifier.fillMaxSize().verticalScroll(vertical).heightIn(min = minHeight)) {
                if (m.prefs.getBoolean("highlight",true)) Box(Modifier.fillMaxWidth().offset(y = row * current)
                    .height(row).background(p.active))
                Row(Modifier.fillMaxWidth().heightIn(min = minHeight)) {
                    val count = maxOf(1,lines.size)
                    val start = (vertical.value / with(density) { row.toPx() }).toInt().coerceIn(0,count-1)
                    val end = minOf(count,start + (minHeight / row).toInt() + 3)
                    Column(Modifier.width(gutter).padding(top = row * start)) {
                        if (numbers) for (i in start until end) Text((i+1).toString(),
                            Modifier.fillMaxWidth().height(row).clickable { m.insert("@"+(i+1)) },
                            style = style.copy(fontSize = size * .8f, textAlign = TextAlign.Center),
                            color = if (i == current) p.number else p.ink.copy(.6f))
                    }
                    Box(Modifier.weight(1f).onSizeChanged {width = it.width}.horizontalScroll(horizontal)) {
                        EditorInput(custom) {
                            BasicTextField(field, { m.change(it) },
                                modifier = Modifier.widthIn(min = inputWidth)
                                    .heightIn(min = minHeight).focusRequester(focus),
                                textStyle = style, cursorBrush = SolidColor(p.number), onTextLayout = {layout = it},
                                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, showKeyboardOnFocus = !custom),
                                visualTransformation = remember(p,m.settings) {
                                    VisualTransformation { TransformedText(highlight(it.text,p,m.settings),OffsetMapping.Identity) }
                                })
                        }
                    }
                    Box(Modifier.width(1.dp).height(maxOf(minHeight,row * count)).background(p.ink.copy(.18f)))
                    Column(Modifier.width(results).padding(top = row * start)) {
                        for (i in start until end) {
                            val l = lines.getOrNull(i)
                            val label = l?.display?.ifBlank { l.error }.orEmpty()
                            val suffix = l?.suffix.orEmpty()
                            val suffixColor = when {
                                suffix == "bool" -> p.boolean
                                suffix in codes -> p.currency
                                else -> p.unit
                            }
                            Text(buildAnnotatedString {
                                append(label)
                                if (suffix == "bool") addStyle(SpanStyle(color = suffixColor),0,length)
                                else if (suffix.isNotBlank() && label.endsWith(suffix))
                                    addStyle(SpanStyle(color = suffixColor),length-suffix.length,length)
                            }, Modifier.fillMaxWidth().height(row).clickable(enabled = label.isNotEmpty()) {full = label}
                                .padding(horizontal = 5.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = style.copy(textAlign = TextAlign.End, color = if (l?.error.isNullOrEmpty()) p.number else p.boolean))
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = p.ink.copy(.2f))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            TextButton({
                keyFeedback()
                m.keypad = !m.keypad
                m.prefs.edit().putBoolean("keypad",m.keypad).apply()
            },Modifier.width(46.dp),contentPadding = PaddingValues(0.dp)) {
                Text(if (m.keypad) "ABC" else "123",fontSize = 17.sp)
            }
            Box {
                var target by remember { mutableStateOf<TextFieldValue?>(null) }
                TextButton({ keyFeedback(); target = m.field },Modifier.width(46.dp),contentPadding = PaddingValues(0.dp)) {
                    Text("ƒ",fontSize = 23.sp, fontFamily = FontFamily.Serif)
                }
                DropdownMenu(target != null, { target = null }) {
                    for ((name,description) in functions) DropdownMenuItem({
                        Text("$name()  ·  $description")
                    }, {
                        keyFeedback()
                        target?.let { m.change(insertFunction(it,name)) }
                        target = null
                        focus.requestFocus()
                    })
                }
            }
            val keys = listOf("=","+","−","×","÷","%","(",")","^","√","π","@","!","to")
            for (key in keys) TextButton({
                keyFeedback()
                when (key) {
                    "√" -> m.change(insertFunction(m.field,"sqrt"))
                    "to" -> m.insert(" to ")
                    else -> m.insert(key)
                }
            },Modifier.width(46.dp), contentPadding = PaddingValues(0.dp)) {Text(key,fontSize = 17.sp)}
        }
        if (custom) PadKeyboard(m,p,keyFeedback)
    }
}

// Suppress Android's IME on repeated taps as well as on initial focus.
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun EditorInput(custom: Boolean, content: @Composable () -> Unit) {
    if (custom) InterceptPlatformTextInput(
        interceptor = { _, _ -> awaitCancellation() },
        content = content
    ) else content()
}

internal fun insertFunction(field: TextFieldValue, name: String): TextFieldValue {
    val start = field.selection.min
    val end = field.selection.max
    val call = name + "(" + field.text.substring(start,end) + ")"
    val cursor = start + call.length - if (start == end) 1 else 0
    return TextFieldValue(field.text.replaceRange(start,end,call), TextRange(cursor))
}

internal val letterRows = listOf("1234567890","qwertyuiop","asdfghjkl","⇧zxcvbnm⌫","_ ↵")
private val numberRows = listOf("789÷⌫","456×(","123−)","0.%+↵")

internal fun erase(value: TextFieldValue): TextFieldValue {
    val selection = value.selection
    val start = if (selection.collapsed && selection.start > 0)
        value.text.offsetByCodePoints(selection.start,-1) else selection.min
    return TextFieldValue(value.text.removeRange(start,selection.max),TextRange(start))
}

internal enum class Shift {
    Lower, Once, Locked;

    fun tap(doubleTap: Boolean) = when (this) {
        Lower -> Once
        Once -> if (doubleTap) Locked else Lower
        Locked -> Lower
    }

    fun afterLetter() = if (this == Once) Lower else this
}

@Composable
private fun PadKeyboard(m: PadModel, p: Palette, keyFeedback: () -> Unit) {
    var shift by remember(m.note.id) { mutableStateOf(Shift.Lower) }
    var lastShift by remember(m.keypad) { mutableLongStateOf(-1000L) }
    val timeout = androidx.compose.ui.platform.LocalViewConfiguration.current.doubleTapTimeoutMillis
    val rows = if (m.keypad) numberRows else letterRows
    for (keys in rows) {
        Row(Modifier.fillMaxWidth()) {
            if (keys == "asdfghjkl") Spacer(Modifier.weight(.5f))
            for (key in keys) {
                val letter = if (shift != Shift.Lower) key.uppercaseChar() else key
                val weight = when {
                    m.keypad -> 1f
                    key == ' ' -> 6f
                    key == '↵' || key == '_' -> 2f
                    key == '⇧' || key == '⌫' -> 1.5f
                    else -> 1f
                }
                val selected = shift != Shift.Lower && key == '⇧'
                FilledTonalButton(
                    onClick = {
                        keyFeedback()
                        if (key != '⇧') lastShift = -1000L
                        when (key) {
                            '⇧' -> {
                                val now = android.os.SystemClock.uptimeMillis()
                                shift = shift.tap(now - lastShift <= timeout)
                                lastShift = now
                            }
                            '⌫' -> m.change(erase(m.field))
                            '↵' -> m.insert("\n")
                            else -> {
                                m.insert(letter.toString())
                                if (key.isLetter()) shift = shift.afterLetter()
                            }
                        }
                    },
                    modifier = Modifier.weight(weight).padding(horizontal = 2.dp),
                    contentPadding = PaddingValues(0.dp),
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (selected) p.number else p.active,
                        contentColor = if (selected) p.background else p.ink)
                ) {
                    when (key) {
                        '⇧' -> if (shift == Shift.Locked) {
                            Icon(painterResource(R.drawable.key_caps_lock), "Caps Lock on")
                        } else {
                            Icon(painterResource(R.drawable.key_shift), "Shift")
                        }
                        '↵' -> Icon(painterResource(R.drawable.key_return), "Return")
                        else -> Text(if (key == ' ') "Space" else letter.toString(),
                            fontSize = if (m.keypad) 20.sp else 17.sp, maxLines = 1)
                    }
                }
            }
            if (keys == "asdfghjkl") Spacer(Modifier.weight(.5f))
        }
    }
}
