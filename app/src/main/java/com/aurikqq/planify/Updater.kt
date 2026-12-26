package com.aurikqq.planify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.round

private val updateClient by lazy { OkHttpClient.Builder().callTimeout(2, TimeUnit.MINUTES).build() }
private val updateCheckLock = Mutex()
private val updateFileLock = Mutex()
private val lastVersionCheck = mutableMapOf<Boolean, Pair<Long, String>>()

private fun downloadedUpdateFile(context: Context): File? =
    context.getExternalFilesDir(null)?.let { File(it, "update.apk") }

internal suspend fun findDownloadedUpdate(context: Context): File? = withContext(Dispatchers.IO) {
    updateFileLock.withLock {
        downloadedUpdateFile(context)?.takeIf { isCompatibleUpdate(context, it) }
    }
}

class UpdateInstalledReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateFileLock.withLock {
                    val apk = downloadedUpdateFile(context) ?: return@withLock
                    val versionComparison = compareUpdateVersion(context, apk) ?: return@withLock
                    if (versionComparison <= 0 && !apk.delete()) {
                        Log.w("Updater", "Could not delete the installed update APK")
                    }
                }
            } catch (e: PackageManager.NameNotFoundException) {
                Log.w("Updater", "Could not verify the installed version", e)
            } catch (e: SecurityException) {
                Log.w("Updater", "Could not access the downloaded APK", e)
            } finally {
                result.finish()
            }
        }
    }
}

suspend fun getLatestVersion(includePrereleases: Boolean = false): String = updateCheckLock.withLock {
    val now = android.os.SystemClock.elapsedRealtime()
    lastVersionCheck[includePrereleases]?.let { (time, tag) ->
        if (now - time < 5 * 60_000L) return@withLock tag
    }
    fetchLatestVersion(includePrereleases).also { lastVersionCheck[includePrereleases] = now to it }
}

private suspend fun fetchLatestVersion(includePrereleases: Boolean): String = withContext(Dispatchers.IO) {
    val client = updateClient
    if (includePrereleases) {
        val releases = Request.Builder()
            .url("https://api.github.com/repos/aurikqq/Planify/releases?per_page=30")
            .build()
        val newest = client.newCall(releases).execute().use { response ->
            if (!response.isSuccessful) null else {
                val list = JSONArray(response.body.string())
                var best = "0.0.0"
                for (index in 0 until list.length()) {
                    val release = list.getJSONObject(index)
                    if (release.optBoolean("draft")) continue
                    val tag = release.optString("tag_name")
                    val assets = release.optJSONArray("assets") ?: continue
                    val hasApk = (0 until assets.length()).any {
                        assets.getJSONObject(it).optString("name").endsWith(".apk", ignoreCase = true)
                    }
                    if (hasApk && isNewVersionAvailable(best, tag)) best = tag
                }
                best.takeUnless { it == "0.0.0" }
            }
        }
        if (newest != null) return@withContext newest
    }
    val request = Request.Builder()
        .url("https://api.github.com/repos/aurikqq/Planify/releases/latest")
        .build()

    client.newCall(request).execute().use { response ->
        if (response.isSuccessful) return@withContext JSONObject(response.body.string()).getString("tag_name")
        if (response.code != 403 && response.code != 429) throw IOException("Update request failed: ${response.code}")
    }

    val fallback = Request.Builder()
        .url("https://github.com/aurikqq/Planify/releases/latest")
        .build()
    client.newCall(fallback).execute().use { response ->
        if (!response.isSuccessful) throw IOException("Update request failed: ${response.code}")
        val path = response.request.url.pathSegments
        if (response.request.url.host != "github.com" || path.size != 5 ||
            path.take(4) != listOf("aurikqq", "Planify", "releases", "tag") || path[4].isBlank()
        ) throw IOException("Latest release was not found")
        path[4]
    }
}

suspend fun downloadApk(context: Context, onProgress: (Float) -> Unit): File =
    withContext(Dispatchers.IO) {
        val tag = getLatestVersion(isPrereleaseVersion(getCurrentVersion(context).orEmpty()))
        val api = okhttp3.HttpUrl.Builder().scheme("https").host("api.github.com")
            .addPathSegments("repos/aurikqq/Planify/releases/tags").addPathSegment(tag).build()
        val request = Request.Builder().url(api).build()
        val candidates = updateClient.newCall(request).execute().use { response ->
            when {
                response.isSuccessful -> {
                    val assets = JSONObject(response.body.string()).getJSONArray("assets")
                    (0 until assets.length()).map { assets.getJSONObject(it) }.mapNotNull { asset ->
                        val name = asset.getString("name")
                        val url = asset.getString("browser_download_url")
                        if (name.endsWith(".apk", ignoreCase = true) &&
                            url.startsWith("https://github.com/aurikqq/Planify/releases/download/")) name to url else null
                    }
                }
                response.code in listOf(403, 429) -> null
                else -> throw IOException("Update request failed: ${response.code}")
            }
        } ?: run {
            val url = okhttp3.HttpUrl.Builder().scheme("https").host("github.com")
                .addPathSegments("aurikqq/Planify/releases/expanded_assets").addPathSegment(tag).build()
            val html = updateClient.newCall(Request.Builder().url(url).build()).execute().use { response ->
                if (!response.isSuccessful) throw IOException("Release assets request failed: ${response.code}")
                response.body.string()
            }
            Regex("""href="(/aurikqq/Planify/releases/download/[^"?#]+\.apk)"""")
                .findAll(html).map {
                    val path = it.groupValues[1]
                    path.substringAfterLast('/') to "https://github.com$path"
                }.toList()
        }
        if (candidates.isEmpty()) throw IOException("No APK asset found in release")

        val apk = downloadedUpdateFile(context) ?: throw IOException("No update storage")
        val temporary = File.createTempFile("planify-update-part-", ".apk", apk.parentFile)
        try {
            val ordered = candidates.distinct().sortedBy { (name, _) ->
                when {
                    name == "planify.apk" -> 0
                    name == "app-debug.apk" -> 1
                    else -> 2
                }
            }
            for ((_, url) in ordered) {
                val download = Request.Builder().url(url).build()
                updateClient.newCall(download).execute().use { response ->
                    if (!response.isSuccessful) throw IOException("APK download failed: ${response.code}")
                    val total = response.body.contentLength()
                    var bytesLoaded = 0L
                    var lastProgress = Int.MIN_VALUE
                    response.body.byteStream().use { input ->
                        FileOutputStream(temporary).use { output ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                ensureActive()
                                val count = input.read(buffer)
                                if (count < 0) break
                                output.write(buffer, 0, count)
                                bytesLoaded += count
                                val progress = if (total > 0L) (bytesLoaded * 100 / total).toInt().coerceIn(0, 99) else -1
                                if (progress != lastProgress) {
                                    lastProgress = progress
                                    withContext(Dispatchers.Main) { onProgress(progress.toFloat()) }
                                }
                            }
                        }
                    }
                    if (total > 0 && bytesLoaded != total) throw IOException("Incomplete APK")
                }
                if (isCompatibleUpdate(context, temporary)) {
                    updateFileLock.withLock {
                        java.nio.file.Files.move(temporary.toPath(), apk.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
                    }
                    return@withContext apk
                }
            }
            throw IncompatibleUpdateException()
        } finally {
            temporary.delete()
        }
    }

class IncompatibleUpdateException : IOException("No release APK has the installed package and signing certificate")

fun isCompatibleUpdate(context: Context, apk: File): Boolean =
    (compareUpdateVersion(context, apk) ?: 0) > 0

@Suppress("DEPRECATION")
private fun compareUpdateVersion(context: Context, apk: File): Int? {
    if (!apk.isFile) return null
    val manager = context.packageManager
    val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
    val installed = manager.getPackageInfo(context.packageName, flags)
    val candidate = manager.getPackageArchiveInfo(apk.absolutePath, flags) ?: return null
    fun version(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
    fun signers(info: PackageInfo) =
        if (Build.VERSION.SDK_INT >= 28) info.signingInfo?.apkContentsSigners.orEmpty().toSet()
        else info.signatures.orEmpty().toSet()
    val currentSigners = signers(installed)
    if (candidate.packageName != context.packageName || currentSigners.isEmpty() || signers(candidate) != currentSigners) {
        return null
    }
    return version(candidate).compareTo(version(installed))
}

fun installApk(context: Context, apk: File?): Boolean {
    if (apk == null || !isCompatibleUpdate(context, apk)) return false
    if (!context.packageManager.canRequestPackageInstalls()) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            "package:${context.packageName}".toUri()
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return false
    }

    val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", apk)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
    }
    context.startActivity(intent)
    return true
}

fun isPrereleaseVersion(version: String): Boolean = '-' in version.substringBefore('+')

private val compactPrerelease = Regex("(alpha|beta|rc)([0-9]+)", RegexOption.IGNORE_CASE)

fun isNewVersionAvailable(currentVersion: String, latestVersion: String): Boolean {
    fun parse(value: String): Pair<List<Int>, List<String>>? {
        val normalized = value.removePrefix("v").substringBefore('+')
        val main = normalized.substringBefore('-')
        val numbers = main.split('.').map { it.toIntOrNull() ?: return null }
        if (numbers.isEmpty() || numbers.any { it < 0 }) return null
        val suffix = if ('-' in normalized) normalized.substringAfter('-')
            .split('.').flatMap { identifier ->
                val compact = compactPrerelease.matchEntire(identifier)
                if (compact == null) listOf(identifier)
                else listOf(compact.groupValues[1].lowercase(java.util.Locale.ROOT), compact.groupValues[2])
            }
        else emptyList()
        if (suffix.any { it.isEmpty() || !it.all { c -> c.isLetterOrDigit() || c == '-' } }) return null
        return numbers to suffix
    }
    val current = parse(currentVersion) ?: return false
    val latest = parse(latestVersion) ?: return false
    for (index in 0 until maxOf(current.first.size, latest.first.size)) {
        val comparison = (latest.first.getOrElse(index) { 0 }).compareTo(current.first.getOrElse(index) { 0 })
        if (comparison != 0) return comparison > 0
    }
    if (current.second.isEmpty()) return false
    if (latest.second.isEmpty()) return true
    for (index in 0 until minOf(current.second.size, latest.second.size)) {
        val a = latest.second[index]
        val b = current.second[index]
        val an = a.takeIf { it.all { c -> c in '0'..'9' } }?.trimStart('0')?.ifEmpty { "0" }
        val bn = b.takeIf { it.all { c -> c in '0'..'9' } }?.trimStart('0')?.ifEmpty { "0" }
        val comparison = when {
            an != null && bn != null -> an.length.compareTo(bn.length).takeIf { it != 0 } ?: an.compareTo(bn)
            an != null -> -1
            bn != null -> 1
            else -> a.compareTo(b)
        }
        if (comparison != 0) return comparison > 0
    }
    return latest.second.size > current.second.size
}

fun getCurrentVersion(context: Context): String? {
    val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
    return packageInfo.versionName
}
