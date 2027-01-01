package dev.anupam.g1axscan.core.data

import kotlinx.coroutines.flow.Flow
import java.io.File
import java.util.UUID

class G1Repository(
    private val db: G1Database,
    private val fileStore: FileStore
) {
    private val folderDao = db.folderDao()
    private val workspaceDao = db.workspaceDao()

    val folders: Flow<List<FolderEntity>> = folderDao.observeAll()
    val items: Flow<List<WorkspaceItemEntity>> = workspaceDao.observeAllItems()

    fun observePages(itemId: String): Flow<List<ScanPageEntity>> = workspaceDao.observePages(itemId)

    suspend fun getPages(itemId: String): List<ScanPageEntity> = workspaceDao.getPages(itemId)

    suspend fun getItem(id: String): WorkspaceItemEntity? = workspaceDao.getItem(id)

    suspend fun createFolder(name: String, parentId: String?): FolderEntity {
        val clean = name.trim().ifEmpty { "Untitled folder" }
        val now = System.currentTimeMillis()
        val folder = FolderEntity(
            id = UUID.randomUUID().toString(),
            parentId = parentId,
            name = clean,
            createdAt = now,
            updatedAt = now
        )
        folderDao.upsert(folder)
        return folder
    }

    suspend fun renameFolder(folder: FolderEntity, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        folderDao.update(folder.copy(name = clean, updatedAt = System.currentTimeMillis()))
    }

    suspend fun toggleFolderPin(folder: FolderEntity) {
        folderDao.update(folder.copy(pinned = !folder.pinned, updatedAt = System.currentTimeMillis()))
    }

    suspend fun moveFolder(folder: FolderEntity, newParentId: String?) {
        if (folder.id == newParentId) return
        folderDao.update(folder.copy(parentId = newParentId, updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteFolder(folder: FolderEntity) {
        folderDao.reparentChildren(folder.id, folder.parentId)
        workspaceDao.reparentItems(folder.id, folder.parentId)
        folderDao.deleteById(folder.id)
    }

    suspend fun createScanItem(
        title: String,
        folderId: String?,
        pages: List<ScanPageEntity>
    ): WorkspaceItemEntity {
        val itemId = UUID.randomUUID().toString()
        val normalized = pages.mapIndexed { idx, p -> p.copy(itemId = itemId, orderIndex = idx) }
        val size = normalized.sumOf { p ->
            File(p.processedPath).takeIf { it.exists() }?.length()
                ?: File(p.originalPath).takeIf { it.exists() }?.length()
                ?: 0L
        }
        val combinedOcr = normalized.map { it.ocrText.trim() }.filter { it.isNotEmpty() }.joinToString("\n\n")
        val now = System.currentTimeMillis()
        val item = WorkspaceItemEntity(
            id = itemId,
            folderId = folderId,
            type = ItemType.SCAN.name,
            title = title.trim().ifEmpty { defaultScanTitle() },
            filePath = normalized.firstOrNull()?.processedPath.orEmpty(),
            pageCount = normalized.size,
            sizeBytes = size,
            ocrText = combinedOcr,
            createdAt = now,
            updatedAt = now
        )
        workspaceDao.upsertItem(item)
        workspaceDao.upsertPages(normalized)
        return item
    }

    suspend fun updateScanPages(itemId: String, pages: List<ScanPageEntity>) {
        val existing = workspaceDao.getItem(itemId) ?: return
        val normalized = pages.mapIndexed { idx, p -> p.copy(itemId = itemId, orderIndex = idx) }
        workspaceDao.deletePagesForItem(itemId)
        workspaceDao.upsertPages(normalized)
        val size = normalized.sumOf { p ->
            File(p.processedPath).takeIf { it.exists() }?.length()
                ?: File(p.originalPath).takeIf { it.exists() }?.length()
                ?: 0L
        }
        val combinedOcr = normalized.map { it.ocrText.trim() }.filter { it.isNotEmpty() }.joinToString("\n\n")
        workspaceDao.upsertItem(
            existing.copy(
                filePath = normalized.firstOrNull()?.processedPath.orEmpty(),
                pageCount = normalized.size,
                sizeBytes = size,
                ocrText = combinedOcr,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun saveItem(item: WorkspaceItemEntity) {
        workspaceDao.upsertItem(item.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun createNote(title: String, body: String, folderId: String?, tagsCsv: String = ""): WorkspaceItemEntity {
        val now = System.currentTimeMillis()
        val item = WorkspaceItemEntity(
            id = UUID.randomUUID().toString(),
            folderId = folderId,
            type = ItemType.NOTE.name,
            title = title.trim().ifEmpty { "Untitled note" },
            contentJson = body,
            ocrText = body,
            sizeBytes = body.toByteArray(Charsets.UTF_8).size.toLong(),
            tagsCsv = tagsCsv,
            createdAt = now,
            updatedAt = now
        )
        workspaceDao.upsertItem(item)
        return item
    }

    suspend fun createDoc(title: String, contentJson: String, folderId: String?): WorkspaceItemEntity {
        val now = System.currentTimeMillis()
        val item = WorkspaceItemEntity(
            id = UUID.randomUUID().toString(),
            folderId = folderId,
            type = ItemType.DOC.name,
            title = title.trim().ifEmpty { "Untitled doc" },
            contentJson = contentJson,
            sizeBytes = contentJson.toByteArray(Charsets.UTF_8).size.toLong(),
            createdAt = now,
            updatedAt = now
        )
        workspaceDao.upsertItem(item)
        return item
    }

    suspend fun createSheet(title: String, contentJson: String, folderId: String?): WorkspaceItemEntity {
        val now = System.currentTimeMillis()
        val item = WorkspaceItemEntity(
            id = UUID.randomUUID().toString(),
            folderId = folderId,
            type = ItemType.SHEET.name,
            title = title.trim().ifEmpty { "Untitled sheet" },
            contentJson = contentJson,
            sizeBytes = contentJson.toByteArray(Charsets.UTF_8).size.toLong(),
            createdAt = now,
            updatedAt = now
        )
        workspaceDao.upsertItem(item)
        return item
    }

    suspend fun registerPdf(title: String, file: File, pageCount: Int, folderId: String? = null): WorkspaceItemEntity {
        val now = System.currentTimeMillis()
        val item = WorkspaceItemEntity(
            id = UUID.randomUUID().toString(),
            folderId = folderId,
            type = ItemType.PDF.name,
            title = title.trim().ifEmpty { file.nameWithoutExtension },
            filePath = file.absolutePath,
            pageCount = pageCount,
            sizeBytes = file.length(),
            createdAt = now,
            updatedAt = now
        )
        workspaceDao.upsertItem(item)
        return item
    }

    suspend fun deleteItem(item: WorkspaceItemEntity) {
        if (item.itemType == ItemType.SCAN) {
            val pages = workspaceDao.getPages(item.id)
            pages.forEach { page ->
                File(page.originalPath).takeIf { it.exists() }?.delete()
                if (page.processedPath != page.originalPath) {
                    File(page.processedPath).takeIf { it.exists() }?.delete()
                }
            }
            workspaceDao.deletePagesForItem(item.id)
        } else if (item.itemType == ItemType.PDF && item.filePath.isNotBlank()) {
            val f = File(item.filePath)
            val owned = f.absolutePath.startsWith(fileStore.importsDir.absolutePath) ||
                f.absolutePath.startsWith(fileStore.exportsDir.absolutePath) ||
                f.absolutePath.startsWith(fileStore.scansDir.absolutePath)
            if (owned && f.exists()) {
                runCatching { f.delete() }
            }
        }
        workspaceDao.deleteItem(item.id)
    }

    fun storageBreakdown(): StorageBreakdown = fileStore.computeBreakdown()

    private fun defaultScanTitle(): String {
        val fmt = java.text.SimpleDateFormat("dd MMM HH.mm", java.util.Locale.ENGLISH)
        return "Scan ${fmt.format(java.util.Date())}"
    }
}
