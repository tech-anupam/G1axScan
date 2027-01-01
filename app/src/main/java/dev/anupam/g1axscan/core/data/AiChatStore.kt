package dev.anupam.g1axscan.core.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

enum class AiOutputTarget(val label: String) {
    CHAT("Chat"),
    NOTE("Note"),
    DOC("Doc"),
    SHEET("Excel")
}

data class AiMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: String,
    val text: String,
    val target: AiOutputTarget = AiOutputTarget.CHAT,
    val imagePaths: List<String> = emptyList(),
    val status: String = "done",
    val createdAt: Long = System.currentTimeMillis()
)

data class AiQueuedPrompt(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val target: AiOutputTarget = AiOutputTarget.NOTE,
    val imagePaths: List<String> = emptyList(),
    val syllabus: String = "",
    val pyq: String = "",
    val webSearch: Boolean = false,
    val deepResearch: Boolean = false
)

data class AiThread(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "New session",
    val updatedAt: Long = System.currentTimeMillis(),
    val messages: List<AiMessage> = emptyList(),
    val queue: List<AiQueuedPrompt> = emptyList()
)

class AiChatStore(context: Context) {
    private val file = File(context.filesDir, "ai_threads.json")

    fun loadAll(): List<AiThread> {
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    add(decodeThread(arr.getJSONObject(i)))
                }
            }.sortedByDescending { it.updatedAt }
        }.getOrDefault(emptyList())
    }

    fun saveAll(threads: List<AiThread>) {
        runCatching {
            val arr = JSONArray()
            threads.forEach { arr.put(encodeThread(it)) }
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(arr.toString(), Charsets.UTF_8)
            if (file.exists()) file.delete()
            tmp.renameTo(file)
        }
    }

    fun upsertThread(thread: AiThread): List<AiThread> {
        val current = loadAll().toMutableList()
        val idx = current.indexOfFirst { it.id == thread.id }
        if (idx >= 0) current[idx] = thread else current.add(0, thread)
        val sorted = current.sortedByDescending { it.updatedAt }
        saveAll(sorted)
        return sorted
    }

    fun deleteThread(threadId: String): List<AiThread> {
        val updated = loadAll().filterNot { it.id == threadId }
        saveAll(updated)
        return updated
    }

    private fun encodeThread(t: AiThread): JSONObject {
        val mArr = JSONArray()
        t.messages.forEach { m ->
            val imgs = JSONArray().apply { m.imagePaths.forEach { put(it) } }
            mArr.put(
                JSONObject()
                    .put("id", m.id)
                    .put("role", m.role)
                    .put("text", m.text)
                    .put("target", m.target.name)
                    .put("images", imgs)
                    .put("status", m.status)
                    .put("createdAt", m.createdAt)
            )
        }
        val qArr = JSONArray()
        t.queue.forEach { q ->
            val imgs = JSONArray().apply { q.imagePaths.forEach { put(it) } }
            qArr.put(
                JSONObject()
                    .put("id", q.id)
                    .put("text", q.text)
                    .put("target", q.target.name)
                    .put("images", imgs)
                    .put("syllabus", q.syllabus)
                    .put("pyq", q.pyq)
                    .put("webSearch", q.webSearch)
                    .put("deepResearch", q.deepResearch)
            )
        }
        return JSONObject()
            .put("id", t.id)
            .put("title", t.title)
            .put("updatedAt", t.updatedAt)
            .put("messages", mArr)
            .put("queue", qArr)
    }

    private fun decodeThread(o: JSONObject): AiThread {
        val mArr = o.optJSONArray("messages")
        val msgs = if (mArr != null) {
            buildList {
                for (i in 0 until mArr.length()) {
                    val m = mArr.getJSONObject(i)
                    val imgs = decodeStringList(m.optJSONArray("images"))
                    add(
                        AiMessage(
                            id = m.optString("id", UUID.randomUUID().toString()),
                            role = m.optString("role", "user"),
                            text = m.optString("text", ""),
                            target = parseTarget(m.optString("target")),
                            imagePaths = imgs,
                            status = m.optString("status", "done"),
                            createdAt = m.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }
        } else emptyList()

        val qArr = o.optJSONArray("queue")
        val queue = if (qArr != null) {
            buildList {
                for (i in 0 until qArr.length()) {
                    val q = qArr.getJSONObject(i)
                    add(
                        AiQueuedPrompt(
                            id = q.optString("id", UUID.randomUUID().toString()),
                            text = q.optString("text", ""),
                            target = parseTarget(q.optString("target")),
                            imagePaths = decodeStringList(q.optJSONArray("images")),
                            syllabus = q.optString("syllabus", ""),
                            pyq = q.optString("pyq", ""),
                            webSearch = q.optBoolean("webSearch", false),
                            deepResearch = q.optBoolean("deepResearch", false)
                        )
                    )
                }
            }
        } else emptyList()

        return AiThread(
            id = o.optString("id", UUID.randomUUID().toString()),
            title = o.optString("title", "New session"),
            updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
            messages = msgs,
            queue = queue
        )
    }

    private fun decodeStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val s = arr.optString(i)
                if (s.isNotBlank()) add(s)
            }
        }
    }

    private fun parseTarget(raw: String): AiOutputTarget {
        return runCatching { AiOutputTarget.valueOf(raw) }.getOrDefault(AiOutputTarget.CHAT)
    }
}
