package com.example.chessera

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

data class ChesseraReleaseUpdate(
    val tagName: String,
    val cleanVersion: String,
    val releaseTitle: String,
    val changelog: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long,
    val releaseHtmlUrl: String
) {
    val formattedSizeLabel: String
        get() {
            if (apkSizeBytes <= 0L) return "APK Package"
            val mb = apkSizeBytes / (1024.0 * 1024.0)
            return if (mb >= 1.0) {
                String.format(Locale.US, "%.1f MB", mb)
            } else {
                String.format(Locale.US, "%d KB", (apkSizeBytes / 1024L).coerceAtLeast(1L))
            }
        }
}

sealed class UpdateCheckOutcome {
    data class UpdateAvailable(val release: ChesseraReleaseUpdate) : UpdateCheckOutcome()
    data class UpToDate(val installedVersion: String) : UpdateCheckOutcome()
    data class SkippedForAutoCheck(val release: ChesseraReleaseUpdate) : UpdateCheckOutcome()
    data class Error(val message: String) : UpdateCheckOutcome()
}

sealed class InstallLaunchOutcome {
    data object Launched : InstallLaunchOutcome()
    data object NeedsInstallPermission : InstallLaunchOutcome()
    data class Failed(val message: String) : InstallLaunchOutcome()
}

/**
 * Self-contained GitHub Releases OTA Auto-Updater for Chessera (`tarun-me/chessera`).
 * - Checks `https://api.github.com/repos/tarun-me/chessera/releases/latest` over HTTPS
 * - Supports "Skip This Version" for silent background checks + manual "Check for Updates" in About
 * - Downloads the signed universal `.apk` directly inside the app with live progress & Cancel support
 * - Launches the Android system Package Installer via `FileProvider` with zero browser redirect
 */
object ChesseraUpdateManager {

    private const val GITHUB_LATEST_RELEASE_API =
        "https://api.github.com/repos/tarun-me/chessera/releases/latest"
    private const val PREFS_UPDATE = "ChesseraUpdatePrefs"
    private const val KEY_SKIPPED_TAG = "skipped_release_tag"
    private const val UPDATES_CACHE_DIR = "updates"
    private const val TARGET_APK_NAME = "Chessera-latest-update.apk"

    private val cancelFlag = AtomicBoolean(false)
    private val activeConnection = AtomicReference<HttpURLConnection?>(null)

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_UPDATE, Context.MODE_PRIVATE)

    fun getSkippedReleaseTag(context: Context): String? =
        prefs(context).getString(KEY_SKIPPED_TAG, null)?.takeIf { it.isNotBlank() }

    fun skipReleaseTag(context: Context, tagName: String) {
        prefs(context).edit().putString(KEY_SKIPPED_TAG, tagName.trim()).apply()
    }

    fun clearSkippedReleaseTag(context: Context) {
        prefs(context).edit().remove(KEY_SKIPPED_TAG).apply()
    }

    /**
     * Frees storage by deleting leftover downloaded update APKs once installed or stale.
     */
    fun cleanupCachedUpdates(context: Context) {
        try {
            val updatesDir = File(context.applicationContext.cacheDir, UPDATES_CACHE_DIR)
            if (!updatesDir.exists()) return
            val pkgInfo = context.packageManager
            val children = updatesDir.listFiles() ?: return
            for (file in children) {
                if (file.name.endsWith(".part")) {
                    file.delete()
                } else if (file.name.endsWith(".apk")) {
                    val archiveInfo = pkgInfo.getPackageArchiveInfo(file.absolutePath, 0)
                    val (installedVer, _) = resolveAppVersionInfo(context)
                    val archiveVer = archiveInfo?.versionName ?: ""
                    val isOlderOrSame = archiveVer.isNotBlank() && !isRemoteVersionNewer(installedVer, archiveVer)
                    val isExpired = (System.currentTimeMillis() - file.lastModified()) > 24L * 60L * 60L * 1000L
                    if (isOlderOrSame || isExpired) {
                        file.delete()
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    fun normalizeVersion(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V").substringBefore('-').trim()

    fun isRemoteVersionNewer(installedRaw: String, remoteRaw: String): Boolean {
        val localParts = normalizeVersion(installedRaw)
            .split('.')
            .map { it.toIntOrNull() ?: 0 }
        val remoteParts = normalizeVersion(remoteRaw)
            .split('.')
            .map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(localParts.size, remoteParts.size)
        for (i in 0 until maxLen) {
            val l = localParts.getOrElse(i) { 0 }
            val r = remoteParts.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }

    suspend fun checkForUpdates(
        context: Context,
        manualCheck: Boolean
    ): UpdateCheckOutcome = withContext(Dispatchers.IO) {
        val (installedVersion, _) = resolveAppVersionInfo(context)
        var conn: HttpURLConnection? = null
        try {
            val url = URL(GITHUB_LATEST_RELEASE_API)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 10_000
                readTimeout = 12_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Chessera-Android/$installedVersion")
            }

            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                // Repository exists or has no published GitHub Release yet
                return@withContext UpdateCheckOutcome.UpToDate(installedVersion)
            }
            if (code !in 200..299) {
                return@withContext UpdateCheckOutcome.Error("Update server returned HTTP $code")
            }

            val bodyJson = BufferedReader(
                InputStreamReader(conn.inputStream, StandardCharsets.UTF_8)
            ).use { it.readText() }

            val root = JSONObject(bodyJson)
            if (root.optBoolean("draft", false) || root.optBoolean("prerelease", false)) {
                return@withContext UpdateCheckOutcome.UpToDate(installedVersion)
            }

            val tagName = root.optString("tag_name", "").trim()
            if (tagName.isEmpty()) {
                return@withContext UpdateCheckOutcome.UpToDate(installedVersion)
            }

            val cleanRemote = normalizeVersion(tagName)
            if (!isRemoteVersionNewer(installedVersion, cleanRemote)) {
                return@withContext UpdateCheckOutcome.UpToDate(installedVersion)
            }

            // Find the downloadable .apk asset attached to the GitHub Release
            val assets = root.optJSONArray("assets")
            var chosenUrl = ""
            var chosenName = ""
            var chosenSize = 0L
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    val dlUrl = asset.optString("browser_download_url", "")
                    if (name.endsWith(".apk", ignoreCase = true) && dlUrl.startsWith("https://")) {
                        val isUniversal = name.contains("universal", ignoreCase = true) ||
                            name.contains("release", ignoreCase = true)
                        if (chosenUrl.isEmpty() || isUniversal) {
                            chosenUrl = dlUrl
                            chosenName = name
                            chosenSize = asset.optLong("size", 0L)
                            if (isUniversal) break
                        }
                    }
                }
            }

            if (chosenUrl.isEmpty()) {
                return@withContext UpdateCheckOutcome.UpToDate(installedVersion)
            }

            val rawNotes = root.optString("body", "").trim()
            val cleanNotes = formatReleaseNotes(rawNotes)
            val releaseTitle = root.optString("name", "").trim().ifEmpty { "Chessera v$cleanRemote" }
            val htmlUrl = root.optString("html_url", CHESSERA_REPO_GITHUB_URL)

            val releaseInfo = ChesseraReleaseUpdate(
                tagName = tagName,
                cleanVersion = cleanRemote,
                releaseTitle = releaseTitle,
                changelog = cleanNotes,
                apkDownloadUrl = chosenUrl,
                apkFileName = chosenName,
                apkSizeBytes = chosenSize,
                releaseHtmlUrl = htmlUrl
            )

            if (!manualCheck && getSkippedReleaseTag(context) == tagName) {
                return@withContext UpdateCheckOutcome.SkippedForAutoCheck(releaseInfo)
            }

            UpdateCheckOutcome.UpdateAvailable(releaseInfo)
        } catch (e: Exception) {
            UpdateCheckOutcome.Error("Could not check for updates. Check your internet connection.")
        } finally {
            try {
                conn?.disconnect()
            } catch (_: Exception) {
            }
        }
    }

    private fun formatReleaseNotes(rawMarkdown: String): String {
        if (rawMarkdown.isBlank()) {
            return "• Performance improvements, bug fixes, and refined chess gameplay."
        }
        return rawMarkdown
            .lines()
            .map { line ->
                val trimmed = line.trim()
                when {
                    trimmed.startsWith("### ") -> trimmed.removePrefix("### ").trim()
                    trimmed.startsWith("## ") -> trimmed.removePrefix("## ").trim()
                    trimmed.startsWith("# ") -> trimmed.removePrefix("# ").trim()
                    trimmed.startsWith("- ") -> "• " + trimmed.removePrefix("- ").trim()
                    trimmed.startsWith("* ") -> "• " + trimmed.removePrefix("* ").trim()
                    else -> trimmed
                }
            }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
            .take(1600)
    }

    fun cancelActiveDownload() {
        cancelFlag.set(true)
        val conn = activeConnection.getAndSet(null)
        if (conn != null) {
            Thread {
                try {
                    conn.disconnect()
                } catch (_: Exception) {
                }
            }.start()
        }
    }

    suspend fun downloadReleaseApk(
        context: Context,
        release: ChesseraReleaseUpdate,
        onProgress: (downloadedBytes: Long, totalBytes: Long, fraction: Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        if (!release.apkDownloadUrl.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("Insecure update URL blocked"))
        }

        cancelFlag.set(false)
        val updatesDir = File(context.applicationContext.cacheDir, UPDATES_CACHE_DIR)
        if (!updatesDir.exists()) {
            updatesDir.mkdirs()
        }
        val partFile = File(updatesDir, "$TARGET_APK_NAME.part")
        val finalApkFile = File(updatesDir, TARGET_APK_NAME)
        if (partFile.exists()) partFile.delete()

        var conn: HttpURLConnection? = null
        try {
            var currentUrl = release.apkDownloadUrl
            var redirects = 0
            while (redirects < 6) {
                val parsed = URL(currentUrl)
                if (!parsed.protocol.equals("https", ignoreCase = true)) {
                    return@withContext Result.failure(SecurityException("HTTPS required for update download"))
                }
                conn = (parsed.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = false
                    connectTimeout = 15_000
                    readTimeout = 25_000
                    setRequestProperty("User-Agent", "Chessera-Android-Updater")
                }
                activeConnection.set(conn)
                val status = conn.responseCode
                if (status in 300..399) {
                    val location = conn.getHeaderField("Location") ?: break
                    conn.disconnect()
                    currentUrl = URL(parsed, location).toString()
                    redirects++
                } else {
                    break
                }
            }

            val finalConn = conn ?: return@withContext Result.failure(IllegalStateException("Connection failed"))
            if (finalConn.responseCode !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException("Download failed (HTTP ${finalConn.responseCode})")
                )
            }

            val contentLength = finalConn.contentLengthLong.takeIf { it > 0L } ?: release.apkSizeBytes
            var downloaded = 0L
            var lastReportedMs = 0L

            finalConn.inputStream.use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        if (cancelFlag.get()) {
                            partFile.delete()
                            return@withContext Result.failure(
                                java.util.concurrent.CancellationException("Update download cancelled")
                            )
                        }
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastReportedMs >= 60L || downloaded == contentLength) {
                            lastReportedMs = now
                            val frac = if (contentLength > 0L) {
                                (downloaded.toFloat() / contentLength.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            withContext(Dispatchers.Main) {
                                onProgress(downloaded, contentLength, frac)
                            }
                        }
                    }
                    output.flush()
                }
            }

            if (cancelFlag.get()) {
                partFile.delete()
                return@withContext Result.failure(
                    java.util.concurrent.CancellationException("Update download cancelled")
                )
            }

            if (!isValidApkArchive(partFile)) {
                partFile.delete()
                return@withContext Result.failure(IllegalStateException("Downloaded package failed integrity check"))
            }

            if (finalApkFile.exists()) {
                finalApkFile.delete()
            }
            if (!partFile.renameTo(finalApkFile)) {
                partFile.copyTo(finalApkFile, overwrite = true)
                partFile.delete()
            }

            Result.success(finalApkFile)
        } catch (e: java.util.concurrent.CancellationException) {
            partFile.delete()
            Result.failure(e)
        } catch (e: Exception) {
            partFile.delete()
            if (cancelFlag.get()) {
                Result.failure(java.util.concurrent.CancellationException("Update download cancelled"))
            } else {
                Result.failure(e)
            }
        } finally {
            activeConnection.set(null)
            try {
                conn?.disconnect()
            } catch (_: Exception) {
            }
        }
    }

    private fun isValidApkArchive(file: File): Boolean {
        if (!file.exists() || file.length() < 64 * 1024L) return false
        return try {
            val magic = ByteArray(4)
            FileInputStream(file).use { fis ->
                if (fis.read(magic) != 4) return false
            }
            // ZIP / APK magic header: PK\x03\x04
            magic[0] == 0x50.toByte() &&
                magic[1] == 0x4B.toByte() &&
                magic[2] == 0x03.toByte() &&
                magic[3] == 0x04.toByte()
        } catch (_: Exception) {
            false
        }
    }

    fun canInstallPackagesNow(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallUnknownAppsSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (_: Exception) {
            }
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): InstallLaunchOutcome {
        if (!apkFile.exists()) {
            return InstallLaunchOutcome.Failed("Update file not found. Please try again.")
        }
        if (!canInstallPackagesNow(context)) {
            return InstallLaunchOutcome.NeedsInstallPermission
        }
        return try {
            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            InstallLaunchOutcome.Launched
        } catch (e: Exception) {
            InstallLaunchOutcome.Failed("Could not launch installer: ${e.localizedMessage ?: "Unknown error"}")
        }
    }
}
