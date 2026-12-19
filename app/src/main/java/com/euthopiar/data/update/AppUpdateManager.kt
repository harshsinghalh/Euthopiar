package com.euthopiar.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.core.content.FileProvider
import kotlinx.coroutines.sync.withLock
import com.euthopiar.data.preferences.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object AppUpdateConfig {
    const val GITHUB_OWNER = "harshsinghalh"
    const val GITHUB_REPO = "Euthopiar"
    const val GITHUB_REPO_URL = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO"
    const val GITHUB_RELEASES_URL = "$GITHUB_REPO_URL/releases"
    const val GITHUB_ALL_RELEASES_API_URL = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases"
}

@Immutable
data class ReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseTitle: String,
    val changelog: String,
    val publishedAt: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long = 0L,
    val isPrerelease: Boolean = false,
    val digest: String = ""
)

sealed interface UpdateCheckState {
    data object Idle : UpdateCheckState
    data object Checking : UpdateCheckState
    data class UpdateAvailable(val release: ReleaseInfo, val currentVersion: String) : UpdateCheckState
    data class UpToDate(val currentVersion: String, val latestRelease: ReleaseInfo? = null) : UpdateCheckState
    data class Error(val message: String) : UpdateCheckState
}

sealed interface ApkDownloadState {
    data object Idle : ApkDownloadState
    data class Downloading(val progressFraction: Float, val downloadedBytes: Long, val totalBytes: Long) : ApkDownloadState
    data class ReadyToInstall(val apkFile: File) : ApkDownloadState
    data class Error(val message: String) : ApkDownloadState
}

class AppUpdateManager private constructor(private val context: Context) {

    private val preferencesRepository = PreferencesRepository.getInstance(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _updateState = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Idle)
    val updateState: StateFlow<UpdateCheckState> = _updateState.asStateFlow()

    private val _downloadState = MutableStateFlow<ApkDownloadState>(ApkDownloadState.Idle)
    val downloadState: StateFlow<ApkDownloadState> = _downloadState.asStateFlow()

    private val _bannerDismissedForSession = MutableStateFlow(false)
    val bannerDismissedForSession: StateFlow<Boolean> = _bannerDismissedForSession.asStateFlow()

    private val _autoPopupShownForSession = MutableStateFlow(false)
    val autoPopupShownForSession: StateFlow<Boolean> = _autoPopupShownForSession.asStateFlow()

    fun getCurrentVersionName(): String {
        return try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.0"
        } catch (_: Exception) {
            "1.0.0"
        }
    }

    private val checkLock = kotlinx.coroutines.sync.Mutex()
    private val transfer = java.util.concurrent.atomic.AtomicBoolean()
    private val client by lazy {
        okhttp3.OkHttpClient.Builder().followSslRedirects(false)
            .callTimeout(5, java.util.concurrent.TimeUnit.MINUTES).build()
    }
    @Volatile private var verified: Pair<ReleaseInfo, File>? = null

    suspend fun checkForUpdates(forceManual: Boolean = false) = checkLock.withLock {
        _updateState.value = UpdateCheckState.Checking
        val currentVersion = getCurrentVersionName()
        withContext(Dispatchers.IO) {
            try {
                val beta = preferencesRepository.includePrereleases.first()
                val nightly = context.getSharedPreferences("edition", 0).getBoolean("nightly", false)
                val request = Request.Builder().url(AppUpdateConfig.GITHUB_ALL_RELEASES_API_URL + "?per_page=100")
                    .header("Accept", "application/vnd.github+json").build()
                val releases = client.newCall(request).execute().use { response ->
                    check(response.isSuccessful) { "GitHub returned HTTP ${response.code}" }
                    JSONArray(requireNotNull(response.body).string())
                }
                val release = (0 until releases.length()).asSequence().mapNotNull { i ->
                    val json = releases.optJSONObject(i) ?: return@mapNotNull null
                    val tag = json.optString("tag_name")
                    val pre = json.optBoolean("prerelease")
                    if (json.optBoolean("draft", true) || !EditionRelease.eligible(tag, pre, beta, nightly))
                        return@mapNotNull null
                    parseReleaseInfo(json, tag, pre)
                }.maxByOrNull { EditionRelease.code(it.tagName)!! }
                preferencesRepository.setLastUpdateCheckTimestamp(System.currentTimeMillis())
                _updateState.value = if (release != null && isRemoteVersionNewer(currentVersion, release.tagName)) {
                    UpdateCheckState.UpdateAvailable(release, currentVersion)
                } else UpdateCheckState.UpToDate(currentVersion, release)
            } catch (e: kotlinx.coroutines.CancellationException) {
                _updateState.value = UpdateCheckState.Idle
                throw e
            } catch (e: Exception) {
                _updateState.value = UpdateCheckState.Error(if (forceManual)
                    e.message ?: "Could not check GitHub" else "Unable to check for Sakuga updates")
            }
        }
    }

    private fun parseReleaseInfo(json: JSONObject, tag: String, pre: Boolean): ReleaseInfo? {
        val assets = json.optJSONArray("assets") ?: return null
        val asset = (0 until assets.length()).mapNotNull { assets.optJSONObject(it) }
            .singleOrNull { it.optString("name") == EditionRelease.asset(tag) && it.optString("state") == "uploaded" }
            ?: return null
        val url = asset.optString("browser_download_url")
        val digest = asset.optString("digest")
        val size = asset.optLong("size")
        if (!EditionRelease.matches(tag, size, digest, url, AppUpdateConfig.GITHUB_REPO_URL)) return null
        return ReleaseInfo(tag, tag.removePrefix("v"), json.optString("name").ifBlank { tag },
            json.optString("body").take(12000), formatPublishedDate(json.optString("published_at")),
            AppUpdateConfig.GITHUB_RELEASES_URL + "/tag/" + tag, url, size, pre, digest)
    }


    private fun formatPublishedDate(isoStr: String): String {
        if (isoStr.isBlank()) return "Recently"
        return try {
            val instant = Instant.parse(isoStr)
            val zdt = instant.atZone(ZoneId.systemDefault())
            DateTimeFormatter.ofPattern("MMM dd, yyyy", Locale.US).format(zdt)
        } catch (_: Exception) {
            isoStr.substringBefore("T")
        }
    }

    @Suppress("DEPRECATION")
    private fun verify(apk: File, release: ReleaseInfo) {
        val pm = context.packageManager
        val modern = Build.VERSION.SDK_INT >= 28
        val flags = if (modern) android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES
                    else android.content.pm.PackageManager.GET_SIGNATURES
        val installed = pm.getPackageInfo(context.packageName, flags)
        val next = requireNotNull(pm.getPackageArchiveInfo(apk.absolutePath, flags)) { "Unreadable APK" }
        fun android.content.pm.PackageInfo.signers() =
            (if (Build.VERSION.SDK_INT >= 28) signingInfo?.apkContentsSigners else signatures)?.toSet().orEmpty()
        fun android.content.pm.PackageInfo.code() =
            if (Build.VERSION.SDK_INT >= 28) longVersionCode else versionCode.toLong()
        require(next.packageName == installed.packageName && next.versionName == release.versionName &&
            next.code() == EditionRelease.code(release.tagName)?.toLong() && next.code() > installed.code()) {
            "Wrong application or build number"
        }
        require((next.applicationInfo?.minSdkVersion ?: Int.MAX_VALUE) <= Build.VERSION.SDK_INT) {
            "This device requires a newer Android version"
        }
        require(installed.signers().isNotEmpty() && installed.signers() == next.signers()) {
            "This update uses a different signing certificate"
        }
    }

    fun downloadAndInstallUpdate(release: ReleaseInfo) {
        if (!transfer.compareAndSet(false, true)) return
        scope.launch(Dispatchers.IO) {
            var pending: File? = null
            try {
                require(EditionRelease.matches(release.tagName, release.apkSizeBytes, release.digest,
                    release.apkDownloadUrl, AppUpdateConfig.GITHUB_REPO_URL) &&
                    isRemoteVersionNewer(getCurrentVersionName(), release.tagName)) { "Invalid update" }
                verified = null
                val dir = File(context.cacheDir, "updates").apply { mkdirs() }
                val file = File(dir, EditionRelease.asset(release.tagName))
                dir.listFiles()?.filter { it.name.endsWith(".apk") || it.name.endsWith(".part") }?.forEach { it.delete() }
                val temp = File.createTempFile("edition-", ".part", dir)
                pending = temp
                val size = release.apkSizeBytes
                _downloadState.value = ApkDownloadState.Downloading(0f, 0L, size)
                client.newCall(Request.Builder().url(requireNotNull(release.apkDownloadUrl)).build()).execute().use { response ->
                    check(response.isSuccessful && response.request.url.isHttps &&
                        response.request.url.host in setOf("github.com", "release-assets.githubusercontent.com",
                            "objects.githubusercontent.com")) { "Could not retrieve the GitHub release" }
                    val body = requireNotNull(response.body)
                    require(body.contentLength() in listOf(-1L, size)) { "Unexpected APK size" }
                    var total = 0L
                    var last = 0L
                    body.byteStream().use { input ->
                        temp.outputStream().buffered().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val n = input.read(buffer)
                                if (n == -1) break
                                total += n
                                require(total <= size) { "APK exceeded its declared size" }
                                output.write(buffer, 0, n)
                                if (total - last >= 262144 || total == size) {
                                    _downloadState.value = ApkDownloadState.Downloading(total.toFloat() / size, total, size)
                                    last = total
                                }
                            }
                        }
                    }
                }
                EditionRelease.checkBytes(temp, size, release.digest)
                check(temp.renameTo(file)) { "Cannot store update" }
                pending = file
                verify(file, release)
                verified = release to file
                pending = null
                _downloadState.value = ApkDownloadState.ReadyToInstall(file)
                withContext(Dispatchers.Main) { requestInstall(file) }
            } catch (e: Exception) {
                _downloadState.value = ApkDownloadState.Error(e.message ?: "Download failed")
            } finally {
                pending?.delete()
                transfer.set(false)
            }
        }
    }

    fun triggerInstallApk(apkFile: File, fallbackUrl: String) {
        if (!transfer.compareAndSet(false, true)) return
        scope.launch(Dispatchers.IO) {
            try {
                val (release, file) = requireNotNull(verified)
                require(file == apkFile && fallbackUrl == release.htmlUrl) { "Please download the selected build again" }
                EditionRelease.checkBytes(file, release.apkSizeBytes, release.digest)
                verify(file, release)
                withContext(Dispatchers.Main) { requestInstall(file) }
            } catch (e: Exception) {
                _downloadState.value = ApkDownloadState.Error(e.message ?: "Install failed")
            } finally { transfer.set(false) }
        }
    }

    private fun requestInstall(file: File) {
        val intent = if (!context.packageManager.canRequestPackageInstalls()) {
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
        } else {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }


    fun openInBrowser(url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    fun dismissBannerForSession() {
        _bannerDismissedForSession.value = true
    }

    fun markAutoPopupShownForSession() {
        _autoPopupShownForSession.value = true
    }

    fun skipVersion(versionName: String) {
        scope.launch {
            preferencesRepository.setSkippedUpdateVersion(versionName)
        }
    }

    fun resetDownloadState() {
        _downloadState.value = ApkDownloadState.Idle
    }

    companion object {
        @Volatile
        private var instance: AppUpdateManager? = null

        fun getInstance(context: Context): AppUpdateManager {
            return instance ?: synchronized(this) {
                instance ?: AppUpdateManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
