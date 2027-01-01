package dev.anupam.g1axscan.core.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import java.io.File
import java.io.InputStream
import java.util.Locale
import java.util.UUID

data class StorageBreakdown(
    val scansBytes: Long,
    val pdfsBytes: Long,
    val exportsBytes: Long,
    val cacheBytes: Long
) {
    val totalAppBytes: Long
        get() = scansBytes + pdfsBytes + exportsBytes + cacheBytes
}

class FileStore(private val context: Context) {
    val scansDir: File = File(context.filesDir, "scans").apply { mkdirs() }
    val exportsDir: File = File(context.filesDir, "exports").apply { mkdirs() }
    val importsDir: File = File(context.filesDir, "imports").apply { mkdirs() }

    fun newScanFile(prefix: String = "scan", ext: String = "jpg"): File {
        return File(scansDir, "${prefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.$ext")
    }

    fun newExportFile(name: String, ext: String): File {
        val safe = name.replace(Regex("[^A-Za-z0-9._ -]"), "_").trim().ifEmpty { "G1axScan" }
        return File(exportsDir, "${safe}_${System.currentTimeMillis()}.$ext")
    }

    fun getDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }

    fun copyUriToImport(uri: Uri, fallbackExt: String = "bin"): File? {
        return runCatching {
            val mime = context.contentResolver.getType(uri).orEmpty()
            val ext = when {
                mime.contains("pdf") -> "pdf"
                mime.contains("png") -> "png"
                mime.contains("webp") -> "webp"
                mime.contains("jpeg") || mime.contains("jpg") -> "jpg"
                else -> fallbackExt
            }
            val dest = File(importsDir, "imp_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                copyStream(input, dest)
            } ?: return null
            dest
        }.getOrNull()
    }

    private fun copyStream(input: InputStream, dest: File) {
        dest.outputStream().use { out -> input.copyTo(out) }
    }

    fun computeBreakdown(): StorageBreakdown {
        val scans = dirSize(scansDir)
        val exports = dirSize(exportsDir)
        val imports = dirSize(importsDir)
        val cache = dirSize(context.cacheDir)
        return StorageBreakdown(
            scansBytes = scans,
            pdfsBytes = imports,
            exportsBytes = exports,
            cacheBytes = cache
        )
    }

    fun clearCache() {
        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
    }

    fun shareFile(file: File, mimeType: String) {
        if (!file.exists()) return
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share ${file.name}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    fun saveToDownloads(source: File, displayName: String, mimeType: String): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/G1axScan")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
                resolver.openOutputStream(uri)?.use { out ->
                    source.inputStream().use { it.copyTo(out) }
                } ?: return false
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                true
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "G1axScan")
                dir.mkdirs()
                source.copyTo(File(dir, displayName), overwrite = true)
                true
            }
        }.getOrDefault(false)
    }

    fun saveImageToGallery(source: File, displayName: String): Boolean {
        return runCatching {
            val mimeType = when (source.extension.lowercase(Locale.ENGLISH)) {
                "png" -> "image/png"
                "webp" -> "image/webp"
                else -> "image/jpeg"
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                    put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/G1axScan")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
                resolver.openOutputStream(uri)?.use { out ->
                    source.inputStream().use { it.copyTo(out) }
                } ?: return false
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                true
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "G1axScan")
                dir.mkdirs()
                source.copyTo(File(dir, displayName), overwrite = true)
                true
            }
        }.getOrDefault(false)
    }

    private fun dirSize(dir: File): Long {
        if (!dir.exists()) return 0L
        var total = 0L
        dir.walkTopDown().forEach { f ->
            if (f.isFile) total += f.length()
        }
        return total
    }

    companion object {
        fun formatBytes(bytes: Long): String {
            if (bytes < 1024L) return "$bytes B"
            val kb = bytes / 1024.0
            if (kb < 1024.0) return String.format(Locale.ENGLISH, "%.1f KB", kb)
            val mb = kb / 1024.0
            if (mb < 1024.0) return String.format(Locale.ENGLISH, "%.2f MB", mb)
            return String.format(Locale.ENGLISH, "%.2f GB", mb / 1024.0)
        }
    }
}
