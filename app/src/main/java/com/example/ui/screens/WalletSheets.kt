package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ExchangeCatalog
import com.example.data.model.ExternalAddress
import com.example.data.model.WalletBalance
import com.example.ui.components.CoinAvatarBadge
import com.example.ui.components.DeterministicQrCanvas
import com.example.ui.components.SecurityPinDialog
import com.example.ui.components.formatQuantity
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MonoPriceSmall
import com.example.ui.theme.NeonLime
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnNeonLime
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DepositModalSheet(
    uid: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmitDeposit: (asset: String, network: String, amount: Double, txId: String, receiptLabel: String?) -> Unit,
    onCopiedMessage: (String) -> Unit
) {
    var selectedAsset by remember { mutableStateOf("USDT") }
    var selectedNetwork by remember { mutableStateOf("TRC20") }
    var amountInput by remember { mutableStateOf("1000") }
    var txIdInput by remember { mutableStateOf("") }
    var receiptLabel by remember { mutableStateOf<String?>(null) }

    val clipboard = LocalClipboardManager.current
    val assetSpec = ExchangeCatalog.assetSpec(selectedAsset)
    val depositAddress = remember(uid, selectedAsset, selectedNetwork) {
        ExchangeCatalog.deterministicDepositAddress(uid, selectedAsset, selectedNetwork)
    }

    val receiptPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            receiptLabel = uri.lastPathSegment?.take(60) ?: "receipt_selected.jpg"
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SurfaceDark) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Manual Crypto Deposit", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            Text("Send funds to the custodial address below, then submit your TXID for Admin verification.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("USDT", "BTC", "ETH", "SOL", "BNB").forEach { asset ->
                    val sel = asset == selectedAsset
                    Surface(
                        color = if (sel) SurfaceElevated else ObsidianBg,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (sel) NeonLime else HairlineBorder),
                        modifier = Modifier.clickable {
                            selectedAsset = asset
                            selectedNetwork = ExchangeCatalog.assetSpec(asset).networks.first().network
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CoinAvatarBadge(asset = asset, size = 16.dp)
                            Spacer(Modifier.width(5.dp))
                            Text(asset, color = if (sel) NeonLime else TextSecondary, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                assetSpec.networks.forEach { net ->
                    val sel = net.network == selectedNetwork
                    Surface(
                        color = if (sel) SurfaceElevated else ObsidianBg,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (sel) NeonLime else HairlineBorder),
                        modifier = Modifier.clickable { selectedNetwork = net.network }
                    ) {
                        Text(net.network, color = if (sel) NeonLime else TextSecondary, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                }
            }

            // QR + Address Card
            Surface(
                color = ObsidianBg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DeterministicQrCanvas(address = depositAddress, modifier = Modifier.size(92.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CoinAvatarBadge(asset = selectedAsset, size = 18.dp)
                            Spacer(Modifier.width(6.dp))
                            Text("Custodial $selectedAsset ($selectedNetwork)", style = MaterialTheme.typography.labelSmall, color = NeonLime)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(depositAddress, style = MonoPriceSmall, color = TextPrimary)
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(depositAddress))
                                onCopiedMessage("Deposit address copied")
                            },
                            border = BorderStroke(1.dp, HairlineBorder)
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = NeonLime, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy Address", color = TextPrimary, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            OutlinedTextField(
                value = amountInput,
                onValueChange = { amountInput = it },
                label = { Text("Deposit Amount ($selectedAsset)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = txIdInput,
                onValueChange = { txIdInput = it },
                label = { Text("Blockchain TXID / Hash (min 6 chars)") },
                placeholder = { Text("0x8f92... or Tron TXID") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("deposit_txid_input")
            )

            OutlinedButton(
                onClick = {
                    receiptPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = NeonLime, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = receiptLabel ?: "Attach Transfer Receipt (Optional)",
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = {
                    val amt = amountInput.toDoubleOrNull() ?: 0.0
                    onSubmitDeposit(selectedAsset, selectedNetwork, amt, txIdInput, receiptLabel)
                },
                enabled = !isBusy && (amountInput.toDoubleOrNull() ?: 0.0) > 0.0 && txIdInput.trim().length >= 6,
                colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = OnNeonLime),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("submit_deposit_button")
            ) {
                Text("Submit Deposit Request", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WithdrawModalSheet(
    wallets: List<WalletBalance>,
    addressBook: List<ExternalAddress>,
    hasPin: Boolean,
    verifyPin: (String) -> Boolean,
    onSetPin: (String) -> Unit,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmitWithdrawal: (asset: String, network: String, address: String, label: String, amount: Double, fee: Double) -> Unit
) {
    var selectedAsset by remember { mutableStateOf("USDT") }
    var selectedNetwork by remember { mutableStateOf("TRC20") }
    var destAddress by remember { mutableStateOf("") }
    var destLabel by remember { mutableStateOf("External Wallet") }
    var amountInput by remember { mutableStateOf("") }
    var showPinDialog by remember { mutableStateOf(false) }
    var pinError by remember { mutableStateOf<String?>(null) }

    val assetSpec = ExchangeCatalog.assetSpec(selectedAsset)
    val networkSpec = assetSpec.networks.firstOrNull { it.network == selectedNetwork } ?: assetSpec.networks.first()
    val spotAvail = wallets.firstOrNull { it.asset == selectedAsset }?.spotAvailable ?: 0.0
    val matchingBook = addressBook.filter { it.asset == selectedAsset }

    val amt = amountInput.toDoubleOrNull() ?: 0.0
    val netAmt = (amt - networkSpec.withdrawalFee).coerceAtLeast(0.0)

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SurfaceDark) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Manual Crypto Withdrawal", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            Text("Spot Available: ${formatQuantity(spotAvail)} $selectedAsset", style = MaterialTheme.typography.bodySmall, color = NeonLime)

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("USDT", "BTC", "ETH", "SOL").forEach { asset ->
                    val sel = asset == selectedAsset
                    Surface(
                        color = if (sel) SurfaceElevated else ObsidianBg,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (sel) NeonLime else HairlineBorder),
                        modifier = Modifier.clickable {
                            selectedAsset = asset
                            selectedNetwork = ExchangeCatalog.assetSpec(asset).networks.first().network
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CoinAvatarBadge(asset = asset, size = 16.dp)
                            Spacer(Modifier.width(5.dp))
                            Text(asset, color = if (sel) NeonLime else TextSecondary, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                assetSpec.networks.forEach { net ->
                    val sel = net.network == selectedNetwork
                    Surface(
                        color = if (sel) SurfaceElevated else ObsidianBg,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (sel) NeonLime else HairlineBorder),
                        modifier = Modifier.clickable { selectedNetwork = net.network }
                    ) {
                        Text(net.network, color = if (sel) NeonLime else TextSecondary, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                }
            }

            if (matchingBook.isNotEmpty()) {
                Text("Select from Address Book:", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    matchingBook.take(3).forEach { saved ->
                        Surface(
                            color = SurfaceElevated,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier.clickable {
                                selectedNetwork = saved.network
                                destAddress = saved.address
                                destLabel = saved.label
                            }
                        ) {
                            Text("${saved.label} (${saved.network})", color = NeonLime, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                        }
                    }
                }
            }

            OutlinedTextField(
                value = destAddress,
                onValueChange = { destAddress = it },
                label = { Text("Destination Address") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = destLabel,
                onValueChange = { destLabel = it },
                label = { Text("Address Label") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = amountInput,
                onValueChange = { amountInput = it },
                label = { Text("Withdraw Amount ($selectedAsset)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Network Fee: ${networkSpec.withdrawalFee} $selectedAsset  •  You Receive: ${formatQuantity(netAmt)} $selectedAsset",
                style = MonoPriceSmall,
                color = TextSecondary
            )

            Button(
                onClick = {
                    pinError = null
                    showPinDialog = true
                },
                enabled = !isBusy && destAddress.trim().length >= 8 && amt > networkSpec.withdrawalFee && amt <= spotAvail,
                colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = OnNeonLime),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("submit_withdrawal_button")
            ) {
                Text(if (hasPin) "Verify PIN & Withdraw" else "Set Security PIN & Withdraw", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(14.dp))
        }
    }

    if (showPinDialog) {
        SecurityPinDialog(
            isSettingNewPin = !hasPin,
            errorText = pinError,
            onDismiss = { showPinDialog = false },
            onSubmitPin = { entered ->
                if (!hasPin) {
                    onSetPin(entered)
                    showPinDialog = false
                    onSubmitWithdrawal(selectedAsset, selectedNetwork, destAddress, destLabel, amt, networkSpec.withdrawalFee)
                } else if (verifyPin(entered)) {
                    showPinDialog = false
                    onSubmitWithdrawal(selectedAsset, selectedNetwork, destAddress, destLabel, amt, networkSpec.withdrawalFee)
                } else {
                    pinError = "Incorrect 6-digit Security PIN."
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransferModalSheet(
    wallets: List<WalletBalance>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmitTransfer: (asset: String, amount: Double, spotToFutures: Boolean) -> Unit
) {
    var spotToFutures by remember { mutableStateOf(true) }
    var amountInput by remember { mutableStateOf("") }

    val usdt = wallets.firstOrNull { it.asset == "USDT" }
    val spotAvail = usdt?.spotAvailable ?: 0.0
    val futAvail = usdt?.futuresAvailable ?: 0.0
    val maxTransfer = if (spotToFutures) spotAvail else futAvail

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SurfaceDark) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CoinAvatarBadge(asset = "USDT", size = 24.dp)
                Spacer(Modifier.width(8.dp))
                Text("Internal Account Transfer (0 Fee)", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            }

            Surface(
                color = ObsidianBg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("From: ${if (spotToFutures) "Spot Account" else "Futures Account"}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text("To: ${if (spotToFutures) "Futures Account" else "Spot Account"}", style = MaterialTheme.typography.bodySmall, color = NeonLime)
                    }
                    IconButton(onClick = { spotToFutures = !spotToFutures }) {
                        Icon(Icons.Filled.SwapVert, contentDescription = "Swap direction", tint = NeonLime)
                    }
                }
            }

            OutlinedTextField(
                value = amountInput,
                onValueChange = { amountInput = it },
                label = { Text("USDT Amount (Max ${"%.2f".format(maxTransfer)})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                trailingIcon = {
                    Text(
                        "MAX",
                        color = NeonLime,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clickable { amountInput = "%.2f".format(maxTransfer) }
                            .padding(end = 10.dp)
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val amt = amountInput.toDoubleOrNull() ?: 0.0
                    onSubmitTransfer("USDT", amt, spotToFutures)
                },
                enabled = !isBusy && (amountInput.toDoubleOrNull() ?: 0.0) in 0.01..maxTransfer,
                colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = OnNeonLime),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("submit_transfer_button")
            ) {
                Text("Confirm Transfer", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}
