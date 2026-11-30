package com.aula.devicestudio.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aula.devicestudio.ui.theme.StudioColors

@Composable
fun TopActionBar(
    activeProfileIndex: Int,
    onSelectProfile: (Int) -> Unit,
    onQuickBackup: () -> Unit,
    onRestoreDefaults: () -> Unit,
    onApplyToDevice: () -> Unit,
    onToggleHexConsole: () -> Unit,
    isConsoleOpen: Boolean,
    consoleLogCount: Int,
    isBusy: Boolean,
    isConnected: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
        color = StudioColors.Panel,
        border = BorderStroke(1.dp, StudioColors.Border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Profile Selector Tabs (Profile 1, 2, 3)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Profile:",
                    fontSize = 11.sp,
                    color = StudioColors.TextMuted,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(end = 4.dp)
                )

                listOf("Profile 1", "Profile 2", "Profile 3").forEachIndexed { index, title ->
                    val isSelected = index == activeProfileIndex
                    Surface(
                        color = if (isSelected) StudioColors.PanelHover else Color.Transparent,
                        shape = RoundedCornerShape(8.dp),
                        border = if (isSelected) BorderStroke(1.dp, StudioColors.Primary.copy(alpha = 0.7f)) else BorderStroke(1.dp, StudioColors.Border.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelectProfile(index) }
                    ) {
                        Text(
                            text = title,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) StudioColors.Primary else StudioColors.TextSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Right Action Controls
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Quick Backup Button
                OutlinedButton(
                    onClick = onQuickBackup,
                    enabled = isConnected && !isBusy,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, StudioColors.Border),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StudioColors.TextPrimary),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sao lưu nhanh", fontSize = 11.sp)
                }

                // Restore Defaults Button
                OutlinedButton(
                    onClick = onRestoreDefaults,
                    enabled = isConnected && !isBusy,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, StudioColors.Border),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StudioColors.AccentAmber),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Khôi phục", fontSize = 11.sp)
                }

                // Primary SAVE TO DEVICE Button (Prominent)
                Button(
                    onClick = onApplyToDevice,
                    enabled = isConnected && !isBusy,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioColors.Primary,
                        contentColor = Color(0xFF041926),
                        disabledContainerColor = StudioColors.Primary.copy(alpha = 0.3f),
                        disabledContentColor = Color(0xFF041926).copy(alpha = 0.5f)
                    ),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            color = Color(0xFF041926),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Đang ghi...", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Lưu vào phím (Ctrl+S)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // DevTools Hex Console Drawer Toggle Button
                Box {
                    IconButton(
                        onClick = onToggleHexConsole,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isConsoleOpen) StudioColors.PanelHover else Color.Transparent)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Code,
                            contentDescription = "DevTools Console",
                            tint = if (isConsoleOpen) StudioColors.Primary else StudioColors.TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (consoleLogCount > 0) {
                        Badge(
                            containerColor = StudioColors.Primary,
                            contentColor = Color(0xFF082F49),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 2.dp, end = 2.dp)
                        ) {
                            Text(
                                text = if (consoleLogCount > 99) "99+" else "$consoleLogCount",
                                fontSize = 8.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }
    }
}
