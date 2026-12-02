package com.mohamedg92.easynotes92b.files

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.mohamedg92.easynotes92b.Bar
import com.mohamedg92.easynotes92b.ConfirmDelete
import com.mohamedg92.easynotes92b.Palette
import com.mohamedg92.easynotes92b.notes.Empty
import com.mohamedg92.easynotes92b.notes.SelectDot
import java.io.File

/** Your files are copied into the app, so they stay even if the original is moved. */
fun filesDir(context: Context) = File(context.filesDir, "files").apply { mkdirs() }

private val mimeTypes = arrayOf(
    "text/plain", "text/markdown", "text/*", "application/pdf",
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "application/msword",
)

@Composable
fun FilesTab() {
    var open by remember { mutableStateOf<File?>(null) }
    val file = open
    if (file != null && file.exists()) {
        BackHandler { open = null }
        FileReaderScreen(file, onBack = { open = null })
    } else {
        FileList(onOpen = { open = it })
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileList(onOpen: (File) -> Unit) {
    val context = LocalContext.current
    var version by remember { mutableIntStateOf(0) }
    val files = remember(version) {
        filesDir(context).listFiles()?.filter { it.isFile }?.sortedByDescending { it.lastModified() } ?: emptyList()
    }
    var selecting by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<File>()) }
    var confirm by remember { mutableStateOf<Set<File>?>(null) }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { copyIn(context, it) }
        version++
    }

    BackHandler(enabled = selecting) { selecting = false; selected = emptySet() }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Bar(
                title = if (selecting) "${selected.size} selected" else "Files",
                navigation = {
                    if (selecting) IconButton(onClick = { selecting = false; selected = emptySet() }) { Icon(Icons.Filled.Close, "Done") }
                },
                actions = {
                    if (selecting) {
                        TextButton(onClick = { selected = if (selected.size == files.size) emptySet() else files.toSet() }) {
                            Text(if (selected.size == files.size) "None" else "All")
                        }
                        IconButton(onClick = { confirm = selected }, enabled = selected.isNotEmpty()) { Icon(Icons.Filled.Delete, "Delete") }
                    } else if (files.isNotEmpty()) {
                        TextButton(onClick = { selecting = true }) { Text("Select") }
                    }
                },
            )
            if (files.isEmpty()) Empty("No files yet", "Tap + to add a .txt (e.g. a GoodNotes export), .pdf or .docx.")
            LazyColumn(Modifier.fillMaxSize()) {
                items(files, key = { it.path }) { f ->
                    val isSel = f in selected
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .background(if (isSel) Palette.accent.copy(alpha = 0.25f) else Palette.card, RoundedCornerShape(14.dp))
                            .combinedClickable(
                                onClick = {
                                    if (selecting) selected = if (isSel) selected - f else selected + f else onOpen(f)
                                },
                                onLongClick = { confirm = setOf(f) },
                            )
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (selecting) SelectDot(isSel)
                        Box(
                            Modifier.size(40.dp).background(Palette.accent.copy(alpha = 0.25f), RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(f.extension.uppercase().take(4), color = Palette.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(f.nameWithoutExtension, color = Palette.soft, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                item { Spacer(Modifier.height(90.dp)) }
            }
        }
        if (!selecting) {
            FloatingActionButton(
                onClick = { importer.launch(mimeTypes) },
                containerColor = Palette.accent,
                modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp),
            ) { Icon(Icons.Filled.Add, "Add files") }
        }
    }

    confirm?.let { set ->
        ConfirmDelete(
            title = "Delete ${set.size} file${if (set.size == 1) "" else "s"}?",
            message = "The files are removed from the app. This can't be undone.",
            onConfirm = { set.forEach { it.delete() }; selected = emptySet(); selecting = false; version++ },
            onDismiss = { confirm = null },
        )
    }
}

private fun copyIn(context: Context, uri: Uri) {
    val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
    } ?: "file-${System.currentTimeMillis()}"
    val dir = filesDir(context)
    var target = File(dir, name)
    var n = 2
    while (target.exists()) {
        val base = name.substringBeforeLast('.')
        val ext = name.substringAfterLast('.', "")
        target = File(dir, if (ext.isEmpty()) "$base $n" else "$base $n.$ext")
        n++
    }
    runCatching {
        context.contentResolver.openInputStream(uri)?.use { input -> target.outputStream().use { input.copyTo(it) } }
    }
}

@Composable
private fun FileReaderScreen(file: File, onBack: () -> Unit) {
    val context = LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Bar(file.nameWithoutExtension, onBack = onBack, actions = {
            IconButton(onClick = { share(context, file) }) { Icon(Icons.Filled.Share, "Share") }
            IconButton(onClick = { confirm = true }) { Icon(Icons.Filled.Delete, "Delete") }
        })
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (file.extension.lowercase()) {
                "pdf" -> PdfReader(file)
                "docx" -> DocxReader(file)
                "txt", "text", "md" -> StyledTextReader(file)
                else -> Empty("Can't show this file here", "Use the Share button to open it in another app.")
            }
        }
    }
    if (confirm) {
        ConfirmDelete(title = "Delete \"${file.name}\"?", onConfirm = { file.delete(); onBack() }, onDismiss = { confirm = false })
    }
}

private fun share(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val type = when (file.extension.lowercase()) {
        "pdf" -> "application/pdf"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "doc" -> "application/msword"
        else -> "text/plain"
    }
    val send = Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, file.name))
}
