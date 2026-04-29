package com.flywithu.kidssmsandunknownphoneblocker.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Telephony
import com.flywithu.kidssmsandunknownphoneblocker.service.ForwardService

class MmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.WAP_PUSH_RECEIVED_ACTION) return

        val latest = MmsContentReader(context).readLatestIncomingMms()
        val sender = latest?.sender ?: "unknown"
        val body = latest?.body ?: "[MMS] Media message received"

        val serviceIntent = Intent(context, ForwardService::class.java).apply {
            putExtra(ForwardService.EXTRA_SENDER, sender)
            putExtra(ForwardService.EXTRA_BODY, body)
            putExtra(ForwardService.EXTRA_MESSAGE_TYPE, "MMS")
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent)
        } else {
            context.startService(serviceIntent)
        }
    }
}
