package dev.anupam.g1axscan.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun G1FolderCard(
    title: String,
    fileCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    pinned: Boolean = false,
    inverted: Boolean = false
) {
    val colors = G1Theme.colors
    val topColor = if (inverted) colors.cardInverted else Color(if (colors.isDark) 0xFF1F1F21 else 0xFFF9F9F6)
    val bottomColor = if (inverted) colors.cardInverted.copy(alpha = 0.88f) else colors.cardPrimary
    val sheetColor = if (inverted) colors.onCardInverted.copy(alpha = 0.22f) else colors.onCardPrimary.copy(alpha = 0.14f)
    val tabBackColor = if (inverted) colors.onCardInverted.copy(alpha = 0.12f) else colors.onCardPrimary.copy(alpha = 0.08f)
    val fg = if (inverted) colors.onCardInverted else colors.onCardPrimary
    val fgMuted = if (inverted) colors.onCardInvertedMuted else colors.onCardPrimaryMuted
    val shape = RoundedCornerShape(G1Radius.card)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(0.95f)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val r = 24.dp.toPx()
            val tabX = w * 0.48f
            val tabDrop = h * 0.11f

            drawRoundRect(
                color = tabBackColor,
                topLeft = Offset.Zero,
                size = Size(w, h),
                cornerRadius = CornerRadius(r, r)
            )
            drawRoundRect(
                color = sheetColor,
                topLeft = Offset(tabX - 6.dp.toPx(), 10.dp.toPx()),
                size = Size(w - tabX - 4.dp.toPx(), tabDrop + 12.dp.toPx()),
                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
            )
            val frontPath = Path().apply {
                moveTo(0f, r)
                quadraticTo(0f, 0f, r, 0f)
                lineTo(tabX - 24.dp.toPx(), 0f)
                cubicTo(
                    tabX - 6.dp.toPx(), 0f,
                    tabX - 2.dp.toPx(), tabDrop,
                    tabX + 18.dp.toPx(), tabDrop
                )
                lineTo(w - r, tabDrop)
                quadraticTo(w, tabDrop, w, tabDrop + r)
                lineTo(w, h - r)
                quadraticTo(w, h, w - r, h)
                lineTo(r, h)
                quadraticTo(0f, h, 0f, h - r)
                close()
            }
            drawPath(
                path = frontPath,
                brush = Brush.verticalGradient(
                    colors = listOf(topColor, bottomColor)
                )
            )
            drawPath(
                path = frontPath,
                color = if (inverted) colors.hairlineOnInverted else colors.hairlineOnPrimary,
                style = Stroke(width = 1.dp.toPx())
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(G1Spacing.cardPadding),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start
            ) {
                if (pinned) {
                    G1StatusDot(size = 7.dp)
                }
            }
            Column {
                Text(
                    text = title,
                    style = G1Type.title,
                    color = fg,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Files: $fileCount",
                    style = G1Type.monoLabel,
                    color = fgMuted
                )
            }
        }
    }
}

@Composable
fun G1AddFolderCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Add new",
    subtitle: String = "Tap to get started"
) {
    val colors = G1Theme.colors
    val shape = RoundedCornerShape(G1Radius.card)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(0.95f)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val dash = PathEffect.dashPathEffect(floatArrayOf(18f, 14f), 0f)
            val r = 24.dp.toPx()
            drawRoundRect(
                color = colors.textMuted.copy(alpha = 0.55f),
                topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                size = Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()),
                cornerRadius = CornerRadius(r, r),
                style = Stroke(width = 1.5.dp.toPx(), pathEffect = dash)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(G1Spacing.cardPadding),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = title,
                    style = G1Type.title,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(G1Spacing.xs))
                Text(
                    text = subtitle,
                    style = G1Type.caption,
                    color = colors.textMuted
                )
            }
            Box(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .align(Alignment.BottomEnd),
                    shape = CircleShape,
                    color = colors.cardInverted,
                    contentColor = colors.onCardInverted
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = title,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }
}
