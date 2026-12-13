package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DepositRequest
import com.example.data.model.ExchangeOrder
import com.example.data.model.FuturesPosition
import com.example.data.model.WithdrawalRequest
import com.example.export.CsvExportHelper
import com.example.export.CsvExportScope
import com.example.export.CsvStatusFilter
import com.example.ui.theme.BearishRed
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MonoPriceSmall
import com.example.ui.theme.NeonLime
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnNeonLime
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportCsvModalSheet(
    deposits: List<DepositRequest>,
    withdrawals: List<WithdrawalRequest>,
    orders: List<ExchangeOrder>,
    positions: List<FuturesPosition>,
    initialScope: CsvExportScope = CsvExportScope.ALL_HISTORY,
    isGuestMode: Boolean = false,
    onDismiss: () -> Unit,
    onExportComplete: (String) -> Unit,
    onRequestSignIn: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedScope by remember(initialScope) { mutableStateOf(initialScope) }
    var statusFilter by remember { mutableStateOf(CsvStatusFilter.ALL) }
    var isExporting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val payload = remember(selectedScope, statusFilter, deposits, withdrawals, orders, positions) {
        CsvExportHelper.buildPayload(
            scope = selectedScope,
            statusFilter = statusFilter,
            deposits = deposits,
            withdrawals = withdrawals,
            orders = orders,
            positions = positions
        )
    }

    val scopeRowCounts = remember(statusFilter, deposits, withdrawals, orders, positions) {
        CsvExportScope.entries.associateWith { s ->
            CsvExportHelper.buildPayload(
                scope = s,
                statusFilter = statusFilter,
                deposits = deposits,
                withdrawals = withdrawals,
                orders = orders,
                positions = positions
            ).rowCount
        }
    }

    val saveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isExporting = true
        errorMessage = null
        scope.launch {
            val result = CsvExportHelper.writeCsvToUri(context, uri, payload.csvContent)
            isExporting = false
            result.fold(
                onSuccess = {
                    val label = if (payload.rowCount == 1) "1 record" else "${payload.rowCount} records"
                    onExportComplete("Exported $label to ${payload.suggestedFileName}")
                    onDismiss()
                },
                onFailure = { err ->
                    errorMessage = err.localizedMessage ?: "Failed to save CSV file"
                }
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceDark
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        color = NeonLime.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, NeonLime.copy(alpha = 0.45f))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.TableChart,
                            contentDescription = null,
                            tint = NeonLime,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Export History as CSV",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "RFC-4180 UTF-8 • Compatible with Excel & Google Sheets",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }

                Surface(
                    color = SurfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, HairlineBorder)
                ) {
                    Text(
                        text = "${payload.rowCount} rows",
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonLime,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            if (isGuestMode && deposits.isEmpty() && withdrawals.isEmpty() && orders.isEmpty() && positions.isEmpty()) {
                Surface(
                    color = NeonLime.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, NeonLime.copy(alpha = 0.38f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Guest Preview has 0 cloud records. Sign in to export your synced trades & transfers, or save the empty CSV template.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        if (onRequestSignIn != null) {
                            Spacer(Modifier.width(8.dp))
                            TextButton(onClick = onRequestSignIn) {
                                Text("Sign In", color = NeonLime, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            Text(
                text = "Statement Scope",
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CsvExportScope.entries.forEach { option ->
                    val selected = option == selectedScope
                    val count = scopeRowCounts[option] ?: 0
                    Surface(
                        color = if (selected) SurfaceElevated else ObsidianBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (selected) NeonLime else HairlineBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedScope = option }
                            .testTag("export_scope_${option.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = option.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (selected) NeonLime else TextPrimary
                                )
                                Text(
                                    text = option.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "$count",
                                    style = MonoPriceSmall,
                                    color = if (selected) NeonLime else TextSecondary,
                                    fontWeight = FontWeight.Bold
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = NeonLime,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CsvStatusFilter.entries.forEach { filter ->
                    val active = filter == statusFilter
                    Surface(
                        color = if (active) NeonLime.copy(alpha = 0.16f) else ObsidianBg,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (active) NeonLime else HairlineBorder),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { statusFilter = filter }
                    ) {
                        Text(
                            text = filter.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) NeonLime else TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Live CSV Preview
            Surface(
                color = ObsidianBg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Preview",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        Text(
                            text = payload.suggestedFileName,
                            style = MonoPriceSmall,
                            color = NeonLime,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    HorizontalDivider(color = HairlineBorder)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .background(ObsidianBg)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            payload.previewLines.forEachIndexed { idx, line ->
                                Text(
                                    text = line,
                                    style = MonoPriceSmall,
                                    color = if (idx == 0) TextPrimary else TextSecondary,
                                    maxLines = 1
                                )
                            }
                            if (payload.rowCount == 0) {
                                Text(
                                    text = "(No data rows match current filter — header columns will still export)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            } else if (payload.rowCount > 3) {
                                Text(
                                    text = "... +${payload.rowCount - 3} more row(s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                        }
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    color = BearishRed.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, BearishRed.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = BearishRed,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        isExporting = true
                        errorMessage = null
                        scope.launch {
                            val res = CsvExportHelper.createShareIntent(
                                context = context,
                                fileName = payload.suggestedFileName,
                                csvContent = payload.csvContent
                            )
                            isExporting = false
                            res.fold(
                                onSuccess = { intent ->
                                    context.startActivity(intent)
                                    onExportComplete("Prepared ${payload.suggestedFileName} for sharing")
                                    onDismiss()
                                },
                                onFailure = { err ->
                                    errorMessage = err.localizedMessage ?: "Unable to share CSV file"
                                }
                            )
                        }
                    },
                    enabled = !isExporting,
                    border = BorderStroke(1.dp, HairlineBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_csv_share_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Share CSV", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                }

                Button(
                    onClick = {
                        errorMessage = null
                        saveDocumentLauncher.launch(payload.suggestedFileName)
                    },
                    enabled = !isExporting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonLime,
                        contentColor = OnNeonLime
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_csv_save_button")
                ) {
                    if (isExporting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = OnNeonLime,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.FileDownload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Save CSV", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}
