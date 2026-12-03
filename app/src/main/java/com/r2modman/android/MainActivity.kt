package com.r2modman.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.r2modman.android.ui.ModmanTheme
import com.r2modman.android.ui.RootScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ModmanTheme {
                RootScreen()
            }
        }
    }
}
