package com.example.ui.components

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.ExchangeCatalog
import com.example.data.model.KycStatus
import com.example.data.model.RequestStatus
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AmberWarningBg
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BearishRedBg
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.BullishGreenBg
import com.example.ui.theme.NeonLime
import com.example.ui.theme.OnNeonLime
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.abs

fun formatPrice(price: Double): String {
    return when {
        price >= 1000.0 -> "%,.2f".format(price)
        price >= 10.0 -> "%.2f".format(price)
        price >= 1.0 -> "%.3f".format(price)
        price > 0.0 -> "%.4f".format(price)
        else -> "0.00"
    }
}

fun formatQuantity(qty: Double): String {
    return when {
        qty >= 1000.0 -> "%.1f".format(qty)
        qty >= 1.0 -> "%.3f".format(qty)
        else -> "%.5f".format(qty)
    }
}

fun formatCompactUsd(amount: Double): String {
    val absVal = abs(amount)
    val sign = if (amount < 0) "-" else ""
    return when {
        absVal >= 1_000_000_000.0 -> "$sign$${"%.2f".format(absVal / 1_000_000_000.0)}B"
        absVal >= 1_000_000.0 -> "$sign$${"%.2f".format(absVal / 1_000_000.0)}M"
        absVal >= 1_000.0 -> "$sign$${"%.1f".format(absVal / 1_000.0)}K"
        else -> "$sign$${"%.2f".format(absVal)}"
    }
}

fun formatSignedPercent(pct: Double): String {
    val sign = if (pct >= 0) "+" else ""
    return "$sign${"%.2f".format(pct)}%"
}

@Composable
fun CoinAvatarBadge(asset: String, size: Dp = 32.dp) {
    CoinSymbolIcon(asset = asset, size = size)
}

@Composable
fun KycStatusPill(
    status: KycStatus,
    onClick: () -> Unit
) {
    val (bg, fg, label, icon) = when (status) {
        KycStatus.VERIFIED -> Quad(BullishGreenBg, BullishGreen, "KYC Verified", Icons.Filled.CheckCircle)
        KycStatus.PENDING -> Quad(AmberWarningBg, AmberWarning, "KYC Pending", Icons.Filled.HourglassTop)
        KycStatus.REJECTED -> Quad(BearishRedBg, BearishRed, "KYC Rejected", Icons.Filled.Warning)
        KycStatus.UNVERIFIED -> Quad(SurfaceElevated, TextSecondary, "Verify KYC", Icons.Filled.Warning)
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f)),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = fg)
        }
    }
}

@Composable
fun RequestStatusBadge(status: RequestStatus) {
    val (bg, fg) = when (status) {
        RequestStatus.APPROVED -> BullishGreenBg to BullishGreen
        RequestStatus.PENDING -> AmberWarningBg to AmberWarning
        RequestStatus.REJECTED -> BearishRedBg to BearishRed
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = status.name,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun SecurityPinDialog(
    isSettingNewPin: Boolean,
    onDismiss: () -> Unit,
    onSubmitPin: (String) -> Unit,
    errorText: String? = null
) {
    var pin by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = NeonLime, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isSettingNewPin) "Set 6-Digit Security PIN" else "Enter Withdrawal PIN",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
            }
        },
        text = {
            Column {
                Text(
                    text = if (isSettingNewPin) {
                        "Protect manual withdrawals with a 6-digit security PIN."
                    } else {
                        "Confirm your 6-digit Security PIN to lock funds and submit withdrawal."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pin = it },
                    label = { Text("6-Digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!errorText.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(errorText, color = BearishRed, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmitPin(pin) },
                enabled = pin.length == 6,
                colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = OnNeonLime)
            ) {
                Text(if (isSettingNewPin) "Save PIN" else "Confirm")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
