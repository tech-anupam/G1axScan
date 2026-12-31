package dev.anupam.g1axscan.core.designsystem

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

const val SUPPORT_UPI_ID = "anupambuilds@fam"

@Composable
fun G1DonateDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val colors = G1Theme.colors

    Dialog(onDismissRequest = onDismiss) {
        G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = AccentRed,
                        modifier = Modifier.size(20.dp)
                    )
                    Text("Buy me a coffee", style = G1Type.displayCard, color = colors.onCardPrimary)
                }
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = colors.onCardPrimaryMuted,
                    modifier = Modifier.size(22.dp).clickable(onClick = onDismiss)
                )
            }
            Spacer(modifier = Modifier.height(G1Spacing.sm))
            Text(
                text = "Support free development. G1axScan stays offline, ad-free, and watermark-free.",
                style = G1Type.body,
                color = colors.onCardPrimaryMuted
            )
            Spacer(modifier = Modifier.height(G1Spacing.sm))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(G1Radius.sm))
                    .clickable {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("UPI ID", SUPPORT_UPI_ID))
                        Toast.makeText(context, "Copied $SUPPORT_UPI_ID", Toast.LENGTH_SHORT).show()
                    },
                shape = RoundedCornerShape(G1Radius.sm),
                color = colors.cardSubtle,
                border = BorderStroke(1.dp, colors.hairlineOnPrimary)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(SUPPORT_UPI_ID, style = G1Type.monoLabel, color = colors.onCardPrimary)
                    Spacer(modifier = Modifier.size(8.dp))
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy UPI", tint = colors.onCardPrimaryMuted, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(modifier = Modifier.height(G1Spacing.md))
            G1DottedDivider()
            Spacer(modifier = Modifier.height(G1Spacing.md))
            G1PillButton(
                text = "Open UPI app",
                icon = Icons.Rounded.Payments,
                inverted = true,
                onClick = {
                    val uri = Uri.parse(
                        "upi://pay?pa=$SUPPORT_UPI_ID&pn=Anupam&cu=INR&tn=${Uri.encode("Support G1axScan")}"
                    )
                    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(intent, "Pay with UPI"))
                    }.onFailure {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("UPI ID", SUPPORT_UPI_ID))
                        Toast.makeText(context, "No UPI app found. Copied $SUPPORT_UPI_ID", Toast.LENGTH_LONG).show()
                    }
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(G1Spacing.xs))
            G1PillButton(
                text = "Close",
                inverted = false,
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
