package com.r2modman.android.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

class ThunderstoreApi(private val cacheDir: File) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .callTimeout(180, TimeUnit.SECONDS)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private data class CachedList(val at: Long, val packages: List<TsPackage>)

    private val memo = mutableMapOf<String, CachedList>()

    /** Community package list. Cached in memory for 10 minutes like r2modman does. */
    suspend fun packages(community: String, force: Boolean = false): List<TsPackage> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val cached = memo[community]
        if (!force && cached != null && now - cached.at < 10 * 60_000L) return@withContext cached.packages
        val text = get("https://thunderstore.io/c/$community/api/v1/package/")
        val list = json.decodeFromString<List<TsPackage>>(text)
        memo[community] = CachedList(now, list)
        list
    }

    /** Full package detail (all versions + dependencies) via the experimental endpoint. */
    suspend fun packageDetail(namespace: String, name: String): TsPackage? = withContext(Dispatchers.IO) {
        runCatching {
            val text = get("https://thunderstore.io/api/experimental/package/$namespace/$name/")
            json.decodeFromString<PackageDetailDto>(text).toPackage(namespace, name)
        }.getOrNull()
    }

    suspend fun download(url: String, destination: File): File = withContext(Dispatchers.IO) {
        if (url.isBlank()) throw IOException("Package has no download URL")
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Download failed: HTTP ${response.code}")
            val body = response.body ?: throw IOException("Empty response body")
            destination.parentFile?.mkdirs()
            body.byteStream().use { input ->
                destination.outputStream().use { output -> input.copyTo(output) }
            }
        }
        destination
    }

    private fun get(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code} from $url")
            return response.body?.string() ?: throw IOException("Empty response from $url")
        }
    }

    @Serializable
    private data class PackageDetailDto(
        val latest: TsVersion? = null,
        val versions: List<TsVersion> = emptyList(),
        @SerialName("package_url") val packageUrl: String = "",
    ) {
        fun toPackage(namespace: String, name: String): TsPackage {
            val latestVersion = latest ?: versions.lastOrNull { it.isActive } ?: versions.lastOrNull()
            return TsPackage(
                name = name,
                fullName = "$namespace-$name",
                owner = namespace,
                packageUrl = packageUrl,
                dateUpdated = latestVersion?.dateCreated.orEmpty(),
                totalDownloads = versions.maxOfOrNull { it.downloads } ?: 0L,
                versions = versions,
            )
        }
    }

    companion object {
        private const val USER_AGENT = "r2modman-android/0.1.0"
    }
}
