package com.example.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.model.DepositRequest
import com.example.data.model.ExchangeOrder
import com.example.data.model.FuturesPosition
import com.example.data.model.WithdrawalRequest
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class CsvExportScope(val title: String, val subtitle: String, val filePrefix: String) {
    ALL_HISTORY(
        title = "Combined Statement",
        subtitle = "Deposits, withdrawals, spot/futures orders & positions",
        filePrefix = "bitunix_statement"
    ),
    TRANSACTIONS_ONLY(
        title = "Transactions (Wallet)",
        subtitle = "Deposits & external withdrawals with TXIDs & fees",
        filePrefix = "bitunix_transactions"
    ),
    TRADES_ONLY(
        title = "Trades & Positions",
        subtitle = "Spot orders, perpetual futures orders & positions",
        filePrefix = "bitunix_trades"
    )
}

enum class CsvStatusFilter(val label: String) {
    ALL("All Statuses"),
    SETTLED_ONLY("Completed / Filled / Closed")
}

data class CsvExportPayload(
    val scope: CsvExportScope,
    val csvContent: String,
    val rowCount: Int,
    val previewLines: List<String>,
    val suggestedFileName: String
)

object CsvExportHelper {

    fun buildPayload(
        scope: CsvExportScope,
        statusFilter: CsvStatusFilter,
        deposits: List<DepositRequest>,
        withdrawals: List<WithdrawalRequest>,
        orders: List<ExchangeOrder>,
        positions: List<FuturesPosition>,
        nowMillis: Long = System.currentTimeMillis()
    ): CsvExportPayload {
        val filteredDeposits = when (statusFilter) {
            CsvStatusFilter.ALL -> deposits
            CsvStatusFilter.SETTLED_ONLY -> deposits.filter { it.status == "APPROVED" }
        }
        val filteredWithdrawals = when (statusFilter) {
            CsvStatusFilter.ALL -> withdrawals
            CsvStatusFilter.SETTLED_ONLY -> withdrawals.filter { it.status == "APPROVED" }
        }
        val filteredOrders = when (statusFilter) {
            CsvStatusFilter.ALL -> orders
            CsvStatusFilter.SETTLED_ONLY -> orders.filter { it.status == "FILLED" }
        }
        val filteredPositions = when (statusFilter) {
            CsvStatusFilter.ALL -> positions
            CsvStatusFilter.SETTLED_ONLY -> positions.filter { it.status == "CLOSED" }
        }

        val lines = when (scope) {
            CsvExportScope.TRANSACTIONS_ONLY -> buildTransactionsLines(filteredDeposits, filteredWithdrawals)
            CsvExportScope.TRADES_ONLY -> buildTradesLines(filteredOrders, filteredPositions)
            CsvExportScope.ALL_HISTORY -> buildCombinedLines(
                deposits = filteredDeposits,
                withdrawals = filteredWithdrawals,
                orders = filteredOrders,
                positions = filteredPositions
            )
        }

        val csvContent = lines.joinToString(separator = "\r\n", postfix = "\r\n")
        val rowCount = (lines.size - 1).coerceAtLeast(0)
        val previewLines = lines.take(4)
        val dateSuffix = formatFileTimestamp(nowMillis)
        return CsvExportPayload(
            scope = scope,
            csvContent = csvContent,
            rowCount = rowCount,
            previewLines = previewLines,
            suggestedFileName = "${scope.filePrefix}_$dateSuffix.csv"
        )
    }

    private fun buildTransactionsLines(
        deposits: List<DepositRequest>,
        withdrawals: List<WithdrawalRequest>
    ): List<String> {
        val header = csvRow(
            listOf(
                "Timestamp (UTC)",
                "Type",
                "Record ID",
                "Asset",
                "Network",
                "Gross Amount",
                "Network Fee",
                "Net Amount",
                "Address",
                "TXID / Wallet Label",
                "Status",
                "Review Note"
            )
        )

        val entries = mutableListOf<Pair<Long, List<String>>>()
        deposits.forEach { d ->
            val ts = d.createdAt.toEpochMillis()
            entries += ts to listOf(
                formatUtcTimestamp(ts),
                "DEPOSIT",
                d.id,
                d.asset,
                d.network,
                formatDecimal(d.amount),
                "0.00000000",
                formatDecimal(d.amount),
                d.depositAddress,
                d.txId,
                d.status,
                d.reviewNote.orEmpty()
            )
        }
        withdrawals.forEach { w ->
            val ts = w.createdAt.toEpochMillis()
            entries += ts to listOf(
                formatUtcTimestamp(ts),
                "WITHDRAWAL",
                w.id,
                w.asset,
                w.network,
                formatDecimal(w.amount),
                formatDecimal(w.networkFee),
                formatDecimal(w.netAmount),
                w.destinationAddress,
                w.destinationLabel,
                w.status,
                w.reviewNote.orEmpty()
            )
        }

        val rows = entries.sortedByDescending { it.first }.map { csvRow(it.second) }
        return listOf(header) + rows
    }

    private fun buildTradesLines(
        orders: List<ExchangeOrder>,
        positions: List<FuturesPosition>
    ): List<String> {
        val header = csvRow(
            listOf(
                "Timestamp (UTC)",
                "Category",
                "Record ID",
                "Market",
                "Symbol",
                "Side",
                "Order / Margin Mode",
                "Leverage",
                "Price / Entry Price",
                "Quantity / Size",
                "Filled Qty / Margin (USDT)",
                "Take Profit",
                "Stop Loss",
                "Realized PnL (USDT)",
                "Status"
            )
        )

        val entries = mutableListOf<Pair<Long, List<String>>>()
        orders.forEach { o ->
            val ts = o.createdAt.toEpochMillis()
            entries += ts to listOf(
                formatUtcTimestamp(ts),
                "ORDER",
                o.id,
                o.marketType,
                o.symbol,
                o.side,
                "${o.orderType}/${o.marginMode}",
                "${o.leverage}x",
                formatDecimal(o.price),
                formatDecimal(o.quantity),
                formatDecimal(o.filledQty),
                o.tpPrice?.let(::formatDecimal).orEmpty(),
                o.slPrice?.let(::formatDecimal).orEmpty(),
                "",
                o.status
            )
        }
        positions.forEach { p ->
            val ts = (p.updatedAt ?: p.createdAt).toEpochMillis()
            entries += ts to listOf(
                formatUtcTimestamp(ts),
                "FUTURES_POSITION",
                p.id,
                "FUTURES",
                p.symbol,
                p.side,
                p.marginMode,
                "${p.leverage}x",
                formatDecimal(p.entryPrice),
                formatDecimal(p.size),
                formatDecimal(p.margin),
                p.tpPrice?.let(::formatDecimal).orEmpty(),
                p.slPrice?.let(::formatDecimal).orEmpty(),
                formatDecimal(p.realizedPnl),
                p.status
            )
        }

        val rows = entries.sortedByDescending { it.first }.map { csvRow(it.second) }
        return listOf(header) + rows
    }

    private fun buildCombinedLines(
        deposits: List<DepositRequest>,
        withdrawals: List<WithdrawalRequest>,
        orders: List<ExchangeOrder>,
        positions: List<FuturesPosition>
    ): List<String> {
        val header = csvRow(
            listOf(
                "Timestamp (UTC)",
                "Category",
                "Record ID",
                "Asset / Pair",
                "Network / Market",
                "Side / Direction",
                "Price / Rate",
                "Amount / Quantity",
                "Fee / Margin",
                "Net / Realized PnL",
                "TXID / Details",
                "Status"
            )
        )

        val entries = mutableListOf<Pair<Long, List<String>>>()
        deposits.forEach { d ->
            val ts = d.createdAt.toEpochMillis()
            entries += ts to listOf(
                formatUtcTimestamp(ts),
                "DEPOSIT",
                d.id,
                d.asset,
                d.network,
                "IN",
                "",
                formatDecimal(d.amount),
                "0.00000000",
                formatDecimal(d.amount),
                d.txId,
                d.status
            )
        }
        withdrawals.forEach { w ->
            val ts = w.createdAt.toEpochMillis()
            entries += ts to listOf(
                formatUtcTimestamp(ts),
                "WITHDRAWAL",
                w.id,
                w.asset,
                w.network,
                "OUT",
                "",
                formatDecimal(w.amount),
                formatDecimal(w.networkFee),
                formatDecimal(w.netAmount),
                "${w.destinationLabel} (${w.destinationAddress})",
                w.status
            )
        }
        orders.forEach { o ->
            val ts = o.createdAt.toEpochMillis()
            entries += ts to listOf(
                formatUtcTimestamp(ts),
                "ORDER",
                o.id,
                o.symbol,
                o.marketType,
                o.side,
                formatDecimal(o.price),
                formatDecimal(o.quantity),
                "${o.orderType} ${o.leverage}x",
                formatDecimal(o.filledQty),
                o.marginMode,
                o.status
            )
        }
        positions.forEach { p ->
            val ts = (p.updatedAt ?: p.createdAt).toEpochMillis()
            entries += ts to listOf(
                formatUtcTimestamp(ts),
                "POSITION",
                p.id,
                p.symbol,
                "FUTURES",
                p.side,
                formatDecimal(p.entryPrice),
                formatDecimal(p.size),
                formatDecimal(p.margin),
                formatDecimal(p.realizedPnl),
                "${p.marginMode} ${p.leverage}x",
                p.status
            )
        }

        val rows = entries.sortedByDescending { it.first }.map { csvRow(it.second) }
        return listOf(header) + rows
    }

    suspend fun writeCsvToUri(
        context: Context,
        uri: Uri,
        csvContent: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(csvContent.toByteArray(Charsets.UTF_8))
                stream.flush()
            } ?: error("Unable to open output stream for selected file")
        }
    }

    suspend fun createShareIntent(
        context: Context,
        fileName: String,
        csvContent: String
    ): Result<Intent> = withContext(Dispatchers.IO) {
        runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            exportDir.listFiles()?.forEach { oldFile ->
                if (System.currentTimeMillis() - oldFile.lastModified() > 24 * 60 * 60 * 1000L) {
                    oldFile.delete()
                }
            }
            val file = File(exportDir, fileName)
            file.writeText(csvContent, Charsets.UTF_8)
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, "Bitunix Export: $fileName")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Intent.createChooser(sendIntent, "Share CSV Statement")
        }
    }

    private fun csvRow(cells: List<String>): String =
        cells.joinToString(separator = ",") { csvCell(it) }

    private fun csvCell(raw: String): String {
        val cleaned = raw.replace("\u0000", "")
        // Prevent CSV formula injection on untrusted text values while keeping negative numbers intact
        val safe = if (
            cleaned.isNotEmpty() &&
            (cleaned[0] == '=' || cleaned[0] == '@' || cleaned[0] == '\t' ||
                ((cleaned[0] == '+' || cleaned[0] == '-') && cleaned.toDoubleOrNull() == null))
        ) {
            "'$cleaned"
        } else {
            cleaned
        }
        return if (safe.contains(',') || safe.contains('"') || safe.contains('\n') || safe.contains('\r')) {
            "\"${safe.replace("\"", "\"\"")}\""
        } else {
            safe
        }
    }

    private fun Timestamp?.toEpochMillis(): Long =
        this?.toDate()?.time ?: 0L

    private fun formatUtcTimestamp(epochMillis: Long): String {
        if (epochMillis <= 0L) return ""
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(epochMillis))
    }

    private fun formatFileTimestamp(epochMillis: Long): String {
        val sdf = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US)
        return sdf.format(Date(epochMillis))
    }

    private fun formatDecimal(value: Double): String {
        if (value == 0.0) return "0"
        val formatted = String.format(Locale.US, "%.8f", value)
        return formatted.trimEnd('0').trimEnd('.')
    }
}
