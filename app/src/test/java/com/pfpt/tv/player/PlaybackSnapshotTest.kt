package com.pfpt.tv.player

import androidx.media3.common.C
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackSnapshotTest {

    @Test
    fun missingSampleIsEmpty() {
        PlaybackSnapshot.clear()
        assertEquals("{}", PlaybackSnapshot.jsonAt(5_000))
    }

    @Test
    fun pausedPlaybackDoesNotExtrapolate() {
        PlaybackSnapshot.replace(1, 2f, 10_000, 1_000, 1_000, false)
        assertEquals(1_000, position(PlaybackSnapshot.jsonAt(5_000)))
    }

    @Test
    fun playingPlaybackExtrapolatesBySpeed() {
        PlaybackSnapshot.replace(3, 2f, 100_000, 1_000, 1_000, true)
        assertEquals(5_000, position(PlaybackSnapshot.jsonAt(3_000)))
    }

    @Test
    fun zeroDurationDoesNotClamp() {
        PlaybackSnapshot.replace(3, 2f, 0, 1_000, 1_000, true)
        assertEquals(5_000, position(PlaybackSnapshot.jsonAt(3_000)))
    }

    @Test
    fun unsetPositionDoesNotExtrapolate() {
        PlaybackSnapshot.replace(3, 1f, 10_000, C.TIME_UNSET, 1_000, true)
        assertEquals(C.TIME_UNSET, position(PlaybackSnapshot.jsonAt(5_000)))
    }

    private fun position(json: String): Long {
        return JsonParser.parseString(json).asJsonObject.get("position").asLong
    }
}
