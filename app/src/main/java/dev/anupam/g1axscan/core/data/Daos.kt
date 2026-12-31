package dev.anupam.g1axscan.core.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY pinned DESC, sortOrder ASC, name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): FolderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(folder: FolderEntity)

    @Update
    suspend fun update(folder: FolderEntity)

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE folders SET parentId = :newParentId, updatedAt = :now WHERE parentId = :oldParentId")
    suspend fun reparentChildren(oldParentId: String, newParentId: String?, now: Long = System.currentTimeMillis())
}

@Dao
interface WorkspaceDao {
    @Query("SELECT * FROM items ORDER BY pinned DESC, updatedAt DESC")
    fun observeAllItems(): Flow<List<WorkspaceItemEntity>>

    @Query("SELECT * FROM items WHERE id = :id LIMIT 1")
    suspend fun getItem(id: String): WorkspaceItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItem(item: WorkspaceItemEntity)

    @Query("DELETE FROM items WHERE id = :id")
    suspend fun deleteItem(id: String)

    @Query("UPDATE items SET folderId = :newFolderId, updatedAt = :now WHERE folderId = :oldFolderId")
    suspend fun reparentItems(oldFolderId: String, newFolderId: String?, now: Long = System.currentTimeMillis())

    @Query("SELECT * FROM scan_pages WHERE itemId = :itemId ORDER BY orderIndex ASC")
    fun observePages(itemId: String): Flow<List<ScanPageEntity>>

    @Query("SELECT * FROM scan_pages WHERE itemId = :itemId ORDER BY orderIndex ASC")
    suspend fun getPages(itemId: String): List<ScanPageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPage(page: ScanPageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPages(pages: List<ScanPageEntity>)

    @Query("DELETE FROM scan_pages WHERE id = :pageId")
    suspend fun deletePage(pageId: String)

    @Query("DELETE FROM scan_pages WHERE itemId = :itemId")
    suspend fun deletePagesForItem(itemId: String)
}
