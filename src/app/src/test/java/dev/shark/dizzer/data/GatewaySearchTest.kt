package dev.shark.dizzer.data

import dev.shark.dizzer.backend.SearchLabels
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GatewaySearchTest {
    private val labels = SearchLabels(
        artist = "Artist",
        album = "Album",
        playlist = "Playlist",
    )

    @Test
    fun unknownSearchSectionsAllowTheBackendFallback() {
        val raw = """{"data":{"searchV2":{"newSection":{"items":[]}}}}"""

        assertNull(GatewaySearch.parse(raw, labels))
    }

    @Test
    fun knownButEmptySectionsRemainAValidEmptySearch() {
        val raw = """{"data":{"searchV2":{"tracksV2":{"items":[]},"artists":{"items":[]},"albumsV2":{"items":[]},"playlists":{"items":[]}}}}"""

        val parsed = GatewaySearch.parse(raw, labels)

        assertNotNull(parsed)
        assertTrue(parsed!!.isEmpty)
    }

    @Test
    fun alternateTrackSectionNameIsRecognized() {
        val raw = """{"data":{"searchV2":{"tracks":{"items":[]}}}}"""

        assertNotNull(GatewaySearch.parse(raw, labels))
    }
}
