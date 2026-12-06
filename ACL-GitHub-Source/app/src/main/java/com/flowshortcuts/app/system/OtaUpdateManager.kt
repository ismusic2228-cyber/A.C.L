package com.flowshortcuts.app.system

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.flowshortcuts.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

data class OtaUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val changelog: String = ""
)

sealed class OtaState {
    data object Idle : OtaState()
    data object Checking : OtaState()
    data class UpToDate(val versionName: String, val versionCode: Int) : OtaState()
    data class Available(val info: OtaUpdateInfo) : OtaState()
    data class Downloading(val info: OtaUpdateInfo, val progressPct: Int, val downloadedBytes: Long, val totalBytes: Long) : OtaState()
    data class ReadyToInstall(val info: OtaUpdateInfo, val apkFile: File) : OtaState()
    data class Error(val message: String) : OtaState()
}

object OtaManifestParser {

    private val repoShorthandRegex = Regex("""^([A-Za-z0-9_.-]+)/([A-Za-z0-9_.-]+)$""")
    private val githubWebRegex = Regex("""^https?://github\.com/([A-Za-z0-9_.-]+)/([A-Za-z0-9_.-]+)(?:/releases(?:/latest)?)?/?$""", RegexOption.IGNORE_CASE)

    /**
     * Accepts:
     * - "owner/repo"
     * - "https://github.com/owner/repo" or ".../releases/latest"
     * - "https://api.github.com/repos/owner/repo/releases/latest"
     * - Any direct HTTPS/HTTP URL to version.json
     */
    fun normalizeManifestUrl(rawInput: String): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ""
        repoShorthandRegex.matchEntire(trimmed)?.let { m ->
            val owner = m.groupValues[1]
            val repo = m.groupValues[2].removeSuffix(".git")
            return "https://api.github.com/repos/$owner/$repo/releases/latest"
        }
        githubWebRegex.matchEntire(trimmed)?.let { m ->
            val owner = m.groupValues[1]
            val repo = m.groupValues[2].removeSuffix(".git")
            return "https://api.github.com/repos/$owner/$repo/releases/latest"
        }
        return trimmed
    }

    fun parse(rawJson: String, manifestUrl: String): OtaUpdateInfo {
        val root = JSONObject(rawJson)

        // Format 1: Custom version.json
        if (root.has("versionCode") || root.has("apkUrl")) {
            val code = root.optInt("versionCode", 0)
            val name = root.optString("versionName", code.toString()).trim()
            val rawApkUrl = root.optString("apkUrl", "").trim()
            val changelog = root.optString("changelog", "").trim()
            require(code > 0 && rawApkUrl.isNotEmpty()) { "Invalid OTA manifest: missing versionCode or apkUrl" }
            return OtaUpdateInfo(
                versionCode = code,
                versionName = name,
                apkUrl = resolveUrl(manifestUrl, rawApkUrl),
                changelog = changelog
            )
        }

        // Format 2: GitHub Releases API (/releases/latest)
        if (root.has("tag_name") && root.has("assets")) {
            val tag = root.optString("tag_name", "").trim()
            val body = root.optString("body", "").trim()
            val assets = root.optJSONArray("assets")
            var apkUrl = ""
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val downloadUrl = asset.optString("browser_download_url", "")
                    if (downloadUrl.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = downloadUrl
                        break
                    }
                }
            }
            val codeFromBody = Regex("""versionCode\s*[:=]\s*(\d+)""", RegexOption.IGNORE_CASE)
                .find(body)?.groupValues?.get(1)?.toIntOrNull()
            val codeFromTagSuffix = Regex("""(?:-b|\+)(\d+)$""", RegexOption.IGNORE_CASE)
                .find(tag)?.groupValues?.get(1)?.toIntOrNull()
            val codeFromTag = extractNumericVersionCode(tag)
            val code = codeFromBody ?: codeFromTagSuffix ?: codeFromTag
            require(code > 0 && apkUrl.isNotEmpty()) { "No APK asset or version found in GitHub release" }
            return OtaUpdateInfo(
                versionCode = code,
                versionName = tag.removePrefix("v").ifBlank { code.toString() },
                apkUrl = apkUrl,
                changelog = body
            )
        }

        throw IllegalArgumentException("Unsupported OTA JSON format")
    }

    private fun extractNumericVersionCode(tag: String): Int {
        val digits = tag.replace(Regex("""[^0-9.]"""), "").split('.').filter { it.isNotEmpty() }
        if (digits.isEmpty()) return 0
        if (digits.size == 1) return digits[0].toIntOrNull() ?: 0
        val major = digits.getOrNull(0)?.toIntOrNull() ?: 0
        val minor = digits.getOrNull(1)?.toIntOrNull() ?: 0
        val patch = digits.getOrNull(2)?.toIntOrNull() ?: 0
        return major * 10000 + minor * 100 + patch
    }

    fun resolveUrl(baseUrl: String, target: String): String {
        if (target.startsWith("http://", ignoreCase = true) || target.startsWith("https://", ignoreCase = true)) {
            return target
        }
        return runCatching {
            URI(baseUrl).resolve(target).toString()
        }.getOrDefault(target)
    }
}

class OtaUpdateManager(private val context: Context) {

    private val _state = MutableStateFlow<OtaState>(OtaState.Idle)
    val state: StateFlow<OtaState> = _state.asStateFlow()

    suspend fun checkForUpdate(manifestUrl: String, silentOnError: Boolean = false) {
        val pinnedOfficial = BuildConfig.OTA_UPDATE_URL.trim()
        val effectiveInput = pinnedOfficial.ifBlank { manifestUrl }
        val normalized = OtaManifestParser.normalizeManifestUrl(effectiveInput)
        if (normalized.isBlank()) {
            if (!silentOnError) _state.value = OtaState.Error("Источник обновлений не настроен в сборке")
            return
        }
        val requireHttps = normalized.startsWith("https://", ignoreCase = true)
        _state.value = OtaState.Checking
        try {
            val body = withContext(Dispatchers.IO) {
                fetchText(normalized, requireHttps)
            }
            val info = OtaManifestParser.parse(body, normalized)
            if (requireHttps && !info.apkUrl.startsWith("https://", ignoreCase = true)) {
                throw SecurityException("Небезопасный URL обновления (требуется HTTPS)")
            }
            if (info.versionCode > BuildConfig.VERSION_CODE) {
                _state.value = OtaState.Available(info)
            } else {
                _state.value = OtaState.UpToDate(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
            }
        } catch (t: Throwable) {
            if (silentOnError) {
                _state.value = OtaState.Idle
            } else {
                _state.value = OtaState.Error(t.message ?: t::class.simpleName ?: "Network error")
            }
        }
    }

    suspend fun downloadAndInstall(info: OtaUpdateInfo) {
        _state.value = OtaState.Downloading(info, progressPct = 0, downloadedBytes = 0L, totalBytes = -1L)
        try {
            val apkFile = withContext(Dispatchers.IO) {
                downloadApk(info)
            }
            _state.value = OtaState.ReadyToInstall(info, apkFile)
            launchInstaller(apkFile)
        } catch (t: Throwable) {
            _state.value = OtaState.Error(t.message ?: "Download failed")
        }
    }

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun launchInstaller(apkFile: File): Boolean {
        if (!apkFile.exists()) {
            _state.value = OtaState.Error("APK file missing")
            return false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(permIntent)
            return false
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(installIntent)
        return true
    }

    fun resetState() {
        _state.value = OtaState.Idle
    }

    private fun openConnectionFollowingRedirects(
        urlString: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
        acceptHeader: String? = null,
        requireHttps: Boolean = false
    ): HttpURLConnection {
        var currentUrl = urlString
        repeat(8) {
            if (requireHttps && !currentUrl.startsWith("https://", ignoreCase = true)) {
                throw SecurityException("Blocked non-HTTPS OTA redirect: $currentUrl")
            }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                instanceFollowRedirects = false
                if (acceptHeader != null) setRequestProperty("Accept", acceptHeader)
                setRequestProperty("User-Agent", "ACL-Android-Command-Lab")
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("Redirect ($code) missing Location header")
                }
                currentUrl = OtaManifestParser.resolveUrl(currentUrl, location)
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects while downloading update")
    }

    private fun fetchText(urlString: String, requireHttps: Boolean): String {
        val conn = openConnectionFollowingRedirects(
            urlString = urlString,
            connectTimeoutMs = 7000,
            readTimeoutMs = 10000,
            acceptHeader = "application/vnd.github+json, application/json",
            requireHttps = requireHttps
        )
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                val errHint = if (code == 404 && urlString.contains("api.github.com")) {
                    "HTTP 404 (репозиторий или релиз не найден)"
                } else {
                    "HTTP $code"
                }
                throw IllegalStateException(errHint)
            }
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun downloadApk(info: OtaUpdateInfo): File {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Remove stale APKs before downloading the new build
        updatesDir.listFiles()?.forEach { old ->
            if (old.name.endsWith(".apk")) old.delete()
        }
        val targetFile = File(updatesDir, "acl-update-v${info.versionCode}.apk")
        val requireHttps = BuildConfig.OTA_UPDATE_URL.startsWith("https://", ignoreCase = true) ||
            info.apkUrl.startsWith("https://", ignoreCase = true)
        val conn = openConnectionFollowingRedirects(
            urlString = info.apkUrl,
            connectTimeoutMs = 10000,
            readTimeoutMs = 60000,
            requireHttps = requireHttps
        )
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code while downloading APK")
            }
            val total = conn.contentLengthLong
            var downloaded = 0L
            conn.inputStream.use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var read: Int
                    var lastReportedPct = -1
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        downloaded += read
                        val pct = if (total > 0) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else -1
                        if (pct != lastReportedPct) {
                            lastReportedPct = pct
                            _state.value = OtaState.Downloading(info, pct, downloaded, total)
                        }
                    }
                    output.flush()
                }
            }
            if (targetFile.length() == 0L) {
                throw IllegalStateException("Downloaded APK is empty")
            }
            return targetFile
        } finally {
            conn.disconnect()
        }
    }
}
