package dev.anupam.g1axscan.core.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [FolderEntity::class, WorkspaceItemEntity::class, ScanPageEntity::class],
    version = 1,
    exportSchema = false
)
abstract class G1Database : RoomDatabase() {
    abstract fun folderDao(): FolderDao
    abstract fun workspaceDao(): WorkspaceDao

    companion object {
        @Volatile
        private var instance: G1Database? = null

        fun get(context: Context): G1Database {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    G1Database::class.java,
                    "g1axscan.db"
                ).build().also { instance = it }
            }
        }
    }
}
