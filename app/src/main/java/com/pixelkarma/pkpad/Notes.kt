package com.pixelkarma.pkpad

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray

data class Note(val id: Long, val title: String = "", val lines: List<Line> = emptyList(),
                val time: Long = System.currentTimeMillis()) {
    val text get() = lines.joinToString("\n") { it.input }
    val result get() = lines.lastOrNull { it.raw.isNotEmpty() }?.display.orEmpty()
    val heading get() = title.ifBlank { result.ifBlank { lines.firstOrNull { it.input.isNotBlank() }?.input.orEmpty() } }
    fun match(query: String) = lines.indexOfFirst {
        it.input.contains(query, true) || it.display.contains(query, true) ||
            it.display.replace(",", "").contains(query, true) || it.raw.contains(query, true)
    }
    fun export(csv: Boolean): String {
        fun quote(s: String): String {
            val safe = if (s.trimStart().firstOrNull() in listOf('=', '+', '-', '@')) "'$s" else s
            return "\"" + safe.replace("\"", "\"\"") + "\""
        }
        if (csv) return "Line,Expression,Result\r\n" + lines.mapIndexed { i, l ->
            "${i+1}," + quote(l.input) + "," + quote(l.display)
        }.joinToString("\r\n")
        val width = lines.maxOfOrNull { it.input.length } ?: 0
        val right = lines.maxOfOrNull { it.display.length } ?: 0
        return (if (title.isBlank()) "" else title + "\n\n") + lines.joinToString("\n") {
            if (it.display.isBlank()) it.input else it.input.padEnd(width) + "  " + it.display.padStart(right)
        }
    }
}

data class HistoryItem(val id: Long, val title: String, val heading: String, val time: Long,
                       val result: String, val match: Int, val preview: String)

class Notes(context: Context) : SQLiteOpenHelper(context, "notes.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE notes(id INTEGER PRIMARY KEY, title TEXT, heading TEXT, modified INTEGER, result TEXT, body TEXT, searchable TEXT)")
        put(db, Note(1, lines = calculate(sample)))
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun save(note: Note) {
        if (note.text.isBlank() && note.title.isBlank()) delete(note.id)
        else put(writableDatabase, note)
    }
    private fun put(db: SQLiteDatabase, note: Note) {
        val data = JSONArray()
        for (l in note.lines) data.put(JSONArray(listOf(l.input, l.raw, l.suffix, l.display, l.error)))
        val values = ContentValues().apply {
            put("id", note.id)
            put("title", note.title)
            put("heading", note.heading)
            put("modified", note.time)
            put("result", note.result)
            put("body", data.toString())
            put("searchable", (note.title + "\n" + note.lines.joinToString("\n") {
                listOf(it.input, it.display, it.display.replace(",", ""), it.raw).joinToString("\n")
            }).lowercase())
        }
        db.replaceOrThrow("notes", null, values)
    }
    fun delete(id: Long?) {
        if (id == null) writableDatabase.delete("notes", null, null)
        else writableDatabase.delete("notes", "id=?", arrayOf(id.toString()))
    }

    private fun decode(body: String): List<Line> {
        val data = JSONArray(body)
        return List(data.length()) { i ->
            val l = data.getJSONArray(i)
            Line(l.getString(0), l.getString(1), l.getString(2), l.getString(3), l.getString(4))
        }
    }

    fun read(id: Long): Note? = readableDatabase.rawQuery(
        "SELECT title,body,modified FROM notes WHERE id=?",arrayOf(id.toString())
    ).use { c ->
        if (c.moveToFirst()) Note(id,c.getString(0),decode(c.getString(1)),c.getLong(2)) else null
    }

    fun hasNotes(): Boolean = readableDatabase.rawQuery("SELECT 1 FROM notes LIMIT 1", null)
        .use { it.moveToFirst() }

    fun search(query: String): List<HistoryItem> {
        val sql = "SELECT id,title,heading,modified,result " +
            (if (query.isEmpty()) "FROM notes " else ",body FROM notes WHERE instr(searchable,?)>0 ") +
            "ORDER BY modified DESC"
        val args = if (query.isEmpty()) emptyArray() else arrayOf(query.lowercase())
        return readableDatabase.rawQuery(sql, args).use { c ->
            buildList {
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val note = if (query.isEmpty()) null else Note(id,lines = decode(c.getString(5)))
                    val match = note?.match(query) ?: -1
                    val preview = note?.lines?.getOrNull(match)?.let { it.input + "  " + it.display }.orEmpty()
                    add(HistoryItem(id,c.getString(1),c.getString(2),c.getLong(3),c.getString(4),match,preview))
                }
            }
        }
    }
}
