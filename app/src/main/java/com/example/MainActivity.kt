package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.carlog.garage.data.remote.configureAppCheck
import com.carlog.garage.ui.CarLogApp
import com.carlog.garage.ui.theme.CarLogTheme

class MainActivity : ComponentActivity() {
    private var quickFuelTriggerToken by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        handleShortcutIntent(intent)
        enableEdgeToEdge()
        setContent {
            CarLogTheme {
                CarLogApp(quickFuelTriggerToken = quickFuelTriggerToken)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShortcutIntent(intent)
    }

    private fun handleShortcutIntent(intent: Intent?) {
        if (intent?.action == ACTION_QUICK_FUEL_SCAN) {
            quickFuelTriggerToken += 1
            intent.action = null
        }
    }

    companion object {
        const val ACTION_QUICK_FUEL_SCAN = "com.carlog.garage.ACTION_QUICK_FUEL_SCAN"
    }
}
