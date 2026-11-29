package com.example.data.remote

import android.util.Base64
import java.security.MessageDigest

object CryptoUtils {
    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun coAdminCredentialKey(name: String, password: String): String {
        val normalizedName = name.trim().lowercase()
        return sha256Hex("coadmin|$normalizedName|$password")
    }

    fun staffCredentialKey(identifier: String, password: String): String {
        val normalizedId = identifier.trim().lowercase()
        return sha256Hex("staff|$normalizedId|$password")
    }

    fun maskAadhaar(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        if (digits.length != 12) return ""
        return "XXXX-XXXX-${digits.takeLast(4)}"
    }

    fun encodeAadhaar(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        if (digits.length != 12) return ""
        return Base64.encodeToString(digits.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
    }

    fun decodeAadhaar(encoded: String): String {
        if (encoded.isBlank()) return ""
        return try {
            String(Base64.decode(encoded, Base64.NO_WRAP), Charsets.UTF_8)
        } catch (_: Exception) {
            ""
        }
    }
}
