package com.pixelkarma.pkpad

import android.app.Application
import androidx.compose.runtime.*
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import java.net.URL
import java.util.concurrent.Executors
import org.json.JSONObject
import org.json.JSONArray

enum class Page { Editor, History, Settings, Themes, Constants, Currency, Dictionary, Guide }

class PadModel(app: Application) : AndroidViewModel(app) {
    val prefs = app.getSharedPreferences("pad", 0)
    private val db = Notes(app)
    private val disk = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val writer = CoroutineScope(SupervisorJob() + disk)
    var revision by mutableIntStateOf(0)
    var page by mutableStateOf(Page.Editor)
    var origin by mutableStateOf(Page.Editor)
    var searchVisible by mutableStateOf(false)
    var query by mutableStateOf("")
    var note by mutableStateOf(Note(System.currentTimeMillis()))
    var field by mutableStateOf(TextFieldValue())
    var preferLetters by mutableStateOf(prefs.getBoolean("preferLetters",true))
    var resultWidth by mutableIntStateOf(prefs.getInt("column",34))
        private set
    fun resizeResults(percent: Int) {
        if (resultWidth == percent) return
        resultWidth = percent
        prefs.edit().putInt("column", percent).apply()
    }

    var keyboardHaptics by mutableStateOf(prefs.getBoolean("keyboardHaptics",false))
    var keyboardMode by mutableStateOf(prefs.getString("keyboardMode","Standard")!!)
    var keypad by mutableStateOf(preferredKeypad())
    fun preferredKeypad() = when (keyboardMode) {
        "Calculator" -> true
        "Standard" -> false
        else -> prefs.getBoolean("keypad",false)
    }
    var settings by mutableStateOf(Options(
        digits = prefs.getInt("digits",10), grouping = prefs.getBoolean("grouping", true),
        degrees = prefs.getBoolean("degrees",true),
        constants = entries("constants",initialConstants), aliases = entries("aliases",Options().aliases),
        manualRates = entries("manualRates",emptyMap()),
        rates = entries("rates", emptyMap()), defaultCode = prefs.getString("default","CAD")!!
    ))
    var updated by mutableLongStateOf(prefs.getLong("updated",0))
    var rateStatus by mutableStateOf(if (settings.rates.isEmpty()) "Refresh to download rates." else "Saved rates available")
    var fetching by mutableStateOf(false)
    var message by mutableStateOf("")
    private var retryAfter = 0L

    private fun entries(key: String, fallback: Map<String,String>): Map<String,String> {
        val obj = JSONObject(prefs.getString(key,null) ?: return fallback)
        return obj.keys().asSequence().associateWith { obj.getString(it) }
    }
    fun configure(o: Options) {
        val retry = settings.manualRates != o.manualRates || settings.aliases != o.aliases
        settings = o
        prefs.edit().putInt("digits",o.digits).putBoolean("grouping",o.grouping)
            .putBoolean("degrees",o.degrees).putString("constants",JSONObject(o.constants).toString())
            .putString("manualRates",JSONObject(o.manualRates).toString())
            .putString("aliases",JSONObject(o.aliases).toString()).putString("default",o.defaultCode).apply()
        if (retry) retryMissing()
    }
    fun back() {
        page = when (page) {
            Page.Editor -> Page.History
            Page.Settings -> origin
            Page.Themes, Page.Currency, Page.Constants -> Page.Settings
            else -> Page.Editor
        }
    }
    fun open(n: Note = Note(System.currentTimeMillis()), line: Int = -1) {
        note = n
        keypad = preferredKeypad()
        val offset = if (line < 0) n.text.length else n.lines.take(line).sumOf { it.input.length + 1 }
        field = TextFieldValue(n.text, TextRange(offset))
        page = Page.Editor
    }
    fun save(n: Note) {
        if (n.id == note.id) note = n
        writer.launch { db.save(n) }
        revision++
    }
    fun delete(n: Note?) {
        if (n == null || n.id == note.id) {
            open()
            page = Page.History
        }
        writer.launch { db.delete(n?.id) }
        revision++
    }
    suspend fun read(id: Long) = withContext(disk) { db.read(id) }
    suspend fun hasNotes() = withContext(disk) { db.hasNotes() }
    suspend fun history() = withContext(disk) { db.search(query.trim()) }
    fun change(value: TextFieldValue) {
        if (value.text != field.text) {
            if (value.text.length > 64000) { message = "Note limit is 64,000 characters"; return }
            val calculated = calculate(value.text, settings, note.lines)
            val (edited, lines) = formatEnter(field, value, calculated)
            field = edited
            save(note.copy(lines = lines, time = System.currentTimeMillis()))
            if (lines.any { it.error == "No rate" || it.suffix in codes }) refreshIfDue()
        } else field = value
    }
    fun insert(s: String) {
        val a = field.selection.min
        change(TextFieldValue(field.text.replaceRange(a,field.selection.max,s), TextRange(a+s.length)))
    }
    fun recalculate() {
        save(note.copy(lines = calculate(field.text, settings), time = System.currentTimeMillis()))
        if (note.lines.any { it.error == "No rate" } && prefs.getBoolean("auto",true)) refresh()
    }

    fun refreshIfDue() {
        val now = System.currentTimeMillis()
        if (prefs.getBoolean("auto", true) && now > retryAfter &&
            (settings.rates.isEmpty() || now - updated > prefs.getInt("hours",24) * 3600000L)) refresh()
    }

    private fun retryMissing() {
        if (note.lines.none { it.error == "No rate" }) return
        val prior = note.lines.map { if (it.error == "No rate") Line("\u0000") else it }
        val lines = calculate(field.text, settings, prior)
        if (lines != note.lines) save(note.copy(lines = lines))
    }

    fun refresh() {
        if (fetching) return
        fetching = true
        rateStatus = "Connecting to Frankfurter…"
        retryAfter = System.currentTimeMillis() + 60000
        viewModelScope.launch {
            try {
                val (rates, fallback) = withContext(Dispatchers.IO) {
                    try {
                        downloadRates(false) to false
                    } catch (_: java.io.IOException) {
                        downloadRates(true) to true
                    }
                }
                val saved = if (fallback) settings.rates + rates else rates
                settings = settings.copy(rates = saved)
                updated = System.currentTimeMillis()
                prefs.edit().putLong("updated",updated).putString("rates",JSONObject(saved).toString()).apply()
                retryMissing()
                rateStatus = if (fallback) "Backup service updated "+rates.size+" rates. Other saved rates may be older."
                    else "Updated "+rates.size+" rates."
                message = "Rates updated. Use Recalculate for saved conversions."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                rateStatus = when (e) {
                    is java.net.UnknownHostException -> "Cannot reach Frankfurter. Check your internet connection and DNS."
                    is java.net.SocketTimeoutException -> "Connection timed out. Try refreshing again."
                    is javax.net.ssl.SSLException -> "Secure connection failed. Check the device date and network."
                    is SecurityException -> "Network access blocked. Check device network restrictions."
                    else -> "Rate update failed. " + (e.message ?: e.javaClass.simpleName).take(100)
                }
                message = rateStatus
            } finally { fetching = false }
        }
    }

    override fun onCleared() {
        writer.launch { db.close(); disk.close() }
    }
}

private fun downloadRates(backup: Boolean): Map<String,String> {
    val url = if (backup) "https://api.frankfurter.app/latest?from=USD"
        else "https://api.frankfurter.dev/v2/rates?base=USD"
    val connection = URL(url).openConnection() as java.net.HttpURLConnection
    connection.connectTimeout = 6000
    connection.readTimeout = 8000
    connection.setRequestProperty("Accept","application/json")
    connection.setRequestProperty("User-Agent","PkPad/Android")
    try {
        if (connection.responseCode != 200) throw java.io.IOException("HTTP " + connection.responseCode)
        val body = connection.inputStream.bufferedReader().use { it.readText() }
        val rates = mutableMapOf<String,String>()
        fun add(code: String, value: String) {
            val n = value.toBigDecimalOrNull() ?: return
            if (code.length == 3 && n.signum() > 0 && n.scale() in -30..30) rates[code] = value
        }
        if (backup) {
            val result = JSONObject(body)
            if (result.optString("base") != "USD") throw java.io.IOException("Unexpected base currency")
            val rows = result.getJSONObject("rates")
            for (code in rows.keys()) add(code,rows.optString(code))
        } else {
            val rows = JSONArray(body)
            for (i in 0 until rows.length()) {
                val row = rows.optJSONObject(i) ?: continue
                if (row.optString("base") == "USD") add(row.optString("quote"),row.optString("rate"))
            }
        }
        if ("CAD" !in rates) throw java.io.IOException("Incomplete rate table")
        return rates
    } catch (e: org.json.JSONException) {
        throw java.io.IOException("Invalid rate response",e)
    } finally {
        connection.disconnect()
    }
}
