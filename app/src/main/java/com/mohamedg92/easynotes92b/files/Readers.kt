package com.mohamedg92.easynotes92b.files

import android.graphics.Bitmap
import android.graphics.Color as AColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Xml
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mohamedg92.easynotes92b.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.nio.charset.Charset
import java.util.zip.ZipFile

// ---------- PDF ----------

/** Pinch to zoom, scroll through the pages. */
@Composable
fun PdfReader(file: File) {
    val renderer = remember(file) {
        runCatching { PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)) }.getOrNull()
    }
    DisposableEffect(renderer) { onDispose { runCatching { renderer?.close() } } }
    if (renderer == null) {
        Text("Could not open this PDF.", color = Palette.soft, modifier = Modifier.padding(20.dp))
        return
    }
    val lock = remember { Mutex() }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableFloatStateOf(0f) }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(1f, 4f)
                    offset = if (scale == 1f) 0f else offset + pan.x
                }
            },
    ) {
        LazyColumn(
            Modifier.fillMaxSize().graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offset
            },
        ) {
            items(renderer.pageCount) { index ->
                val page by produceState<Bitmap?>(null, index) {
                    value = withContext(Dispatchers.IO) {
                        lock.withLock {
                            runCatching {
                                renderer.openPage(index).use { p ->
                                    val w = 1400
                                    val h = (w.toFloat() * p.height / p.width).toInt()
                                    Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { bmp ->
                                        bmp.eraseColor(AColor.WHITE)
                                        p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                    }
                                }
                            }.getOrNull()
                        }
                    }
                }
                val bmp = page
                if (bmp != null) {
                    Image(
                        bmp.asImageBitmap(), "Page ${index + 1}",
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)
                            .aspectRatio(bmp.width.toFloat() / bmp.height),
                    )
                } else {
                    Box(Modifier.fillMaxWidth().aspectRatio(0.707f).padding(8.dp).background(Palette.card))
                }
            }
        }
    }
}

// ---------- Word (.docx) ----------

@Composable
fun DocxReader(file: File) {
    val text by produceState<AnnotatedString?>(null, file) {
        value = withContext(Dispatchers.IO) { runCatching { parseDocx(file) }.getOrNull() ?: AnnotatedString("Could not read this document.") }
    }
    ScrollingText(text ?: AnnotatedString("Loading…"))
}

/** Reads the text of a .docx: headings, bold/italic/underline, list items, line breaks and tabs. */
private fun parseDocx(file: File): AnnotatedString {
    ZipFile(file).use { zip ->
        val entry = zip.getEntry("word/document.xml") ?: return AnnotatedString("Empty document.")
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        zip.getInputStream(entry).use { input ->
            parser.setInput(input, "UTF-8")
            val out = AnnotatedString.Builder()
            var paraStart = 0
            var heading = false
            var listItem = false
            var bold = false
            var italic = false
            var underline = false
            var inRunProps = false
            var inText = false
            val para = StringBuilder()
            val runs = mutableListOf<Triple<IntRange, Boolean, Pair<Boolean, Boolean>>>()

            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                when (parser.eventType) {
                    XmlPullParser.START_TAG -> when (parser.name) {
                        "w:p" -> { para.clear(); runs.clear(); heading = false; listItem = false }
                        "w:pStyle" -> {
                            val v = parser.getAttributeValue(null, "w:val").orEmpty().lowercase()
                            if (v.startsWith("heading") || v == "title" || v.startsWith("titre")) heading = true
                        }
                        "w:numPr" -> listItem = true
                        "w:r" -> { bold = false; italic = false; underline = false }
                        "w:rPr" -> inRunProps = true
                        "w:b" -> if (inRunProps) bold = parser.getAttributeValue(null, "w:val") != "0"
                        "w:i" -> if (inRunProps) italic = parser.getAttributeValue(null, "w:val") != "0"
                        "w:u" -> if (inRunProps) underline = parser.getAttributeValue(null, "w:val") != "none"
                        "w:t" -> inText = true
                        "w:tab" -> para.append('\t')
                        "w:br", "w:cr" -> para.append('\n')
                    }
                    XmlPullParser.TEXT -> if (inText) {
                        val s = parser.text
                        val start = para.length
                        para.append(s)
                        if (bold || italic || underline) runs += Triple(start until para.length, bold, italic to underline)
                    }
                    XmlPullParser.END_TAG -> when (parser.name) {
                        "w:rPr" -> inRunProps = false
                        "w:t" -> inText = false
                        "w:p" -> {
                            paraStart = out.length
                            val prefix = if (listItem) "•  " else ""
                            out.append(prefix)
                            out.append(para.toString())
                            val base = paraStart + prefix.length
                            for ((range, b, iu) in runs) {
                                if (range.isEmpty()) continue
                                out.addStyle(
                                    SpanStyle(
                                        fontWeight = if (b) FontWeight.Bold else null,
                                        fontStyle = if (iu.first) androidx.compose.ui.text.font.FontStyle.Italic else null,
                                        textDecoration = if (iu.second) TextDecoration.Underline else null,
                                    ),
                                    base + range.first, base + range.last + 1,
                                )
                            }
                            if (listItem) out.addStyle(SpanStyle(color = Palette.accent, fontWeight = FontWeight.Bold), paraStart, paraStart + 1)
                            if (heading) out.addStyle(SpanStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Palette.accent), paraStart, out.length)
                            out.append("\n")
                        }
                    }
                }
            }
            return out.toAnnotatedString()
        }
    }
}

// ---------- .txt (GoodNotes exports) with colors ----------

@Composable
fun StyledTextReader(file: File) {
    val text by produceState<AnnotatedString?>(null, file) {
        value = withContext(Dispatchers.IO) { TextStyler.style(readText(file)) }
    }
    ScrollingText(text ?: AnnotatedString("Loading…"))
}

@Composable
private fun ScrollingText(text: AnnotatedString) {
    SelectionContainer {
        Text(
            text,
            style = TextStyle(color = Palette.soft, fontSize = 17.sp, lineHeight = 25.sp),
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}

private fun readText(file: File): String {
    val bytes = file.readBytes()
    val utf8 = Charsets.UTF_8.newDecoder()
    return runCatching { utf8.decode(java.nio.ByteBuffer.wrap(bytes)).toString() }.getOrElse {
        if (bytes.size >= 2 && (bytes[0] == 0xFF.toByte() || bytes[0] == 0xFE.toByte())) String(bytes, Charsets.UTF_16)
        else String(bytes, Charset.forName("windows-1252"))
    }
}

object TextStyler {
    private val numbered = Regex("""^\s*(\d+[.)]|[a-zA-Z][.)])\s""")
    private val bullet = Regex("""^\s*([•\-*–▪◦●○■□✓✔☐☑])\s""")
    private val date = Regex(
        """\b(\d{1,2}[/.-]\d{1,2}[/.-]\d{2,4}|\d{4}-\d{2}-\d{2}|\d{1,2} (jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-zé]*\.? \d{4})\b""",
        RegexOption.IGNORE_CASE,
    )
    private val page = Regex("""^\s*(page|p\.)\s*\d+\s*$""", RegexOption.IGNORE_CASE)

    fun style(text: String): AnnotatedString {
        val b = AnnotatedString.Builder(text)
        var start = 0
        for (line in text.split('\n')) {
            val end = start + line.length
            val trimmed = line.trim()
            when {
                page.containsMatchIn(line) ->
                    b.addStyle(SpanStyle(fontSize = 13.sp, color = Color.Gray), start, end)
                isHeading(trimmed) ->
                    b.addStyle(SpanStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Palette.accent), start, end)
                else -> {
                    (numbered.find(line) ?: bullet.find(line))?.groups?.get(1)?.range?.let { r ->
                        b.addStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Palette.accent), start + r.first, start + r.last + 1)
                    }
                }
            }
            for (m in date.findAll(line)) {
                b.addStyle(SpanStyle(color = Palette.amber), start + m.range.first, start + m.range.last + 1)
            }
            start = end + 1
        }
        return b.toAnnotatedString()
    }

    /** "# Title", "TITLE IN CAPS", or a short line ending with ":". */
    private fun isHeading(line: String): Boolean {
        if (line.isEmpty()) return false
        if (line.startsWith("#")) return true
        val letters = line.count { it.isLetter() }
        if (letters >= 3 && line == line.uppercase() && line.length <= 60) return true
        return line.endsWith(":") && line.length <= 50
    }
}
