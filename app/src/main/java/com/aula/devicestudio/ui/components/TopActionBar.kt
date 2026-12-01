package com.aula.devicestudio.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aula.devicestudio.ui.theme.StudioColors

/**
 * Shared Desktop ProfileToolbar modeled after AULA Toolkit ProfileBar.tsx (Section 9).
 * - Profile selector
 * - Rename, Create, Duplicate, Delete (UI Foundation placeholders — does not alter profile storage engine)
 * - Import / Export (connected to real ConfigBackupManager JSON import/export)
 * - Optional Quick Backup & Apply actions when real verified driver is online
 */
@Composable
fun ProfileToolbar(
    profiles: List<Pair<Int, String>>,
    activeProfileIndex: Int,
    onSelectProfile: (Int) -> Unit,
    onImportJson: () -> Unit,
    onExportJson: () -> Unit,
    onQuickBackup: (() -> Unit)? = null,
    onApplyToDevice: (() -> Unit)? = null,
    isOnline: Boolean,
    isVerifiedDriver: Boolean,
    isBusy: Boolean,
    onPlaceholderNotice: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = StudioColors.Panel,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, StudioColors.Border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "PROFILE",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
                color = StudioColors.TextMuted,
                modifier = Modifier.padding(end = 4.dp)
            )

            StudioSelect(
                options = profiles,
                selected = activeProfileIndex,
                onSelect = onSelectProfile,
                minWidth = 156.dp
            )

            // TODO(Phase-ProfileEngine): Wire Rename/Create/Duplicate/Delete once multi-profile persistence is added
            ToolbarGhostIconButton(
                icon = Icons.Default.Edit,
                tooltip = "Rename (UI Shell · Chưa nối Profile Engine)",
                enabled = false,
                onClick = { onPlaceholderNotice("Rename Profile chưa tích hợp trong giai đoạn UI Foundation.") }
            )
            ToolbarGhostIconButton(
                icon = Icons.Default.Add,
                tooltip = "Create Profile (UI Shell · Chưa nối Profile Engine)",
                enabled = false,
                onClick = { onPlaceholderNotice("Create Profile chưa tích hợp trong giai đoạn UI Foundation.") }
            )
            ToolbarGhostIconButton(
                icon = Icons.Default.ContentCopy,
                tooltip = "Duplicate Profile (UI Shell · Chưa nối Profile Engine)",
                enabled = false,
                onClick = { onPlaceholderNotice("Duplicate Profile chưa tích hợp trong giai đoạn UI Foundation.") }
            )
            ToolbarGhostIconButton(
                icon = Icons.Default.DeleteOutline,
                tooltip = "Delete Profile (UI Shell · Chưa nối Profile Engine)",
                enabled = false,
                onClick = { onPlaceholderNotice("Delete Profile chưa tích hợp trong giai đoạn UI Foundation.") }
            )

            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .width(1.dp)
                    .height(20.dp)
                    .background(StudioColors.Border)
            )

            // Connected to real ConfigBackupManager JSON import/export
            SecondaryActionButton(
                text = "Import",
                icon = Icons.Default.Upload,
                enabled = !isBusy,
                onClick = onImportJson
            )
            SecondaryActionButton(
                text = "Export",
                icon = Icons.Default.Download,
                enabled = !isBusy,
                onClick = onExportJson
            )

            Spacer(Modifier.weight(1f))

            if (onQuickBackup != null) {
                SecondaryActionButton(
                    text = "Backup Onboard",
                    icon = Icons.Default.Save,
                    enabled = isOnline && !isBusy,
                    onClick = onQuickBackup
                )
            }
            if (onApplyToDevice != null && isVerifiedDriver) {
                PrimaryActionButton(
                    text = "Apply to Device",
                    icon = Icons.Default.Check,
                    enabled = isOnline && !isBusy,
                    onClick = onApplyToDevice
                )
            }
        }
    }
}

@Composable
private fun ToolbarGhostIconButton(
    icon: ImageVector,
    tooltip: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(if (hovered && enabled) StudioColors.PanelHover else StudioColors.InputBg)
            .hoverable(interaction)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = tooltip,
            tint = if (enabled) StudioColors.TextSecondary else StudioColors.TextMuted.copy(alpha = 0.55f),
            modifier = Modifier.size(16.dp)
        )
    }
}
