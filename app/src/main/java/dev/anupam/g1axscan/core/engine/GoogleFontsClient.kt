package dev.anupam.g1axscan.core.engine

import android.content.Context
import android.graphics.Typeface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class GoogleFontItem(
    val family: String,
    val category: String,
    val popularity: Int
)

enum class GoogleFontCategory(val label: String, val apiValue: String?) {
    HANDWRITING("Handwriting", "Handwriting"),
    ALL("All", null),
    SERIF("Serif", "Serif"),
    DISPLAY("Display", "Display"),
    SANS("Sans", "Sans Serif"),
    MONO("Mono", "Monospace")
}

object GoogleFontsClient {
    private const val METADATA_URL = "https://fonts.google.com/metadata/fonts"
    private const val LEGACY_TTF_UA =
        "Mozilla/5.0 (Linux; U; Android 2.2; en-us; Nexus One Build/FRF91) AppleWebKit/533.1 (KHTML, like Gecko) Version/4.0 Mobile Safari/533.1"
    private const val CATALOG_TTL_MS = 7L * 24L * 60L * 60L * 1000L

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val downloadGate = Semaphore(3)
    private val urlRegex = Regex("""url\((https://fonts\.gstatic\.com/[^)]+?\.(?:ttf|otf))\)""", RegexOption.IGNORE_CASE)
    private val anyUrlRegex = Regex("""url\((https://[^)]+?)\)""", RegexOption.IGNORE_CASE)

    @Volatile
    private var memoryCatalog: List<GoogleFontItem>? = null
    private val typefaceCache = mutableMapOf<String, Typeface>()

    private fun fontsDir(context: Context): File =
        File(context.filesDir, "google_fonts").apply { mkdirs() }

    private fun catalogFile(context: Context): File =
        File(fontsDir(context), "catalog.json")

    fun fontFileFor(context: Context, family: String): File {
        val slug = family.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "font" }
        return File(fontsDir(context), "$slug.ttf")
    }

    fun isCachedOnDisk(context: Context, family: String): Boolean {
        val f = fontFileFor(context, family)
        return f.exists() && f.length() > 2048L
    }

    fun cachedTypeface(context: Context, family: String): Typeface? {
        synchronized(typefaceCache) {
            typefaceCache[family]?.let { return it }
        }
        val f = fontFileFor(context, family)
        if (!f.exists() || f.length() <= 2048L) return null
        return runCatching {
            Typeface.createFromFile(f).also { tf ->
                synchronized(typefaceCache) { typefaceCache[family] = tf }
            }
        }.getOrNull()
    }

    suspend fun loadCatalog(context: Context, forceRefresh: Boolean = false): Result<List<GoogleFontItem>> =
        withContext(Dispatchers.IO) {
            memoryCatalog?.takeIf { !forceRefresh && it.isNotEmpty() }?.let {
                return@withContext Result.success(it)
            }
            val cache = catalogFile(context)
            val freshCache = cache.exists() && (System.currentTimeMillis() - cache.lastModified() < CATALOG_TTL_MS)
            if (!forceRefresh && freshCache) {
                parseCatalog(cache.readText())?.takeIf { it.isNotEmpty() }?.let { list ->
                    memoryCatalog = list
                    return@withContext Result.success(list)
                }
            }
            if (!AppUpdater.isInternetConnected(context)) {
                if (cache.exists()) {
                    parseCatalog(cache.readText())?.takeIf { it.isNotEmpty() }?.let { list ->
                        memoryCatalog = list
                        return@withContext Result.success(list)
                    }
                }
                return@withContext Result.failure(IllegalStateException("Connect to internet to load Google Fonts"))
            }
            runCatching {
                val req = Request.Builder()
                    .url(METADATA_URL)
                    .header("User-Agent", "G1axScan")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("Google Fonts returned ${resp.code}")
                    val raw = resp.body?.string().orEmpty()
                    val parsed = parseCatalog(raw) ?: error("Could not read font list")
                    cache.writeText(raw)
                    memoryCatalog = parsed
                    parsed
                }
            }.recoverCatching { err ->
                if (cache.exists()) {
                    parseCatalog(cache.readText())?.takeIf { it.isNotEmpty() }?.also {
                        memoryCatalog = it
                    } ?: throw err
                } else {
                    throw err
                }
            }
        }

    private fun parseCatalog(raw: String): List<GoogleFontItem>? {
        val jsonStart = raw.indexOf('{')
        if (jsonStart < 0) return null
        val cleaned = raw.substring(jsonStart)
        return runCatching {
            val root = JSONObject(cleaned)
            val arr = root.optJSONArray("familyMetadataList") ?: return null
            val out = ArrayList<GoogleFontItem>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val family = obj.optString("family").trim()
                if (family.isEmpty()) continue
                val category = obj.optString("category").trim()
                val popularity = obj.optInt("popularity", i + 1)
                out.add(GoogleFontItem(family = family, category = category, popularity = popularity))
            }
            out.sortedBy { it.popularity }
        }.getOrNull()
    }

    suspend fun fetchTypeface(context: Context, family: String): Result<Typeface> = withContext(Dispatchers.IO) {
        cachedTypeface(context, family)?.let { return@withContext Result.success(it) }
        downloadGate.withPermit {
            cachedTypeface(context, family)?.let { return@withPermit Result.success(it) }
            if (!AppUpdater.isInternetConnected(context)) {
                return@withPermit Result.failure(IllegalStateException("Offline"))
            }
            runCatching {
                val encoded = URLEncoder.encode(family, "UTF-8").replace("+", "%20")
                val cssUrl = "https://fonts.googleapis.com/css2?family=$encoded:wght@400&display=swap"
                val fallbackCssUrl = "https://fonts.googleapis.com/css2?family=$encoded&display=swap"

                var css = fetchCss(cssUrl)
                var ttfUrl = extractTtfUrl(css)
                if (ttfUrl == null) {
                    css = fetchCss(fallbackCssUrl)
                    ttfUrl = extractTtfUrl(css)
                }
                if (ttfUrl == null) error("No TTF available for $family")

                val fontReq = Request.Builder()
                    .url(ttfUrl)
                    .header("User-Agent", LEGACY_TTF_UA)
                    .build()
                val bytes = client.newCall(fontReq).execute().use { resp ->
                    if (!resp.isSuccessful) error("Download failed (${resp.code})")
                    resp.body?.bytes() ?: error("Empty font file")
                }
                if (!isValidSfnt(bytes)) {
                    error("Unsupported font format")
                }
                val dest = fontFileFor(context, family)
                val tmp = File(dest.parentFile, "${dest.name}.tmp")
                tmp.writeBytes(bytes)
                if (dest.exists()) dest.delete()
                if (!tmp.renameTo(dest)) {
                    tmp.copyTo(dest, overwrite = true)
                    tmp.delete()
                }
                Typeface.createFromFile(dest).also { tf ->
                    synchronized(typefaceCache) { typefaceCache[family] = tf }
                }
            }
        }
    }

    private fun fetchCss(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", LEGACY_TTF_UA)
            .build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) "" else resp.body?.string().orEmpty()
        }
    }

    private fun extractTtfUrl(css: String): String? {
        urlRegex.find(css)?.groupValues?.getOrNull(1)?.let { return it }
        return anyUrlRegex.findAll(css)
            .map { it.groupValues[1] }
            .firstOrNull { !it.endsWith(".woff2", ignoreCase = true) && !it.endsWith(".woff", ignoreCase = true) }
    }

    private fun isValidSfnt(bytes: ByteArray): Boolean {
        if (bytes.size < 2048) return false
        val b0 = bytes[0].toInt() and 0xFF
        val b1 = bytes[1].toInt() and 0xFF
        val b2 = bytes[2].toInt() and 0xFF
        val b3 = bytes[3].toInt() and 0xFF
        val isTtf = b0 == 0x00 && b1 == 0x01 && b2 == 0x00 && b3 == 0x00
        val isOtf = b0 == 'O'.code && b1 == 'T'.code && b2 == 'T'.code && b3 == 'O'.code
        val isTrue = b0 == 't'.code && b1 == 'r'.code && b2 == 'u'.code && b3 == 'e'.code
        return isTtf || isOtf || isTrue
    }
}
