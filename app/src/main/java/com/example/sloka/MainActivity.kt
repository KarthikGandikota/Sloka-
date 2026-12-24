package com.example.sloka

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.sloka.ui.navigation.SlokaNavHost
import com.example.sloka.ui.theme.SlokaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SlokaTheme {
                SlokaNavHost()
            }
        }
    }
}
