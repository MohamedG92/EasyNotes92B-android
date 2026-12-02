package com.mohamedg92.easynotes92b.birthdays

import android.app.NotificationManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mohamedg92.easynotes92b.AppTheme
import com.mohamedg92.easynotes92b.Palette

/** The screen that appears over the lock screen at 22:00. "Got it" stops the ringing. */
class AlarmActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        @Suppress("DEPRECATION")
        window.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )
        val name = intent.getStringExtra(BirthdayScheduler.EXTRA_NAME).orEmpty()
        val code = intent.getIntExtra(BirthdayScheduler.EXTRA_CODE, 0)
        setContent {
            AppTheme {
                Column(
                    Modifier.fillMaxSize().background(Palette.bg).padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("🎂", fontSize = 96.sp)
                    Spacer(Modifier.height(16.dp))
                    Text("$name's birthday at midnight", color = Palette.soft, fontSize = 28.sp,
                        fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    Text("2 hours to go!", color = Palette.accent, fontSize = 18.sp)
                    Spacer(Modifier.height(40.dp))
                    Button(
                        onClick = {
                            getSystemService(NotificationManager::class.java).cancel(code)
                            finish()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Palette.accent, contentColor = Color.White),
                    ) { Text("Got it", fontSize = 20.sp, modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)) }
                }
            }
        }
    }
}
