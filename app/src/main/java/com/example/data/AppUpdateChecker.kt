package com.example.data

import android.content.Context
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val tagName: String,
    val versionLabel: String,
    val remoteVersionCode: Int?,
    val releaseNotes: String,
    val downloadUrl: String,
    val releasePageUrl: String,
)

sealed interface AppUpdateCheckResult {
    data class UpdateAvailable(val info: AppUpdateInfo) : AppUpdateCheckResult
    data object UpToDate : AppUpdateCheckResult
    data object NoReleaseOrPrivate : AppUpdateCheckResult
    data class Error(val message: String) : AppUpdateCheckResult
}

object AppUpdateChecker {
    private const val GITHUB_LATEST_API =
        "https://api.github.com/repos/gandem-tmg/ARISANKITA/releases/latest"
    const val GITHUB_RELEASES_URL =
        "https://github.com/gandem-tmg/ARISANKITA/releases"
    private const val PREFS_NAME = "arisankita_update_prefs"
    private const val KEY_SKIPPED_TAG = "skipped_release_tag"

    fun isVersionSkipped(context: Context, tagName: String): Boolean {
        if (tagName.isBlank()) return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_SKIPPED_TAG, null) == tagName
    }

    fun markVersionSkipped(context: Context, tagName: String) {
        if (tagName.isBlank()) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SKIPPED_TAG, tagName)
            .apply()
    }

    suspend fun checkForUpdate(
        currentVersionCode: Int = BuildConfig.VERSION_CODE,
        currentVersionName: String = BuildConfig.VERSION_NAME,
    ): AppUpdateCheckResult = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val url = URL(GITHUB_LATEST_API)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "ArisanKita-Android/${currentVersionName}")
            }
            val code = connection.responseCode
            if (code == 404 || code == 403 || code == 401) {
                return@withContext AppUpdateCheckResult.NoReleaseOrPrivate
            }
            if (code !in 200..299) {
                return@withContext AppUpdateCheckResult.Error("Gagal mengecek pembaruan (HTTP $code).")
            }
            val payload = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(payload)
            if (json.optBoolean("draft", false) || json.optBoolean("prerelease", false)) {
                return@withContext AppUpdateCheckResult.UpToDate
            }

            val tagName = json.optString("tag_name").trim()
            val releaseTitle = json.optString("name").trim()
            val body = json.optString("body").trim()
            val htmlUrl = json.optString("html_url").trim().ifBlank { GITHUB_RELEASES_URL }

            var apkDownloadUrl = ""
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val assetName = asset.optString("name").trim()
                    val assetUrl = asset.optString("browser_download_url").trim()
                    if (assetName.endsWith(".apk", ignoreCase = true) && assetUrl.isNotBlank()) {
                        apkDownloadUrl = assetUrl
                        break
                    }
                }
            }
            val finalDownloadUrl = apkDownloadUrl.ifBlank { htmlUrl }
            val remoteBuildCode = extractBuildCode("$releaseTitle\n$body")
            val isNewer = isRemoteNewer(
                remoteTag = tagName,
                remoteBuildCode = remoteBuildCode,
                currentVersionCode = currentVersionCode,
                currentVersionName = currentVersionName,
            )
            if (!isNewer) {
                return@withContext AppUpdateCheckResult.UpToDate
            }

            val cleanTag = tagName.ifBlank { releaseTitle.ifBlank { "Versi Baru" } }
            val versionLabel = if (remoteBuildCode != null) {
                "$cleanTag (Build $remoteBuildCode)"
            } else {
                cleanTag
            }

            AppUpdateCheckResult.UpdateAvailable(
                AppUpdateInfo(
                    tagName = cleanTag,
                    versionLabel = versionLabel,
                    remoteVersionCode = remoteBuildCode,
                    releaseNotes = body,
                    downloadUrl = finalDownloadUrl,
                    releasePageUrl = htmlUrl,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppUpdateCheckResult.Error(e.localizedMessage ?: "Tidak dapat memeriksa pembaruan.")
        } finally {
            connection?.disconnect()
        }
    }

    private fun extractBuildCode(text: String): Int? {
        val buildRegex = Regex("""(?i)\b(?:build|versionCode)\s*[:#]?\s*(\d+)""")
        return buildRegex.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    private fun isRemoteNewer(
        remoteTag: String,
        remoteBuildCode: Int?,
        currentVersionCode: Int,
        currentVersionName: String,
    ): Boolean {
        if (remoteBuildCode != null) {
            if (remoteBuildCode > currentVersionCode) return true
            if (remoteBuildCode < currentVersionCode) return false
        }
        val remoteParts = parseSemverParts(remoteTag)
        val localParts = parseSemverParts(currentVersionName)
        if (remoteParts.isEmpty()) return false
        val maxLen = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }

    private fun parseSemverParts(raw: String): List<Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
        return Regex("""\d+""")
            .findAll(cleaned)
            .mapNotNull { it.value.toIntOrNull() }
            .take(4)
            .toList()
    }
}
