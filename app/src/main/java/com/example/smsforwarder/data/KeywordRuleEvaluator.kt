package com.flywithu.kidssmsandunknownphoneblocker.data

class KeywordRuleEvaluator {
    fun isMatched(messageBody: String, keywords: List<String>, mode: KeywordMatchMode): Boolean {
        if (keywords.isEmpty()) return false

        return when (mode) {
            KeywordMatchMode.CONTAINS -> {
                keywords.any { keyword -> messageBody.contains(keyword, ignoreCase = true) }
            }

            KeywordMatchMode.REGEX -> {
                keywords.any { pattern ->
                    runCatching {
                        Regex(pattern, RegexOption.IGNORE_CASE).containsMatchIn(messageBody)
                    }.getOrDefault(false)
                }
            }
        }
    }

    fun shouldSend(matched: Boolean, matchedAction: RuleAction, unmatchedAction: RuleAction): Boolean {
        return if (matched) {
            matchedAction == RuleAction.SEND
        } else {
            unmatchedAction == RuleAction.SEND
        }
    }
}
