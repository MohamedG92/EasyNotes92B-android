package com.mohamedg92.easynotes92b.notes

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import com.mohamedg92.easynotes92b.Palette
import java.time.LocalDate
import java.time.format.DateTimeFormatter

enum class LineKind { NONE, HEADING, NUMBERED, BULLET, UNCHECKED, CHECKED }

enum class NoteCommand { HEADING, NUMBERED, BULLET, CHECKBOX, DATE }

/** Headings (# ), numbered lists (1. ), bullets (• ) and checkboxes (☐ / ☑ ). */
object NoteFormatter {
    private val numbered = Regex("""^(\s*)(\d+)\. """)
    private val markers = listOf(
        LineKind.HEADING to "# ",
        LineKind.BULLET to "• ",
        LineKind.UNCHECKED to "☐ ",
        LineKind.CHECKED to "☑ ",
    )

    fun split(line: String): Pair<LineKind, String> {
        for ((kind, marker) in markers) if (line.startsWith(marker)) return kind to marker
        numbered.find(line)?.let { return LineKind.NUMBERED to it.value }
        return LineKind.NONE to ""
    }

    fun stripPrefix(line: String) = line.removePrefix(split(line).second)

    private fun number(prefix: String) = prefix.trim().trimEnd('.').toIntOrNull() ?: 0
    private fun lineStart(text: String, pos: Int) = if (pos <= 0) 0 else text.lastIndexOf('\n', pos - 1) + 1
    private fun lineEnd(text: String, pos: Int) = text.indexOf('\n', pos).let { if (it < 0) text.length else it }

    /** Return continues a list (1. → 2., • → •, ☐ → ☐). Return on an empty item ends the list. */
    fun onEdit(old: TextFieldValue, new: TextFieldValue): TextFieldValue {
        if (new.text.length != old.text.length + 1 || !new.selection.collapsed) return new
        val pos = new.selection.start
        if (pos <= 0 || new.text[pos - 1] != '\n' || new.text.removeRange(pos - 1, pos) != old.text) return new

        val ls = lineStart(new.text, pos - 1)
        val before = new.text.substring(ls, pos - 1)
        val (kind, prefix) = split(before)
        if (kind == LineKind.NONE || kind == LineKind.HEADING) return new

        if (before == prefix) {
            val t = old.text.removeRange(ls, ls + prefix.length)
            return renumber(TextFieldValue(t, TextRange(ls)))
        }
        val next = when (kind) {
            LineKind.NUMBERED -> prefix.takeWhile { it == ' ' || it == '\t' } + "${number(prefix) + 1}. "
            LineKind.CHECKED -> "☐ "
            else -> prefix
        }
        val t = new.text.substring(0, pos) + next + new.text.substring(pos)
        return renumber(TextFieldValue(t, TextRange(pos + next.length)))
    }

    fun apply(command: NoteCommand, v: TextFieldValue): TextFieldValue {
        val text = v.text
        if (command == NoteCommand.DATE) {
            val d = LocalDate.now().format(DateTimeFormatter.ofPattern("d MMM yyyy"))
            val t = text.substring(0, v.selection.min) + d + text.substring(v.selection.max)
            return TextFieldValue(t, TextRange(v.selection.min + d.length))
        }
        val cur = v.selection.start
        val ls = lineStart(text, cur)
        val le = lineEnd(text, cur)
        val (kind, prefix) = split(text.substring(ls, le))
        val newPrefix = when (command) {
            NoteCommand.HEADING -> if (kind == LineKind.HEADING) "" else "# "
            NoteCommand.BULLET -> if (kind == LineKind.BULLET) "" else "• "
            NoteCommand.CHECKBOX -> if (kind == LineKind.UNCHECKED) "☑ " else "☐ "
            NoteCommand.NUMBERED -> if (kind == LineKind.NUMBERED) "" else {
                var previous = 0
                if (ls > 0) {
                    val pls = lineStart(text, ls - 1)
                    val (pk, pp) = split(text.substring(pls, ls - 1))
                    if (pk == LineKind.NUMBERED) previous = number(pp)
                }
                "${previous + 1}. "
            }
            NoteCommand.DATE -> ""
        }
        val t = text.substring(0, ls) + newPrefix + text.substring(ls + prefix.length)
        val newCur = if (cur - ls < prefix.length) ls + newPrefix.length else cur + newPrefix.length - prefix.length
        return renumber(TextFieldValue(t, TextRange(newCur)))
    }

    /** Every block of numbered lines reads 1, 2, 3… again. */
    fun renumber(v: TextFieldValue): TextFieldValue {
        val lines = v.text.split('\n')
        val sb = StringBuilder()
        var counter = 0
        var cursor = v.selection.start
        var offset = 0
        lines.forEachIndexed { i, line ->
            var out = line
            val m = numbered.find(line)
            if (m != null) {
                counter++
                val range = m.groups[2]!!.range
                val want = counter.toString()
                out = line.replaceRange(range, want)
                val delta = want.length - (range.last - range.first + 1)
                if (delta != 0 && v.selection.start > offset + range.last) cursor += delta
            } else {
                counter = 0
            }
            sb.append(out)
            if (i < lines.size - 1) sb.append('\n')
            offset += line.length + 1
        }
        val t = sb.toString()
        return if (t == v.text) v else TextFieldValue(t, TextRange(cursor.coerceIn(0, t.length)))
    }
}

/** Colors headings, list markers and checked items while you type. */
object NoteVisual : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val s = text.text
        val b = AnnotatedString.Builder(s)
        var start = 0
        for (line in s.split('\n')) {
            val end = start + line.length
            val (kind, prefix) = NoteFormatter.split(line)
            val pEnd = start + prefix.length
            when (kind) {
                LineKind.HEADING -> {
                    b.addStyle(SpanStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Palette.accent), start, end)
                    b.addStyle(SpanStyle(color = Palette.accent.copy(alpha = 0.45f)), start, pEnd)
                }
                LineKind.CHECKED -> {
                    b.addStyle(SpanStyle(color = Color.Gray, textDecoration = TextDecoration.LineThrough), start, end)
                    b.addStyle(SpanStyle(color = Palette.accent), start, pEnd)
                }
                LineKind.NUMBERED, LineKind.BULLET, LineKind.UNCHECKED ->
                    b.addStyle(SpanStyle(color = Palette.accent, fontWeight = FontWeight.SemiBold), start, pEnd)
                LineKind.NONE -> Unit
            }
            start = end + 1
        }
        return TransformedText(b.toAnnotatedString(), OffsetMapping.Identity)
    }
}
