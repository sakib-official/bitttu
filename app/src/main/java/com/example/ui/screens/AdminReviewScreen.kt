package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.DepositRequest
import com.example.data.model.KycRequest
import com.example.data.model.RequestStatus
import com.example.data.model.WithdrawalRequest
import com.example.ui.components.RequestStatusBadge
import com.example.ui.components.formatQuantity
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MonoPriceMedium
import com.example.ui.theme.MonoPriceSmall
import com.example.ui.theme.NeonLime
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AdminReviewScreen(
    isGlobalAdmin: Boolean,
    kycRequests: List<KycRequest>,
    depositRequests: List<DepositRequest>,
    withdrawalRequests: List<WithdrawalRequest>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onReviewKyc: (KycRequest, Boolean, String) -> Unit,
    onReviewDeposit: (DepositRequest, Boolean, String) -> Unit,
    onReviewWithdrawal: (WithdrawalRequest, Boolean, String) -> Unit
) {
    BackHandler(onBack = onBack)

    var queueTab by remember { mutableIntStateOf(0) } // 0=KYC, 1=Deposits, 2=Withdrawals
    var pendingOnly by remember { mutableStateOf(true) }
    var reviewNote by remember { mutableStateOf("") }

    val pendingKyc = kycRequests.count { it.parsedStatus == RequestStatus.PENDING }
    val pendingDep = depositRequests.count { it.parsedStatus == RequestStatus.PENDING }
    val pendingWdr = withdrawalRequests.count { it.parsedStatus == RequestStatus.PENDING }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Column {
                    Text("Admin Review Console", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Text(
                        text = if (isGlobalAdmin) "Global Platform Reviewer Mode" else "Account Manual Review Queue",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonLime
                    )
                }
            }
            Surface(
                color = if (pendingOnly) SurfaceElevated else SurfaceDark,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (pendingOnly) NeonLime else HairlineBorder),
                modifier = Modifier.clickable { pendingOnly = !pendingOnly }
            ) {
                Text(
                    text = if (pendingOnly) "Pending Only" else "All Statuses",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (pendingOnly) NeonLime else TextSecondary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "KYC ($pendingKyc)",
                "Deposits ($pendingDep)",
                "Withdrawals ($pendingWdr)"
            ).forEachIndexed { idx, label ->
                val active = idx == queueTab
                Surface(
                    color = if (active) SurfaceElevated else SurfaceDark,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (active) NeonLime else HairlineBorder),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { queueTab = idx }
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active) NeonLime else TextSecondary,
                        modifier = Modifier.padding(vertical = 9.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }

        OutlinedTextField(
            value = reviewNote,
            onValueChange = { reviewNote = it },
            label = { Text("Operator Review Note (Optional)") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp)
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (queueTab) {
                0 -> {
                    val itemsList = kycRequests.filter { !pendingOnly || it.parsedStatus == RequestStatus.PENDING }
                    if (itemsList.isEmpty()) {
                        item { AdminEmptyState("No KYC submissions in this queue.") }
                    } else {
                        items(itemsList, key = { it.id }) { req ->
                            AdminRequestCard(
                                title = "${req.fullName} (${req.country})",
                                subtitle = "${req.parsedDocType.label} • #${req.documentNumber}",
                                detail = "User: ${req.userEmail}\nDocs: ${req.frontDocLabel}, ${req.selfieLabel}",
                                status = req.parsedStatus,
                                reviewNote = req.reviewNote,
                                isBusy = isBusy,
                                onApprove = { onReviewKyc(req, true, reviewNote) },
                                onReject = { onReviewKyc(req, false, reviewNote.ifBlank { "Document unclear" }) }
                            )
                        }
                    }
                }
                1 -> {
                    val itemsList = depositRequests.filter { !pendingOnly || it.parsedStatus == RequestStatus.PENDING }
                    if (itemsList.isEmpty()) {
                        item { AdminEmptyState("No manual deposit requests in this queue.") }
                    } else {
                        items(itemsList, key = { it.id }) { req ->
                            AdminRequestCard(
                                title = "+${formatQuantity(req.amount)} ${req.asset} (${req.network})",
                                subtitle = "TXID: ${req.txId}",
                                detail = "User: ${req.userEmail}\nTo Vault: ${req.depositAddress}",
                                status = req.parsedStatus,
                                reviewNote = req.reviewNote,
                                isBusy = isBusy,
                                onApprove = { onReviewDeposit(req, true, reviewNote) },
                                onReject = { onReviewDeposit(req, false, reviewNote.ifBlank { "TXID not confirmed" }) }
                            )
                        }
                    }
                }
                else -> {
                    val itemsList = withdrawalRequests.filter { !pendingOnly || it.parsedStatus == RequestStatus.PENDING }
                    if (itemsList.isEmpty()) {
                        item { AdminEmptyState("No manual withdrawal requests in this queue.") }
                    } else {
                        items(itemsList, key = { it.id }) { req ->
                            AdminRequestCard(
                                title = "-${formatQuantity(req.amount)} ${req.asset} (${req.network})",
                                subtitle = "Net: ${formatQuantity(req.netAmount)} ${req.asset} (Fee ${req.networkFee})",
                                detail = "User: ${req.userEmail}\nDest (${req.destinationLabel}): ${req.destinationAddress}",
                                status = req.parsedStatus,
                                reviewNote = req.reviewNote,
                                isBusy = isBusy,
                                onApprove = { onReviewWithdrawal(req, true, reviewNote) },
                                onReject = { onReviewWithdrawal(req, false, reviewNote.ifBlank { "Compliance hold - refunded" }) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminRequestCard(
    title: String,
    subtitle: String,
    detail: String,
    status: RequestStatus,
    reviewNote: String?,
    isBusy: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    Surface(
        color = SurfaceDark,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MonoPriceMedium, color = TextPrimary, modifier = Modifier.weight(1f))
                RequestStatusBadge(status)
            }
            Text(subtitle, style = MaterialTheme.typography.titleSmall, color = NeonLime)
            Text(detail, style = MonoPriceSmall, color = TextSecondary)
            if (!reviewNote.isNullOrBlank()) {
                Text("Note: $reviewNote", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }

            if (status == RequestStatus.PENDING) {
                HorizontalDivider(color = HairlineBorder)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onReject,
                        enabled = !isBusy,
                        border = BorderStroke(1.dp, BearishRed.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_reject_button")
                    ) {
                        Text("Reject", color = BearishRed, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onApprove,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = BullishGreen, contentColor = TextPrimary),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_approve_button")
                    ) {
                        Text("Approve", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminEmptyState(text: String) {
    Surface(
        color = SurfaceDark,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, modifier = Modifier.padding(18.dp))
    }
}
