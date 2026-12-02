package com.mohamedg92.easynotes92b.birthdays

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.mohamedg92.easynotes92b.Bar
import com.mohamedg92.easynotes92b.ConfirmDelete
import com.mohamedg92.easynotes92b.Palette
import com.mohamedg92.easynotes92b.Person
import com.mohamedg92.easynotes92b.Stores
import com.mohamedg92.easynotes92b.notes.Empty
import com.mohamedg92.easynotes92b.notes.PrimaryButton
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private sealed interface BScreen {
    data object List : BScreen
    data class Edit(val id: String?) : BScreen
    data object Paste : BScreen
}

private val dayMonth = DateTimeFormatter.ofPattern("d MMMM")

@Composable
fun BirthdaysTab() {
    var screen by remember { mutableStateOf<BScreen>(BScreen.List) }
    AskPermissions()
    when (val s = screen) {
        BScreen.List -> BirthdayList(onEdit = { screen = BScreen.Edit(it) }, onPaste = { screen = BScreen.Paste })
        is BScreen.Edit -> {
            BackHandler { screen = BScreen.List }
            PersonEditor(s.id, onDone = { screen = BScreen.List })
        }
        BScreen.Paste -> {
            BackHandler { screen = BScreen.List }
            PasteList(onDone = { screen = BScreen.List })
        }
    }
}

@Composable
private fun AskPermissions() {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BirthdayList(onEdit: (String?) -> Unit, onPaste: () -> Unit) {
    val context = LocalContext.current
    val store = Stores.birthdays(context)
    var menu by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<Person?>(null) }
    val list = store.upcoming

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Bar("Birthdays")
            FullScreenAlarmHint()
            if (list.isEmpty()) {
                Empty("No birthdays yet", "Tap + to add someone. You get a reminder at 10:00 the day before and an alarm at 22:00.")
            }
            LazyColumn(Modifier.fillMaxSize()) {
                itemsIndexed(list, key = { _, p -> p.id }) { index, p ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .background(Palette.card, RoundedCornerShape(14.dp))
                            .combinedClickable(onClick = { onEdit(p.id) }, onLongClick = { confirm = p })
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${index + 1}.", color = Palette.accent, fontWeight = FontWeight.Bold, fontSize = 17.sp,
                            modifier = Modifier.widthIn(min = 30.dp))
                        Avatar(store.photo(p), p.name, 48.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.name, color = Palette.soft, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                            Text(p.next().format(dayMonth), color = Palette.muted, fontSize = 14.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            val d = p.daysUntil()
                            Text(
                                when (d) { 0 -> "🎉 Today"; 1 -> "Tomorrow"; else -> "in $d days" },
                                color = if (d <= 1) Palette.amber else Palette.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                            )
                            p.turningAge()?.let { Text("turns $it", color = Palette.muted, fontSize = 12.sp) }
                        }
                    }
                }
                item { Spacer(Modifier.height(90.dp)) }
            }
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(18.dp)) {
            FloatingActionButton(onClick = { menu = true }, containerColor = Palette.accent) { Icon(Icons.Filled.Add, "Add") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = Palette.card) {
                DropdownMenuItem(text = { Text("Add a person") }, onClick = { menu = false; onEdit(null) })
                DropdownMenuItem(text = { Text("Paste a list") }, onClick = { menu = false; onPaste() })
            }
        }
    }

    confirm?.let { p ->
        ConfirmDelete(title = "Delete ${p.name}?", onConfirm = { store.delete(p) }, onDismiss = { confirm = null })
    }
}

/** Android 14+ asks once before an app may show its alarm over the lock screen. */
@Composable
private fun FullScreenAlarmHint() {
    val context = LocalContext.current
    if (Build.VERSION.SDK_INT < 34) return
    val nm = context.getSystemService(NotificationManager::class.java)
    if (nm.canUseFullScreenIntent()) return
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .background(Palette.accent.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
            .clickable {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${context.packageName}"))
                )
            }
            .padding(12.dp),
    ) {
        Text("Tap to let the 22:00 alarm show on the lock screen", color = Palette.soft, fontSize = 14.sp)
    }
}

@Composable
fun Avatar(photo: Bitmap?, name: String, size: Dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(Palette.accent.copy(alpha = 0.35f)),
        contentAlignment = Alignment.Center,
    ) {
        if (photo != null) {
            Image(photo.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Text(name.take(1).uppercase().ifEmpty { "?" }, color = Palette.soft, fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.42f).sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PersonEditor(id: String?, onDone: () -> Unit) {
    val context = LocalContext.current
    val store = Stores.birthdays(context)
    val original = id?.let { pid -> store.people.firstOrNull { it.id == pid } }

    var name by rememberSaveable { mutableStateOf(original?.name ?: "") }
    var date by rememberSaveable {
        mutableStateOf(original?.let { LocalDate.of(it.year ?: 2000, it.month, it.day) } ?: LocalDate.now().minusYears(20))
    }
    var knowsYear by rememberSaveable { mutableStateOf(original?.let { it.year != null } ?: true) }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var picking by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) photo = runCatching { loadScaled(context, uri) }.getOrNull()
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        Bar(
            title = if (original == null) "New birthday" else "Edit birthday",
            onBack = onDone,
            actions = {
                if (original != null) IconButton(onClick = { confirm = true }) { Icon(Icons.Filled.Delete, "Delete") }
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        val base = original ?: Person(name = "", month = 1, day = 1)
                        store.save(
                            base.copy(name = name.trim(), month = date.monthValue, day = date.dayOfMonth, year = if (knowsYear) date.year else null),
                            photo,
                        )
                        onDone()
                    },
                ) { Text("Save", fontWeight = FontWeight.Bold) }
            },
        )
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clickable {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
            ) {
                Avatar(photo ?: original?.let { store.photo(it) }, name, 110.dp)
                Spacer(Modifier.height(6.dp))
                Text("Choose photo", color = Palette.accent, fontSize = 14.sp)
            }
            Field("Name", name) { name = it }
            Row(
                Modifier.fillMaxWidth().background(Palette.card, RoundedCornerShape(12.dp)).clickable { picking = true }.padding(16.dp),
            ) {
                Text("Birthday", color = Palette.soft, modifier = Modifier.weight(1f))
                Text(
                    if (knowsYear) date.format(DateTimeFormatter.ofPattern("d MMMM yyyy")) else date.format(dayMonth),
                    color = Palette.accent,
                )
            }
            Row(
                Modifier.fillMaxWidth().background(Palette.card, RoundedCornerShape(12.dp)).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("I know the birth year", color = Palette.soft, modifier = Modifier.weight(1f))
                Switch(knowsYear, { knowsYear = it }, colors = SwitchDefaults.colors(checkedTrackColor = Palette.accent))
            }
            Text("Notification at 10:00 the day before · alarm at 22:00 the night before.", color = Palette.muted, fontSize = 13.sp)
        }
    }

    if (picking) {
        val state = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    picking = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }

    if (confirm && original != null) {
        ConfirmDelete(title = "Delete ${original.name}?", onConfirm = { store.delete(original); onDone() }, onDismiss = { confirm = false })
    }
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit) {
    BasicTextField(
        value, onChange, singleLine = true,
        textStyle = TextStyle(color = Palette.soft, fontSize = 17.sp),
        cursorBrush = SolidColor(Palette.accent),
        modifier = Modifier.fillMaxWidth().background(Palette.card, RoundedCornerShape(12.dp)).padding(16.dp),
        decorationBox = { inner ->
            if (value.isEmpty()) Text(label, color = Palette.muted, fontSize = 17.sp)
            inner()
        },
    )
}

/** Paste a list like "Sam : 05/11" (one person per line, day/month) to add everyone at once. */
@Composable
private fun PasteList(onDone: () -> Unit) {
    val store = Stores.birthdays(LocalContext.current)
    val clipboard = LocalClipboardManager.current
    var text by remember { mutableStateOf(clipboard.getText()?.text ?: "") }
    val found = remember(text) { com.mohamedg92.easynotes92b.BirthdayStore.parse(text) }

    Column(Modifier.fillMaxSize().imePadding()) {
        Bar("Paste a list", onBack = onDone, actions = {
            TextButton(enabled = found.isNotEmpty(), onClick = { store.importList(text); onDone() }) {
                Text("Add ${found.size}", fontWeight = FontWeight.Bold)
            }
        })
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text("One person per line: name : day/month", color = Palette.muted, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            BasicTextField(
                text, { text = it },
                textStyle = TextStyle(color = Palette.soft, fontSize = 16.sp),
                cursorBrush = SolidColor(Palette.accent),
                modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp, max = 240.dp)
                    .background(Palette.card, RoundedCornerShape(12.dp)).padding(12.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text("${found.size} birthdays found", color = Palette.accent, fontWeight = FontWeight.Bold)
        }
        LazyColumn(Modifier.fillMaxSize().padding(top = 6.dp)) {
            itemsIndexed(found) { _, p ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Text(p.name, color = Palette.soft, modifier = Modifier.weight(1f))
                    Text(p.next().format(dayMonth), color = Palette.muted)
                }
            }
        }
    }
}

private fun loadScaled(context: android.content.Context, uri: Uri): Bitmap {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 600) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    val bmp = context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, opts) }
        ?: error("not an image")
    val scale = minOf(1f, 600f / maxOf(bmp.width, bmp.height))
    return if (scale < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true) else bmp
}
