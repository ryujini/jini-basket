package com.jinisoft.jinibasket

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.jinisoft.jinibasket.ui.JiniBasketApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 게임 중 화면이 꺼지지 않게 합니다.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF4CF0D4),
                    background = Color(0xFF080D24),
                    surface = Color(0xFF101940)
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF080D24)) {
                    JiniBasketApp()
                }
            }
        }
    }
}
