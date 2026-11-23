package com.yunx.app.data.download

import java.io.File
import java.security.MessageDigest
import java.util.HexFormat

private const val MAX_METADATA_BYTES = 64 * 1024 * 1024
private const val MAX_NESTING = 128
private const val INVALID_TORRENT = "种子文件格式无效或不完整"

/** 在本地读取文件列表。Gopeed 的 resolve 会把种子加入 BT 客户端并提前绑定保存目录。 */
internal fun readTorrentPreview(path: String): TorrentPreview {
    val file = File(path)
    require(file.isFile) { "找不到种子文件，请重新选择" }
    val bytes = file.inputStream().buffered().use { it.readNBytes(MAX_METADATA_BYTES + 1) }
    require(bytes.size <= MAX_METADATA_BYTES) { "种子文件超过 64 MB，无法预览" }
    val info = (BencodeReader(bytes).read() as? BencodeDictionary)?.dictionary("info")
        ?: throw IllegalArgumentException(INVALID_TORRENT)
    val name = info.text("name.utf-8").ifEmpty { info.text("name") }
    val files = if (info.number("meta version") == 2L) {
        buildList { appendV2Files(info.dictionary("file tree"), emptyList(), this) }
    } else {
        val entries = info.list("files").orEmpty()
        if (entries.isEmpty()) {
            listOf(TorrentFile(0, name, info.fileSize()))
        } else {
            entries.mapIndexed { index, entry ->
                val metadata = entry as? BencodeDictionary ?: throw IllegalArgumentException(INVALID_TORRENT)
                val parts = metadata.list("path.utf-8").orEmpty().ifEmpty { metadata.list("path").orEmpty() }
                require(parts.isNotEmpty()) { INVALID_TORRENT }
                val relativePath = parts.joinToString("/") {
                    (it as? ByteArray)?.decodeToString() ?: throw IllegalArgumentException(INVALID_TORRENT)
                }
                TorrentFile(index, relativePath, metadata.fileSize())
            }
        }
    }
    require(files.isNotEmpty()) { "种子里没有可下载的文件" }
    val digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))
    return TorrentPreview(name, files, digest)
}

private fun appendV2Files(tree: BencodeDictionary, prefix: List<String>, files: MutableList<TorrentFile>) {
    val children = tree.keys.filter(String::isNotEmpty).sorted()
    if (children.isEmpty()) {
        require(prefix.isNotEmpty()) { INVALID_TORRENT }
        files.add(TorrentFile(files.size, prefix.joinToString("/"), tree.dictionary("").fileSize()))
    } else {
        // Gopeed 按原始字节排序遍历 v2 文件树，索引必须和引擎一致。
        for (key in children) {
            val segment = key.toByteArray(Charsets.ISO_8859_1).decodeToString()
            appendV2Files(tree.dictionary(key), prefix + segment, files)
        }
    }
}

private class BencodeDictionary(private val values: Map<String, Any>) {
    val keys: Set<String> get() = values.keys

    fun dictionary(key: String): BencodeDictionary = values[key] as? BencodeDictionary
        ?: throw IllegalArgumentException(INVALID_TORRENT)

    fun list(key: String): List<*>? = values[key] as? List<*>
    fun text(key: String): String = (values[key] as? ByteArray)?.decodeToString().orEmpty()
    fun number(key: String): Long? = values[key] as? Long
    fun fileSize(): Long = number("length")?.takeIf { it >= 0 }
        ?: throw IllegalArgumentException(INVALID_TORRENT)
}

private class BencodeReader(private val bytes: ByteArray) {
    private var position = 0

    fun read(depth: Int = 0): Any {
        require(depth <= MAX_NESTING) { INVALID_TORRENT }
        return when (peek()) {
            'd' -> {
                position++
                val values = buildMap {
                    while (peek() != 'e') {
                        val key = readBytes().toString(Charsets.ISO_8859_1)
                        require(!containsKey(key)) { INVALID_TORRENT }
                        put(key, read(depth + 1))
                    }
                }
                position++
                BencodeDictionary(values)
            }
            'l' -> {
                position++
                val values = buildList {
                    while (peek() != 'e') add(read(depth + 1))
                }
                position++
                values
            }
            'i' -> {
                position++
                readNumber('e', allowNegative = true)
            }
            in '0'..'9' -> readBytes()
            else -> throw IllegalArgumentException(INVALID_TORRENT)
        }
    }

    private fun peek(): Char = bytes.getOrNull(position)?.toInt()?.toChar()
        ?: throw IllegalArgumentException(INVALID_TORRENT)

    private fun readBytes(): ByteArray {
        val length = readNumber(':')
        require(length <= bytes.size - position) { INVALID_TORRENT }
        val end = position + length.toInt()
        return bytes.copyOfRange(position, end).also { position = end }
    }

    private fun readNumber(terminator: Char, allowNegative: Boolean = false): Long {
        val start = position
        if (allowNegative && peek() == '-') position++
        while (peek() in '0'..'9') {
            position++
            require(position - start <= 20) { INVALID_TORRENT }
        }
        require(peek() == terminator) { INVALID_TORRENT }
        val value = bytes.decodeToString(start, position).toLongOrNull()
            ?: throw IllegalArgumentException(INVALID_TORRENT)
        position++
        return value
    }
}
