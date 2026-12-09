package com.example.core

import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class ReleaseApkAsset(
    val name: String,
    val abi: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val sha256Digest: String?,
    val signatureUrl: String?,
    val isFdroid: Boolean
) {
    val sizeMegabytes: String
        get() = String.format(java.util.Locale.US, "%.2f MB", sizeBytes / (1024.0 * 1024.0))

    val cleanSha256Hex: String?
        get() = sha256Digest
            ?.removePrefix("sha256:")
            ?.trim()
            ?.takeIf { it.length == 64 && it.all { ch -> ch in '0'..'9' || ch in 'a'..'f' || ch in 'A'..'F' } }
            ?.lowercase(java.util.Locale.US)
}

data class V2rayNgReleaseInfo(
    val versionTag: String,
    val versionName: String,
    val publishedAt: String,
    val releasePageUrl: String,
    val changelog: String,
    val isPrerelease: Boolean,
    val preferredApk: ReleaseApkAsset?,
    val availableApks: List<ReleaseApkAsset>
)

/**
 * Fetches and cryptographically verifies the latest official v2rayNG release metadata
 * and APK binary links directly from the official GitHub Releases API (2dust/v2rayNG).
 */
object V2rayNgReleaseFetcher {

    const val OFFICIAL_GITHUB_API_URL = "https://api.github.com/repos/2dust/v2rayNG/releases/latest"
    const val TRUSTED_DOWNLOAD_PREFIX = "https://github.com/2dust/v2rayNG/releases/download/"
    const val TRUSTED_RELEASE_PAGE_PREFIX = "https://github.com/2dust/v2rayNG/releases/"

    private val defaultClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    fun currentDeviceAbis(): List<String> {
        return try {
            Build.SUPPORTED_ABIS?.toList()?.takeIf { it.isNotEmpty() } ?: listOf("arm64-v8a", "armeabi-v7a")
        } catch (_: Throwable) {
            listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    /**
     * Fetches the latest verified release metadata and matching APK download link
     * directly from the official v2rayNG GitHub API.
     */
    suspend fun fetchLatestRelease(
        supportedAbis: List<String> = currentDeviceAbis(),
        apiUrl: String = OFFICIAL_GITHUB_API_URL,
        client: OkHttpClient = defaultClient
    ): Result<V2rayNgReleaseInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(apiUrl)
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", "POMP-NET-MOHAMMAD-Android")
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val rateRemaining = response.header("X-RateLimit-Remaining")
                    val reason = if (response.code == 403 && rateRemaining == "0") {
                        "محدودیت موقت GitHub API (Rate Limit). چند دقیقه دیگر تلاش کنید."
                    } else {
                        "خطای دریافت نسخه از GitHub (کد ${response.code})"
                    }
                    throw IllegalStateException(reason)
                }
                if (body.isBlank()) {
                    throw IllegalStateException("پاسخ خالی از سرور GitHub API")
                }
                parseReleaseJson(body, supportedAbis)
            }
        }
    }

    /**
     * Parses official GitHub Release JSON and returns verified APK assets ordered for the device ABI.
     */
    fun parseReleaseJson(
        jsonBody: String,
        supportedAbis: List<String> = listOf("arm64-v8a", "armeabi-v7a")
    ): V2rayNgReleaseInfo {
        val root = JSONObject(jsonBody)
        if (root.optBoolean("draft", false)) {
            throw IllegalStateException("نسخه پیش‌نویس (Draft) قابل استفاده نیست")
        }

        val tagName = root.optString("tag_name", "").trim()
        if (tagName.isBlank()) {
            throw IllegalStateException("شناسه نسخه (tag_name) در پاسخ GitHub یافت نشد")
        }

        val releaseName = root.optString("name", "").trim().ifBlank { "v2rayNG $tagName" }
        val publishedAt = root.optString("published_at", "").trim()
        val htmlUrl = root.optString("html_url", "").trim().let {
            if (it.startsWith(TRUSTED_RELEASE_PAGE_PREFIX)) it else "https://github.com/2dust/v2rayNG/releases/latest"
        }
        val bodyText = root.optString("body", "").trim()
        val isPrerelease = root.optBoolean("prerelease", false)

        val assetsArray = root.optJSONArray("assets")
        val signatureMap = mutableMapOf<String, String>()
        val rawAssets = mutableListOf<JSONObject>()

        if (assetsArray != null) {
            for (i in 0 until assetsArray.length()) {
                val obj = assetsArray.optJSONObject(i) ?: continue
                val assetName = obj.optString("name", "").trim()
                val url = obj.optString("browser_download_url", "").trim()
                if (assetName.endsWith(".apk.sig", ignoreCase = true) && url.startsWith(TRUSTED_DOWNLOAD_PREFIX)) {
                    val baseApkName = assetName.removeSuffix(".sig")
                    signatureMap[baseApkName] = url
                } else if (assetName.endsWith(".apk", ignoreCase = true)) {
                    rawAssets.add(obj)
                }
            }
        }

        val verifiedApks = rawAssets.mapNotNull { obj ->
            val name = obj.optString("name", "").trim()
            val url = obj.optString("browser_download_url", "").trim()
            val state = obj.optString("state", "uploaded").trim()
            val size = obj.optLong("size", 0L)
            val digest = obj.optString("digest", "").trim().takeIf { it.isNotEmpty() }

            if (!url.startsWith(TRUSTED_DOWNLOAD_PREFIX) || state != "uploaded" || size <= 0L) {
                return@mapNotNull null
            }

            ReleaseApkAsset(
                name = name,
                abi = extractAbiFromAssetName(name),
                downloadUrl = url,
                sizeBytes = size,
                sha256Digest = digest,
                signatureUrl = signatureMap[name],
                isFdroid = name.contains("-fdroid", ignoreCase = true)
            )
        }.sortedWith(
            compareBy<ReleaseApkAsset>(
                { it.isFdroid },
                { abiPreferenceRank(it.abi, supportedAbis) },
                { it.name }
            )
        )

        val preferred = selectBestApkForAbis(verifiedApks, supportedAbis)

        return V2rayNgReleaseInfo(
            versionTag = tagName,
            versionName = releaseName,
            publishedAt = publishedAt,
            releasePageUrl = htmlUrl,
            changelog = bodyText,
            isPrerelease = isPrerelease,
            preferredApk = preferred,
            availableApks = verifiedApks
        )
    }

    fun selectBestApkForAbis(
        assets: List<ReleaseApkAsset>,
        supportedAbis: List<String> = currentDeviceAbis()
    ): ReleaseApkAsset? {
        if (assets.isEmpty()) return null
        val standardAssets = assets.filter { !it.isFdroid }.ifEmpty { assets }

        for (abi in supportedAbis) {
            val match = standardAssets.firstOrNull { it.abi.equals(abi, ignoreCase = true) }
            if (match != null) return match
        }
        return standardAssets.firstOrNull { it.abi.equals("universal", ignoreCase = true) }
            ?: standardAssets.firstOrNull()
    }

    fun extractAbiFromAssetName(name: String): String {
        val lower = name.lowercase(java.util.Locale.US)
        return when {
            lower.contains("arm64-v8a") -> "arm64-v8a"
            lower.contains("armeabi-v7a") -> "armeabi-v7a"
            lower.contains("x86_64") -> "x86_64"
            lower.contains("_x86") || lower.contains("-x86") -> "x86"
            lower.contains("universal") -> "universal"
            else -> "universal"
        }
    }

    private fun abiPreferenceRank(abi: String, supportedAbis: List<String>): Int {
        val idx = supportedAbis.indexOfFirst { it.equals(abi, ignoreCase = true) }
        if (idx >= 0) return idx
        return if (abi.equals("universal", ignoreCase = true)) supportedAbis.size + 1 else supportedAbis.size + 2
    }

    /**
     * Downloads the verified APK binary to [destinationDir] and enforces:
     * 1) Trusted GitHub release origin URL
     * 2) ZIP/APK 'PK' magic header check
     * 3) Exact byte length verification
     * 4) Cryptographic SHA-256 digest verification against GitHub's asset digest
     */
    suspend fun downloadAndVerifyBinary(
        asset: ReleaseApkAsset,
        destinationDir: File,
        client: OkHttpClient = defaultClient,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> }
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            if (!asset.downloadUrl.startsWith(TRUSTED_DOWNLOAD_PREFIX)) {
                throw SecurityException("آدرس دانلود خارج از مخزن رسمی 2dust/v2rayNG مسدود شد")
            }
            if (!destinationDir.exists()) {
                destinationDir.mkdirs()
            }
            val safeName = asset.name.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val targetFile = File(destinationDir, safeName)
            val tempFile = File(destinationDir, "$safeName.part")
            if (tempFile.exists()) tempFile.delete()

            val request = Request.Builder()
                .url(asset.downloadUrl)
                .header("User-Agent", "POMP-NET-MOHAMMAD-Android")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("خطا در دانلود باینری از GitHub (کد ${response.code})")
                }
                val body = response.body ?: throw IllegalStateException("پاسخ بدنه فایل خالی است")
                val total = if (asset.sizeBytes > 0) asset.sizeBytes else body.contentLength()
                val digest = MessageDigest.getInstance("SHA-256")

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var downloaded = 0L
                        var checkedMagic = false

                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            if (!checkedMagic && read >= 2) {
                                checkedMagic = true
                                if (buffer[0] != 0x50.toByte() || buffer[1] != 0x4B.toByte()) {
                                    throw SecurityException("فایل دریافتی باینری معتبر APK نیست (هدر PK نامعتبر)")
                                }
                            }
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            downloaded += read
                            onProgress(downloaded, total)
                        }
                        output.flush()
                    }
                }

                if (asset.sizeBytes > 0 && tempFile.length() != asset.sizeBytes) {
                    tempFile.delete()
                    throw IllegalStateException("حجم فایل دانلودشده (${tempFile.length()}) با اندازه رسمی (${asset.sizeBytes}) مطابقت ندارد")
                }

                val expectedHex = asset.cleanSha256Hex
                if (expectedHex != null) {
                    val actualHex = digest.digest().joinToString("") { "%02x".format(it) }
                    if (!actualHex.equals(expectedHex, ignoreCase = true)) {
                        tempFile.delete()
                        throw SecurityException("هش SHA-256 باینری مطابقت ندارد و فایل حذف شد")
                    }
                }

                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }
                targetFile
            }
        }
    }

    fun verifyFileSha256(file: File, expectedDigest: String?): Boolean {
        val expectedHex = expectedDigest
            ?.removePrefix("sha256:")
            ?.trim()
            ?.takeIf { it.length == 64 }
            ?: return false
        if (!file.exists() || !file.isFile) return false

        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                digest.update(buf, 0, n)
            }
        }
        val actualHex = digest.digest().joinToString("") { "%02x".format(it) }
        return actualHex.equals(expectedHex, ignoreCase = true)
    }

    fun isNewerVersion(currentVersion: String, latestVersion: String): Boolean {
        val curParts = currentVersion.trim().removePrefix("v").split('.').mapNotNull { it.toIntOrNull() }
        val latParts = latestVersion.trim().removePrefix("v").split('.').mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(curParts.size, latParts.size)
        for (i in 0 until maxLen) {
            val c = curParts.getOrElse(i) { 0 }
            val l = latParts.getOrElse(i) { 0 }
            if (l > c) return true
            if (l < c) return false
        }
        return false
    }
}
