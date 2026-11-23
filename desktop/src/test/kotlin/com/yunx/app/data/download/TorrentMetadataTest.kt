package com.yunx.app.data.download

import java.nio.file.Files
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class TorrentMetadataTest {
    @Test
    fun v1PreservesTheFileIndicesAndPrefersUtf8Paths() {
        val preview = previewTorrent(
            "d4:infod5:filesl" +
                "d6:lengthi20e4:pathl5:z.txte10:path.utf-8l9:目录内7:另.txtee" +
                "d6:lengthi10e4:pathl5:a.txteee4:name4:Packee"
        )

        assertEquals("Pack", preview.name)
        assertEquals(listOf(TorrentFile(0, "目录内/另.txt", 20), TorrentFile(1, "a.txt", 10)), preview.files)
    }

    @Test
    fun v2HybridIndexesComeFromTheFileTreeInByteOrder() {
        val preview = previewTorrent(
            "d4:infod9:file treed" +
                "5:z.txtd0:d6:lengthi20eee" +
                "5:a.txtd0:d6:lengthi10eeee" +
                "5:filesld6:lengthi99e4:pathl7:paddingeee" +
                "12:meta versioni2e4:name4:Packee"
        )

        assertEquals(listOf(TorrentFile(0, "a.txt", 10), TorrentFile(1, "z.txt", 20)), preview.files)
    }

    @Test
    fun singleFileAndStoredSelectionRoundTrip() {
        val preview = previewTorrent("d4:infod6:lengthi42e4:name8:file.txtee")

        assertEquals(listOf(TorrentFile(0, "file.txt", 42)), preview.files)
        val selection = TorrentSelection(preview.fileDigest, listOf(0))
        assertEquals(selection, TorrentSelection.decode(selection.encode()))
        assertNull(TorrentSelection.decode(""))
        assertFailsWith<IllegalArgumentException> { TorrentSelection(preview.fileDigest, emptyList()) }
    }

    @Test
    fun malformedMetadataIsRejected() {
        assertFailsWith<IllegalArgumentException> { previewTorrent("d4:infod4:name10:cut") }
    }

    private fun previewTorrent(encoded: String): TorrentPreview {
        val path = Files.createTempFile("yunx-torrent-test", ".torrent")
        try {
            path.writeText(encoded)
            return readTorrentPreview(path.toString()).also {
                assertEquals(it.fileDigest, torrentFileDigest(path.toString()))
            }
        } finally {
            Files.deleteIfExists(path)
        }
    }
}
