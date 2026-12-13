package com.dayl.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.dayl.app.ui.DaylApp
import com.dayl.core.ui.theme.DaylTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as DaylApplication).container
        setContent {
            DaylTheme {
                DaylApp(container)
            }
        }
    }
}