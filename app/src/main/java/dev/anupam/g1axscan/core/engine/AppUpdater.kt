package dev.anupam.g1axscan.core.engine

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import dev.anupam.g1axscan.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val releasePageUrl: String,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long,
    val publishedAt: String
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val currentVersion: String, val release: ReleaseInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String, val latestTag: String?) : UpdateCheckResult
    data object Offline : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

object AppUpdater {
    const val GITHUB_OWNER = "tech-anupam"
    const val GITHUB_REPO = "G1axScan"
    private const val LATEST_RELEASE_API = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    fun isInternetConnected(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        val hasTransport = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        return hasTransport && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    suspend fun checkLatestRelease(context: Context): UpdateCheckResult = withContext(Dispatchers.IO) {
        val currentVersion = BuildConfig.VERSION_NAME
        if (!isInternetConnected(context)) {
            return@withContext UpdateCheckResult.Offline
        }
        val request = Request.Builder()
            .url(LATEST_RELEASE_API)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "G1axScan/$currentVersion")
            .build()

        runCatching {
            client.newCall(request).execute().use { response ->
                if (response.code == 404) {
                    return@withContext UpdateCheckResult.UpToDate(currentVersion, latestTag = null)
                }
                if (!response.isSuccessful) {
                    return@withContext UpdateCheckResult.Error("GitHub returned ${response.code}")
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    return@withContext UpdateCheckResult.Error("Empty response from GitHub")
                }
                val json = JSONObject(body)
                val tag = json.optString("tag_name").trim()
                val version = tag.removePrefix("v").removePrefix("V").trim()
                val title = json.optString("name").trim().ifBlank { tag.ifBlank { "New update" } }
                val notes = json.optString("body").trim()
                val pageUrl = json.optString("html_url").trim()
                    .ifBlank { "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases/latest" }
                val published = json.optString("published_at").take(10)

                var apkUrl: String? = null
                var apkSize = 0L
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.optJSONObject(i) ?: continue
                        val name = a.optString("name")
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            apkUrl = a.optString("browser_download_url").takeIf { it.isNotBlank() }
                            apkSize = a.optLong("size", 0L)
                            break
                        }
                    }
                }

                if (version.isNotBlank() && compareVersions(version, currentVersion) > 0) {
                    UpdateCheckResult.UpdateAvailable(
                        currentVersion = currentVersion,
                        release = ReleaseInfo(
                            tagName = tag,
                            versionName = version,
                            releaseTitle = title,
                            releaseNotes = notes,
                            releasePageUrl = pageUrl,
                            apkDownloadUrl = apkUrl,
                            apkSizeBytes = apkSize,
                            publishedAt = published
                        )
                    )
                } else {
                    UpdateCheckResult.UpToDate(currentVersion = currentVersion, latestTag = tag.ifBlank { null })
                }
            }
        }.getOrElse { err ->
            UpdateCheckResult.Error(err.message ?: "Could not reach GitHub")
        }
    }

    fun openReleaseUrl(context: Context, url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun compareVersions(a: String, b: String): Int {
        val partsA = a.removePrefix("v").removePrefix("V")
            .split(Regex("[^0-9]+"))
            .filter { it.isNotEmpty() }
            .map { it.toIntOrNull() ?: 0 }
        val partsB = b.removePrefix("v").removePrefix("V")
            .split(Regex("[^0-9]+"))
            .filter { it.isNotEmpty() }
            .map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(partsA.size, partsB.size, 3)
        for (i in 0 until maxLen) {
            val va = partsA.getOrElse(i) { 0 }
            val vb = partsB.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }
}
