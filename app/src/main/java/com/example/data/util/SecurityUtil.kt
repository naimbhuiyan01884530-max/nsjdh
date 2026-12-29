package com.example.data.util

import java.security.MessageDigest

object SecurityUtil {
    fun hashPin(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(("worddoc_v1:" + pin.trim()).toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun verifyPin(pin: String, storedHash: String?): Boolean {
        if (storedHash.isNullOrBlank()) return true
        return hashPin(pin) == storedHash
    }
}
