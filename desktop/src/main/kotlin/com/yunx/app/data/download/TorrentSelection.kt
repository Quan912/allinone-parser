package com.yunx.app.data.download

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.HexFormat

data class TorrentSelection(val fileDigest: String, val indices: List<Int>) {
    init {
        require(fileDigest.isNotBlank() && indices.isNotEmpty() && indices.all { it >= 0 })
    }

    internal fun encode(): String = JSONObject()
        .put("fileDigest", fileDigest)
        .put("indices", JSONArray(indices))
        .toString()

    companion object {
        internal fun decode(value: String): TorrentSelection? {
            if (value.isEmpty()) return null // 旧任务沿用整包下载。
            val json = JSONObject(value)
            val indices = json.getJSONArray("indices")
            return TorrentSelection(json.getString("fileDigest"), List(indices.length()) { indices.getInt(it) })
        }
    }
}

internal data class TorrentFile(val index: Int, val path: String, val size: Long)

internal data class TorrentPreview(val name: String, val files: List<TorrentFile>, val fileDigest: String)

internal fun torrentFileDigest(path: String): String {
    val file = File(path)
    require(file.isFile) { "找不到种子文件，请重新选择" }
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().buffered().use { stream ->
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val count = stream.read(buffer)
            if (count == -1) break
            digest.update(buffer, 0, count)
        }
    }
    return HexFormat.of().formatHex(digest.digest())
}
