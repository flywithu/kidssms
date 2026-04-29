package com.flywithu.kidssmsandunknownphoneblocker.data

data class ForwardLogEntry(
    val timestamp: Long,
    val sender: String,
    val preview: String,
    val decision: String,
    val smsResult: String,
    val emailResult: String,
)
