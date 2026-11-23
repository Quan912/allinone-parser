package com.yunx.app.data.gopeed

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PublicBtTrackersTest {
    @Test
    fun subscriptionUsesPublicTrackerProtocolsAndPreservesOrder() {
        val udp = "udp://tracker.example.org:6969/announce"
        val https = "https://peers.example.org/announce"
        val feed = """
            # public tracker list
            $udp
            $https
            $udp
            http://127.0.0.1/announce
            http://router.local/announce
            http://user@tracker.example.org/announce
            https://private.example.org/announce?passkey=token
            udp://tracker.example.org/announce
            file:///tmp/tracker
        """.trimIndent()

        assertEquals(listOf(udp, https), PublicBtTrackers.parse(feed))
    }

    @Test
    fun bundledSourcesIncludeUdpAndHttpsWhenRefreshIsUnavailable() {
        val bundled = PublicBtTrackers.bundled
        assertTrue(bundled.size > 17)
        assertTrue(bundled.any { it.startsWith("udp://") })
        assertTrue(bundled.any { it.startsWith("https://") })
    }

    @Test
    fun oversizedFeedsAreCapped() {
        val feed = (1..100).joinToString("\n") { "udp://tracker$it.example.org:6969/announce" }
        val urls = PublicBtTrackers.parse(feed)

        assertEquals(48, urls.size)
        assertEquals("udp://tracker48.example.org:6969/announce", urls.last())
    }

    @Test
    fun replacingAFullSubscriptionKeepsOriginalTrackers() {
        val fallback = PublicBtTrackers.candidates(emptyList())
        val fresh = (1..48).map { "udp://tracker$it.example.org:6969/announce" }
        val refreshed = PublicBtTrackers.candidates(fresh)

        assertEquals(43, fallback.size)
        assertEquals(48, refreshed.size)
        assertEquals(fallback.take(17), refreshed.take(17))
        assertTrue("https://tracker.gbitt.info:443/announce" in refreshed)
        assertTrue(fresh.first() in refreshed)
    }
}
