package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.KycStatus
import com.example.data.model.UserProfile
import com.example.ui.components.KycStatusPill
import com.example.ui.components.SecurityPinDialog
import com.example.ui.theme.BearishRed
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.NeonLime
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnNeonLime
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileModalSheet(
    userProfile: UserProfile?,
    userEmail: String,
    isGlobalAdmin: Boolean,
    pendingAdminCount: Int,
    activeAlertCount: Int = 0,
    onDismiss: () -> Unit,
    onOpenKyc: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenAlerts: () -> Unit = {},
    onOpenExportCsv: () -> Unit = {},
    onSavePin: (String) -> Unit,
    onSignOut: () -> Unit
) {
    var showPinSetup by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SurfaceDark) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(NeonLime),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = (userProfile?.displayName ?: userEmail).take(2).uppercase(),
                            color = OnNeonLime,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(userProfile?.displayName ?: "Bitunix Trader", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(userEmail, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
                KycStatusPill(status = userProfile?.parsedKycStatus ?: KycStatus.UNVERIFIED, onClick = {
                    onDismiss()
                    onOpenKyc()
                })
            }

            HorizontalDivider(color = HairlineBorder)

            ProfileRowItem(
                icon = Icons.Filled.VerifiedUser,
                title = "Identity Verification (KYC)",
                subtitle = "Status: ${userProfile?.kycStatus ?: "UNVERIFIED"}",
                onClick = {
                    onDismiss()
                    onOpenKyc()
                }
            )
            ProfileRowItem(
                icon = Icons.Filled.Lock,
                title = if (userProfile?.hasWithdrawalPin == true) "Update 6-Digit Withdrawal PIN" else "Set 6-Digit Withdrawal PIN",
                subtitle = if (userProfile?.hasWithdrawalPin == true) "Security PIN active" else "Required for manual withdrawals",
                onClick = { showPinSetup = true }
            )
            ProfileRowItem(
                icon = Icons.Filled.NotificationsActive,
                title = "Price Alerts & Push Notifications",
                subtitle = "$activeAlertCount active triggers",
                onClick = {
                    onDismiss()
                    onOpenAlerts()
                }
            )
            ProfileRowItem(
                icon = Icons.Filled.FileDownload,
                title = "Export History (CSV)",
                subtitle = "Download transactions, orders & futures statement",
                onClick = {
                    onDismiss()
                    onOpenExportCsv()
                }
            )
            ProfileRowItem(
                icon = Icons.Filled.AdminPanelSettings,
                title = "Admin Review Console",
                subtitle = "${if (isGlobalAdmin) "Global Admin" else "Account Queue"} • $pendingAdminCount pending",
                onClick = {
                    onDismiss()
                    onOpenAdmin()
                }
            )

            OutlinedButton(
                onClick = {
                    onDismiss()
                    onSignOut()
                },
                border = BorderStroke(1.dp, BearishRed.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = BearishRed, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Sign Out", color = BearishRed, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(14.dp))
        }
    }

    if (showPinSetup) {
        SecurityPinDialog(
            isSettingNewPin = true,
            onDismiss = { showPinSetup = false },
            onSubmitPin = { pin ->
                onSavePin(pin)
                showPinSetup = false
            }
        )
    }
}

@Composable
private fun ProfileRowItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        color = ObsidianBg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = NeonLime, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = TextSecondary)
        }
    }
}
