package com.example.data.cloud

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

const val OWNER_EMAIL = "hussainmonowar56640@gmail.com"
const val OWNER_WHATSAPP_RAW = "9365527791"
const val OWNER_WHATSAPP_E164 = "919365527791" // India country code +91

data class LocalUserProfile(
    val name: String,
    val contact: String, // Phone number or Gmail
    val isOwner: Boolean = false
)

object LocalSessionStore {
    private const val PREFS_NAME = "rk_sani_session"
    private const val KEY_NAME = "user_name"
    private const val KEY_CONTACT = "user_contact"
    private const val KEY_LOGGED_IN = "is_logged_in"

    fun load(context: Context): LocalUserProfile? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_LOGGED_IN, false)) return null
        val name = prefs.getString(KEY_NAME, "")?.trim().orEmpty()
        val contact = prefs.getString(KEY_CONTACT, "")?.trim().orEmpty()
        if (name.isEmpty() && contact.isEmpty()) return null
        return LocalUserProfile(
            name = name.ifEmpty { contact.substringBefore("@").ifEmpty { "গ্রাহক" } },
            contact = contact,
            isOwner = contact.equals(OWNER_EMAIL, ignoreCase = true) ||
                contact.filter { it.isDigit() }.endsWith(OWNER_WHATSAPP_RAW)
        )
    }

    fun save(context: Context, name: String, contact: String): LocalUserProfile {
        val cleanName = name.trim().ifEmpty { contact.trim().substringBefore("@").ifEmpty { "গ্রাহক" } }
        val cleanContact = contact.trim()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_NAME, cleanName)
            .putString(KEY_CONTACT, cleanContact)
            .putBoolean(KEY_LOGGED_IN, true)
            .apply()
        return LocalUserProfile(
            name = cleanName,
            contact = cleanContact,
            isOwner = cleanContact.equals(OWNER_EMAIL, ignoreCase = true) ||
                cleanContact.filter { it.isDigit() }.endsWith(OWNER_WHATSAPP_RAW)
        )
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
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
}
