package cl.lossless.player.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TapSyncTest {

    @Test
    fun resultWithEveryLineMarked() {
        val lines = listOf("uno", "dos", "tres")
        assertNull(TapSync.result(lines, emptyList()))
        assertNull(TapSync.result(emptyList(), emptyList()))
        assertEquals(
            listOf(LyricLine(1_000, "uno"), LyricLine(2_000, "dos"), LyricLine(3_000, "tres")),
            TapSync.result(lines, listOf(1_000L, 2_000L, 3_000L), 180_000),
        )
    }

    @Test
    fun partialProgressSpreadsMissingLinesUntilTheEnd() {
        val lines = listOf("uno", "dos", "tres", "cuatro")
        assertEquals(
            listOf(LyricLine(1_000, "uno"), LyricLine(2_000, "dos"), LyricLine(4_000, "tres"), LyricLine(6_000, "cuatro")),
            TapSync.result(lines, listOf(1_000L, 2_000L), 8_000),
        )
        // Sin duración conocida: separación fija tras la última marca.
        assertEquals(
            listOf(LyricLine(1_000, "uno"), LyricLine(2_000, "dos"), LyricLine(5_000, "tres"), LyricLine(8_000, "cuatro")),
            TapSync.result(lines, listOf(1_000L, 2_000L)),
        )
    }

    @Test
    fun detectsStopAtEndOfQueue() {
        val w = TrackEndWatcher()
        assertFalse(w.onProgress(150_000, 180_000, playing = true))
        assertFalse(w.onProgress(179_000, 180_000, playing = true))
        assertTrue(w.onProgress(180_000, 180_000, playing = false))
        // Sigue detenida en el final: no vuelve a avisar.
        assertFalse(w.onProgress(180_000, 180_000, playing = false))
    }

    @Test
    fun detectsRestartOfSameTrack() {
        val w = TrackEndWatcher()
        assertFalse(w.onProgress(178_500, 180_000, playing = true))
        assertTrue(w.onProgress(200, 180_000, playing = true))
    }

    @Test
    fun desktopTailResetsPositionToZero() {
        val w = TrackEndWatcher()
        assertFalse(w.onProgress(179_400, 180_000, playing = true))
        assertTrue(w.onProgress(0, 180_000, playing = false))
    }

    @Test
    fun ignoresPausesAndSeeksAwayFromTheEnd() {
        val w = TrackEndWatcher()
        assertFalse(w.onProgress(60_000, 180_000, playing = false))
        assertFalse(w.onProgress(100, 180_000, playing = true)) // "Desde el inicio" a mitad de canción
        assertFalse(w.onProgress(90_000, 180_000, playing = true))
    }
}
