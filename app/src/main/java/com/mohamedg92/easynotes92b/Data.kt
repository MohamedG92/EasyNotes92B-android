package com.mohamedg92.easynotes92b

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.mutableStateListOf
import com.mohamedg92.easynotes92b.birthdays.BirthdayScheduler
import com.mohamedg92.easynotes92b.notes.NoteFormatter
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.Year
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.UUID

// ---------- Notes ----------

data class Note(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val body: String = "",
    val updated: Long = System.currentTimeMillis(),
) {
    val displayTitle: String get() = title.trim().ifEmpty { "Untitled" }
    val preview: String get() = body.lines().firstOrNull { it.isNotBlank() }?.let { NoteFormatter.stripPrefix(it) } ?: ""
    val isEmpty: Boolean get() = title.isBlank() && body.isBlank()
}

class NotesStore(context: Context) {
    private val file = File(context.filesDir, "notes.json")
    val notes = mutableStateListOf<Note>()

    init {
        runCatching {
            if (file.exists()) {
                val arr = JSONArray(file.readText())
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    notes += Note(o.getString("id"), o.optString("title"), o.optString("body"), o.optLong("updated"))
                }
            }
        }
    }

    val sorted: List<Note> get() = notes.sortedByDescending { it.updated }

    fun get(id: String) = notes.firstOrNull { it.id == id }

    fun add(): Note = Note().also { notes += it; save() }

    fun update(id: String, title: String? = null, body: String? = null) {
        val i = notes.indexOfFirst { it.id == id }
        if (i < 0) return
        val n = notes[i]
        val updated = n.copy(title = title ?: n.title, body = body ?: n.body, updated = System.currentTimeMillis())
        if (updated.title == n.title && updated.body == n.body) return
        notes[i] = updated
        save()
    }

    fun delete(ids: Collection<String>) {
        notes.removeAll { it.id in ids }
        save()
    }

    /** A note you opened and left completely empty is thrown away. */
    fun removeIfEmpty(id: String) {
        if (get(id)?.isEmpty == true) delete(listOf(id))
    }

    private fun save() {
        val arr = JSONArray()
        notes.forEach {
            arr.put(JSONObject().put("id", it.id).put("title", it.title).put("body", it.body).put("updated", it.updated))
        }
        writeAtomic(file, arr.toString())
    }
}

// ---------- Birthdays ----------

data class Person(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val month: Int,
    val day: Int,
    val year: Int? = null,
    val photoFile: String? = null,
) {
    /** 29 February is celebrated on 28 February in non-leap years. */
    fun dateIn(y: Int): LocalDate {
        val ym = YearMonth.of(y, month)
        var d = if (month == 2 && day == 29 && !Year.isLeap(y.toLong())) 28 else day
        d = d.coerceAtMost(ym.lengthOfMonth())
        return LocalDate.of(y, month, d)
    }

    /** The coming birthdays, starting today. */
    fun occurrences(today: LocalDate = LocalDate.now(), count: Int): List<LocalDate> {
        val out = mutableListOf<LocalDate>()
        var y = today.year
        while (out.size < count && y < 3000) {
            val d = dateIn(y)
            if (!d.isBefore(today)) out += d
            y++
        }
        return out
    }

    fun next(today: LocalDate = LocalDate.now()) = occurrences(today, 1).first()
    fun daysUntil(today: LocalDate = LocalDate.now()) = ChronoUnit.DAYS.between(today, next(today)).toInt()
    fun turningAge(today: LocalDate = LocalDate.now()) = year?.let { next(today).year - it }
}

class BirthdayStore(private val context: Context) {
    private val file = File(context.filesDir, "birthdays.json")
    val people = mutableStateListOf<Person>()

    init {
        people += load(context)
    }

    val upcoming: List<Person> get() = people.sortedBy { it.next() }

    fun save(person: Person, photo: Bitmap?) {
        var p = person
        if (photo != null) {
            val name = "photo-${p.id}.jpg"
            File(context.filesDir, name).outputStream().use { photo.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            p = p.copy(photoFile = name)
            photoCache.remove(name)
        }
        val i = people.indexOfFirst { it.id == p.id }
        if (i >= 0) people[i] = p else people += p
        persist()
    }

    fun delete(person: Person) {
        person.photoFile?.let { File(context.filesDir, it).delete() }
        people.removeAll { it.id == person.id }
        persist()
    }

    /** Adds people from text like "Sam : 05/11" (day/month, optional /year). Returns how many were added. */
    fun importList(text: String): Int {
        val added = mutableListOf<Person>()
        for (p in parse(text)) {
            val exists = (people + added).any { it.name.equals(p.name, true) && it.day == p.day && it.month == p.month }
            if (!exists) added += p
        }
        if (added.isNotEmpty()) {
            people += added
            persist()
        }
        return added.size
    }

    fun photo(person: Person): Bitmap? {
        val f = person.photoFile ?: return null
        return photoCache.getOrPut(f) { BitmapFactory.decodeFile(File(context.filesDir, f).path) ?: return null }
    }

    private fun persist() {
        val arr = JSONArray()
        people.forEach {
            val o = JSONObject().put("id", it.id).put("name", it.name).put("month", it.month).put("day", it.day)
            it.year?.let { y -> o.put("year", y) }
            it.photoFile?.let { f -> o.put("photoFile", f) }
            arr.put(o)
        }
        writeAtomic(file, arr.toString())
        BirthdayScheduler.rescheduleAll(context, people.toList())
    }

    companion object {
        private val photoCache = mutableMapOf<String, Bitmap>()

        fun load(context: Context): List<Person> = runCatching {
            val f = File(context.filesDir, "birthdays.json")
            if (!f.exists()) return emptyList()
            val arr = JSONArray(f.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Person(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    month = o.getInt("month"),
                    day = o.getInt("day"),
                    year = if (o.has("year")) o.getInt("year") else null,
                    photoFile = if (o.has("photoFile")) o.getString("photoFile") else null,
                )
            }
        }.getOrDefault(emptyList())

        private val lineRegex =
            Regex("""^\s*(.+?)\s*[:\-–]\s*(\d{1,2})\s*[/.\-]\s*(\d{1,2})(?:\s*[/.\-]\s*(\d{2,4}))?\s*$""")

        fun parse(text: String): List<Person> = text.lines().mapNotNull { line ->
            val m = lineRegex.find(line) ?: return@mapNotNull null
            val day = m.groupValues[2].toInt()
            val month = m.groupValues[3].toInt()
            if (month !in 1..12 || day !in 1..31) return@mapNotNull null
            val raw = m.groupValues[1].trim()
            val name = raw.replaceFirstChar { it.uppercase() }
            val year = m.groupValues[4].toIntOrNull()?.let { if (it < 100) it + if (it > 30) 1900 else 2000 else it }
            Person(name = name, month = month, day = day, year = year)
        }
    }
}

// ---------- shared ----------

object Stores {
    private var notesStore: NotesStore? = null
    private var birthdayStore: BirthdayStore? = null

    fun notes(context: Context) = notesStore ?: NotesStore(context.applicationContext).also { notesStore = it }
    fun birthdays(context: Context) = birthdayStore ?: BirthdayStore(context.applicationContext).also { birthdayStore = it }
}

fun writeAtomic(file: File, text: String) {
    val tmp = File(file.parentFile, file.name + ".tmp")
    tmp.writeText(text)
    tmp.renameTo(file)
}
