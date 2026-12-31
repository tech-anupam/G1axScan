package dev.anupam.g1axscan.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun G1CanvasBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val colors = G1Theme.colors
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(colors.canvasTop, colors.canvasBottom),
                    start = Offset(0f, 0f),
                    end = Offset(1080f, 2340f)
                )
            )
    ) {
        content()
    }
}

@Composable
fun G1BentoCard(
    modifier: Modifier = Modifier,
    inverted: Boolean = false,
    shape: Shape = RoundedCornerShape(G1Radius.card),
    contentPadding: PaddingValues = PaddingValues(G1Spacing.cardPadding),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = G1Theme.colors
    val containerColor = if (inverted) colors.cardInverted else colors.cardPrimary
    val contentColor = if (inverted) colors.onCardInverted else colors.onCardPrimary
    val borderColor = if (inverted) colors.hairlineOnInverted else colors.hairlineOnPrimary
    val clickModifier = if (onClick != null) {
        Modifier.clip(shape).clickable(onClick = onClick)
    } else {
        Modifier
    }
    Surface(
        modifier = modifier.then(clickModifier),
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun G1DottedDivider(
    modifier: Modifier = Modifier,
    color: Color = G1Theme.colors.onCardPrimaryMuted.copy(alpha = 0.45f),
    dotRadius: Dp = 1.25.dp,
    spacing: Dp = 7.dp
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(dotRadius * 2 + 2.dp)
    ) {
        val r = dotRadius.toPx()
        val step = spacing.toPx().coerceAtLeast(r * 3f)
        val cy = size.height / 2f
        var x = r
        while (x <= size.width - r) {
            drawCircle(color = color, radius = r, center = Offset(x, cy))
            x += step
        }
    }
}

@Composable
fun G1StatusDot(
    modifier: Modifier = Modifier,
    color: Color = G1Theme.colors.accent,
    size: Dp = 7.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
    )
}
