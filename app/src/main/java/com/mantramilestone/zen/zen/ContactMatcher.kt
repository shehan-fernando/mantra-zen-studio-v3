package com.mantramilestone.zen.zen

import android.content.Context
import android.telephony.PhoneNumberUtils
import com.mantramilestone.zen.data.EmergencyContact

object ContactMatcher {

    fun isAllowedPhoneNumber(
        context: Context,
        incomingNumber: String?,
        allowedContact: EmergencyContact
    ): Boolean {
        val allowed = allowedContact.phoneNumber.trim()
        val incoming = incomingNumber?.trim().orEmpty()
        if (allowed.isEmpty() || incoming.isEmpty()) return false

        @Suppress("DEPRECATION")
        if (PhoneNumberUtils.compare(context, incoming, allowed)) {
            return true
        }

        val incomingDigits = digitsOnly(incoming)
        val allowedDigits = digitsOnly(allowed)
        if (incomingDigits.length < 7 || allowedDigits.length < 7) {
            return incomingDigits == allowedDigits
        }

        val tailLength = minOf(9, incomingDigits.length, allowedDigits.length)
        return incomingDigits.takeLast(tailLength) == allowedDigits.takeLast(tailLength)
    }

    fun matchesWhatsAppCaller(
        fields: List<String?>,
        allowedContact: EmergencyContact
    ): Boolean {
        if (!allowedContact.isConfigured) return false

        val combinedText = fields
            .filterNotNull()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" ")

        if (combinedText.isEmpty()) return false

        val allowedName = allowedContact.name.trim()
        if (allowedName.length >= 2 && combinedText.contains(allowedName, ignoreCase = true)) {
            return true
        }

        val allowedDigits = digitsOnly(allowedContact.phoneNumber)
        if (allowedDigits.length >= 7) {
            val textDigits = digitsOnly(combinedText)
            val tail = allowedDigits.takeLast(minOf(9, allowedDigits.length))
            if (textDigits.contains(tail)) {
                return true
            }
        }

        return false
    }

    fun digitsOnly(raw: String): String = raw.filter { it.isDigit() }
}
