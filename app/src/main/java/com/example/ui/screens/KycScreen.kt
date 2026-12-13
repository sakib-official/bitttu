package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Face
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.KycDocumentType
import com.example.data.model.KycStatus
import com.example.data.model.UserProfile
import com.example.ui.components.KycStatusPill
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.NeonLime
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnNeonLime
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun KycScreen(
    userProfile: UserProfile?,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSubmitKyc: (
        fullName: String,
        country: String,
        docType: KycDocumentType,
        docNumber: String,
        frontLabel: String,
        backLabel: String?,
        selfieLabel: String
    ) -> Unit
) {
    BackHandler(onBack = onBack)

    val status = userProfile?.parsedKycStatus ?: KycStatus.UNVERIFIED
    var fullName by remember(userProfile?.displayName) { mutableStateOf(userProfile?.displayName ?: "") }
    var country by remember { mutableStateOf("") }
    var docType by remember { mutableStateOf(KycDocumentType.PASSPORT) }
    var docNumber by remember { mutableStateOf("") }
    var frontLabel by remember { mutableStateOf("") }
    var backLabel by remember { mutableStateOf<String?>(null) }
    var selfieLabel by remember { mutableStateOf("") }

    val frontPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) frontLabel = uri.lastPathSegment?.take(60) ?: "id_front.jpg"
    }
    val backPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) backLabel = uri.lastPathSegment?.take(60) ?: "id_back.jpg"
    }
    val selfiePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) selfieLabel = uri.lastPathSegment?.take(60) ?: "selfie_kyc.jpg"
    }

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
                Text("Identity Verification (KYC)", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            }
            KycStatusPill(status = status, onClick = {})
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                border = BorderStroke(1.dp, HairlineBorder),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Manual KYC Compliance", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(
                        text = when (status) {
                            KycStatus.VERIFIED -> "Your identity has been verified. Full Spot, Futures, and manual withdrawal limits are active."
                            KycStatus.PENDING -> "Your KYC submission is queued for manual verification in the Admin Review console."
                            KycStatus.REJECTED -> "Rejected: ${userProfile?.kycRejectionReason ?: "Please resubmit clear documents."}"
                            KycStatus.UNVERIFIED -> "Submit government ID details and photo attachments using the secure Android Photo Picker for manual review."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (status == KycStatus.REJECTED) BearishRed else TextSecondary
                    )
                }
            }

            if (status != KycStatus.VERIFIED) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Full Legal Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = country,
                    onValueChange = { country = it },
                    label = { Text("Country / Region") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Document Type", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KycDocumentType.entries.forEach { type ->
                        val active = type == docType
                        Surface(
                            color = if (active) SurfaceElevated else SurfaceDark,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (active) NeonLime else HairlineBorder),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { docType = type }
                        ) {
                            Text(
                                text = type.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) NeonLime else TextSecondary,
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = docNumber,
                    onValueChange = { docNumber = it },
                    label = { Text("Document ID Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = { frontPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    border = BorderStroke(1.dp, if (frontLabel.isNotBlank()) BullishGreen else HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = if (frontLabel.isNotBlank()) Icons.Filled.CheckCircle else Icons.Filled.Badge,
                        contentDescription = null,
                        tint = if (frontLabel.isNotBlank()) BullishGreen else NeonLime,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (frontLabel.isBlank()) "Select ID Front Photo *" else "Front: $frontLabel",
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = { backPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    border = BorderStroke(1.dp, if (!backLabel.isNullOrBlank()) BullishGreen else HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = if (!backLabel.isNullOrBlank()) Icons.Filled.CheckCircle else Icons.Filled.Badge,
                        contentDescription = null,
                        tint = if (!backLabel.isNullOrBlank()) BullishGreen else TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (backLabel.isNullOrBlank()) "Select ID Back Photo (Optional)" else "Back: $backLabel",
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = { selfiePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    border = BorderStroke(1.dp, if (selfieLabel.isNotBlank()) BullishGreen else HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = if (selfieLabel.isNotBlank()) Icons.Filled.CheckCircle else Icons.Filled.Face,
                        contentDescription = null,
                        tint = if (selfieLabel.isNotBlank()) BullishGreen else NeonLime,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (selfieLabel.isBlank()) "Select Selfie Verification Photo *" else "Selfie: $selfieLabel",
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = {
                        onSubmitKyc(fullName, country, docType, docNumber, frontLabel, backLabel, selfieLabel)
                    },
                    enabled = !isBusy && fullName.trim().length >= 2 && country.trim().length >= 2 &&
                        docNumber.trim().length >= 3 && frontLabel.isNotBlank() && selfieLabel.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = OnNeonLime),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("submit_kyc_button")
                ) {
                    Text(if (status == KycStatus.PENDING) "Resubmit KYC Verification" else "Submit for Manual Review", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
