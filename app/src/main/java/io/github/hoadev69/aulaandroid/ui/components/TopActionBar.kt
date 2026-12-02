package io.github.hoadev69.aulaandroid.ui.components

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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.hoadev69.aulaandroid.ui.i18n.I18n
import io.github.hoadev69.aulaandroid.ui.theme.StudioColors

/**
 * Shared Desktop ProfileToolbar modeled after AULA Toolkit ProfileBar.tsx (Section 9),
 * fully localized via I18n.S.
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
    val s = I18n.S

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
                text = s.profileLabel,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
                color = StudioColors.TextMuted,
                modifier = Modifier.padding(end = 4.dp)
            )

            StudioSelect(
                options = profiles.map { (idx, name) -> idx to s.trDynamic(name) },
                selected = activeProfileIndex,
                onSelect = onSelectProfile,
                minWidth = 156.dp
            )

            ToolbarGhostIconButton(
                icon = Icons.Default.Edit,
                tooltip = s.profileRenameTooltip,
                enabled = false,
                onClick = { onPlaceholderNotice(s.profileRenameNotice) }
            )
            ToolbarGhostIconButton(
                icon = Icons.Default.Add,
                tooltip = s.profileCreateTooltip,
                enabled = false,
                onClick = { onPlaceholderNotice(s.profileCreateNotice) }
            )
            ToolbarGhostIconButton(
                icon = Icons.Default.ContentCopy,
                tooltip = s.profileDuplicateTooltip,
                enabled = false,
                onClick = { onPlaceholderNotice(s.profileDuplicateNotice) }
            )
            ToolbarGhostIconButton(
                icon = Icons.Default.DeleteOutline,
                tooltip = s.profileDeleteTooltip,
                enabled = false,
                onClick = { onPlaceholderNotice(s.profileDeleteNotice) }
            )

            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .width(1.dp)
                    .height(20.dp)
                    .background(StudioColors.Border)
            )

            SecondaryActionButton(
                text = s.profileImport,
                icon = Icons.Default.Upload,
                enabled = !isBusy,
                onClick = onImportJson
            )
            SecondaryActionButton(
                text = s.profileExport,
                icon = Icons.Default.Download,
                enabled = !isBusy,
                onClick = onExportJson
            )

            Spacer(Modifier.weight(1f))

            if (onQuickBackup != null) {
                SecondaryActionButton(
                    text = s.profileBackupOnboard,
                    icon = Icons.Default.Save,
                    enabled = isOnline && !isBusy,
                    onClick = onQuickBackup
                )
            }
            if (onApplyToDevice != null && isVerifiedDriver) {
                PrimaryActionButton(
                    text = s.profileApplyToDevice,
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
