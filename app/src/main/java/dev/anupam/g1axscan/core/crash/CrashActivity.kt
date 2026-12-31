package dev.anupam.g1axscan.core.crash

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.anupam.g1axscan.MainActivity
import dev.anupam.g1axscan.core.designsystem.G1BentoCard
import dev.anupam.g1axscan.core.designsystem.G1CanvasBackground
import dev.anupam.g1axscan.core.designsystem.G1DottedDivider
import dev.anupam.g1axscan.core.designsystem.G1Links
import dev.anupam.g1axscan.core.designsystem.G1PillButton
import dev.anupam.g1axscan.core.designsystem.G1Spacing
import dev.anupam.g1axscan.core.designsystem.G1StatusDot
import dev.anupam.g1axscan.core.designsystem.G1Theme
import dev.anupam.g1axscan.core.designsystem.G1Type
import dev.anupam.g1axscan.core.designsystem.G1axScanTheme
import dev.anupam.g1axscan.core.designsystem.ThemeMode

class CrashActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val report = intent.getStringExtra(EXTRA_REPORT)
            ?: CrashHandler.readLastCrash(this)
            ?: "No details recorded."
        setContent {
            G1axScanTheme(themeMode = ThemeMode.DARK) {
                CrashScreen(
                    report = report,
                    onRestart = {
                        val restart = Intent(this, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                        }
                        startActivity(restart)
                        finish()
                    }
                )
            }
        }
    }

    companion object {
        const val EXTRA_REPORT = "extra_crash_report"
    }
}

@Composable
private fun CrashScreen(
    report: String,
    onRestart: () -> Unit
) {
    val context = LocalContext.current
    val colors = G1Theme.colors
    G1CanvasBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(G1Spacing.screenMargin),
            verticalArrangement = Arrangement.spacedBy(G1Spacing.md)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("CRASHED", style = G1Type.displayHero, color = colors.textPrimary)
                G1StatusDot(size = 10.dp)
            }
            Text(
                text = "G1axScan caught an unexpected error and saved a local log. Your files and encrypted keys are untouched.",
                style = G1Type.body,
                color = colors.textMuted
            )
            G1BentoCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(G1Spacing.cardPadding)
            ) {
                Text("Diagnostic log", style = G1Type.displayCard, color = colors.onCardPrimary)
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                G1DottedDivider()
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                Text(
                    text = report,
                    style = G1Type.mono,
                    color = colors.onCardPrimaryMuted,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)
            ) {
                G1PillButton(
                    text = "Copy log",
                    icon = Icons.Rounded.ContentCopy,
                    inverted = false,
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("G1axScan Crash", report))
                        Toast.makeText(context, "Crash log copied", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f)
                )
                G1PillButton(
                    text = "Report",
                    icon = Icons.Rounded.MailOutline,
                    inverted = false,
                    onClick = {
                        runCatching {
                            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${G1Links.CONTACT_EMAIL}")).apply {
                                putExtra(Intent.EXTRA_SUBJECT, "G1axScan Crash Report")
                                putExtra(Intent.EXTRA_TEXT, report.take(4000))
                            }
                            context.startActivity(intent)
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
            G1PillButton(
                text = "Restart G1axScan",
                icon = Icons.Rounded.Refresh,
                inverted = true,
                onClick = onRestart,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
