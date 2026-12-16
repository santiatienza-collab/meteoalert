package com.meteoalert.miapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.meteoalert.miapp.ui.MeteoApp
import com.meteoalert.miapp.ui.theme.MeteoalertTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MeteoalertTheme { MeteoApp() } }
    }
}
