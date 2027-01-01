package dev.anupam.g1axscan.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun G1CircularToggle(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    circleSize: Dp = 64.dp
) {
    val colors = G1Theme.colors
    val bg by animateColorAsState(
        targetValue = if (active) colors.cardInverted else colors.cardPrimary,
        animationSpec = tween(180),
        label = "toggleBg"
    )
    val fg by animateColorAsState(
        targetValue = if (active) colors.onCardInverted else colors.onCardPrimary,
        animationSpec = tween(180),
        label = "toggleFg"
    )
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier
                .size(circleSize)
                .clip(CircleShape)
                .clickable(role = Role.Switch, onClick = onToggle),
            shape = CircleShape,
            color = bg,
            contentColor = fg,
            border = BorderStroke(
                1.dp,
                if (active) colors.hairlineOnInverted else colors.hairlineOnPrimary
            ),
            shadowElevation = 2.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
        if (label != null) {
            Spacer(modifier = Modifier.height(G1Spacing.xs + 2.dp))
            Text(
                text = label,
                style = G1Type.label,
                color = if (active) colors.textPrimary else colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun G1Switch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = G1Theme.colors
    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.toggleOnTrack else colors.toggleOffTrack,
        animationSpec = tween(160),
        label = "switchTrack"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) colors.toggleOnThumb else colors.toggleOffThumb,
        animationSpec = tween(160),
        label = "switchThumb"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 4.dp,
        animationSpec = tween(160),
        label = "switchThumbOffset"
    )
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = G1Spacing.minTouch, minHeight = G1Spacing.minTouch)
            .clickable(role = Role.Switch) { onCheckedChange(!checked) },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(50.dp)
                .height(30.dp)
                .clip(CircleShape)
                .background(trackColor),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(thumbColor)
            )
        }
    }
}

@Composable
fun G1PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    inverted: Boolean = true,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    compact: Boolean = false
) {
    val colors = G1Theme.colors
    val bg = when {
        !enabled -> colors.cardSubtle
        inverted -> colors.cardInverted
        else -> colors.cardPrimary
    }
    val fg = when {
        !enabled -> colors.onCardPrimaryMuted
        inverted -> colors.onCardInverted
        else -> colors.onCardPrimary
    }
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = G1Spacing.minTouch)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        shape = CircleShape,
        color = bg,
        contentColor = fg,
        border = BorderStroke(
            1.dp,
            if (inverted) colors.hairlineOnInverted else colors.hairlineOnPrimary
        )
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 10.dp else G1Spacing.lg,
                vertical = 12.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(if (compact) 16.dp else 18.dp)
                )
                Spacer(modifier = Modifier.width(if (compact) 5.dp else G1Spacing.sm))
            }
            Text(
                text = text,
                style = G1Type.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun G1FilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = G1Theme.colors
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 40.dp)
            .clip(CircleShape)
            .clickable(role = Role.Tab, onClick = onClick),
        shape = CircleShape,
        color = if (selected) colors.cardInverted else colors.cardPrimary,
        contentColor = if (selected) colors.onCardInverted else colors.onCardPrimaryMuted,
        border = BorderStroke(
            1.dp,
            if (selected) colors.hairlineOnInverted else colors.hairlineOnPrimary
        )
    ) {
        Box(
            modifier = Modifier.padding(horizontal = G1Spacing.md, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = G1Type.label,
                maxLines = 1
            )
        }
    }
}

@Composable
fun G1SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val colors = G1Theme.colors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = G1Spacing.minTouch),
        shape = RoundedCornerShape(G1Radius.pill),
        color = colors.cardPrimary,
        contentColor = colors.onCardPrimary,
        border = BorderStroke(1.dp, colors.hairlineOnPrimary)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = G1Spacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = colors.onCardPrimaryMuted,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(G1Spacing.sm))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = G1Type.body,
                        color = colors.onCardPrimaryMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = G1Type.body.copy(color = colors.onCardPrimary),
                    cursorBrush = SolidColor(colors.onCardPrimary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(G1Spacing.minTouch)
                        .clip(CircleShape)
                        .clickable { onQueryChange("") },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = colors.onCardPrimaryMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
