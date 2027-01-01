package dev.anupam.g1axscan.feature.pdf

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BurstMode
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.SwapVert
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.anupam.g1axscan.core.designsystem.G1DottedDivider
import dev.anupam.g1axscan.core.designsystem.G1Radius
import dev.anupam.g1axscan.core.designsystem.G1Spacing
import dev.anupam.g1axscan.core.designsystem.G1Theme
import dev.anupam.g1axscan.core.designsystem.G1Type

data class ToolSheetEntry(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfToolsMenuSheet(
    selectedMode: PdfToolMode? = null,
    onDismiss: () -> Unit,
    onSelectTool: (PdfToolMode) -> Unit
) {
    val colors = G1Theme.colors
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = G1Spacing.screenMargin)
                .padding(bottom = G1Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(G1Spacing.sm)
        ) {
            Text(
                text = "PDF Tools",
                style = G1Type.displayPage,
                color = colors.onCardPrimary
            )
            Text(
                text = "Pick what you want to do. Your original files stay safe.",
                style = G1Type.caption,
                color = colors.onCardPrimaryMuted
            )
            G1DottedDivider()
            Spacer(modifier = Modifier.height(2.dp))
            PdfToolMode.entries.forEach { tool ->
                val isSelected = selectedMode == tool
                ToolListRow(
                    title = tool.label,
                    subtitle = tool.subtitle,
                    icon = tool.icon,
                    highlighted = isSelected,
                    onClick = {
                        onDismiss()
                        onSelectTool(tool)
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreToolsSheet(
    onDismiss: () -> Unit,
    onOpenBatchScan: () -> Unit,
    onOpenBookScan: () -> Unit,
    onOpenFromGallery: () -> Unit,
    onOpenSignature: () -> Unit,
    onOpenPdfTool: (PdfToolMode) -> Unit,
    onOpenAi: () -> Unit,
    onCreateDoc: () -> Unit,
    onCreateSheet: () -> Unit
) {
    val colors = G1Theme.colors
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = G1Spacing.screenMargin)
                .padding(bottom = G1Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(G1Spacing.sm)
        ) {
            Text(
                text = "More tools",
                style = G1Type.displayPage,
                color = colors.onCardPrimary
            )
            G1DottedDivider()
            Text("Scan & sign", style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
            ToolListRow(
                title = "Multi-page Scan",
                subtitle = "Scan several pages into one file",
                icon = Icons.Rounded.BurstMode,
                onClick = { onDismiss(); onOpenBatchScan() }
            )
            ToolListRow(
                title = "Book Scan",
                subtitle = "Split two open book pages side by side",
                icon = Icons.Rounded.AutoStories,
                onClick = { onDismiss(); onOpenBookScan() }
            )
            ToolListRow(
                title = "From Gallery",
                subtitle = "Pick photos from your phone to clean & save",
                icon = Icons.Rounded.PhotoLibrary,
                onClick = { onDismiss(); onOpenFromGallery() }
            )
            ToolListRow(
                title = "Signature",
                subtitle = "Draw or type a clean signature to sign docs",
                icon = Icons.Rounded.Draw,
                onClick = { onDismiss(); onOpenSignature() }
            )

            Spacer(modifier = Modifier.height(4.dp))
            Text("PDF tools", style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
            PdfToolMode.entries.forEach { tool ->
                ToolListRow(
                    title = tool.label,
                    subtitle = tool.subtitle,
                    icon = tool.icon,
                    onClick = { onDismiss(); onOpenPdfTool(tool) }
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text("Create & smart help", style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
            ToolListRow(
                title = "AI Helper",
                subtitle = "Summarize, explain, or format text (optional key)",
                icon = Icons.Rounded.AutoAwesome,
                onClick = { onDismiss(); onOpenAi() }
            )
            ToolListRow(
                title = "New Document",
                subtitle = "Write and export a clean text document",
                icon = Icons.Rounded.Description,
                onClick = { onDismiss(); onCreateDoc() }
            )
            ToolListRow(
                title = "New Sheet",
                subtitle = "Create a simple table or spreadsheet",
                icon = Icons.Rounded.GridOn,
                onClick = { onDismiss(); onCreateSheet() }
            )
        }
    }
}

@Composable
private fun ToolListRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    val colors = G1Theme.colors
    val bg = if (highlighted) colors.cardInverted else colors.cardSubtle
    val fg = if (highlighted) colors.onCardInverted else colors.onCardPrimary
    val fgMuted = if (highlighted) colors.onCardInvertedMuted else colors.onCardPrimaryMuted
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(G1Radius.md))
            .clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(G1Radius.md),
        color = bg,
        contentColor = fg,
        border = BorderStroke(1.dp, if (highlighted) colors.hairlineOnInverted else colors.hairlineOnPrimary)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = if (highlighted) colors.onCardInverted.copy(alpha = 0.14f) else colors.cardPrimary,
                border = BorderStroke(1.dp, if (highlighted) colors.hairlineOnInverted else colors.hairlineOnPrimary),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = G1Type.title,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = G1Type.caption,
                    color = fgMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = fgMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

val PdfToolMode.subtitle: String
    get() = when (this) {
        PdfToolMode.TARGET_KB -> "Shrink photo or PDF under a chosen file size"
        PdfToolMode.COMPRESS -> "Make a PDF smaller while keeping it clear"
        PdfToolMode.IMG_TO_PDF -> "Turn selected photos into a clean PDF"
        PdfToolMode.MERGE -> "Combine 2 or more PDFs into one file"
        PdfToolMode.SPLIT -> "Save only selected pages as a new PDF"
        PdfToolMode.REORDER -> "Rearrange PDF pages in any order"
    }

val PdfToolMode.icon: ImageVector
    get() = when (this) {
        PdfToolMode.TARGET_KB -> Icons.Rounded.Compress
        PdfToolMode.COMPRESS -> Icons.Rounded.PictureAsPdf
        PdfToolMode.IMG_TO_PDF -> Icons.Rounded.Image
        PdfToolMode.MERGE -> Icons.AutoMirrored.Rounded.MergeType
        PdfToolMode.SPLIT -> Icons.AutoMirrored.Rounded.CallSplit
        PdfToolMode.REORDER -> Icons.Rounded.SwapVert
    }
