package com.pixelkarma.pkpad

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.viewModels
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

class MainActivity : ComponentActivity() {
    private val model by viewModels<PadModel>()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = getSharedPreferences("appearance", MODE_PRIVATE)
        setContent {
            var theme by remember {
                mutableStateOf(Palette.entries.find { it.name == prefs.getString("theme", null) } ?: Palette.Neon)
            }
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !theme.dark
                    isAppearanceLightNavigationBars = !theme.dark
                }
            }
            val base = if (theme.dark) darkColorScheme() else lightColorScheme()
            MaterialTheme(colorScheme = base.copy(primary = theme.number, surface = theme.background,
                onPrimary = theme.background, primaryContainer = theme.active, onPrimaryContainer = theme.ink, onSurface = theme.ink, onSurfaceVariant = theme.ink.copy(alpha = .7f))) {
                Surface(Modifier.fillMaxSize()) {
                    Pad(model, theme) {
                        theme = it
                        prefs.edit().putString("theme", it.name).apply()
                    }
                }
            }
        }
    }
}

@Composable
fun ThemePicker(theme: Palette, select: (Palette) -> Unit) {
    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState())) {
        Text("PkPad", Modifier.padding(start = 20.dp, top = 16.dp), color = theme.number)
        Text("Editor theme", Modifier.padding(20.dp, 8.dp), style = MaterialTheme.typography.headlineMedium)
        Sample(theme)
        Column(Modifier.selectableGroup().padding(vertical = 12.dp)) {
            Palette.entries.forEach { option ->
                val selected = theme == option
                Row(Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton) { select(option) }
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected, onClick = null)
                    Text(option.title, Modifier.weight(1f).padding(start = 14.dp))
                    Row(Modifier.background(option.background, MaterialTheme.shapes.small).padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(option.number, option.variable, option.currency, option.boolean).forEach {
                            Box(Modifier.size(12.dp).background(it, androidx.compose.foundation.shape.CircleShape))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Sample(p: Palette) = with(p) {
    fun tokens(vararg parts: Pair<String, Color>) = buildAnnotatedString {
        parts.forEach { (value, color) -> withStyle(SpanStyle(color = color)) { append(value) } }
    }
    val rows = listOf(
        tokens("t" to variable, " = " to operator, "500" to number) to tokens("500" to number),
        tokens("p" to variable, " = " to operator, "t" to variable, " × " to operator, ".7" to number) to tokens("350" to number),
        tokens("p" to variable, " = " to operator, "p" to variable, " − " to operator, "30" to number) to tokens("320" to number),
        tokens("p" to variable, " usd" to currency, " to " to ink, "cad" to currency) to tokens("444.21" to number, " CAD" to currency),
        tokens("sin(" to function, "π" to constant, ")" to function) to tokens("0" to number),
        tokens("2" to number, " km" to unit, " to " to ink, "m" to unit) to tokens("2000" to number, " m" to unit),
        tokens("p" to variable, " < " to operator, "t" to variable) to tokens("true" to boolean)
    )
    ProvideTextStyle(TextStyle(fontFamily = FontFamily.Monospace, fontSize = 16.sp)) {
        Column(Modifier.padding(vertical = 12.dp)) {
            rows.forEachIndexed { i, (expression, result) ->
                Row(Modifier.fillMaxWidth().background(if (i == 3) active else background)
                    .padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}", color = if (i == 3) number else ink.copy(alpha = .6f))
                    Text(expression, Modifier.weight(1.4f).padding(10.dp, 6.dp))
                    Text(result, Modifier.weight(1f).borderStart(ink.copy(alpha = .2f)).padding(vertical = 6.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.End)
                }
            }
        }
    }
}

private fun Modifier.borderStart(color: Color) = drawBehind {
    drawLine(color, androidx.compose.ui.geometry.Offset.Zero, androidx.compose.ui.geometry.Offset(0f, size.height))
}
