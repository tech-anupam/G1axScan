package dev.anupam.g1axscan.core.designsystem

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.anupam.g1axscan.R

object G1Links {
    const val GITHUB_URL = "https://github.com/tech-anupam/G1axScan"
    const val PORTFOLIO_URL = "https://anupambuilds.store"
    const val CONTACT_EMAIL = "techwithanupam@gmail.com"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun G1InfoSheet(
    onDismiss: () -> Unit
) {
    val colors = G1Theme.colors
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.cardPrimary,
        contentColor = colors.onCardPrimary,
        shape = RoundedCornerShape(topStart = G1Radius.cardLarge, topEnd = G1Radius.cardLarge)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = G1Spacing.screenMargin)
                .padding(bottom = G1Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(G1Spacing.gridGap)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "G1AXSCAN",
                    style = G1Type.displayPage,
                    color = colors.onCardPrimary
                )
                G1StatusDot(size = 8.dp)
            }
            Text(
                text = "Offline-first document, ID card, book, and QR scanner. No watermarks, no accounts, no forced cloud.",
                style = G1Type.body,
                color = colors.onCardPrimaryMuted
            )
            G1DottedDivider()
            LinkRowPainter(
                painter = painterResource(id = R.drawable.ic_github),
                title = "Source on GitHub",
                subtitle = "tech-anupam/G1axScan",
                onClick = { openUrl(context, G1Links.GITHUB_URL) }
            )
            LinkRowPainter(
                painter = painterResource(id = R.drawable.ic_globe),
                title = "Portfolio",
                subtitle = "anupambuilds.store",
                onClick = { openUrl(context, G1Links.PORTFOLIO_URL) }
            )
            LinkRow(
                icon = Icons.Rounded.MailOutline,
                title = "Paid development",
                subtitle = G1Links.CONTACT_EMAIL,
                onClick = { openEmail(context, G1Links.CONTACT_EMAIL) }
            )
            LinkRow(
                icon = Icons.Rounded.Favorite,
                title = "Support via UPI",
                subtitle = SUPPORT_UPI_ID,
                onClick = {
                    val uri = Uri.parse("upi://pay?pa=$SUPPORT_UPI_ID&pn=Anupam&cu=INR&tn=${Uri.encode("Support G1axScan")}")
                    runCatching { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_VIEW, uri), "Pay with UPI")) }
                }
            )
            G1BentoCard(
                modifier = Modifier.fillMaxWidth(),
                inverted = true,
                contentPadding = PaddingValues(G1Spacing.cardPadding)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = colors.onCardInverted,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Minimal permissions",
                        style = G1Type.title,
                        color = colors.onCardInverted
                    )
                }
                Spacer(modifier = Modifier.height(G1Spacing.xs))
                Text(
                    text = "Requests camera access only when scanning. Uses the system file picker for imports. Never asks for Accessibility, Overlay, or All Files access.",
                    style = G1Type.caption,
                    color = colors.onCardInvertedMuted
                )
            }
        }
    }
}

@Composable
private fun LinkRowPainter(
    painter: Painter,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = G1Theme.colors
    val shape = RoundedCornerShape(G1Radius.md)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick),
        shape = shape,
        color = colors.cardSubtle,
        contentColor = colors.onCardSubtle,
        border = BorderStroke(1.dp, colors.hairlineOnPrimary)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = G1Spacing.md, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painter,
                contentDescription = null,
                tint = colors.onCardSubtle,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(G1Spacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = G1Type.title,
                    color = colors.onCardSubtle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = G1Type.monoLabel,
                    color = colors.onCardPrimaryMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Rounded.ArrowOutward,
                contentDescription = "Open",
                tint = colors.onCardPrimaryMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun LinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = G1Theme.colors
    val shape = RoundedCornerShape(G1Radius.md)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick),
        shape = shape,
        color = colors.cardSubtle,
        contentColor = colors.onCardSubtle,
        border = BorderStroke(1.dp, colors.hairlineOnPrimary)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = G1Spacing.md, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.onCardSubtle,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(G1Spacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = G1Type.title,
                    color = colors.onCardSubtle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = G1Type.monoLabel,
                    color = colors.onCardPrimaryMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Rounded.ArrowOutward,
                contentDescription = "Open",
                tint = colors.onCardPrimaryMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}

private fun openEmail(context: Context, email: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email")).apply {
            putExtra(Intent.EXTRA_SUBJECT, "G1axScan inquiry")
        }
        context.startActivity(intent)
    }
}
