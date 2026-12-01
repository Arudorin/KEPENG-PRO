package com.arudorin.kepengpro.core.security

import java.security.MessageDigest

/**
 * PIN disimpan sebagai hash SHA-256 dengan salt aplikasi.
 *
 * Format nilai tersimpan: `sha256:<64 hex chars>`. Nilai lama yang masih berupa
 * 4 digit PIN mentah tetap dapat dibaca agar pengguna yang sudah memasang PIN
 * sebelum pembaruan ini tidak terkunci.
 */
object PinHasher {
    private const val PREFIX = "sha256:"
    private const val SALT = "KEPENG_PRO_PIN_V1:"

    fun hash(pin: String): String = PREFIX + sha256Hex(SALT + pin)

    fun isHashed(value: String?): Boolean = value?.startsWith(PREFIX) == true

    fun isValidHash(value: String?): Boolean {
        if (value == null || !value.startsWith(PREFIX)) return false
        val hex = value.removePrefix(PREFIX)
        return hex.length == 64 && hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
    }

    /** Nilai yang aman untuk diekspor: PIN lama dinormalisasi menjadi hash. */
    fun normalizeForExport(storedPin: String?): String? = when {
        storedPin.isNullOrBlank() -> null
        isValidHash(storedPin) -> storedPin.lowercase()
        isHashed(storedPin) -> null
        else -> hash(storedPin)
    }

    /**
     * Nilai PIN dari berkas impor. Hanya hash SHA-256 valid atau PIN 4 digit lama
     * yang diterima; nilai lain ditolak agar tidak ada string arbitrer yang bisa
     * masuk ke penyimpanan PIN.
     */
    fun sanitizeImported(value: String?): String? {
        if (value.isNullOrBlank()) return null
        if (isValidHash(value)) return value.lowercase()
        if (value.length == 4 && value.all { it.isDigit() }) return hash(value)
        return null
    }

    fun matches(enteredPin: String, storedPin: String?): Boolean {
        if (storedPin.isNullOrBlank()) return false
        val expected = if (isHashed(storedPin)) storedPin.lowercase() else storedPin
        val actual = if (isHashed(storedPin)) hash(enteredPin) else enteredPin
        return MessageDigest.isEqual(expected.toByteArray(Charsets.UTF_8), actual.toByteArray(Charsets.UTF_8))
    }

    private fun sha256Hex(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
}
