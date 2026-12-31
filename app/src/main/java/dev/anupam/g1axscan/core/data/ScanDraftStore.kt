package dev.anupam.g1axscan.core.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class ScanDraft(
    val mode: String = "SINGLE",
    val pendingRawPath: String? = null,
    val idFrontPath: String? = null,
    val batchPages: List<ScanPageEntity> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val isEmpty: Boolean
        get() = pendingRawPath == null && idFrontPath == null && batchPages.isEmpty()

    val count: Int
        get() = batchPages.size + (if (pendingRawPath != null) 1 else 0) + (if (idFrontPath != null) 1 else 0)
}

class ScanDraftStore(context: Context) {
    private val file = File(context.filesDir, "scan_draft.json")

    fun load(): ScanDraft? {
        if (!file.exists()) return null
        return runCatching {
            val obj = JSONObject(file.readText(Charsets.UTF_8))
            val pending = obj.optString("pendingRawPath").takeIf { it.isNotBlank() && File(it).exists() }
            val idFront = obj.optString("idFrontPath").takeIf { it.isNotBlank() && File(it).exists() }
            val arr = obj.optJSONArray("batchPages")
            val pages = if (arr != null) {
                buildList {
                    for (i in 0 until arr.length()) {
                        val p = arr.getJSONObject(i)
                        val orig = p.optString("originalPath")
                        val proc = p.optString("processedPath")
                        if (orig.isNotBlank() && File(orig).exists() && proc.isNotBlank() && File(proc).exists()) {
                            add(
                                ScanPageEntity(
                                    id = p.optString("id"),
                                    itemId = "",
                                    orderIndex = i,
                                    originalPath = orig,
                                    processedPath = proc,
                                    filterName = p.optString("filterName", "ORIGINAL"),
                                    filterStrength = p.optInt("filterStrength", 75),
                                    rotationDeg = p.optInt("rotationDeg", 0),
                                    ocrText = p.optString("ocrText", "")
                                )
                            )
                        }
                    }
                }
            } else emptyList()
            val draft = ScanDraft(
                mode = obj.optString("mode", "SINGLE"),
                pendingRawPath = pending,
                idFrontPath = idFront,
                batchPages = pages,
                updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
            )
            if (draft.isEmpty) null else draft
        }.getOrNull()
    }

    fun save(draft: ScanDraft) {
        if (draft.isEmpty) {
            clear()
            return
        }
        runCatching {
            val arr = JSONArray()
            draft.batchPages.forEach { p ->
                arr.put(
                    JSONObject()
                        .put("id", p.id)
                        .put("originalPath", p.originalPath)
                        .put("processedPath", p.processedPath)
                        .put("filterName", p.filterName)
                        .put("filterStrength", p.filterStrength)
                        .put("rotationDeg", p.rotationDeg)
                        .put("ocrText", p.ocrText)
                )
            }
            val obj = JSONObject()
                .put("mode", draft.mode)
                .put("pendingRawPath", draft.pendingRawPath.orEmpty())
                .put("idFrontPath", draft.idFrontPath.orEmpty())
                .put("batchPages", arr)
                .put("updatedAt", System.currentTimeMillis())
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(obj.toString(), Charsets.UTF_8)
            if (file.exists()) file.delete()
            tmp.renameTo(file)
        }
    }

    fun clear() {
        runCatching { if (file.exists()) file.delete() }
    }
}
