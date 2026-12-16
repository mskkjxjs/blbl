package blbl.cat3399.core.update

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import androidx.core.text.HtmlCompat
import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory
import blbl.cat3399.BuildConfig
import blbl.cat3399.core.net.BiliClient
import blbl.cat3399.core.net.await
import blbl.cat3399.core.net.ipv4OnlyDns
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

object ApkUpdater {
    private const val RELEASES_PAGE = "https://github.com/mskkjxjs/blbl/releases"
    private const val RELEASE_DOWNLOAD_BASE_URL = "$RELEASES_PAGE/download"
    private const val RELEASES_API = "https://api.github.com/repos/mskkjxjs/blbl/releases"
    private const val COOLDOWN_MS = 5_000L

    @Volatile
    private var lastStartedAtMs: Long = 0L

    private val okHttpLazy: Lazy<OkHttpClient> =
        lazy {
            OkHttpClient.Builder()
                .dns(ipv4OnlyDns { BiliClient.prefs.ipv4OnlyEnabled })
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)
                .build()
        }

    private val okHttp: OkHttpClient
        get() = okHttpLazy.value

    fun evictConnections() {
        if (okHttpLazy.isInitialized()) okHttp.connectionPool.evictAll()
    }

    sealed class Progress {
        data object Connecting : Progress()

        data class Downloading(
            val downloadedBytes: Long,
            val totalBytes: Long?,
            val bytesPerSecond: Long,
        ) : Progress() {
            val percent: Int? =
                totalBytes?.takeIf { it > 0 }?.let { total ->
                    ((downloadedBytes.toDouble() / total.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
                }

            val hint: String =
                buildString {
                    if (totalBytes != null && totalBytes > 0) {
                        append("${formatBytes(downloadedBytes)} / ${formatBytes(totalBytes)}")
                    } else {
                        append(formatBytes(downloadedBytes))
                    }
                    if (bytesPerSecond > 0) append("（${formatBytes(bytesPerSecond)}/s）")
                }
        }
    }

    data class RemoteUpdate(
        val versionName: String,
        val changelog: String,
        val versions: List<RemoteUpdate> = emptyList(),
    ) {
        val displayChangelog: String
            get() = changelog.ifBlank { "暂无更新日志" }
    }

    fun markStarted(nowMs: Long = System.currentTimeMillis()) {
        lastStartedAtMs = nowMs
    }

    fun cooldownLeftMs(nowMs: Long = System.currentTimeMillis()): Long {
        val last = lastStartedAtMs
        val left = (last + COOLDOWN_MS) - nowMs
        return left.coerceAtLeast(0)
    }

    suspend fun fetchLatestUpdate(
        includeBeta: Boolean = BiliClient.prefs.includeBetaUpdates,
    ): RemoteUpdate {
        return withContext(Dispatchers.IO) {
            var lastError: Throwable? = null
            val maxAttempts = 3
            for (attempt in 1..maxAttempts) {
                ensureActive()
                try {
                    val candidates = try {
                        val releases = JSONArray(fetchReleases("$RELEASES_API?per_page=100"))
                        val page = releaseCandidates(releases, includeBeta)
                        if (releases.length() == 100 && page.none { !it.versionName.contains("-") }) {
                            page + releaseCandidates(JSONArray().put(org.json.JSONObject(fetchReleases("$RELEASES_API/latest"))), false)
                        } else page
                    } catch (e: IOException) {
                        // Shared networks often exhaust GitHub's anonymous REST quota.
                        ensureActive()
                        fetchFromFeed(includeBeta)
                    }
                    val sorted = candidates.sortedWith { a, b ->
                        compareVersion(parseVersion(b.versionName)!!, parseVersion(a.versionName)!!)
                    }
                    check(sorted.isNotEmpty()) { "未找到可安装的版本" }
                    return@withContext sorted.first().copy(versions = sorted)
                } catch (t: Throwable) {
                    if (t is CancellationException) throw t
                    lastError = t
                    val shouldRetry =
                        attempt < maxAttempts &&
                            (t is IOException || t.message?.startsWith("HTTP ") == true)
                    if (!shouldRetry) throw t
                    delay(400L * attempt)
                }
            }
            throw lastError ?: IllegalStateException("fetch latest version failed")
        }
    }

    private fun fetchReleases(url: String): String {
        val req =
            Request.Builder()
                .url(url)
                .header("Cache-Control", "no-cache")
                .get()
                .build()
        val call = okHttp.newCall(req)
        val res = call.execute()
        res.use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code} ${r.message}")
            val body = r.body ?: error("empty body")
            return body.string()
        }
    }

    private fun fetchFromFeed(includeBeta: Boolean): List<RemoteUpdate> {
        val entries = feedCandidates(fetchReleases("$RELEASES_PAGE.atom"), includeBeta)
        for (entry in entries) {
            val assets = fetchReleases("$RELEASES_PAGE/expanded_assets/v${entry.versionName}")
            val path = apkUrlFor(entry.versionName).removePrefix("https://github.com")
            if (!assets.contains("href=\"$path\"")) continue
            val notes = HtmlCompat.fromHtml(entry.changelog, HtmlCompat.FROM_HTML_MODE_COMPACT)
            return listOf(entry.copy(changelog = notes.toString().trim()))
        }
        error("未找到可安装的版本")
    }

    internal fun feedCandidates(xml: String, includeBeta: Boolean): List<RemoteUpdate> {
        require(!xml.contains("<!DOCTYPE", ignoreCase = true))
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(xml.byteInputStream())
        val entries = document.getElementsByTagName("entry")
        return (0 until entries.length).mapNotNull { index ->
            val entry = entries.item(index) as Element
            val tag = entry.getElementsByTagName("id").item(0)?.textContent?.substringAfterLast('/')
                ?: return@mapNotNull null
            if (!tag.startsWith("v")) return@mapNotNull null
            val version = tag.drop(1)
            if (parseVersion(version) == null || (!includeBeta && version.contains("-"))) return@mapNotNull null
            RemoteUpdate(version, entry.getElementsByTagName("content").item(0)?.textContent.orEmpty())
        }.sortedWith { a, b -> compareVersion(parseVersion(b.versionName)!!, parseVersion(a.versionName)!!) }
    }

    internal fun releaseCandidates(releases: JSONArray, includeBeta: Boolean): List<RemoteUpdate> {
        return buildList {
            for (i in 0 until releases.length()) {
                val release = releases.optJSONObject(i) ?: continue
                if (release.optBoolean("draft")) continue
                val tag = release.optString("tag_name")
                if (!tag.startsWith("v")) continue
                val version = tag.drop(1)
                if (parseVersion(version) == null) continue
                val beta = version.contains("-beta.")
                if (beta != release.optBoolean("prerelease") || (beta && !includeBeta)) continue
                val assets = release.optJSONArray("assets") ?: continue
                val expected = apkUrlFor(version)
                if ((0 until assets.length()).none { index ->
                        val asset = assets.optJSONObject(index) ?: return@none false
                        asset.optString("browser_download_url") == expected &&
                            asset.optString("state") == "uploaded" && asset.optLong("size") > 0
                    }) continue
                val notes = if (release.isNull("body")) "" else release.optString("body")
                add(RemoteUpdate(version, notes.trim()))
            }
        }
    }

    fun apkUrlFor(versionName: String): String {
        val cleanVersion = versionName.trim().removePrefix("v")
        return "$RELEASE_DOWNLOAD_BASE_URL/v$cleanVersion/blbl-android-$cleanVersion-release.apk"
    }

    fun isRemoteNewer(remoteVersionName: String, currentVersionName: String = BuildConfig.VERSION_NAME): Boolean {
        val remote = parseVersion(remoteVersionName) ?: return false
        val current = parseVersion(currentVersionName) ?: return remoteVersionName.trim() != currentVersionName.trim()
        return compareVersion(remote, current) > 0
    }

    suspend fun downloadApkToCache(
        context: Context,
        url: String,
        onProgress: (Progress) -> Unit,
    ): File {
        onProgress(Progress.Connecting)

        val dir = File(context.cacheDir, "test_update").apply { mkdirs() }
        val part = File(dir, "update.apk.part")
        val target = File(dir, "update.apk")
        runCatching { part.delete() }
        runCatching { target.delete() }

        val req = Request.Builder().url(url).get().build()
        val call = okHttp.newCall(req)
        val res = call.await()
        res.use { r ->
            check(r.isSuccessful) { "HTTP ${r.code} ${r.message}" }
            val body = r.body ?: error("empty body")
            val total = body.contentLength().takeIf { it > 0 }
            withContext(Dispatchers.IO) {
                body.byteStream().use { input ->
                    FileOutputStream(part).use { output ->
                        val buf = ByteArray(32 * 1024)
                        var downloaded = 0L

                        var lastEmitAtMs = 0L
                        var speedAtMs = System.currentTimeMillis()
                        var speedBytes = 0L
                        var bytesPerSecond = 0L

                        while (true) {
                            ensureActive()
                            val read = input.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                            downloaded += read

                            // Speed estimate (1s window)
                            speedBytes += read
                            val nowMs = System.currentTimeMillis()
                            val speedElapsedMs = nowMs - speedAtMs
                            if (speedElapsedMs >= 1_000) {
                                bytesPerSecond = (speedBytes * 1_000L / speedElapsedMs.coerceAtLeast(1)).coerceAtLeast(0)
                                speedBytes = 0L
                                speedAtMs = nowMs
                            }

                            // UI progress: at most 5 updates per second.
                            if (nowMs - lastEmitAtMs >= 200) {
                                lastEmitAtMs = nowMs
                                onProgress(Progress.Downloading(downloadedBytes = downloaded, totalBytes = total, bytesPerSecond = bytesPerSecond))
                            }
                        }
                        output.fd.sync()
                    }
                }
            }
        }

        check(part.exists() && part.length() > 0) { "downloaded file is empty" }
        check(part.renameTo(target)) { "rename failed" }
        return target
    }

    fun installApk(context: Context, apkFile: File) {
        val uri = installUriFor(context, apkFile)
        val intent =
            Intent(Intent.ACTION_VIEW).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        grantInstallerReadPermissions(context, intent, uri)
        context.startActivity(intent)
    }

    @SuppressLint("SetWorldReadable")
    private fun installUriFor(context: Context, apkFile: File): Uri {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val authority = "${context.packageName}.fileprovider"
            FileProvider.getUriForFile(context, authority, apkFile)
        } else {
            apkFile.setReadable(true, false)
            Uri.fromFile(apkFile)
        }
    }

    @Suppress("DEPRECATION")
    private fun grantInstallerReadPermissions(
        context: Context,
        intent: Intent,
        uri: Uri,
    ) {
        if (uri.scheme != "content") return

        val installers =
            context.packageManager.queryIntentActivities(
                intent,
                PackageManager.MATCH_DEFAULT_ONLY,
            )
        for (installer in installers) {
            val packageName = installer.activityInfo?.packageName ?: continue
            context.grantUriPermission(packageName, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun formatBytes(bytes: Long): String {
        val b = bytes.coerceAtLeast(0)
        if (b < 1024) return "${b}B"
        val kb = b / 1024.0
        if (kb < 1024) return String.format(Locale.US, "%.1fKB", kb)
        val mb = kb / 1024.0
        if (mb < 1024) return String.format(Locale.US, "%.1fMB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2fGB", gb)
    }

    private val versionPattern = Regex("""v?(0|[1-9][0-9]?)\.(0|[1-9][0-9]?)\.(0|[1-9][0-9]?)(?:-beta\.([1-9][0-9]{0,2}))?""")

    private fun parseVersion(raw: String): List<Int>? {
        val parts = versionPattern.matchEntire(raw.trim())?.groupValues ?: return null
        val stage = parts[4].ifEmpty { "999" }.toInt()
        if (stage == 999 && parts[4].isNotEmpty()) return null
        return listOf(parts[1].toInt(), parts[2].toInt(), parts[3].toInt(), stage)
    }

    private fun compareVersion(a: List<Int>, b: List<Int>): Int {
        for (i in a.indices) {
            if (a[i] != b[i]) return a[i].compareTo(b[i])
        }
        return 0
    }
}
