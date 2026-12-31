package dev.anupam.g1axscan.core.engine

import android.graphics.Bitmap
import android.util.Base64
import dev.anupam.g1axscan.core.data.AiProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

data class AiPayload(
    val prompt: String,
    val syllabus: String,
    val pyq: String,
    val imagePaths: List<String>,
    val outputMode: String
) {
    fun buildCombinedPrompt(): String = buildString {
        appendLine("You are a concise study assistant. Produce clean, well-structured, exam-ready output.")
        appendLine("Target output format: $outputMode.")
        appendLine("Avoid filler, emojis, and em dashes.")
        if (syllabus.isNotBlank()) {
            appendLine("\nSYLLABUS CONTEXT:\n${syllabus.trim()}")
        }
        if (pyq.isNotBlank()) {
            appendLine("\nPREVIOUS YEAR QUESTIONS:\n${pyq.trim()}")
        }
        appendLine("\nUSER REQUEST:\n${prompt.trim()}")
    }
}

class AiClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun testConnection(
        provider: AiProvider,
        baseUrl: String,
        model: String,
        apiKey: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = AiPayload(
                prompt = "Reply with OK only.",
                syllabus = "",
                pyq = "",
                imagePaths = emptyList(),
                outputMode = "Short text"
            )
            val reply = generate(provider, baseUrl, model, apiKey, payload).getOrThrow()
            "Connected (${reply.take(36).trim()})"
        }
    }

    suspend fun generate(
        provider: AiProvider,
        baseUrl: String,
        model: String,
        apiKey: String,
        payload: AiPayload
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(apiKey.isNotBlank()) { "API key missing" }
            val imagesBase64 = payload.imagePaths.mapNotNull { encodeImageForAi(it) }
            val promptText = payload.buildCombinedPrompt()
            when (provider) {
                AiProvider.OPENAI -> callOpenAi(baseUrl, model, apiKey, promptText, imagesBase64)
                AiProvider.ANTHROPIC -> callAnthropic(baseUrl, model, apiKey, promptText, imagesBase64)
                AiProvider.GEMINI -> callGemini(baseUrl, model, apiKey, promptText, imagesBase64)
            }
        }
    }

    private fun callOpenAi(
        baseUrl: String,
        model: String,
        apiKey: String,
        prompt: String,
        imagesBase64: List<String>
    ): String {
        val url = baseUrl.trimEnd('/') + "/chat/completions"
        val content = JSONArray().apply {
            put(JSONObject().put("type", "text").put("text", prompt))
            imagesBase64.forEach { b64 ->
                put(
                    JSONObject()
                        .put("type", "image_url")
                        .put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$b64"))
                )
            }
        }
        val body = JSONObject()
            .put("model", model.trim())
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", content)))
            .put("temperature", 0.3)
        val req = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer ${apiKey.trim()}")
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        http.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}: ${extractError(raw)}")
            val json = JSONObject(raw)
            return json.getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
                .trim()
        }
    }

    private fun callAnthropic(
        baseUrl: String,
        model: String,
        apiKey: String,
        prompt: String,
        imagesBase64: List<String>
    ): String {
        val url = baseUrl.trimEnd('/') + "/messages"
        val content = JSONArray().apply {
            imagesBase64.forEach { b64 ->
                put(
                    JSONObject()
                        .put("type", "image")
                        .put(
                            "source",
                            JSONObject()
                                .put("type", "base64")
                                .put("media_type", "image/jpeg")
                                .put("data", b64)
                        )
                )
            }
            put(JSONObject().put("type", "text").put("text", prompt))
        }
        val body = JSONObject()
            .put("model", model.trim())
            .put("max_tokens", 2048)
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", content)))
        val req = Request.Builder()
            .url(url)
            .addHeader("x-api-key", apiKey.trim())
            .addHeader("anthropic-version", "2023-06-01")
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        http.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}: ${extractError(raw)}")
            val arr = JSONObject(raw).getJSONArray("content")
            val sb = StringBuilder()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                if (obj.optString("type") == "text") {
                    if (sb.isNotEmpty()) sb.append("\n")
                    sb.append(obj.optString("text"))
                }
            }
            return sb.toString().trim()
        }
    }

    private fun callGemini(
        baseUrl: String,
        model: String,
        apiKey: String,
        prompt: String,
        imagesBase64: List<String>
    ): String {
        val cleanModel = model.trim().removePrefix("models/")
        val url = "${baseUrl.trimEnd('/')}/models/$cleanModel:generateContent?key=${apiKey.trim()}"
        val parts = JSONArray().apply {
            put(JSONObject().put("text", prompt))
            imagesBase64.forEach { b64 ->
                put(
                    JSONObject().put(
                        "inline_data",
                        JSONObject()
                            .put("mime_type", "image/jpeg")
                            .put("data", b64)
                    )
                )
            }
        }
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("parts", parts)))
        val req = Request.Builder()
            .url(url)
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        http.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}: ${extractError(raw)}")
            val partsOut = JSONObject(raw)
                .getJSONArray("candidates")
                .getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts")
            return buildString {
                for (i in 0 until partsOut.length()) {
                    val t = partsOut.getJSONObject(i).optString("text")
                    if (t.isNotEmpty()) append(t)
                }
            }.trim()
        }
    }

    private fun encodeImageForAi(path: String): String? {
        val bmp = ImageEnhancer.decodeNormalized(path, 1280) ?: return null
        val baos = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 78, baos)
        bmp.recycle()
        return Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
    }

    private fun extractError(raw: String): String {
        return runCatching {
            val obj = JSONObject(raw)
            obj.optJSONObject("error")?.optString("message")
                ?.takeIf { it.isNotBlank() }
                ?: raw.take(120)
        }.getOrElse { raw.take(120) }
    }
}
