package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.notifications.ExchangeNotificationManager
import com.example.ui.BitunixApp
import com.example.ui.theme.BitunixTheme

class MainActivity : ComponentActivity() {
    private var openAlertsSignal by mutableIntStateOf(0)
    private var deepLinkAlertSymbol by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ExchangeNotificationManager.init(applicationContext)
        handleNotificationIntent(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            BitunixTheme {
                BitunixApp(
                    openAlertsSignal = openAlertsSignal,
                    deepLinkAlertSymbol = deepLinkAlertSymbol
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(ExchangeNotificationManager.EXTRA_OPEN_ALERTS, false) == true) {
            deepLinkAlertSymbol = intent.getStringExtra(ExchangeNotificationManager.EXTRA_ALERT_SYMBOL)
            openAlertsSignal++
        }
    }
}

