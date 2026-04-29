package com.flywithu.kidssmsandunknownphoneblocker.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.telephony.SmsManager
import androidx.core.app.NotificationCompat
import com.flywithu.kidssmsandunknownphoneblocker.data.ForwardLogEntry
import com.flywithu.kidssmsandunknownphoneblocker.data.ForwardLogRepository
import com.flywithu.kidssmsandunknownphoneblocker.data.KeywordRuleEvaluator
import com.flywithu.kidssmsandunknownphoneblocker.data.SettingsRepository
import com.flywithu.kidssmsandunknownphoneblocker.email.SmtpEmailSender
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ForwardService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, buildNotification("Processing incoming message"))

        val eventType = intent?.getStringExtra(EXTRA_EVENT_TYPE).orEmpty()
        val sender = intent?.getStringExtra(EXTRA_SENDER).orEmpty()
        val body = intent?.getStringExtra(EXTRA_BODY).orEmpty()
        val messageType = intent?.getStringExtra(EXTRA_MESSAGE_TYPE).orEmpty().ifBlank { "SMS" }

        scope.launch {
            if (eventType == EVENT_SHUTDOWN_ALERT) {
                processShutdownAlert()
            } else if (eventType == EVENT_BOOT_COMPLETED) {
                processBootCompleted()
            } else {
                processMessage(sender = sender, body = body, messageType = messageType)
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
        }

        return START_NOT_STICKY
    }

    private fun processMessage(sender: String, body: String, messageType: String) {
        if (sender.isBlank() || body.isBlank()) return

        val settings = SettingsRepository(this).load()
        if (!settings.forwardingEnabled) return

        val evaluator = KeywordRuleEvaluator()
        val keywords = settings.keywords()
        val keywordMatched = evaluator.isMatched(
            messageBody = body,
            keywords = keywords,
            mode = settings.parsedKeywordMatchMode(),
        )

        val matchedAction = settings.parsedMatchedAction()
        val unmatchedAction = settings.parsedUnmatchedAction()

        val shouldSend = if (keywords.isEmpty()) {
            true
        } else {
            evaluator.shouldSend(keywordMatched, matchedAction, unmatchedAction)
        }

        var smsResult = "not_attempted"
        var emailResult = "not_attempted"

        if (!shouldSend) {
            saveLog(sender, body, "${messageType}:blocked_by_rule", smsResult, emailResult)
            return
        }

        if (settings.forwardingPhone.isNotBlank()) {
            smsResult = runCatching {
                val smsManager = SmsManager.getDefault()
                val forwardedText = "[$messageType] From: $sender\n$body"
                smsManager.sendTextMessage(settings.forwardingPhone, null, forwardedText, null, null)
            }.fold(
                onSuccess = { "success" },
                onFailure = { "failed:${it.javaClass.simpleName}" },
            )
        }

        if (settings.forwardEmail.isNotBlank() && settings.smtpHost.isNotBlank()) {
            emailResult = SmtpEmailSender().send(
                settings = settings,
                sender = sender,
                body = "[$messageType]\n$body",
            ).fold(
                onSuccess = { "success" },
                onFailure = { "failed:${it.javaClass.simpleName}" },
            )
        }

        val decision = if (keywordMatched) {
            "${messageType}:matched:${matchedAction.name.lowercase()}"
        } else {
            "${messageType}:unmatched:${unmatchedAction.name.lowercase()}"
        }

        saveLog(sender, body, decision, smsResult, emailResult)
    }

    private fun processShutdownAlert() {
        val settings = SettingsRepository(this).load()
        if (!settings.forwardingEnabled || settings.forwardingPhone.isBlank()) return

        val location = LocationResolver(this).resolveLastKnownLocation()
        val locationText = if (location != null) {
            "lat=${location.latitude}, lon=${location.longitude}"
        } else {
            "location unavailable"
        }

        val text = "[SHUTDOWN ALERT] Device is powering off. $locationText"

        val smsResult = runCatching {
            val smsManager = SmsManager.getDefault()
            smsManager.sendTextMessage(settings.forwardingPhone, null, text, null, null)
        }.fold(
            onSuccess = { "success" },
            onFailure = { "failed:${it.javaClass.simpleName}" },
        )

        saveLog(
            sender = "system",
            body = text,
            decision = "shutdown_alert:send",
            smsResult = smsResult,
            emailResult = "not_attempted",
        )
    }

    private fun processBootCompleted() {
        val settings = SettingsRepository(this).load()
        val status = if (settings.forwardingEnabled) "enabled" else "disabled"
        val body = "[BOOT ALERT] Device boot completed. Forwarding is $status."

        val smsResult = if (settings.sendBootConfirmationSms && settings.forwardingPhone.isNotBlank()) {
            runCatching {
                val smsManager = SmsManager.getDefault()
                smsManager.sendTextMessage(settings.forwardingPhone, null, body, null, null)
            }.fold(
                onSuccess = { "success" },
                onFailure = { "failed:${it.javaClass.simpleName}" },
            )
        } else {
            "not_attempted"
        }

        saveLog(
            sender = "system",
            body = body,
            decision = "boot_completed:init",
            smsResult = smsResult,
            emailResult = "not_attempted",
        )
    }

    private fun saveLog(sender: String, body: String, decision: String, smsResult: String, emailResult: String) {
        val preview = body.take(80)
        ForwardLogRepository(this).appendLog(
            ForwardLogEntry(
                timestamp = System.currentTimeMillis(),
                sender = sender,
                preview = preview,
                decision = decision,
                smsResult = smsResult,
                emailResult = emailResult,
            )
        )
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            "SMS Forward Service",
            NotificationManager.IMPORTANCE_LOW,
        )

        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(content: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("SMS Forwarding")
            .setContentText(content)
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setOngoing(true)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val EXTRA_SENDER = "extra_sender"
        const val EXTRA_BODY = "extra_body"
        const val EXTRA_MESSAGE_TYPE = "extra_message_type"
        const val EXTRA_EVENT_TYPE = "extra_event_type"
        const val EVENT_SHUTDOWN_ALERT = "shutdown_alert"
        const val EVENT_BOOT_COMPLETED = "boot_completed"

        private const val CHANNEL_ID = "sms_forward_channel"
        private const val NOTIFICATION_ID = 2001
    }
}
