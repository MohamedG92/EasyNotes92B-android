package com.mohamedg92.easynotes92b

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.mohamedg92.easynotes92b.birthdays.BirthdayScheduler
import com.mohamedg92.easynotes92b.birthdays.BirthdaysTab
import com.mohamedg92.easynotes92b.files.FilesTab
import com.mohamedg92.easynotes92b.notes.NotesTab

object Palette {
    val bg = Color(0xFF0D0221)
    val card = Color(0xFF1E0B33)
    val accent = Color(0xFFA855F7)
    val soft = Color(0xFFE9D5FF)
    val amber = Color(0xFFFBBF24)
    val link = Color(0xFF7DD3FC)
    val muted = Color(0xFF9CA3AF)
}

private val scheme: ColorScheme = darkColorScheme(
    primary = Palette.accent,
    onPrimary = Color.White,
    secondary = Palette.accent,
    background = Palette.bg,
    onBackground = Palette.soft,
    surface = Palette.bg,
    onSurface = Palette.soft,
    surfaceVariant = Palette.card,
    onSurfaceVariant = Palette.muted,
    surfaceContainer = Palette.card,
    surfaceContainerHigh = Palette.card,
    surfaceContainerHighest = Palette.card,
    secondaryContainer = Palette.accent.copy(alpha = 0.35f),
    error = Color(0xFFF87171),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = scheme, content = content)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        BirthdayScheduler.createChannels(this)
        setContent { AppTheme { App() } }
    }

    override fun onResume() {
        super.onResume()
        // Re-plan reminders every time the app comes to the front.
        BirthdayScheduler.rescheduleAll(this, Stores.birthdays(this).people.toList())
    }
}

@Composable
private fun App() {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val colors = NavigationBarItemDefaults.colors(
        selectedIconColor = Palette.accent,
        selectedTextColor = Palette.accent,
        indicatorColor = Palette.accent.copy(alpha = 0.2f),
        unselectedIconColor = Palette.muted,
        unselectedTextColor = Palette.muted,
    )
    Scaffold(
        containerColor = Palette.bg,
        bottomBar = {
            NavigationBar(containerColor = Palette.card) {
                NavigationBarItem(tab == 0, { tab = 0 }, { Icon(Icons.Filled.Edit, null) }, label = { Text("Notes") }, colors = colors)
                NavigationBarItem(tab == 1, { tab = 1 }, { Icon(Icons.Filled.DateRange, null) }, label = { Text("Birthdays") }, colors = colors)
                NavigationBarItem(tab == 2, { tab = 2 }, { Icon(Icons.Filled.List, null) }, label = { Text("Files") }, colors = colors)
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad).consumeWindowInsets(pad)) {
            when (tab) {
                0 -> NotesTab()
                1 -> BirthdaysTab()
                else -> FilesTab()
            }
        }
    }
}
