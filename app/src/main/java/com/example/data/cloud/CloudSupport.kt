package com.example.data.cloud

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

const val OWNER_NAME = "আর কে সানি"
const val OWNER_EMAIL = "hussainmonowar56640@gmail.com"
const val OWNER_WHATSAPP_RAW = "9365527791"
const val OWNER_WHATSAPP_E164 = "919365527791"
const val DEFAULT_OWNER_PIN = "9365" // First 4 digits of owner's contact number; changeable in Owner Panel

data class LocalUserProfile(
    val name: String,
    val contact: String,
    val phone: String = "",
    val address: String = "",
    val isOwnerUnlocked: Boolean = false
)

object LocalSessionStore {
    private const val PREFS_NAME = "rk_shops_session"
    private const val KEY_NAME = "user_name"
    private const val KEY_CONTACT = "user_contact"
    private const val KEY_PHONE = "user_phone"
    private const val KEY_ADDRESS = "user_address"
    private const val KEY_OWNER_UNLOCKED = "owner_unlocked"
    private const val KEY_OWNER_PIN = "owner_pin"

    fun load(context: Context): LocalUserProfile {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return LocalUserProfile(
            name = prefs.getString(KEY_NAME, "")?.trim().orEmpty(),
            contact = prefs.getString(KEY_CONTACT, "")?.trim().orEmpty(),
            phone = prefs.getString(KEY_PHONE, "")?.trim().orEmpty(),
            address = prefs.getString(KEY_ADDRESS, "")?.trim().orEmpty(),
            isOwnerUnlocked = prefs.getBoolean(KEY_OWNER_UNLOCKED, false)
        )
    }

    fun saveCustomerProfile(
        context: Context,
        name: String,
        contact: String,
        phone: String = "",
        address: String = ""
    ): LocalUserProfile {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_NAME, name.trim())
            .putString(KEY_CONTACT, contact.trim())
            .putString(KEY_PHONE, phone.trim())
            .putString(KEY_ADDRESS, address.trim())
            .apply()
        return load(context)
    }

    fun getOwnerPin(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_OWNER_PIN, DEFAULT_OWNER_PIN)?.takeIf { it.isNotBlank() }
            ?: DEFAULT_OWNER_PIN
    }

    fun setOwnerPin(context: Context, newPin: String): Boolean {
        val clean = newPin.trim()
        if (clean.length < 4) return false
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_OWNER_PIN, clean)
            .apply()
        return true
    }

    fun isValidOwnerIdentity(identity: String): Boolean {
        val clean = identity.trim()
        if (clean.equals(OWNER_EMAIL, ignoreCase = true)) return true
        val digits = clean.filter { it.isDigit() }
        return digits.length >= 10 && digits.endsWith(OWNER_WHATSAPP_RAW)
    }

    fun unlockOwner(context: Context, identity: String, pin: String): Boolean {
        val valid = isValidOwnerIdentity(identity) && pin.trim() == getOwnerPin(context)
        if (valid) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_OWNER_UNLOCKED, true)
                .apply()
        }
        return valid
    }

    fun lockOwner(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_OWNER_UNLOCKED, false)
            .apply()
    }
}

object WhatsAppHelper {
    fun openOwnerWhatsApp(context: Context, message: String): Boolean {
        return runCatching {
            val encoded = URLEncoder.encode(message, StandardCharsets.UTF_8.name())
            val uri = Uri.parse("https://wa.me/$OWNER_WHATSAPP_E164?text=$encoded")
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openCallDialer(context: Context): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:+91$OWNER_WHATSAPP_RAW")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openOwnerEmail(context: Context, subject: String, body: String = ""): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:$OWNER_EMAIL")
                putExtra(Intent.EXTRA_SUBJECT, subject)
                if (body.isNotBlank()) putExtra(Intent.EXTRA_TEXT, body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun copyToClipboard(context: Context, label: String, text: String): Boolean {
        return runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
            true
        }.getOrDefault(false)
    }
}
