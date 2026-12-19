package com.pixelkarma.pkpad

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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

import android.content.Intent
import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.*

fun date(ms: Long): String = DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT).format(Date(ms))

@Composable
fun Prompt(title: String, initial: String?, dismiss: () -> Unit, accept: (String) -> Unit) {
    var value by remember { mutableStateOf(initial.orEmpty()) }
    AlertDialog(onDismissRequest = dismiss, title = { Text(title) },
        text = if (initial == null) null else ({
            val focus = remember { FocusRequester() }
            OutlinedTextField(value, { value = it }, Modifier.focusRequester(focus), singleLine = true)
            LaunchedEffect(Unit) { focus.requestFocus() }
        }),
        confirmButton = { TextButton({ accept(value.trim()); dismiss() }) { Text(if (initial == null) "Delete" else "Save") } },
        dismissButton = { TextButton(dismiss) { Text("Cancel") } })
}

@Composable
fun Pad(m: PadModel, p: Palette, select: (Palette) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var rename by remember { mutableStateOf<Note?>(null) }
    var clear by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var data by remember { mutableStateOf("") }
    fun write(uri: android.net.Uri?) {
        if (uri != null) scope.launch {
            val success = withContext(Dispatchers.IO) {
                runCatching { requireNotNull(ctx.contentResolver.openOutputStream(uri)).use { it.write(data.toByteArray()) } }.isSuccess
            }
            m.message = if (success) "Saved" else "Could not save file"
        }
    }
    val txt = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { write(it) }
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { write(it) }
    fun export(note: Note, action: ExportAction) {
        data = note.export(action == ExportAction.Csv)
        val name = note.title.ifBlank { "PkPad" }
        when (action) {
            ExportAction.Copy -> {
                ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(name,data))
                m.message = "Copied"
            }
            ExportAction.Text -> txt.launch("$name.txt")
            ExportAction.Csv -> csv.launch("$name.csv")
            ExportAction.Share -> ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT,data)
            }, "Share note"))
        }
    }
    val editor = m.page == Page.Editor
    val history = m.page == Page.History
    BackHandler(!history) { m.back() }
    LaunchedEffect(m.message) {
        if (m.message.isNotBlank()) {
            Toast.makeText(ctx,m.message,Toast.LENGTH_SHORT).show()
            m.message = ""
        }
    }
    rename?.let { n ->
        Prompt("Rename note",n.title,{ rename = null }) { title ->
            m.save((if (n.id == m.note.id) m.note else n).copy(title = title,time = System.currentTimeMillis()))
        }
    }
    if (clear) Prompt("Delete all notes?", null, {clear = false}) { m.query = ""; m.delete(null) }
    Column(Modifier.safeDrawingPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!history) IconButton({ m.back() }) {
                Icon(Icons.Filled.KeyboardArrowLeft, "Back", Modifier.size(32.dp))
            }
            if (history) {
                IconButton({
                    m.searchVisible = !m.searchVisible
                    if (!m.searchVisible) m.query = ""
                }) {
                    Icon(Icons.Filled.Search, if (m.searchVisible) "Hide search" else "Search",
                        tint = if (m.searchVisible) p.number else p.ink)
                }
                Spacer(Modifier.weight(1f))
            } else Column(Modifier.weight(1f).then(if (editor) Modifier.clickable { rename = m.note } else Modifier)
                .padding(horizontal = 2.dp)) {
                Text(if (editor) m.note.title.ifBlank { if (m.note.lines.isEmpty()) "New note" else "Untitled" } else m.page.name,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 20.sp)
            }
            if (history) {
                val hasNotes by produceState(false, m.revision) { value = m.hasNotes() }
                if (hasNotes) TextButton({clear = true}) { Text("Clear all") }
                IconButton({ m.origin = Page.History; m.page = Page.Settings }) {
                    Icon(Icons.Filled.Settings, "Settings")
                }
            }
            if (editor) Box {
                TextButton({ menu = true }, Modifier.width(48.dp), contentPadding = PaddingValues(0.dp)) {
                    Text("⋮",fontSize = 26.sp)
                }
                DropdownMenu(menu, {menu = false}) {
                    DropdownMenuItem({Text("Recalculate")}, { menu = false; m.recalculate() })
                    DropdownMenuItem({Text("Help / Dictionary")}, { menu = false; m.page = Page.Guide })
                    HorizontalDivider()
                    ExportItems { action ->
                        menu = false
                        export(m.note,action)
                    }
                }
            }
        }
        HorizontalDivider(color = p.ink.copy(alpha = .15f))
        when (m.page) {
            Page.Editor -> Editor(m,p)
            Page.History -> History(m, ::export) { rename = it }
            Page.Themes -> ThemePicker(p,select)
            Page.Dictionary, Page.Guide -> ReferencePage(m)
            else -> key(m.page) { Settings(m,p) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun History(m: PadModel, export: (Note, ExportAction) -> Unit, rename: (Note) -> Unit) {
    var notes by remember { mutableStateOf(emptyList<HistoryItem>()) }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    LaunchedEffect(m.query, m.revision) { notes = m.history() }
    LaunchedEffect(m.query) { list.scrollToItem(0) }
    Box(Modifier.fillMaxSize()) {
        Column {
            if (m.searchVisible) {
                val focus = remember { FocusRequester() }
                LaunchedEffect(Unit) { focus.requestFocus() }
                OutlinedTextField(m.query,{ m.query = it },Modifier.fillMaxWidth().padding(12.dp).focusRequester(focus),
                    placeholder = { Text("Search notes and results") }, singleLine = true,
                    trailingIcon = { if (m.query.isNotEmpty()) TextButton({m.query = ""}) {Text("Clear")} })
            }
            LazyColumn(state = list, contentPadding = PaddingValues(bottom = 96.dp)) {
                if (notes.isEmpty()) item { Text("No notes found",Modifier.padding(20.dp)) }
                items(notes, key = { it.id }) { n ->
                    var actions by remember { mutableStateOf(false) }
                    fun withNote(action: (Note) -> Unit) {
                        scope.launch { m.read(n.id)?.let(action) }
                    }
                    fun remove() = withNote { deleted ->
                        notes = notes.filterNot { it.id == n.id }
                        m.delete(deleted)
                        scope.launch {
                            snack.currentSnackbarData?.dismiss()
                            if (snack.showSnackbar("Note deleted","Undo",duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed)
                                m.save(deleted)
                        }
                    }
                    val swipe = rememberSwipeToDismissBoxState()
                    LaunchedEffect(swipe.currentValue) {
                        if (swipe.currentValue == SwipeToDismissBoxValue.EndToStart) {
                            remove()
                            swipe.reset()
                        }
                    }
                    SwipeToDismissBox(swipe, backgroundContent = {
                        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer).padding(16.dp),
                            contentAlignment = Alignment.CenterEnd) { Text("Delete",color = MaterialTheme.colorScheme.onErrorContainer) }
                    }, enableDismissFromStartToEnd = false) {
                        val match = n.match
                        Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                            .combinedClickable(onClick = { withNote { m.open(it,match) } }, onLongClick = { actions = true }).padding(18.dp)) {
                            if (n.title.isNotEmpty() || n.result.isEmpty()) Text(n.heading,maxLines = 1,overflow = TextOverflow.Ellipsis)
                            if (n.result.isNotEmpty()) Text(n.result,color = MaterialTheme.colorScheme.primary,fontFamily = FontFamily.Monospace)
                            if (match >= 0) {
                                val preview = n.preview
                                val start = preview.indexOf(m.query.trim(),ignoreCase = true)
                                Text(buildAnnotatedString {
                                    append(preview)
                                    if (start >= 0) addStyle(SpanStyle(background = MaterialTheme.colorScheme.primary.copy(.2f)),
                                        start,start + m.query.trim().length)
                                }, maxLines = 2,overflow = TextOverflow.Ellipsis)
                            }
                            Text(date(n.time),fontSize = 12.sp,color = MaterialTheme.colorScheme.onSurfaceVariant)
                            DropdownMenu(actions,{actions = false}) {
                                DropdownMenuItem({Text("Rename")},{actions = false; withNote(rename)})
                                DropdownMenuItem({Text("Duplicate")},{
                                    actions = false
                                    val now = System.currentTimeMillis()
                                    withNote { m.save(it.copy(id = now,time = now)) }
                                })
                                DropdownMenuItem({Text("Delete")},{actions = false; remove()})
                                HorizontalDivider()
                                ExportItems { action ->
                                    actions = false
                                    withNote { export(it,action) }
                                }
                            }
                        }
                    }
                }
            }
        }
        FloatingActionButton({ m.query = ""; m.open() },Modifier.align(Alignment.BottomEnd).padding(20.dp)) {
            Text("+", fontSize = 30.sp)
        }
        SnackbarHost(snack,Modifier.align(Alignment.BottomCenter))
    }
}

private enum class ExportAction(val label: String) {
    Copy("Copy aligned text"), Text("Save TXT"), Csv("Save CSV"), Share("Share")
}

@Composable
private fun ExportItems(onSelect: (ExportAction) -> Unit) {
    for (action in ExportAction.entries) {
        DropdownMenuItem({ Text(action.label) }, { onSelect(action) })
    }
}
