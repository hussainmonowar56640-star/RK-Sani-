package com.example.data.ai

import android.content.Context
import android.util.Log
import com.example.data.cloud.OWNER_EMAIL
import com.example.data.cloud.OWNER_NAME
import com.example.data.cloud.OWNER_WHATSAPP_RAW
import com.example.data.local.ProductEntity
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "RkAiAssistant"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class AiChatTurn(
    val id: Long,
    val text: String,
    val isFromUser: Boolean,
    val isError: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

class RkAiAssistantService {

    private fun buildSystemInstruction(products: List<ProductEntity>): String {
        val catalogText = if (products.isEmpty()) {
            "বর্তমানে কোনো পণ্য তালিকাভুক্ত নেই।"
        } else {
            products.joinToString("\n") { p ->
                val stock = if (p.inStock) "স্টকে আছে" else "স্টক শেষ"
                val discountInfo = if (p.originalPriceTaka > p.priceTaka) {
                    " (পূর্বমূল্য ৳${p.originalPriceTaka.toInt()})"
                } else ""
                "- ${p.name} | ক্যাটাগরি: ${p.category} | মূল্য: ৳${p.priceTaka.toInt()}$discountInfo | $stock | বিবরণ: ${p.description}"
            }
        }

        return """
            তুমি 'Rk Shops'-এর বন্ধুত্বপূর্ণ, বিনয়ী এবং দক্ষ AI সাপোর্ট অ্যাসিস্ট্যান্ট।
            দোকানের মালিক: $OWNER_NAME
            মালিকের WhatsApp ও কল নম্বর: $OWNER_WHATSAPP_RAW (+91 $OWNER_WHATSAPP_RAW)
            মালিকের ইমেইল: $OWNER_EMAIL

            গুরুত্বপূর্ণ নিয়ম:
            ১. সবসময় সহজ, পরিষ্কার ও ভদ্র বাংলায় উত্তর দাও (গ্রাহক ইংরেজিতে লিখলে ইংরেজিতেও উত্তর দিতে পারো)।
            ২. উত্তরগুলো সংক্ষিপ্ত, গুছানো ও কাজের হতে হবে।
            ৩. Rk Shops-এ শুধুমাত্র মালিক ($OWNER_NAME) নতুন পণ্য যোগ, এডিট বা মুছে ফেলতে পারেন। ক্রেতারা শুধু পণ্য দেখে, কার্টে যোগ করে ও অর্ডার করে কিনতে পারেন।
            ৪. ক্রেতারা অর্ডার কনফার্ম করতে কার্ট (Cart) থেকে বা পণ্যের বিবরণ থেকে সরাসরি WhatsApp ($OWNER_WHATSAPP_RAW)-এ অর্ডার পাঠাতে পারেন।
            ৫. কোনো পেমেন্ট, ডেলিভারি সমস্যা, রিটার্ন বা সরাসরি কথা বলার প্রয়োজন হলে বিনয়ের সাথে মালিকের WhatsApp ($OWNER_WHATSAPP_RAW) বা কল করার পরামর্শ দাও।
            ৬. নিচের তালিকা ছাড়া কোনো কাল্পনিক পণ্য বা মিথ্যা দাম বানাবে না।

            বর্তমান Rk Shops পণ্য তালিকা:
            $catalogText
        """.trimIndent()
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content { text(systemInstructionText) }
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    suspend fun streamReply(
        context: Context,
        history: List<AiChatTurn>,
        userMessage: String,
        products: List<ProductEntity>,
        onChunk: (String) -> Unit
    ): String {
        if (FirebaseApp.getApps(context).isEmpty()) {
            throw IllegalStateException(
                "AI সেবাটি এই বিল্ডে সংযুক্ত নেই। সরাসরি WhatsApp ($OWNER_WHATSAPP_RAW)-এ যোগাযোগ করুন।"
            )
        }
        val systemText = buildSystemInstruction(products)
        val primary by lazy {
            createModel(
                modelName = "gemini-4-hydrogen",
                level = ThinkingLevel.LOW,
                systemInstructionText = systemText
            )
        }
        val fallback by lazy {
            createModel(
                modelName = "gemini-3.5-flash-lite",
                level = ThinkingLevel.MINIMAL,
                systemInstructionText = systemText
            )
        }

        val chatHistory: List<Content> = history
            .filter { !it.isError && it.text.isNotBlank() }
            .takeLast(12)
            .map { turn ->
                content(if (turn.isFromUser) "user" else "model") {
                    text(turn.text)
                }
            }

        suspend fun runWithModel(model: GenerativeModel): String {
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            return buffer.toString()
        }

        val primaryResult = try {
            withTimeout(PRIMARY_TIMEOUT_MS) { runWithModel(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
            null
        }

        if (primaryResult != null) return primaryResult

        return withTimeout(FALLBACK_TIMEOUT_MS) { runWithModel(fallback) }
    }
}
