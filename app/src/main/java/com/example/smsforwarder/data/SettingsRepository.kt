package com.flywithu.kidssmsandunknownphoneblocker.data

import android.content.Context

class SettingsRepository(context: Context) {
    private val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    private val secureStore = SecureSettingsStore(context)

    fun load(): AppSettings {
        return AppSettings(
            forwardingPhone = prefs.getString(KEY_PHONE, "") ?: "",
            forwardEmail = prefs.getString(KEY_EMAIL, "") ?: "",
            smtpHost = prefs.getString(KEY_SMTP_HOST, "") ?: "",
            smtpPort = prefs.getInt(KEY_SMTP_PORT, 587),
            smtpUsername = prefs.getString(KEY_SMTP_USERNAME, "") ?: "",
            smtpPassword = secureStore.getString(KEY_SMTP_PASSWORD),
            smtpUseStartTls = prefs.getBoolean(KEY_SMTP_STARTTLS, true),
            keywordsCsv = prefs.getString(KEY_KEYWORDS, "") ?: "",
            keywordMatchMode = prefs.getString(KEY_MATCH_MODE, "CONTAINS") ?: "CONTAINS",
            matchedAction = prefs.getString(KEY_MATCHED_ACTION, "SEND") ?: "SEND",
            unmatchedAction = prefs.getString(KEY_UNMATCHED_ACTION, "BLOCK") ?: "BLOCK",
            forwardingEnabled = prefs.getBoolean(KEY_ENABLED, true),
            sendBootConfirmationSms = prefs.getBoolean(KEY_BOOT_CONFIRM_SMS, false),
            blockUnknownCallsEnabled = prefs.getBoolean(KEY_BLOCK_UNKNOWN_CALLS, false),
        )
    }

    fun save(settings: AppSettings) {
        prefs.edit()
            .putString(KEY_PHONE, settings.forwardingPhone)
            .putString(KEY_EMAIL, settings.forwardEmail)
            .putString(KEY_SMTP_HOST, settings.smtpHost)
            .putInt(KEY_SMTP_PORT, settings.smtpPort)
            .putString(KEY_SMTP_USERNAME, settings.smtpUsername)
            .putBoolean(KEY_SMTP_STARTTLS, settings.smtpUseStartTls)
            .putString(KEY_KEYWORDS, settings.keywordsCsv)
            .putString(KEY_MATCH_MODE, settings.keywordMatchMode)
            .putString(KEY_MATCHED_ACTION, settings.matchedAction)
            .putString(KEY_UNMATCHED_ACTION, settings.unmatchedAction)
            .putBoolean(KEY_ENABLED, settings.forwardingEnabled)
            .putBoolean(KEY_BOOT_CONFIRM_SMS, settings.sendBootConfirmationSms)
            .putBoolean(KEY_BLOCK_UNKNOWN_CALLS, settings.blockUnknownCallsEnabled)
            .apply()

        secureStore.putString(KEY_SMTP_PASSWORD, settings.smtpPassword)
    }

    companion object {
        private const val PREF_NAME = "forward_settings"
        private const val KEY_PHONE = "phone"
        private const val KEY_EMAIL = "email"
        private const val KEY_SMTP_HOST = "smtp_host"
        private const val KEY_SMTP_PORT = "smtp_port"
        private const val KEY_SMTP_USERNAME = "smtp_username"
        private const val KEY_SMTP_PASSWORD = "smtp_password"
        private const val KEY_SMTP_STARTTLS = "smtp_starttls"
        private const val KEY_KEYWORDS = "keywords"
        private const val KEY_MATCH_MODE = "match_mode"
        private const val KEY_MATCHED_ACTION = "matched_action"
        private const val KEY_UNMATCHED_ACTION = "unmatched_action"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_BOOT_CONFIRM_SMS = "boot_confirm_sms"
        private const val KEY_BLOCK_UNKNOWN_CALLS = "block_unknown_calls"
    }
}
