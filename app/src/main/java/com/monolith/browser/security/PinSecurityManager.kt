package com.monolith.browser.security

import android.content.Context
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.WebStorage
import com.monolith.browser.data.MonolithDatabase
import com.monolith.browser.engine.WebViewHardening
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

enum class PinVerifyResult {
    UNLOCKED,
    PANIC_WIPED,
    INVALID
}

object PinSecurityManager {
    private const val PREFS_NAME = "monolith_pin_prefs"
    private const val KEY_ENABLED = "pin_enabled"
    private const val KEY_MAIN_HASH = "main_pin_hash"
    private const val KEY_MAIN_SALT = "main_pin_salt"
    private const val KEY_PANIC_HASH = "panic_pin_hash"
    private const val KEY_PANIC_SALT = "panic_pin_salt"

    fun isPinEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, false)
    }

    fun setPins(context: Context, mainPin: String, panicPin: String?) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val mainSalt = generateSalt()
        val mainHash = hashPin(mainPin, mainSalt)

        val editor = prefs.edit()
            .putBoolean(KEY_ENABLED, true)
            .putString(KEY_MAIN_HASH, mainHash)
            .putString(KEY_MAIN_SALT, Base64.encodeToString(mainSalt, Base64.NO_WRAP))

        if (!panicPin.isNullOrBlank() && panicPin != mainPin) {
            val panicSalt = generateSalt()
            editor.putString(KEY_PANIC_HASH, hashPin(panicPin, panicSalt))
                .putString(KEY_PANIC_SALT, Base64.encodeToString(panicSalt, Base64.NO_WRAP))
        } else {
            editor.remove(KEY_PANIC_HASH).remove(KEY_PANIC_SALT)
        }
        editor.apply()
    }

    fun disablePin(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
    }

    fun verifyPin(
        context: Context,
        inputPin: String,
        dbName: String = MonolithDatabase.DB_NAME,
        activeProfileIds: List<String> = emptyList(),
        onCloseDatabase: () -> Unit = { MonolithDatabase.closeInstance() }
    ): PinVerifyResult {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        // Сначала проверяем тревожный PIN (Panic Wipe)
        val panicHash = prefs.getString(KEY_PANIC_HASH, null)
        val panicSalt = prefs.getString(KEY_PANIC_SALT, null)
        if (panicHash != null && panicSalt != null) {
            val computedPanic = hashPin(inputPin, Base64.decode(panicSalt, Base64.NO_WRAP))
            if (constantTimeEquals(panicHash, computedPanic)) {
                executePanicWipe(context, dbName, activeProfileIds, onCloseDatabase)
                return PinVerifyResult.PANIC_WIPED
            }
        }

        // Проверяем основной PIN
        val mainHash = prefs.getString(KEY_MAIN_HASH, null) ?: return PinVerifyResult.UNLOCKED
        val mainSalt = prefs.getString(KEY_MAIN_SALT, null) ?: return PinVerifyResult.UNLOCKED
        val computedMain = hashPin(inputPin, Base64.decode(mainSalt, Base64.NO_WRAP))

        return if (constantTimeEquals(mainHash, computedMain)) {
            PinVerifyResult.UNLOCKED
        } else {
            PinVerifyResult.INVALID
        }
    }

    fun executePanicWipe(
        context: Context,
        dbName: String = MonolithDatabase.DB_NAME,
        profileIds: List<String> = emptyList(),
        onCloseDatabase: () -> Unit = { MonolithDatabase.closeInstance() }
    ) {
        runCatching { onCloseDatabase() }
        runCatching { WebViewHardening.shutdown() }

        // 1. Удаляем нативные профили WebView
        profileIds.forEach { WebViewHardening.deleteNativeProfile(it) }

        // 2. Чистим куки, WebStorage и кэш приложения
        runCatching {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
            WebStorage.getInstance().deleteAllData()
        }
        runCatching { context.cacheDir.deleteRecursively() }

        // 3. Удаляем зашифрованную базу и ключ из Keystore
        context.deleteDatabase(dbName)
        DatabaseKeyManager.wipeKey(context)

        // 4. Сбрасываем PIN, чтобы браузер открылся как свежеустановленный
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun generateSalt(): ByteArray = ByteArray(16).also { SecureRandom().nextBytes(it) }

    private fun hashPin(pin: String, salt: ByteArray): String {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 65536, 256)
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec)
        return Base64.encodeToString(key.encoded, Base64.NO_WRAP)
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        return MessageDigest.isEqual(a.toByteArray(), b.toByteArray())
    }
}
