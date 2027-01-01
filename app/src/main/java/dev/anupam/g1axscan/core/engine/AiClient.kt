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
    val history: List<AiChatTurn> = emptyList(),
    val webSearch: Boolean = false,
    val deepResearch: Boolean = false
) {
    fun buildCombinedPrompt(): String = buildString {
        appendLine("You are G1axScan AI Helper. Produce accurate, clean, practical, direct output.")
        appendLine()
        appendLine(G1AXSCAN_APP_CONTEXT)
        appendLine()
        appendLine("Strict style rules:")
        appendLine("- Never use em dashes (—) or en dashes (–). Use commas, periods, colons, or plain hyphens (-) instead.")
        appendLine("- Do not use emojis unless the user explicitly asks for emojis.")
        appendLine("- Use clean Markdown: # headings, ## subheadings, **bold** key terms, - bullets, numbered lists, inline `code`, and | col | tables.")
        appendLine("- When creating one or more files (notes, CSV, JSON, HTML, scripts, reports), keep your chat explanation brief and output each file in its own fenced block formatted strictly as:")
        appendLine("  ```lang file=exact_filename.ext")
        appendLine("  <file contents>")
        appendLine("  ```")
        appendLine("- Never invent G1axScan features that are not listed in the app context above.")
        when (outputMode) {
            "Excel" -> {
                appendLine("Output STRICTLY clean CSV data inside a ```csv file=sheet.csv block so it previews and exports directly into Excel.")
                appendLine("Use a clear header row. Use real formulas like =SUM(B2:B10) or =AVERAGE(C2:C10) for totals when helpful.")
            }
            "Doc" -> {
                appendLine("Format as a structured document using # headings, ## subheadings, - bullets, numbered lists, and markdown tables (| col1 | col2 |) when helpful.")
            }
            "Note" -> {
                appendLine("Format as concise exam-ready study notes with # headings, ## subheadings, bullet points, definitions, and formulas.")
            }
            else -> {
                appendLine("Mode: $outputMode. Answer clearly and directly; include structured file blocks whenever the user asks to create files.")
            }
        }
        if (webSearch) {
            appendLine("\nWEB SEARCH GROUNDING:")
            appendLine("- Verify current facts carefully. Include a short '## Sources' section listing verified source titles/URLs if available.")
            appendLine("- Never fabricate URLs or fake citations.")
        }
        if (deepResearch) {
            appendLine("\nDEEP RESEARCH MODE:")
            appendLine("- Structure the response with: # Summary, ## Key Findings, ## Detailed Breakdown, ## Comparison Table (if applicable), ## Actionable Recommendations, and ## Caveats & Verification.")
            appendLine("- Be thorough, factual, balanced, and cite evidence or clearly mark assumptions.")
        }
        if (syllabus.isNotBlank()) {
            appendLine("\nSYLLABUS CONTEXT:\n${syllabus.trim()}")
        }
        if (pyq.isNotBlank()) {
            appendLine("\nPREVIOUS YEAR QUESTIONS:\n${pyq.trim()}")
        }
        appendLine("\nUSER REQUEST:\n${prompt.trim()}")
    }

    companion object {
        const val G1AXSCAN_APP_CONTEXT = """APP CONTEXT (G1axScan v1.1.1):
- Name: G1axScan, a free, open-source, offline-first Android document scanner and workspace app by Anupam.
- Links: GitHub https://github.com/tech-anupam/G1axScan | Portfolio https://anupambuilds.store
- Privacy: No ads, no watermarks, no cloud lock-in, no account required. All scans, PDFs, notes, docs, sheets, and signatures stay locally on device.
- Permissions: Camera, Internet, and Network State only (internet is only used for optional BYOK AI, Google Fonts browsing, and GitHub release update checks).
- Home screen: Tools quick actions (Document, ID Card, QR Code, Photo, PDF Tools, From Gallery) plus More Tools, Signature, Reduce Size, and recent Scans.
- Scan camera modes (swipe left/right on preview or mode bar): Single, Batch, ID Card, QR (animated result card for UPI, website URLs, Wi-Fi, email, phone, contact cards, text), and Book. Every mode also has a direct Gallery media picker button.
- Scan filters (drawer stays hidden until user taps Filter): Original, Magic (balanced illumination and crisp text), Photo (white balance, glare control, local contrast for color photos/IDs/receipts), No Shadow, Book (gutter shadow and bleed-through cleanup), B&W (Wolf-Jolion adaptive threshold), Black Ink, Blue Ink, Red Ink, Lighten, Gray, Invert.
- Inline OCR: On-device Google ML Kit English and Hindi text detection. Tapping OCR directly highlights words on the page (no popup modal) so users can tap words, Copy, Save, or send to Doc.
- Signature Studio: Draw, type, or scan signatures, export transparent PNG, JPEG, PDF, or Word (.docx), and browse Google Fonts with lazy pagination and local caching.
- PDF Tools menu: Reduce Size (strictly shrinks file size, never inflates), Compress PDF (never increases size), Photos to PDF, Merge PDF, Split PDF, and Reorder PDF pages with drag-to-reorder handles.
- Scans and Files workspace: Folders, Notes, Docs (Word .docx and PDF export), Sheets (formulas like =SUM, =AVG, =MIN, =MAX, =COUNT, =IF, =ABS, Excel .xlsx export), search, pin, rename, move, tags, share, and delete confirmation.
- AI Helper (optional BYOK): Uses the user's own OpenAI-compatible, Anthropic, or Gemini API key stored locally. Supports streaming chat, image analysis, prompt queueing, Search and Research toggles, rich Markdown, live sheet previews, and downloadable file cards.
- Updates: Checks GitHub Releases (tech-anupam/G1axScan) inside Settings when online or when the user taps Check for updates."""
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
                AiProvider.GEMINI -> callGeminiSync(baseUrl, model, apiKey, promptText, imagesBase64, payload.webSearch || payload.deepResearch)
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
                AiProvider.GEMINI -> streamGemini(baseUrl, model, apiKey, promptText, imagesBase64, payload.history, payload.webSearch || payload.deepResearch, onCallCreated, onDelta)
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
        imagesBase64: List<String>,
        enableGoogleSearch: Boolean
    ): String {
        val cleanModel = model.trim().removePrefix("models/")
        val url = "${baseUrl.trimEnd('/')}/models/$cleanModel:generateContent?key=${apiKey.trim()}"
        val body = buildGeminiBody(prompt, imagesBase64, emptyList(), enableGoogleSearch)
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
        enableGoogleSearch: Boolean,
        onCallCreated: (Call) -> Unit,
        onDelta: (String) -> Unit
    ): String {
        val cleanModel = model.trim().removePrefix("models/")
        val url = "${baseUrl.trimEnd('/')}/models/$cleanModel:streamGenerateContent?alt=sse&key=${apiKey.trim()}"
        val body = buildGeminiBody(prompt, imagesBase64, history, enableGoogleSearch)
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
            val sources = linkedSetOf<String>()
            bodyObj.charStream().buffered().useLines { lines ->
                lines.forEach { rawLine ->
                    if (!rawLine.startsWith("data:")) return@forEach
                    val data = rawLine.removePrefix("data:").trim()
                    if (data.isEmpty() || data == "[DONE]") return@forEach
                    val chunk = runCatching {
                        extractGeminiSources(data, sources)
                        parseGeminiJson(data)
                    }.getOrDefault("")
                    if (chunk.isNotEmpty()) {
                        acc.append(chunk)
                        onDelta(acc.toString())
                    }
                }
            }
            val finalText = acc.toString().trim()
            if (sources.isNotEmpty() && !finalText.contains("http", ignoreCase = true)) {
                val appended = buildString {
                    append(finalText)
                    append("\n\n## Sources\n")
                    sources.take(8).forEach { appendLine("- $it") }
                }.trim()
                onDelta(appended)
                return appended
            }
            return finalText
        }
    }

    private fun buildGeminiBody(
        prompt: String,
        imagesBase64: List<String>,
        history: List<AiChatTurn>,
        enableGoogleSearch: Boolean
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
        val obj = JSONObject().put("contents", contents)
        if (enableGoogleSearch) {
            obj.put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
        }
        return obj
    }

    private fun extractGeminiSources(raw: String, out: MutableSet<String>) {
        val candidates = JSONObject(raw).optJSONArray("candidates") ?: return
        if (candidates.length() == 0) return
        val chunks = candidates.getJSONObject(0)
            .optJSONObject("groundingMetadata")
            ?.optJSONArray("groundingChunks") ?: return
        for (i in 0 until chunks.length()) {
            val web = chunks.optJSONObject(i)?.optJSONObject("web") ?: continue
            val uri = web.optString("uri").trim()
            val title = web.optString("title").trim()
            if (uri.isNotEmpty()) {
                out.add(if (title.isNotEmpty()) "$title: $uri" else uri)
            }
        }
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
