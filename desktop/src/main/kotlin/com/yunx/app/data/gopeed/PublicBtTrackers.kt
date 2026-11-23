package com.yunx.app.data.gopeed

import com.yunx.app.AppContext
import com.yunx.app.data.network.HttpClients
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URI
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.TimeUnit

/** 公开 BT 订阅。请求只获取 Tracker 地址列表，种子内容由下载引擎自行处理。 */
internal object PublicBtTrackers {
    private val subscriptions = listOf(
        "https://raw.githubusercontent.com/ngosang/trackerslist/master/trackers_best.txt",
        "https://ngosang.github.io/trackerslist/trackers_all_https.txt",
        "https://cf.trackerslist.com/best.txt"
    )
    private const val MAX_BYTES = 64 * 1024
    private const val ADDRESS_LIMIT = 48
    private val refreshInterval = TimeUnit.HOURS.toMillis(24)
    private val retryInterval = TimeUnit.MINUTES.toMillis(30)
    private val lock = Mutex()
    private var lastAttempt = 0L
    private val cache = File(AppContext.filesDir, "public-bt-trackers.json")

    data class Snapshot(val updatedAt: Long = 0, val addresses: List<String> = emptyList())

    private val snapshot = MutableStateFlow(load())
    val updates = snapshot.asStateFlow()

    private val original by lazy { loadBundled("/public-bt-trackers-base.txt") }
    val bundled by lazy { loadBundled("/public-bt-trackers.txt") }

    fun defaults(): List<String> = candidates(snapshot.value.addresses)

    // 订阅更新补充原有来源。即使刷新结果已达到条数上限，也保留原有列表。
    internal fun candidates(refreshed: List<String>): List<String> =
        (original + refreshed + bundled).distinct().take(ADDRESS_LIMIT)

    private fun loadBundled(resource: String): List<String> =
        PublicBtTrackers::class.java.getResourceAsStream(resource)
            ?.bufferedReader()?.use { parse(it.readText()) }.orEmpty()

    /** 首次建公开 BT 任务时短时尝试；断网时继续使用最近的缓存和随包列表。 */
    suspend fun refresh(force: Boolean = false): Boolean = lock.withLock {
        val now = System.currentTimeMillis()
        if (!force && now - snapshot.value.updatedAt in 0 until refreshInterval) return@withLock true
        if (!force && now - lastAttempt in 0 until retryInterval) return@withLock false
        lastAttempt = now
        val client = HttpClients.apiClient().newBuilder()
            .callTimeout(3500, TimeUnit.MILLISECONDS)
            .followSslRedirects(false)
            .build()
        val addresses = coroutineScope {
            subscriptions.map { url ->
                async(Dispatchers.IO) {
                    runCatching {
                        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                            if (!response.isSuccessful) return@use emptyList()
                            val bytes = response.body?.byteStream()?.readNBytes(MAX_BYTES + 1) ?: return@use emptyList()
                            if (bytes.size > MAX_BYTES) emptyList() else parse(bytes.decodeToString())
                        }
                    }.getOrDefault(emptyList())
                }
            }.awaitAll().flatten().distinct().take(ADDRESS_LIMIT)
        }
        if (addresses.isEmpty()) return@withLock false
        val next = Snapshot(now, addresses)
        withContext(Dispatchers.IO) { save(next) }
        snapshot.value = next
        true
    }

    internal fun parse(text: String): List<String> = text.lineSequence()
        .map(String::trim)
        .filter(::isPublicAddress)
        .distinct()
        .take(ADDRESS_LIMIT)
        .toList()

    private fun isPublicAddress(line: String): Boolean {
        if (line.length !in 12..512) return false
        val uri = runCatching { URI(line) }.getOrNull() ?: return false
        val host = uri.host?.lowercase()?.trimEnd('.') ?: return false
        return uri.scheme in setOf("udp", "http", "https", "ws", "wss") &&
            uri.userInfo == null && uri.rawQuery == null && uri.fragment == null &&
            (uri.port == -1 && uri.scheme != "udp" || uri.port in 1..65535) &&
            host.contains('.') && host.substringAfterLast('.').any(Char::isLetter) &&
            host.substringAfterLast('.') !in setOf("local", "localhost", "internal", "test", "invalid", "i2p", "onion", "lan")
    }

    private fun load(): Snapshot = runCatching {
        if (cache.length() !in 1L..MAX_BYTES.toLong()) return@runCatching Snapshot()
        val json = JSONObject(cache.readText())
        val entries = json.getJSONArray("addresses")
        val addresses = parse(List(entries.length()) { entries.getString(it) }.joinToString("\n"))
        if (addresses.isEmpty()) Snapshot() else Snapshot(json.getLong("updatedAt"), addresses)
    }.getOrDefault(Snapshot())

    private fun save(candidate: Snapshot) = runCatching {
        cache.parentFile.mkdirs()
        val temporary = Files.createTempFile(cache.parentFile.toPath(), "bt-trackers-", ".json")
        try {
            val json = JSONObject().put("updatedAt", candidate.updatedAt).put("addresses", JSONArray(candidate.addresses))
            Files.writeString(temporary, json.toString())
            Files.move(temporary, cache.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(temporary)
        }
    }
}
