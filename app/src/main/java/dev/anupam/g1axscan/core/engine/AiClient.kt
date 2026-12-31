package dev.anupam.g1axscan.core.engine

import android.graphics.Bitmap
import android.util.Base64
import dev.anupam.g1axscan.core.data.AiProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

data class AiChatTurn(
    val role: String,
    val text: String
)

data class AiPayload(
    val prompt: String,
    val syllabus: String = "",
    val pyq: String = "",
    val imagePaths: List<String> = emptyList(),
    val outputMode: String = "Chat",
    val history: List<AiChatTurn> = emptyList()
) {
    fun buildCombinedPrompt(): String = buildString {
        appendLine("You are G1axScan AI Studio. Produce accurate, clean, practical output.")
        appendLine("Avoid filler, emojis, and em dashes.")
        when (outputMode) {
            "Excel" -> {
                appendLine("Output STRICTLY clean CSV data inside a ```csv block or raw CSV lines so it imports directly into Excel.")
                appendLine("Use a clear header row. Use real formulas like =SUM(B2:B10) or =AVERAGE(C2:C10) for totals when helpful.")
            }
            "Doc" -> {
                appendLine("Format as a structured document using # headings, ## subheadings, - bullets, numbered lists, and markdown tables (| col1 | col2 |) when helpful.")
            }
            "Note" -> {
                appendLine("Format as concise exam-ready study notes with # headings, ## subheadings, bullet points, definitions, and formulas.")
            }
            else -> {
                appendLine("Target format: $outputMode.")
            }
        }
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
        .readTimeout(120, TimeUnit.SECONDS)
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
                AiProvider.OPENAI -> callOpenAiSync(baseUrl, model, apiKey, promptText, imagesBase64)
                AiProvider.ANTHROPIC -> callAnthropicSync(baseUrl, model, apiKey, promptText, imagesBase64)
                AiProvider.GEMINI -> callGeminiSync(baseUrl, model, apiKey, promptText, imagesBase64)
            }
        }
    }

    suspend fun streamGenerate(
        provider: AiProvider,
        baseUrl: String,
        model: String,
        apiKey: String,
        payload: AiPayload,
        onCallCreated: (Call) -> Unit,
        onDelta: (String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(apiKey.isNotBlank()) { "API key missing" }
            val imagesBase64 = payload.imagePaths.mapNotNull { encodeImageForAi(it) }
            val promptText = payload.buildCombinedPrompt()
            when (provider) {
                AiProvider.OPENAI -> streamOpenAi(baseUrl, model, apiKey, promptText, imagesBase64, payload.history, onCallCreated, onDelta)
                AiProvider.ANTHROPIC -> streamAnthropic(baseUrl, model, apiKey, promptText, imagesBase64, payload.history, onCallCreated, onDelta)
                AiProvider.GEMINI -> streamGemini(baseUrl, model, apiKey, promptText, imagesBase64, payload.history, onCallCreated, onDelta)
            }
        }
    }

    private fun callOpenAiSync(
        baseUrl: String,
        model: String,
        apiKey: String,
        prompt: String,
        imagesBase64: List<String>
    ): String {
        val url = baseUrl.trimEnd('/') + "/chat/completions"
        val body = buildOpenAiBody(model, prompt, imagesBase64, emptyList(), stream = false)
        val req = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer ${apiKey.trim()}")
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        http.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}: ${extractError(raw)}")
            return parseOpenAiJson(raw)
        }
    }

    private fun streamOpenAi(
        baseUrl: String,
        model: String,
        apiKey: String,
        prompt: String,
        imagesBase64: List<String>,
        history: List<AiChatTurn>,
        onCallCreated: (Call) -> Unit,
        onDelta: (String) -> Unit
    ): String {
        val url = baseUrl.trimEnd('/') + "/chat/completions"
        val body = buildOpenAiBody(model, prompt, imagesBase64, history, stream = true)
        val req = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer ${apiKey.trim()}")
            .addHeader("Accept", "text/event-stream")
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        val call = http.newCall(req)
        onCallCreated(call)
        call.execute().use { resp ->
            val contentType = resp.header("Content-Type").orEmpty()
            val bodyObj = resp.body ?: throw IllegalStateException("Empty response")
            if (!resp.isSuccessful) {
                val raw = bodyObj.string()
                throw IllegalStateException("HTTP ${resp.code}: ${extractError(raw)}")
            }
            if (!contentType.contains("event-stream", ignoreCase = true)) {
                val text = parseOpenAiJson(bodyObj.string())
                if (text.isNotEmpty()) onDelta(text)
                return text
            }
            val acc = StringBuilder()
            bodyObj.charStream().buffered().useLines { lines ->
                lines.forEach { rawLine ->
                    if (!rawLine.startsWith("data:")) return@forEach
                    val data = rawLine.removePrefix("data:").trim()
                    if (data.isEmpty() || data == "[DONE]") return@forEach
                    val delta = runCatching {
                        val obj = JSONObject(data)
                        val choices = obj.optJSONArray("choices") ?: return@runCatching ""
                        if (choices.length() == 0) return@runCatching ""
                        val choice = choices.getJSONObject(0)
                        choice.optJSONObject("delta")?.optString("content").orEmpty()
                            .ifEmpty { choice.optJSONObject("message")?.optString("content").orEmpty() }
                    }.getOrDefault("")
                    if (delta.isNotEmpty()) {
                        acc.append(delta)
                        onDelta(acc.toString())
                    }
                }
            }
            return acc.toString().trim()
        }
    }

    private fun buildOpenAiBody(
        model: String,
        prompt: String,
        imagesBase64: List<String>,
        history: List<AiChatTurn>,
        stream: Boolean
    ): JSONObject {
        val messages = JSONArray()
        history.takeLast(8).forEach { turn ->
            messages.put(JSONObject().put("role", turn.role).put("content", turn.text))
        }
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
        messages.put(JSONObject().put("role", "user").put("content", content))
        return JSONObject()
            .put("model", model.trim())
            .put("messages", messages)
            .put("temperature", 0.3)
            .put("stream", stream)
    }

    private fun parseOpenAiJson(raw: String): String {
        return JSONObject(raw)
            .getJSONArray("choices")
            .getJSONObject(0)
            .getJSONObject("message")
            .getString("content")
            .trim()
    }

    private fun callAnthropicSync(
        baseUrl: String,
        model: String,
        apiKey: String,
        prompt: String,
        imagesBase64: List<String>
    ): String {
        val url = baseUrl.trimEnd('/') + "/messages"
        val body = buildAnthropicBody(model, prompt, imagesBase64, emptyList(), stream = false)
        val req = Request.Builder()
            .url(url)
            .addHeader("x-api-key", apiKey.trim())
            .addHeader("anthropic-version", "2023-06-01")
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        http.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}: ${extractError(raw)}")
            return parseAnthropicJson(raw)
        }
    }

    private fun streamAnthropic(
        baseUrl: String,
        model: String,
        apiKey: String,
        prompt: String,
        imagesBase64: List<String>,
        history: List<AiChatTurn>,
        onCallCreated: (Call) -> Unit,
        onDelta: (String) -> Unit
    ): String {
        val url = baseUrl.trimEnd('/') + "/messages"
        val body = buildAnthropicBody(model, prompt, imagesBase64, history, stream = true)
        val req = Request.Builder()
            .url(url)
            .addHeader("x-api-key", apiKey.trim())
            .addHeader("anthropic-version", "2023-06-01")
            .addHeader("Accept", "text/event-stream")
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        val call = http.newCall(req)
        onCallCreated(call)
        call.execute().use { resp ->
            val contentType = resp.header("Content-Type").orEmpty()
            val bodyObj = resp.body ?: throw IllegalStateException("Empty response")
            if (!resp.isSuccessful) {
                throw IllegalStateException("HTTP ${resp.code}: ${extractError(bodyObj.string())}")
            }
            if (!contentType.contains("event-stream", ignoreCase = true)) {
                val text = parseAnthropicJson(bodyObj.string())
                if (text.isNotEmpty()) onDelta(text)
                return text
            }
            val acc = StringBuilder()
            bodyObj.charStream().buffered().useLines { lines ->
                lines.forEach { rawLine ->
                    if (!rawLine.startsWith("data:")) return@forEach
                    val data = rawLine.removePrefix("data:").trim()
                    if (data.isEmpty()) return@forEach
                    val delta = runCatching {
                        val obj = JSONObject(data)
                        if (obj.optString("type") == "content_block_delta") {
                            obj.optJSONObject("delta")?.optString("text").orEmpty()
                        } else ""
                    }.getOrDefault("")
                    if (delta.isNotEmpty()) {
                        acc.append(delta)
                        onDelta(acc.toString())
                    }
                }
            }
            return acc.toString().trim()
        }
    }

    private fun buildAnthropicBody(
        model: String,
        prompt: String,
        imagesBase64: List<String>,
        history: List<AiChatTurn>,
        stream: Boolean
    ): JSONObject {
        val messages = JSONArray()
        history.takeLast(8).forEach { turn ->
            val role = if (turn.role == "assistant") "assistant" else "user"
            messages.put(JSONObject().put("role", role).put("content", turn.text))
        }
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
        messages.put(JSONObject().put("role", "user").put("content", content))
        return JSONObject()
            .put("model", model.trim())
            .put("max_tokens", 3072)
            .put("stream", stream)
            .put("messages", messages)
    }

    private fun parseAnthropicJson(raw: String): String {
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

    private fun callGeminiSync(
        baseUrl: String,
        model: String,
        apiKey: String,
        prompt: String,
        imagesBase64: List<String>
    ): String {
        val cleanModel = model.trim().removePrefix("models/")
        val url = "${baseUrl.trimEnd('/')}/models/$cleanModel:generateContent?key=${apiKey.trim()}"
        val body = buildGeminiBody(prompt, imagesBase64, emptyList())
        val req = Request.Builder()
            .url(url)
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        http.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}: ${extractError(raw)}")
            return parseGeminiJson(raw)
        }
    }

    private fun streamGemini(
        baseUrl: String,
        model: String,
        apiKey: String,
        prompt: String,
        imagesBase64: List<String>,
        history: List<AiChatTurn>,
        onCallCreated: (Call) -> Unit,
        onDelta: (String) -> Unit
    ): String {
        val cleanModel = model.trim().removePrefix("models/")
        val url = "${baseUrl.trimEnd('/')}/models/$cleanModel:streamGenerateContent?alt=sse&key=${apiKey.trim()}"
        val body = buildGeminiBody(prompt, imagesBase64, history)
        val req = Request.Builder()
            .url(url)
            .addHeader("Accept", "text/event-stream")
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        val call = http.newCall(req)
        onCallCreated(call)
        call.execute().use { resp ->
            val contentType = resp.header("Content-Type").orEmpty()
            val bodyObj = resp.body ?: throw IllegalStateException("Empty response")
            if (!resp.isSuccessful) {
                throw IllegalStateException("HTTP ${resp.code}: ${extractError(bodyObj.string())}")
            }
            if (!contentType.contains("event-stream", ignoreCase = true)) {
                val text = parseGeminiJson(bodyObj.string())
                if (text.isNotEmpty()) onDelta(text)
                return text
            }
            val acc = StringBuilder()
            bodyObj.charStream().buffered().useLines { lines ->
                lines.forEach { rawLine ->
                    if (!rawLine.startsWith("data:")) return@forEach
                    val data = rawLine.removePrefix("data:").trim()
                    if (data.isEmpty() || data == "[DONE]") return@forEach
                    val chunk = runCatching { parseGeminiJson(data) }.getOrDefault("")
                    if (chunk.isNotEmpty()) {
                        acc.append(chunk)
                        onDelta(acc.toString())
                    }
                }
            }
            return acc.toString().trim()
        }
    }

    private fun buildGeminiBody(
        prompt: String,
        imagesBase64: List<String>,
        history: List<AiChatTurn>
    ): JSONObject {
        val contents = JSONArray()
        history.takeLast(8).forEach { turn ->
            val role = if (turn.role == "assistant") "model" else "user"
            contents.put(
                JSONObject()
                    .put("role", role)
                    .put("parts", JSONArray().put(JSONObject().put("text", turn.text)))
            )
        }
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
        contents.put(JSONObject().put("role", "user").put("parts", parts))
        return JSONObject().put("contents", contents)
    }

    private fun parseGeminiJson(raw: String): String {
        val candidates = JSONObject(raw).optJSONArray("candidates") ?: return ""
        if (candidates.length() == 0) return ""
        val partsOut = candidates.getJSONObject(0)
            .optJSONObject("content")
            ?.optJSONArray("parts") ?: return ""
        return buildString {
            for (i in 0 until partsOut.length()) {
                val t = partsOut.getJSONObject(i).optString("text")
                if (t.isNotEmpty()) append(t)
            }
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
                ?: raw.take(140)
        }.getOrElse { raw.take(140) }
    }
}
