package dev.anupam.g1axscan.core.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class ItemType(val label: String) {
    SCAN("Scan"),
    NOTE("Note"),
    DOC("Doc"),
    SHEET("Sheet"),
    PDF("PDF")
}

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val id: String,
    val parentId: String? = null,
    val name: String,
    val pinned: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "items")
data class WorkspaceItemEntity(
    @PrimaryKey val id: String,
    val folderId: String? = null,
    val type: String,
    val title: String,
    val contentJson: String = "",
    val filePath: String = "",
    val pageCount: Int = 0,
    val sizeBytes: Long = 0L,
    val tagsCsv: String = "",
    val pinned: Boolean = false,
    val ocrText: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val itemType: ItemType
        get() = runCatching { ItemType.valueOf(type) }.getOrDefault(ItemType.NOTE)

    val tags: List<String>
        get() = tagsCsv.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
}

@Entity(tableName = "scan_pages")
data class ScanPageEntity(
    @PrimaryKey val id: String,
    val itemId: String,
    val orderIndex: Int,
    val originalPath: String,
    val processedPath: String,
    val filterName: String = "ENHANCE",
    val filterStrength: Int = 70,
    val rotationDeg: Int = 0,
    val ocrText: String = ""
)
