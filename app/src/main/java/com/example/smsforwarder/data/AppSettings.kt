package com.flywithu.kidssmsandunknownphoneblocker.data

data class AppSettings(
    val forwardingPhone: String = "",
    val forwardEmail: String = "",
    val smtpHost: String = "",
    val smtpPort: Int = 587,
    val smtpUsername: String = "",
    val smtpPassword: String = "",
    val smtpUseStartTls: Boolean = true,
    val keywordsCsv: String = "",
    val keywordMatchMode: String = KeywordMatchMode.CONTAINS.name,
    val matchedAction: String = RuleAction.SEND.name,
    val unmatchedAction: String = RuleAction.BLOCK.name,
    val forwardingEnabled: Boolean = true,
    val sendBootConfirmationSms: Boolean = false,
    val blockUnknownCallsEnabled: Boolean = false,
) {
    fun keywords(): List<String> = keywordsCsv
        .split(",")
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    fun parsedKeywordMatchMode(): KeywordMatchMode =
        KeywordMatchMode.entries.firstOrNull { it.name == keywordMatchMode } ?: KeywordMatchMode.CONTAINS

    fun parsedMatchedAction(): RuleAction =
        RuleAction.entries.firstOrNull { it.name == matchedAction } ?: RuleAction.SEND

    fun parsedUnmatchedAction(): RuleAction =
        RuleAction.entries.firstOrNull { it.name == unmatchedAction } ?: RuleAction.BLOCK

    fun parsedKeywordSendPolicy(): KeywordSendPolicy {
        val matched = parsedMatchedAction()
        val unmatched = parsedUnmatchedAction()

        return when {
            matched == RuleAction.SEND && unmatched == RuleAction.BLOCK -> KeywordSendPolicy.SEND_WHEN_MATCHED
            matched == RuleAction.BLOCK && unmatched == RuleAction.SEND -> KeywordSendPolicy.SEND_WHEN_UNMATCHED
            else -> KeywordSendPolicy.SEND_WHEN_MATCHED
        }
    }

    fun withKeywordSendPolicy(policy: KeywordSendPolicy): AppSettings {
        return when (policy) {
            KeywordSendPolicy.SEND_WHEN_MATCHED -> copy(
                matchedAction = RuleAction.SEND.name,
                unmatchedAction = RuleAction.BLOCK.name,
            )

            KeywordSendPolicy.SEND_WHEN_UNMATCHED -> copy(
                matchedAction = RuleAction.BLOCK.name,
                unmatchedAction = RuleAction.SEND.name,
            )
        }
    }
}

enum class KeywordMatchMode {
    CONTAINS,
    REGEX,
}

enum class RuleAction {
    SEND,
    BLOCK,
}

enum class KeywordSendPolicy {
    SEND_WHEN_MATCHED,
    SEND_WHEN_UNMATCHED,
}

