package dev.anupam.g1axscan.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

enum class G1Destination(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val isCenterScan: Boolean = false
) {
    HOME("home", "Home", Icons.Rounded.Home),
    NOTES("scans", "Scans", Icons.AutoMirrored.Rounded.MenuBook),
    SCAN("scan", "Scan", Icons.Rounded.CenterFocusStrong, isCenterScan = true),
    FILES("files", "Files", Icons.Rounded.Folder),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings)
}

@Composable
fun G1FloatingDock(
    current: G1Destination,
    onSelect: (G1Destination) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = G1Theme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                horizontal = G1Spacing.screenMargin,
                vertical = G1Spacing.dockBottomMargin
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(G1Spacing.dockHeight),
            shape = CircleShape,
            color = colors.dockSurface,
            border = BorderStroke(1.dp, colors.dockBorder),
            shadowElevation = 6.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                G1Destination.entries.forEach { destination ->
                    DockItem(
                        destination = destination,
                        selected = destination == current,
                        onClick = { onSelect(destination) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DockItem(
    destination: G1Destination,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = G1Theme.colors
    val itemSize = if (destination.isCenterScan) 58.dp else 52.dp
    val bg by animateColorAsState(
        targetValue = if (selected) colors.dockItemActive else colors.dockItemInactive,
        animationSpec = tween(160),
        label = "dockBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) colors.dockIconActive else colors.dockIconInactive,
        animationSpec = tween(160),
        label = "dockFg"
    )
    Box(
        modifier = Modifier
            .size(itemSize)
            .clip(CircleShape)
            .background(bg)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = destination.label },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = destination.icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(if (destination.isCenterScan) 28.dp else 23.dp)
        )
        if (destination.isCenterScan) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-10).dp, y = 10.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(colors.accent)
            )
        }
    }
}
