package dev.anupam.g1axscan

import android.content.Intent
import android.net.Uri
import android.os.Build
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

data class IncomingShare(
    val uris: List<Uri>,
    val mimeType: String,
    val token: Long = System.nanoTime()
)

class MainActivity : ComponentActivity() {
    private var incomingShareState = mutableStateOf<IncomingShare?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)
        val container = (application as G1axScanApp).container
        setContent {
            var themeMode by remember { mutableStateOf(container.prefsStore.load().themeMode) }
            val pendingShare by incomingShareState
            G1axScanTheme(themeMode = themeMode) {
                G1RootShell(
                    container = container,
                    themeMode = themeMode,
                    onThemeModeChange = { themeMode = it },
                    incomingShare = pendingShare,
                    onIncomingShareHandled = { incomingShareState.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action ?: return
        val mime = intent.type.orEmpty()
        when (action) {
            Intent.ACTION_SEND -> {
                val uri = readStreamUri(intent) ?: return
                incomingShareState.value = IncomingShare(listOf(uri), mime)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val list = readStreamUriList(intent)
                if (list.isNotEmpty()) {
                    incomingShareState.value = IncomingShare(list, mime)
                }
            }
        }
    }

    private fun readStreamUri(intent: Intent): Uri? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
    }

    private fun readStreamUriList(intent: Intent): List<Uri> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
        }
    }
}
