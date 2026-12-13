package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.AlertConditionType
import com.example.data.model.AlertFrequency
import com.example.data.model.ExchangeNotificationItem
import com.example.data.model.MarketTicker
import com.example.data.model.NotificationPreferences
import com.example.data.model.PriceAlert
import com.example.ui.components.formatPrice
import com.example.ui.components.formatSignedPercent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.abs

data class CachedAlertRule(
    val id: String,
    val symbol: String,
    val baseAsset: String,
    val conditionType: AlertConditionType,
    val targetValue: Double,
    val frequency: AlertFrequency,
    val note: String?,
    val enabled: Boolean,
    val lastTriggeredMillis: Long
)

object PriceAlertEvaluator {
    const val RECURRING_COOLDOWN_MS = 5 * 60 * 1000L

    fun isConditionMet(
        condition: AlertConditionType,
        targetValue: Double,
        lastPrice: Double,
        changePercent: Double
    ): Boolean {
        if (lastPrice <= 0.0 || targetValue <= 0.0) return false
        return when (condition) {
            AlertConditionType.PRICE_ABOVE -> lastPrice >= targetValue
            AlertConditionType.PRICE_BELOW -> lastPrice <= targetValue
            AlertConditionType.CHANGE_UP_PERCENT -> changePercent >= abs(targetValue)
            AlertConditionType.CHANGE_DOWN_PERCENT -> changePercent <= -abs(targetValue)
        }
    }

    fun formatConditionDescription(condition: AlertConditionType, targetValue: Double): String {
        return when (condition) {
            AlertConditionType.PRICE_ABOVE -> "Rises above $${formatPrice(targetValue)}"
            AlertConditionType.PRICE_BELOW -> "Drops below $${formatPrice(targetValue)}"
            AlertConditionType.CHANGE_UP_PERCENT -> "24h gain >= +${"%.2f".format(abs(targetValue))}%"
            AlertConditionType.CHANGE_DOWN_PERCENT -> "24h drop <= -${"%.2f".format(abs(targetValue))}%"
        }
    }
}

object ExchangeNotificationManager {
    private const val PREFS_NAME = "bitunix_notifications_prefs"
    private const val KEY_MASTER_PUSH = "master_push_enabled"
    private const val KEY_PRICE_ALERTS = "price_alerts_enabled"
    private const val KEY_ORDER_EXEC = "order_exec_enabled"
    private const val KEY_ACCOUNT_UPDATES = "account_updates_enabled"
    private const val KEY_HISTORY_JSON = "notification_history_json"
    private const val KEY_CACHED_ALERTS_JSON = "cached_alerts_json"

    const val CHANNEL_PRICE_ALERTS = "bitunix_price_alerts"
    const val CHANNEL_EXCHANGE_EVENTS = "bitunix_exchange_events"
    const val EXTRA_OPEN_ALERTS = "extra_open_alerts"
    const val EXTRA_ALERT_SYMBOL = "extra_alert_symbol"

    @Volatile
    private var initialized = false

    private val _preferences = MutableStateFlow(NotificationPreferences())
    val preferences: StateFlow<NotificationPreferences> = _preferences.asStateFlow()

    private val _history = MutableStateFlow<List<ExchangeNotificationItem>>(emptyList())
    val history: StateFlow<List<ExchangeNotificationItem>> = _history.asStateFlow()

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val appCtx = context.applicationContext
            ensureChannels(appCtx)
            val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            _preferences.value = NotificationPreferences(
                masterPushEnabled = prefs.getBoolean(KEY_MASTER_PUSH, true),
                priceAlertsEnabled = prefs.getBoolean(KEY_PRICE_ALERTS, true),
                orderExecutionsEnabled = prefs.getBoolean(KEY_ORDER_EXEC, true),
                accountUpdatesEnabled = prefs.getBoolean(KEY_ACCOUNT_UPDATES, true)
            )
            _history.value = parseHistoryJson(prefs.getString(KEY_HISTORY_JSON, null))
            initialized = true
        }
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val priceChannel = NotificationChannel(
                CHANNEL_PRICE_ALERTS,
                "Crypto Price Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Instant heads-up alerts when cryptocurrency price or 24h % targets trigger"
                enableVibration(true)
            }
            val eventChannel = NotificationChannel(
                CHANNEL_EXCHANGE_EVENTS,
                "Orders & Account Updates",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Spot limit fills, Futures TP/SL, and deposit/KYC review notifications"
            }
            manager.createNotificationChannel(priceChannel)
            manager.createNotificationChannel(eventChannel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return runtimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun updatePreferences(context: Context, updated: NotificationPreferences) {
        init(context)
        _preferences.value = updated
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_MASTER_PUSH, updated.masterPushEnabled)
            .putBoolean(KEY_PRICE_ALERTS, updated.priceAlertsEnabled)
            .putBoolean(KEY_ORDER_EXEC, updated.orderExecutionsEnabled)
            .putBoolean(KEY_ACCOUNT_UPDATES, updated.accountUpdatesEnabled)
            .apply()
    }

    fun postPriceAlertNotification(
        context: Context,
        baseAsset: String,
        symbol: String,
        condition: AlertConditionType,
        targetValue: Double,
        triggeredPrice: Double,
        changePercent: Double,
        note: String?
    ) {
        init(context)
        val prefs = _preferences.value
        val condTitle = when (condition) {
            AlertConditionType.PRICE_ABOVE -> "$baseAsset/USDT crossed above $${formatPrice(targetValue)}"
            AlertConditionType.PRICE_BELOW -> "$baseAsset/USDT dropped below $${formatPrice(targetValue)}"
            AlertConditionType.CHANGE_UP_PERCENT -> "$baseAsset/USDT surged ${formatSignedPercent(changePercent)}"
            AlertConditionType.CHANGE_DOWN_PERCENT -> "$baseAsset/USDT dropped ${formatSignedPercent(changePercent)}"
        }
        val body = buildString {
            append("Current: $${formatPrice(triggeredPrice)} (${formatSignedPercent(changePercent)})")
            if (!note.isNullOrBlank()) {
                append(" • $note")
            }
        }
        appendHistoryItem(
            context = context,
            item = ExchangeNotificationItem(
                id = UUID.randomUUID().toString(),
                title = condTitle,
                body = body,
                symbol = symbol,
                category = "PRICE_ALERT",
                timestampMillis = System.currentTimeMillis(),
                read = false
            )
        )
        if (prefs.masterPushEnabled && prefs.priceAlertsEnabled) {
            dispatchSystemNotification(
                context = context,
                channelId = CHANNEL_PRICE_ALERTS,
                title = "Price Alert: $condTitle",
                body = body,
                symbol = symbol,
                priority = NotificationCompat.PRIORITY_HIGH
            )
        }
    }

    fun postExchangeEventNotification(
        context: Context,
        title: String,
        body: String,
        symbol: String? = null,
        category: String = "ORDER"
    ) {
        init(context)
        val prefs = _preferences.value
        val categoryEnabled = when (category) {
            "PRICE_ALERT" -> prefs.priceAlertsEnabled
            "ORDER" -> prefs.orderExecutionsEnabled
            else -> prefs.accountUpdatesEnabled
        }
        appendHistoryItem(
            context = context,
            item = ExchangeNotificationItem(
                id = UUID.randomUUID().toString(),
                title = title,
                body = body,
                symbol = symbol,
                category = category,
                timestampMillis = System.currentTimeMillis(),
                read = false
            )
        )
        if (prefs.masterPushEnabled && categoryEnabled) {
            dispatchSystemNotification(
                context = context,
                channelId = CHANNEL_EXCHANGE_EVENTS,
                title = title,
                body = body,
                symbol = symbol,
                priority = NotificationCompat.PRIORITY_DEFAULT
            )
        }
    }

    fun sendTestPushNotification(context: Context, sampleTicker: MarketTicker?) {
        init(context)
        val ticker = sampleTicker
        val asset = ticker?.baseAsset ?: "BTC"
        val symbol = ticker?.symbol ?: "BTCUSDT"
        val price = ticker?.lastPrice ?: 95000.0
        val change = ticker?.priceChangePercent ?: 2.45
        val title = "$asset/USDT Alert Test • $${formatPrice(price)}"
        val body = "Push notifications are active on this device (${formatSignedPercent(change)} 24h)."
        appendHistoryItem(
            context = context,
            item = ExchangeNotificationItem(
                id = UUID.randomUUID().toString(),
                title = title,
                body = body,
                symbol = symbol,
                category = "PRICE_ALERT",
                timestampMillis = System.currentTimeMillis(),
                read = false
            )
        )
        dispatchSystemNotification(
            context = context,
            channelId = CHANNEL_PRICE_ALERTS,
            title = title,
            body = body,
            symbol = symbol,
            priority = NotificationCompat.PRIORITY_HIGH
        )
    }

    fun markAllRead(context: Context) {
        init(context)
        val updated = _history.value.map { it.copy(read = true) }
        _history.value = updated
        persistHistory(context, updated)
    }

    fun clearHistory(context: Context) {
        init(context)
        _history.value = emptyList()
        persistHistory(context, emptyList())
    }

    fun syncCachedAlerts(context: Context, alerts: List<PriceAlert>) {
        init(context)
        val arr = JSONArray()
        alerts.filter { it.enabled }.forEach { alert ->
            arr.put(
                JSONObject().apply {
                    put("id", alert.id)
                    put("symbol", alert.symbol)
                    put("baseAsset", alert.baseAsset)
                    put("conditionType", alert.conditionType)
                    put("targetValue", alert.targetValue)
                    put("frequency", alert.frequency)
                    put("note", alert.note ?: "")
                    put("enabled", alert.enabled)
                    put("lastTriggeredMillis", alert.lastTriggeredAt?.toDate()?.time ?: 0L)
                }
            )
        }
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CACHED_ALERTS_JSON, arr.toString())
            .apply()
    }

    fun loadCachedAlerts(context: Context): List<CachedAlertRule> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_CACHED_ALERTS_JSON, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        CachedAlertRule(
                            id = obj.optString("id"),
                            symbol = obj.optString("symbol"),
                            baseAsset = obj.optString("baseAsset"),
                            conditionType = AlertConditionType.fromRaw(obj.optString("conditionType")),
                            targetValue = obj.optDouble("targetValue", 0.0),
                            frequency = AlertFrequency.fromRaw(obj.optString("frequency")),
                            note = obj.optString("note").takeIf { it.isNotBlank() },
                            enabled = obj.optBoolean("enabled", true),
                            lastTriggeredMillis = obj.optLong("lastTriggeredMillis", 0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveCachedAlerts(context: Context, rules: List<CachedAlertRule>) {
        val arr = JSONArray()
        rules.forEach { rule ->
            arr.put(
                JSONObject().apply {
                    put("id", rule.id)
                    put("symbol", rule.symbol)
                    put("baseAsset", rule.baseAsset)
                    put("conditionType", rule.conditionType.name)
                    put("targetValue", rule.targetValue)
                    put("frequency", rule.frequency.name)
                    put("note", rule.note ?: "")
                    put("enabled", rule.enabled)
                    put("lastTriggeredMillis", rule.lastTriggeredMillis)
                }
            )
        }
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CACHED_ALERTS_JSON, arr.toString())
            .apply()
    }

    private fun dispatchSystemNotification(
        context: Context,
        channelId: String,
        title: String,
        body: String,
        symbol: String?,
        priority: Int
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val intent = Intent(context.applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_ALERTS, true)
            if (symbol != null) putExtra(EXTRA_ALERT_SYMBOL, symbol)
        }
        val reqCode = (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
        val pendingIntent = PendingIntent.getActivity(
            context.applicationContext,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context.applicationContext, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(priority)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context.applicationContext).notify(reqCode, notification)
        } catch (_: SecurityException) {
            // Permission revoked mid-flight; gracefully ignored
        }
    }

    private fun appendHistoryItem(context: Context, item: ExchangeNotificationItem) {
        val updated = (listOf(item) + _history.value).take(40)
        _history.value = updated
        persistHistory(context, updated)
    }

    private fun persistHistory(context: Context, items: List<ExchangeNotificationItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("body", item.body)
                    put("symbol", item.symbol ?: "")
                    put("category", item.category)
                    put("timestampMillis", item.timestampMillis)
                    put("read", item.read)
                }
            )
        }
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_HISTORY_JSON, arr.toString())
            .apply()
    }

    private fun parseHistoryJson(raw: String?): List<ExchangeNotificationItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        ExchangeNotificationItem(
                            id = obj.optString("id"),
                            title = obj.optString("title"),
                            body = obj.optString("body"),
                            symbol = obj.optString("symbol").takeIf { it.isNotBlank() },
                            category = obj.optString("category", "PRICE_ALERT"),
                            timestampMillis = obj.optLong("timestampMillis", System.currentTimeMillis()),
                            read = obj.optBoolean("read", false)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
