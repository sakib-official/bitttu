package com.example.notifications

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.util.Log
import com.example.data.model.AlertFrequency
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class PriceAlertJobService : JobService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters?): Boolean {
        val rules = ExchangeNotificationManager.loadCachedAlerts(applicationContext)
            .filter { it.enabled }
        if (rules.isEmpty()) {
            return false
        }

        serviceScope.launch {
            try {
                val symbols = rules.map { it.symbol }.distinct()
                val jsonSymbols = JSONArray(symbols).toString()
                val url = "https://api.binance.com/api/v3/ticker/24hr?symbols=" +
                    URLEncoder.encode(jsonSymbols, "UTF-8")

                val client = OkHttpClient.Builder()
                    .connectTimeout(10, TimeUnit.SECONDS)
                    .readTimeout(10, TimeUnit.SECONDS)
                    .build()

                val req = Request.Builder().url(url).build()
                client.newCall(req).execute().use { resp ->
                    val body = resp.body?.string()
                    if (resp.isSuccessful && !body.isNullOrBlank()) {
                        val arr = JSONArray(body)
                        val priceMap = mutableMapOf<String, Pair<Double, Double>>()
                        for (i in 0 until arr.length()) {
                            val obj = arr.getJSONObject(i)
                            val sym = obj.optString("symbol")
                            val last = obj.optString("lastPrice").toDoubleOrNull() ?: 0.0
                            val pct = obj.optString("priceChangePercent").toDoubleOrNull() ?: 0.0
                            if (sym.isNotBlank() && last > 0.0) {
                                priceMap[sym] = last to pct
                            }
                        }

                        val now = System.currentTimeMillis()
                        val updatedRules = rules.map { rule ->
                            val quote = priceMap[rule.symbol] ?: return@map rule
                            val (lastPrice, pctChange) = quote
                            val cooldownPassed = rule.frequency == AlertFrequency.ONCE ||
                                (now - rule.lastTriggeredMillis >= PriceAlertEvaluator.RECURRING_COOLDOWN_MS)

                            if (cooldownPassed && PriceAlertEvaluator.isConditionMet(
                                    condition = rule.conditionType,
                                    targetValue = rule.targetValue,
                                    lastPrice = lastPrice,
                                    changePercent = pctChange
                                )
                            ) {
                                ExchangeNotificationManager.postPriceAlertNotification(
                                    context = applicationContext,
                                    baseAsset = rule.baseAsset,
                                    symbol = rule.symbol,
                                    condition = rule.conditionType,
                                    targetValue = rule.targetValue,
                                    triggeredPrice = lastPrice,
                                    changePercent = pctChange,
                                    note = rule.note
                                )
                                rule.copy(
                                    enabled = rule.frequency == AlertFrequency.RECURRING,
                                    lastTriggeredMillis = now
                                )
                            } else {
                                rule
                            }
                        }
                        ExchangeNotificationManager.saveCachedAlerts(applicationContext, updatedRules)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Background price alert check failed: ${e.message}")
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        serviceScope.cancel()
        return true
    }

    companion object {
        private const val TAG = "PriceAlertJob"
        private const val JOB_ID = 40821

        fun schedule(context: Context) {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            if (scheduler.getPendingJob(JOB_ID) != null) return
            val info = JobInfo.Builder(
                JOB_ID,
                ComponentName(context.applicationContext, PriceAlertJobService::class.java)
            )
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(15 * 60 * 1000L)
                .build()
            scheduler.schedule(info)
        }

        fun cancel(context: Context) {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            scheduler.cancel(JOB_ID)
        }
    }
}
