package dev.anupam.g1axscan

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.anupam.g1axscan.core.designsystem.G1axScanTheme
import dev.anupam.g1axscan.core.navigation.G1RootShell

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as G1axScanApp).container
        setContent {
            var themeMode by remember { mutableStateOf(container.prefsStore.load().themeMode) }
            G1axScanTheme(themeMode = themeMode) {
                G1RootShell(
                    container = container,
                    themeMode = themeMode,
                    onThemeModeChange = { themeMode = it }
                )
            }
        }
    }
}
