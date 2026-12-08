package com.katoaapps.openminilaunch.model

data class ContactResult(
    val contactUri: String,
    val name: String,
    val phone: String,
    val phoneLabel: String,
    val lookupKey: String? = null,
    val normalizedPhone: String? = null,
)
