package com.flywithu.kidssmsandunknownphoneblocker.service

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallScreeningService
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.flywithu.kidssmsandunknownphoneblocker.data.ForwardLogEntry
import com.flywithu.kidssmsandunknownphoneblocker.data.ForwardLogRepository
import com.flywithu.kidssmsandunknownphoneblocker.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class UnknownCallerScreeningService : CallScreeningService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onScreenCall(callDetails: Call.Details) {
        val shouldBlockUnknown = SettingsRepository(this).load().blockUnknownCallsEnabled
        if (!shouldBlockUnknown) {
            allow(callDetails)
            return
        }

        val hasContactsPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.READ_CONTACTS,
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasContactsPermission) {
            allow(callDetails)
            return
        }

        val incomingNumber = callDetails.handle?.schemeSpecificPart.orEmpty()
        if (incomingNumber.isBlank()) {
            allow(callDetails)
            return
        }

        if (isInContacts(incomingNumber)) {
            allow(callDetails)
        } else {
            // Block unknown caller and send notification SMS
            scope.launch {
                sendBlockedCallNotification(incomingNumber)
                saveBlockLog(incomingNumber)
            }
            block(callDetails)
        }
    }

    private fun isInContacts(number: String): Boolean {
        val lookupUri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(number),
        )
        val projection = arrayOf(ContactsContract.PhoneLookup._ID)

        contentResolver.query(lookupUri, projection, null, null, null).use { cursor ->
            return cursor != null && cursor.moveToFirst()
        }
    }

    private fun sendBlockedCallNotification(blockedNumber: String) {
        val settings = SettingsRepository(this).load()
        if (settings.forwardingPhone.isBlank()) return

        runCatching {
            val smsManager = SmsManager.getDefault()
            val message = "[UNKNOWN BLOCKED] Call from: $blockedNumber"
            smsManager.sendTextMessage(settings.forwardingPhone, null, message, null, null)
        }
    }

    private fun saveBlockLog(blockedNumber: String) {
        val logRepository = ForwardLogRepository(this)
        logRepository.appendLog(
            ForwardLogEntry(
                timestamp = System.currentTimeMillis(),
                sender = blockedNumber,
                preview = "Unknown call blocked",
                decision = "call:blocked:unknown",
                smsResult = "success",
                emailResult = "not_attempted",
            )
        )
    }

    private fun allow(callDetails: Call.Details) {
        val response = CallResponse.Builder()
            .setDisallowCall(false)
            .setRejectCall(false)
            .setSkipCallLog(false)
            .setSkipNotification(false)
            .build()
        respondToCall(callDetails, response)
    }

    private fun block(callDetails: Call.Details) {
        val response = CallResponse.Builder()
            .setDisallowCall(true)
            .setRejectCall(true)
            .setSkipCallLog(false)
            .setSkipNotification(false)
            .build()
        respondToCall(callDetails, response)
    }
}

