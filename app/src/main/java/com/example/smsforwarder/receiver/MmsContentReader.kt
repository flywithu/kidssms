package com.flywithu.kidssmsandunknownphoneblocker.receiver

import android.content.Context
import android.net.Uri

class MmsContentReader(private val context: Context) {
    fun readLatestIncomingMms(): MmsPayload? {
        val uri = Uri.parse("content://mms/inbox")
        val projection = arrayOf("_id", "date", "sub")

        context.contentResolver.query(uri, projection, null, null, "date DESC")?.use { cursor ->
            if (!cursor.moveToFirst()) return null

            val id = cursor.getString(cursor.getColumnIndexOrThrow("_id"))
            val dateSeconds = cursor.getLong(cursor.getColumnIndexOrThrow("date"))
            val subject = cursor.getString(cursor.getColumnIndexOrThrow("sub")) ?: ""

            val sender = readAddress(id)
            val text = readTextParts(id)
            val messageBody = when {
                text.isNotBlank() && subject.isNotBlank() -> "[MMS] Subject: $subject\\n$text"
                text.isNotBlank() -> "[MMS] $text"
                subject.isNotBlank() -> "[MMS] Subject: $subject"
                else -> "[MMS] Media message received"
            }

            val ageMs = System.currentTimeMillis() - (dateSeconds * 1000)
            if (ageMs > MAX_AGE_MS) return null

            return MmsPayload(sender = sender, body = messageBody)
        }

        return null
    }

    private fun readAddress(mmsId: String): String {
        val addrUri = Uri.parse("content://mms/$mmsId/addr")
        val projection = arrayOf("address", "type")

        context.contentResolver.query(addrUri, projection, "type=137", null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return "unknown"
            val addr = cursor.getString(cursor.getColumnIndexOrThrow("address")) ?: "unknown"
            return if (addr == "insert-address-token") "unknown" else addr
        }

        return "unknown"
    }

    private fun readTextParts(mmsId: String): String {
        val partUri = Uri.parse("content://mms/part")
        val projection = arrayOf("_id", "ct", "text", "_data")
        val selection = "mid=?"
        val args = arrayOf(mmsId)
        val parts = mutableListOf<String>()

        context.contentResolver.query(partUri, projection, selection, args, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                val contentType = cursor.getString(cursor.getColumnIndexOrThrow("ct")) ?: continue
                if (contentType != "text/plain") continue

                val data = cursor.getString(cursor.getColumnIndexOrThrow("_data"))
                val text = if (data != null) {
                    val partId = cursor.getString(cursor.getColumnIndexOrThrow("_id"))
                    readPartText(partId)
                } else {
                    cursor.getString(cursor.getColumnIndexOrThrow("text"))
                }

                if (!text.isNullOrBlank()) {
                    parts += text
                }
            }
        }

        return parts.joinToString("\n")
    }

    private fun readPartText(partId: String): String {
        val uri = Uri.parse("content://mms/part/$partId")
        return runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull().orEmpty()
    }

    data class MmsPayload(
        val sender: String,
        val body: String,
    )

    companion object {
        private const val MAX_AGE_MS = 2 * 60 * 1000L
    }
}
