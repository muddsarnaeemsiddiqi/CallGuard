package com.callguard.app

import android.content.Context
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Stores only a salted PBKDF2 hash of the parent's PIN - never the plain PIN.
 */
object Prefs {
    private const val FILE = "callguard_prefs"
    private const val KEY_PIN_HASH = "pin_hash"
    private const val KEY_PIN_SALT = "pin_salt"
    private const val KEY_PIN_LENGTH = "pin_length"
    private const val KEY_AUTO_ENABLED = "auto_enabled"
    private const val KEY_PIN_REQUIRED = "pin_required"
    private const val KEY_ICON_X = "icon_x"
    private const val KEY_ICON_Y = "icon_y"

    private const val PBKDF2_ITERATIONS = 20_000
    private const val SALT_BYTES = 16
    private const val HASH_BYTES = 32

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun hasPin(ctx: Context): Boolean {
        val p = prefs(ctx)
        return !p.getString(KEY_PIN_HASH, null).isNullOrEmpty() &&
            !p.getString(KEY_PIN_SALT, null).isNullOrEmpty()
    }

    fun setPin(ctx: Context, pin: String) {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val hash = hash(pin, salt)
        prefs(ctx).edit()
            .putString(KEY_PIN_SALT, hex(salt))
            .putString(KEY_PIN_HASH, hex(hash))
            .putInt(KEY_PIN_LENGTH, pin.length)
            .putBoolean(KEY_PIN_REQUIRED, true)
            .apply()
    }

    fun pinLength(ctx: Context): Int = prefs(ctx).getInt(KEY_PIN_LENGTH, 4).coerceIn(4, 6)

    fun verifyPin(ctx: Context, pin: String): Boolean {
        val p = prefs(ctx)
        val saltHex = p.getString(KEY_PIN_SALT, null) ?: return false
        val expectedHex = p.getString(KEY_PIN_HASH, null) ?: return false
        val salt = unhex(saltHex) ?: return false
        val expected = unhex(expectedHex) ?: return false
        return MessageDigest.isEqual(hash(pin, salt), expected)
    }

    private fun hash(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(
            pin.toCharArray(),
            salt,
            PBKDF2_ITERATIONS,
            HASH_BYTES * 8
        )
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun isAutoEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_AUTO_ENABLED, true)

    /** True only when a PIN exists AND the user has left the PIN requirement ON. */
    fun isPinRequired(ctx: Context): Boolean =
        hasPin(ctx) && prefs(ctx).getBoolean(KEY_PIN_REQUIRED, true)

    fun setPinRequired(ctx: Context, required: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_PIN_REQUIRED, required).apply()
    }

    /** Saved top-left position (px) of the floating lock icon, or null for default. */
    fun iconPosition(ctx: Context): Pair<Int, Int>? {
        val p = prefs(ctx)
        if (!p.contains(KEY_ICON_X) || !p.contains(KEY_ICON_Y)) return null
        return Pair(p.getInt(KEY_ICON_X, 0), p.getInt(KEY_ICON_Y, 0))
    }

    fun setIconPosition(ctx: Context, x: Int, y: Int) {
        prefs(ctx).edit().putInt(KEY_ICON_X, x).putInt(KEY_ICON_Y, y).apply()
    }

    fun setAutoEnabled(ctx: Context, enabled: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_AUTO_ENABLED, enabled).apply()
    }

    private fun hex(bytes: ByteArray): String =
        bytes.joinToString("") { "%02x".format(it) }

    private fun unhex(s: String): ByteArray? {
        return try {
            if (s.length % 2 != 0) return null
            ByteArray(s.length / 2) { i ->
                s.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        } catch (_: NumberFormatException) {
            null
        }
    }
}
