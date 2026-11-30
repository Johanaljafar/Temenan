package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import com.example.notification.NotificationDeepLinkRouter
import com.example.notification.TheaterNotificationHelper
import com.example.ui.navigation.TheaterFulldayApp
import com.example.ui.theme.TheaterFulldayTheme

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        TheaterNotificationHelper.ensureChannel(this)
        NotificationDeepLinkRouter.emitFromIntent(intent)
        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            TheaterFulldayTheme {
                TheaterFulldayApp(windowSizeClass = windowSizeClass)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        NotificationDeepLinkRouter.emitFromIntent(intent)
    }
}
