package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AlertConditionType
import com.example.data.model.AlertFrequency
import com.example.data.model.MarketTicker
import com.example.ui.components.CoinAvatarBadge
import com.example.ui.components.formatPrice
import com.example.ui.components.formatSignedPercent
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MonoPriceMedium
import com.example.ui.theme.NeonLime
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnNeonLime
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatePriceAlertSheet(
    tickers: List<MarketTicker>,
    initialSymbol: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onCreateAlert: (
        symbol: String,
        baseAsset: String,
        conditionType: AlertConditionType,
        targetValue: Double,
        frequency: AlertFrequency,
        note: String?
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedSymbol by remember { mutableStateOf(initialSymbol.ifBlank { tickers.firstOrNull()?.symbol ?: "BTCUSDT" }) }
    val activeTicker = remember(tickers, selectedSymbol) {
        tickers.firstOrNull { it.symbol == selectedSymbol } ?: tickers.firstOrNull()
    }
    var conditionType by remember { mutableStateOf(AlertConditionType.PRICE_ABOVE) }
    var targetText by remember(selectedSymbol) {
        val basePrice = activeTicker?.lastPrice ?: 95000.0
        mutableStateOf(formatTargetInput(basePrice * 1.02))
    }
    var frequency by remember { mutableStateOf(AlertFrequency.ONCE) }
    var noteText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val isPriceCondition = conditionType == AlertConditionType.PRICE_ABOVE || conditionType == AlertConditionType.PRICE_BELOW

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
            Text("Create Custom Price Alert", style = MaterialTheme.typography.titleLarge, color = TextPrimary, fontWeight = FontWeight.Bold)

            // Coin Selector Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tickers.forEach { ticker ->
                    val selected = ticker.symbol == (activeTicker?.symbol ?: selectedSymbol)
                    Surface(
                        color = if (selected) SurfaceElevated else ObsidianBg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (selected) NeonLime else HairlineBorder),
                        modifier = Modifier.clickable {
                            selectedSymbol = ticker.symbol
                            if (isPriceCondition) {
                                val mult = if (conditionType == AlertConditionType.PRICE_ABOVE) 1.02 else 0.98
                                targetText = formatTargetInput(ticker.lastPrice * mult)
                            }
                            errorMsg = null
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CoinAvatarBadge(asset = ticker.baseAsset, size = 20.dp)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = ticker.baseAsset,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) NeonLime else TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Live Reference Banner
            if (activeTicker != null) {
                val isPos = activeTicker.priceChangePercent >= 0
                Surface(
                    color = ObsidianBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CoinAvatarBadge(asset = activeTicker.baseAsset, size = 28.dp)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("${activeTicker.baseAsset}/USDT Live", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                                Text(
                                    text = "$${formatPrice(activeTicker.lastPrice)}",
                                    style = MonoPriceMedium,
                                    color = TextPrimary
                                )
                            }
                        }
                        Text(
                            text = formatSignedPercent(activeTicker.priceChangePercent),
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isPos) BullishGreen else BearishRed,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Condition Type Grid
            Text("Trigger Condition", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AlertConditionType.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { cond ->
                            val selected = cond == conditionType
                            Surface(
                                color = if (selected) SurfaceElevated else ObsidianBg,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (selected) NeonLime else HairlineBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        conditionType = cond
                                        val live = activeTicker?.lastPrice ?: 95000.0
                                        targetText = when (cond) {
                                            AlertConditionType.PRICE_ABOVE -> formatTargetInput(live * 1.02)
                                            AlertConditionType.PRICE_BELOW -> formatTargetInput(live * 0.98)
                                            AlertConditionType.CHANGE_UP_PERCENT -> "5.0"
                                            AlertConditionType.CHANGE_DOWN_PERCENT -> "5.0"
                                        }
                                        errorMsg = null
                                    }
                            ) {
                                Text(
                                    text = cond.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) NeonLime else TextPrimary,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Quick Target Presets
            val livePrice = activeTicker?.lastPrice ?: 0.0
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isPriceCondition && livePrice > 0.0) {
                    val offsets = if (conditionType == AlertConditionType.PRICE_ABOVE) {
                        listOf(0.5, 1.0, 3.0, 5.0, 10.0)
                    } else {
                        listOf(-0.5, -1.0, -3.0, -5.0, -10.0)
                    }
                    offsets.forEach { pct ->
                        Surface(
                            color = ObsidianBg,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    targetText = formatTargetInput(livePrice * (1.0 + pct / 100.0))
                                    errorMsg = null
                                }
                        ) {
                            Text(
                                text = "${if (pct > 0) "+" else ""}${pct.let { if (it % 1.0 == 0.0) it.toInt() else it }}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonLime,
                                modifier = Modifier.padding(vertical = 6.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                } else {
                    listOf(2.0, 5.0, 10.0, 15.0).forEach { pct ->
                        val prefix = if (conditionType == AlertConditionType.CHANGE_UP_PERCENT) "+" else "-"
                        Surface(
                            color = ObsidianBg,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    targetText = pct.toString()
                                    errorMsg = null
                                }
                        ) {
                            Text(
                                text = "$prefix${pct.toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonLime,
                                modifier = Modifier.padding(vertical = 6.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = targetText,
                onValueChange = {
                    targetText = it
                    errorMsg = null
                },
                label = {
                    Text(if (isPriceCondition) "Target Price (USDT)" else "24h Change Magnitude (%)")
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_alert_target_input")
            )

            // Frequency selector
            Text("Notification Frequency", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AlertFrequency.entries.forEach { freq ->
                    val selected = freq == frequency
                    Surface(
                        color = if (selected) SurfaceElevated else ObsidianBg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (selected) NeonLime else HairlineBorder),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { frequency = freq }
                    ) {
                        Text(
                            text = freq.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) NeonLime else TextPrimary,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }

            OutlinedTextField(
                value = noteText,
                onValueChange = { if (it.length <= 120) noteText = it },
                label = { Text("Custom Note (Optional)") },
                placeholder = { Text("e.g. Breakout level, DCA buy zone") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (errorMsg != null) {
                Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = BearishRed)
            }

            Button(
                onClick = {
                    val parsedVal = targetText.trim().replace(",", "").toDoubleOrNull()
                    if (parsedVal == null || parsedVal <= 0.0) {
                        errorMsg = "Enter a valid positive number."
                        return@Button
                    }
                    val sym = activeTicker?.symbol ?: selectedSymbol
                    val base = activeTicker?.baseAsset ?: sym.removeSuffix("USDT")
                    onCreateAlert(sym, base, conditionType, parsedVal, frequency, noteText.trim().takeIf { it.isNotEmpty() })
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = OnNeonLime),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("create_alert_submit_button")
            ) {
                Text("Create Price Alert", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}

private fun formatTargetInput(value: Double): String {
    return when {
        value >= 1000.0 -> "%.2f".format(value)
        value >= 10.0 -> "%.2f".format(value)
        value >= 1.0 -> "%.3f".format(value)
        else -> "%.4f".format(value)
    }
}
