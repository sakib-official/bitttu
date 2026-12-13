package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.AlertConditionType
import com.example.data.model.AlertFrequency
import com.example.data.model.ExchangeNotificationItem
import com.example.data.model.MarketTicker
import com.example.data.model.NotificationPreferences
import com.example.data.model.PriceAlert
import com.example.notifications.ExchangeNotificationManager
import com.example.notifications.PriceAlertEvaluator
import com.example.ui.components.CoinAvatarBadge
import com.example.ui.components.formatPrice
import com.example.ui.components.formatSignedPercent
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AmberWarningBg
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BearishRedBg
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.BullishGreenBg
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MonoPriceMedium
import com.example.ui.theme.NeonLime
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnNeonLime
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PriceAlertsScreen(
    alerts: List<PriceAlert>,
    tickers: List<MarketTicker>,
    preferences: NotificationPreferences,
    notificationHistory: List<ExchangeNotificationItem>,
    onBack: () -> Unit,
    onCreateAlertClick: () -> Unit,
    onToggleAlert: (PriceAlert, Boolean) -> Unit,
    onDeleteAlert: (String) -> Unit,
    onUpdatePreferences: (NotificationPreferences) -> Unit,
    onSendTestPush: () -> Unit,
    onMarkAllRead: () -> Unit,
    onClearHistory: () -> Unit,
    onOpenTicker: (MarketTicker) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasPermission by remember { mutableStateOf(ExchangeNotificationManager.hasNotificationPermission(context)) }
    var permissionRequestedOnce by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionRequestedOnce = true
        hasPermission = granted && ExchangeNotificationManager.hasNotificationPermission(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermission = ExchangeNotificationManager.hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var selectedTab by remember { mutableIntStateOf(0) } // 0=Triggers, 1=Notification Log
    var showPrefsExpanded by remember { mutableStateOf(false) }
    val tickerMap = remember(tickers) { tickers.associateBy { it.symbol } }
    val timeFormatter = remember { SimpleDateFormat("MMM dd, HH:mm:ss", Locale.US) }
    val unreadCount = remember(notificationHistory) { notificationHistory.count { !it.read } }

    LaunchedEffect(selectedTab) {
        if (selectedTab == 1 && unreadCount > 0) {
            onMarkAllRead()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header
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
                    Text("Price Alerts & Push", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Text(
                        text = "${alerts.count { it.enabled }} active triggers • Live WebSocket + background monitor",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
            Button(
                onClick = onCreateAlertClick,
                colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = OnNeonLime),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("alerts_new_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("New Alert", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Permission Banner if missing
            if (!hasPermission) {
                item {
                    Surface(
                        color = AmberWarningBg,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.NotificationsOff, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "System Push Notifications Disabled",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = AmberWarning,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Grant notification access so Bitunix can send instant heads-up alerts when crypto price targets hit.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permissionRequestedOnce) {
                                    Button(
                                        onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                        colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = OnNeonLime),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.testTag("alerts_grant_permission_button")
                                    ) {
                                        Text("Allow Push Alerts", fontWeight = FontWeight.Bold)
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                        }
                                        context.startActivity(intent)
                                    },
                                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.6f)),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("Open OS Settings", color = AmberWarning)
                                }
                            }
                        }
                    }
                }
            }

            // Push Control & Test Card
            item {
                Surface(
                    color = SurfaceDark,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(if (hasPermission && preferences.masterPushEnabled) BullishGreenBg else SurfaceElevated),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.NotificationsActive,
                                        contentDescription = null,
                                        tint = if (hasPermission && preferences.masterPushEnabled) BullishGreen else TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = if (hasPermission && preferences.masterPushEnabled) "Push Engine Ready" else "Push Notifications Muted",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${alerts.count { it.enabled }} active • ${notificationHistory.size} delivered",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { showPrefsExpanded = !showPrefsExpanded },
                                    modifier = Modifier.testTag("alerts_settings_toggle")
                                ) {
                                    Icon(
                                        Icons.Filled.Settings,
                                        contentDescription = "Notification Preferences",
                                        tint = if (showPrefsExpanded) NeonLime else TextSecondary
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (!hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        onSendTestPush()
                                    }
                                },
                                border = BorderStroke(1.dp, NeonLime.copy(alpha = 0.55f)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .testTag("alerts_test_push_button")
                            ) {
                                Icon(Icons.Filled.Send, contentDescription = null, tint = NeonLime, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Test Push", color = NeonLime, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { showPrefsExpanded = !showPrefsExpanded },
                                border = BorderStroke(1.dp, HairlineBorder),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                            ) {
                                Text(
                                    text = if (showPrefsExpanded) "Hide Channels" else "Push Channels",
                                    color = TextPrimary,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }

                        if (showPrefsExpanded) {
                            Spacer(Modifier.height(12.dp))
                            PreferenceToggleRow(
                                label = "Master Push Notifications",
                                checked = preferences.masterPushEnabled,
                                onCheckedChange = { onUpdatePreferences(preferences.copy(masterPushEnabled = it)) }
                            )
                            PreferenceToggleRow(
                                label = "Custom Price Alert Triggers",
                                checked = preferences.priceAlertsEnabled,
                                onCheckedChange = { onUpdatePreferences(preferences.copy(priceAlertsEnabled = it)) }
                            )
                            PreferenceToggleRow(
                                label = "Spot Fills & Futures TP/SL",
                                checked = preferences.orderExecutionsEnabled,
                                onCheckedChange = { onUpdatePreferences(preferences.copy(orderExecutionsEnabled = it)) }
                            )
                            PreferenceToggleRow(
                                label = "Deposits, Withdrawals & KYC",
                                checked = preferences.accountUpdatesEnabled,
                                onCheckedChange = { onUpdatePreferences(preferences.copy(accountUpdatesEnabled = it)) }
                            )
                        }
                    }
                }
            }

            // Tabs: Active Triggers vs Notification Log
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val tabs = listOf(
                        "Triggers (${alerts.size})",
                        if (unreadCount > 0) "History ($unreadCount new)" else "History (${notificationHistory.size})"
                    )
                    tabs.forEachIndexed { idx, label ->
                        val active = idx == selectedTab
                        Surface(
                            color = if (active) SurfaceElevated else SurfaceDark,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (active) NeonLime else HairlineBorder),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedTab = idx }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (active) NeonLime else TextSecondary,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(vertical = 10.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
            }

            if (selectedTab == 0) {
                if (alerts.isEmpty()) {
                    item {
                        Surface(
                            color = SurfaceDark,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.NotificationsNone,
                                    contentDescription = null,
                                    tint = NeonLime,
                                    modifier = Modifier.size(40.dp)
                                )
                                Spacer(Modifier.height(10.dp))
                                Text("No Price Triggers Configured", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Create custom price targets or 24h percentage triggers for BTC, ETH, SOL, or any supported coin.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                                Spacer(Modifier.height(14.dp))
                                Button(
                                    onClick = onCreateAlertClick,
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = OnNeonLime),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Create First Price Alert", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else {
                    items(alerts, key = { it.id }) { alert ->
                        PriceAlertCard(
                            alert = alert,
                            liveTicker = tickerMap[alert.symbol],
                            onToggle = { onToggleAlert(alert, it) },
                            onDelete = { onDeleteAlert(alert.id) },
                            onClick = { tickerMap[alert.symbol]?.let(onOpenTicker) }
                        )
                    }
                }
            } else {
                if (notificationHistory.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = onClearHistory) {
                                Text("Clear History", color = BearishRed, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
                if (notificationHistory.isEmpty()) {
                    item {
                        Surface(
                            color = SurfaceDark,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("No Delivered Alerts Yet", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Triggered price alerts, order fills, and KYC/deposit notifications appear here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(notificationHistory, key = { it.id }) { logItem ->
                        NotificationLogCard(
                            item = logItem,
                            formattedTime = timeFormatter.format(Date(logItem.timestampMillis)),
                            onOpenSymbol = { sym -> tickerMap[sym]?.let(onOpenTicker) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreferenceToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = OnNeonLime,
                checkedTrackColor = NeonLime
            )
        )
    }
}

@Composable
private fun PriceAlertCard(
    alert: PriceAlert,
    liveTicker: MarketTicker?,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onClick: () -> Unit
) {
    val cond = alert.parsedCondition
    val isBullishCond = cond == AlertConditionType.PRICE_ABOVE || cond == AlertConditionType.CHANGE_UP_PERCENT
    val badgeBg = if (isBullishCond) BullishGreenBg else BearishRedBg
    val badgeFg = if (isBullishCond) BullishGreen else BearishRed
    val livePrice = liveTicker?.lastPrice ?: 0.0

    val distanceText = remember(alert, liveTicker) {
        if (liveTicker == null || liveTicker.lastPrice <= 0.0) {
            "Syncing live price..."
        } else if (cond == AlertConditionType.PRICE_ABOVE || cond == AlertConditionType.PRICE_BELOW) {
            val pctDiff = ((alert.targetValue - liveTicker.lastPrice) / liveTicker.lastPrice) * 100.0
            "Now $${formatPrice(liveTicker.lastPrice)} (${formatSignedPercent(pctDiff)} to target)"
        } else {
            "Now ${formatSignedPercent(liveTicker.priceChangePercent)} 24h • $${formatPrice(liveTicker.lastPrice)}"
        }
    }

    Surface(
        color = SurfaceDark,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (alert.enabled) HairlineBorder else HairlineBorder.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    CoinAvatarBadge(asset = alert.baseAsset, size = 36.dp)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${alert.baseAsset}/USDT", style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(8.dp))
                            Surface(color = badgeBg, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = cond.shortTag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeFg,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = PriceAlertEvaluator.formatConditionDescription(cond, alert.targetValue),
                            style = MonoPriceMedium,
                            color = if (alert.enabled) TextPrimary else TextMuted
                        )
                    }
                }
                Switch(
                    checked = alert.enabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = OnNeonLime,
                        checkedTrackColor = NeonLime
                    ),
                    modifier = Modifier.testTag("alert_toggle_${alert.id}")
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = distanceText,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Surface(
                            color = SurfaceElevated,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (alert.parsedFrequency == AlertFrequency.ONCE) "Notify Once" else "Every 5m",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (alert.triggerCount > 0) {
                            Surface(color = BullishGreenBg, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = "Triggered ×${alert.triggerCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BullishGreen,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (!alert.note.isNullOrBlank()) {
                            Text(
                                text = "• ${alert.note}",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonLime,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete alert", tint = TextSecondary, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun NotificationLogCard(
    item: ExchangeNotificationItem,
    formattedTime: String,
    onOpenSymbol: (String) -> Unit
) {
    val (catLabel, catColor) = when (item.category) {
        "PRICE_ALERT" -> "PRICE ALERT" to NeonLime
        "ORDER" -> "ORDER" to BullishGreen
        else -> "ACCOUNT" to AmberWarning
    }
    Surface(
        color = SurfaceDark,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = Modifier
            .fillMaxWidth()
            .let { mod ->
                if (item.symbol != null) mod.clickable { onOpenSymbol(item.symbol) } else mod
            }
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(color = catColor.copy(alpha = 0.14f), shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = catLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = catColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(formattedTime, style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
            Spacer(Modifier.height(6.dp))
            Text(item.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(item.body, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}
