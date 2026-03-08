package com.dinorin.realtimeobjectcounter

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.dinorin.realtimeobjectcounter.ui.MainScreen
import com.dinorin.realtimeobjectcounter.ui.theme.RealtimeObjectCounterTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RealtimeObjectCounterTheme {
                MainScreen()
            }
        }
    }
}
