package dev.anupam.g1axscan.core.designsystem

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun G1EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val colors = G1Theme.colors
    G1BentoCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(G1Spacing.lg)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(colors.cardSubtle),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.onCardPrimary,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.height(G1Spacing.md))
            Text(
                text = title,
                style = G1Type.displayCard,
                color = colors.onCardPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(G1Spacing.sm))
            Text(
                text = message,
                style = G1Type.body,
                color = colors.onCardPrimaryMuted,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(G1Spacing.lg))
                G1PillButton(
                    text = actionLabel,
                    onClick = onAction,
                    inverted = true
                )
            }
        }
    }
}

@Composable
fun G1LoadingState(
    label: String,
    modifier: Modifier = Modifier
) {
    val colors = G1Theme.colors
    val transition = rememberInfiniteTransition(label = "dotLoader")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dotPhase"
    )
    G1BentoCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(G1Spacing.lg)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(5) { index ->
                    val distance = kotlin.math.abs(phase - index)
                    val activeAlpha = (1f - (distance * 0.4f)).coerceIn(0.2f, 1f)
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .alpha(activeAlpha)
                            .clip(CircleShape)
                            .background(if (index == 2) colors.accent else colors.onCardPrimary)
                    )
                }
            }
            Spacer(modifier = Modifier.height(G1Spacing.md))
            Text(
                text = label,
                style = G1Type.monoLabel,
                color = colors.onCardPrimaryMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun G1ErrorState(
    title: String,
    message: String,
    retryLabel: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = G1Theme.colors
    G1BentoCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(G1Spacing.lg)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(colors.accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.height(G1Spacing.md))
            Text(
                text = title,
                style = G1Type.displayCard,
                color = colors.onCardPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(G1Spacing.sm))
            Text(
                text = message,
                style = G1Type.body,
                color = colors.onCardPrimaryMuted,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(G1Spacing.lg))
            G1PillButton(
                text = retryLabel,
                icon = Icons.Rounded.Refresh,
                onClick = onRetry,
                inverted = true
            )
        }
    }
}
