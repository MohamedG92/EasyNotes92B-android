package com.mohamedg92.easynotes92b.notes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mohamedg92.easynotes92b.Bar
import com.mohamedg92.easynotes92b.ConfirmDelete
import com.mohamedg92.easynotes92b.Palette
import com.mohamedg92.easynotes92b.Stores
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NotesTab() {
    val store = Stores.notes(LocalContext.current)
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    val id = openId
    if (id != null && store.get(id) != null) {
        val close = { store.removeIfEmpty(id); openId = null }
        BackHandler(onBack = close)
        NoteDetail(id, onBack = close)
    } else {
        NotesList(onOpen = { openId = it })
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NotesList(onOpen: (String) -> Unit) {
    val store = Stores.notes(LocalContext.current)
    var search by rememberSaveable { mutableStateOf("") }
    var selecting by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var confirm by remember { mutableStateOf<Set<String>?>(null) }
    val shown = store.sorted.filter {
        search.isBlank() || it.title.contains(search, true) || it.body.contains(search, true)
    }
    val dateFmt = remember { SimpleDateFormat("d MMM", Locale.getDefault()) }

    BackHandler(enabled = selecting) { selecting = false; selected = emptySet() }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Bar(
                title = if (selecting) "${selected.size} selected" else "Notes",
                navigation = {
                    if (selecting) {
                        IconButton(onClick = { selecting = false; selected = emptySet() }) { Icon(Icons.Filled.Close, "Done") }
                    }
                },
                actions = {
                    if (selecting) {
                        TextButton(onClick = {
                            selected = if (selected.size == shown.size) emptySet() else shown.map { it.id }.toSet()
                        }) { Text(if (selected.size == shown.size) "None" else "All") }
                        IconButton(onClick = { confirm = selected }, enabled = selected.isNotEmpty()) {
                            Icon(Icons.Filled.Delete, "Delete")
                        }
                    } else if (store.notes.isNotEmpty()) {
                        TextButton(onClick = { selecting = true }) { Text("Select") }
                    }
                },
            )
            SearchField(search) { search = it }
            if (store.notes.isEmpty()) {
                Empty("No notes yet", "Tap + to write your first note.")
            }
            LazyColumn(Modifier.fillMaxSize()) {
                items(shown, key = { it.id }) { note ->
                    val isSel = note.id in selected
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .background(if (isSel) Palette.accent.copy(alpha = 0.25f) else Palette.card, RoundedCornerShape(14.dp))
                            .combinedClickable(
                                onClick = {
                                    if (selecting) selected = if (isSel) selected - note.id else selected + note.id
                                    else onOpen(note.id)
                                },
                                onLongClick = { confirm = setOf(note.id) },
                            )
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (selecting) SelectDot(isSel)
                        Column(Modifier.weight(1f)) {
                            Text(note.displayTitle, color = Palette.soft, fontWeight = FontWeight.SemiBold, fontSize = 17.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Row {
                                Text(dateFmt.format(Date(note.updated)), color = Palette.accent, fontSize = 14.sp)
                                Spacer(Modifier.width(8.dp))
                                Text(note.preview, color = Palette.muted, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(90.dp)) }
            }
        }
        if (!selecting) {
            FloatingActionButton(
                onClick = { onOpen(store.add().id) },
                containerColor = Palette.accent,
                modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp),
            ) { Icon(Icons.Filled.Add, "New note") }
        }
    }

    confirm?.let { ids ->
        ConfirmDelete(
            title = "Delete ${ids.size} note${if (ids.size == 1) "" else "s"}?",
            onConfirm = { store.delete(ids); selected = emptySet(); selecting = false },
            onDismiss = { confirm = null },
        )
    }
}

@Composable
fun SearchField(value: String, onChange: (String) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .background(Palette.card, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Search, null, tint = Palette.muted)
        Spacer(Modifier.width(8.dp))
        BasicTextField(
            value, onChange, singleLine = true,
            textStyle = TextStyle(color = Palette.soft, fontSize = 16.sp),
            cursorBrush = SolidColor(Palette.accent),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                if (value.isEmpty()) Text("Search", color = Palette.muted, fontSize = 16.sp)
                inner()
            },
        )
    }
}

@Composable
fun Empty(title: String, text: String) {
    Column(Modifier.fillMaxWidth().padding(top = 80.dp, start = 32.dp, end = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, color = Palette.soft, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(text, color = Palette.muted, fontSize = 15.sp)
    }
}

@Composable
private fun NoteDetail(id: String, onBack: () -> Unit) {
    val store = Stores.notes(LocalContext.current)
    val note = store.get(id) ?: return
    var title by remember(id) { mutableStateOf(note.title) }
    var body by remember(id) { mutableStateOf(TextFieldValue(note.body)) }
    var confirm by remember { mutableStateOf(false) }
    val titleFocus = remember { FocusRequester() }
    val bodyFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    fun run(c: NoteCommand) {
        body = NoteFormatter.apply(c, body)
        store.update(id, body = body.text)
    }

    LaunchedEffect(id) { if (note.isEmpty) titleFocus.requestFocus() }

    Column(Modifier.fillMaxSize().imePadding()) {
        Bar(title = "", onBack = onBack, actions = {
            IconButton(onClick = { confirm = true }) { Icon(Icons.Filled.Delete, "Delete note") }
        })
        BasicTextField(
            value = title,
            onValueChange = { title = it; store.update(id, title = it) },
            singleLine = true,
            textStyle = TextStyle(color = Palette.soft, fontSize = 28.sp, fontWeight = FontWeight.Bold),
            cursorBrush = SolidColor(Palette.accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { bodyFocus.requestFocus() }),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp).focusRequester(titleFocus),
            decorationBox = { inner ->
                if (title.isEmpty()) Text("Title", color = Palette.muted, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                inner()
            },
        )
        HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = Palette.accent.copy(alpha = 0.35f))
        BasicTextField(
            value = body,
            onValueChange = { new ->
                body = NoteFormatter.onEdit(body, new)
                store.update(id, body = body.text)
            },
            textStyle = TextStyle(color = Palette.soft, fontSize = 17.sp, lineHeight = 25.sp),
            cursorBrush = SolidColor(Palette.accent),
            visualTransformation = NoteVisual,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .focusRequester(bodyFocus)
                .onPreviewKeyEvent { e ->
                    // Hardware keyboard: Ctrl+1 heading, Ctrl+L numbered, Ctrl+Shift+L bullets, Ctrl+K checkbox, Ctrl+D date
                    if (e.type != KeyEventType.KeyDown || !e.isCtrlPressed) return@onPreviewKeyEvent false
                    when (e.key) {
                        Key.One -> run(NoteCommand.HEADING)
                        Key.L -> run(if (e.isShiftPressed) NoteCommand.BULLET else NoteCommand.NUMBERED)
                        Key.K -> run(NoteCommand.CHECKBOX)
                        Key.D -> run(NoteCommand.DATE)
                        else -> return@onPreviewKeyEvent false
                    }
                    true
                },
        )
        // The bar above the keyboard.
        Row(
            Modifier.fillMaxWidth().background(Palette.card).horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToolButton("H") { run(NoteCommand.HEADING) }
            ToolButton("1.") { run(NoteCommand.NUMBERED) }
            ToolButton("•") { run(NoteCommand.BULLET) }
            ToolButton("☐") { run(NoteCommand.CHECKBOX) }
            IconButton(onClick = { run(NoteCommand.DATE) }) { Icon(Icons.Filled.DateRange, "Date", tint = Palette.accent) }
            IconButton(onClick = { focusManager.clearFocus() }) { Icon(Icons.Filled.KeyboardArrowDown, "Hide keyboard", tint = Palette.accent) }
        }
    }

    if (confirm) {
        ConfirmDelete(title = "Delete this note?", onConfirm = { store.delete(listOf(id)); onBack() }, onDismiss = { confirm = false })
    }
}

@Composable
private fun ToolButton(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Text(label, color = Palette.accent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun PrimaryButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick, enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = Palette.accent, contentColor = MaterialTheme.colorScheme.onPrimary),
    ) { Text(text) }
}

/** The round tick shown in front of rows while selecting. */
@Composable
fun SelectDot(checked: Boolean) {
    Box(
        Modifier
            .padding(end = 12.dp)
            .size(24.dp)
            .background(if (checked) Palette.accent else androidx.compose.ui.graphics.Color.Transparent, CircleShape)
            .border(2.dp, if (checked) Palette.accent else Palette.muted, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) Icon(Icons.Filled.Check, null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(16.dp))
    }
}
