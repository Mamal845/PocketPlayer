package com.example.pocketplayer

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArtworkStreamTest {
    @Test fun acceptsExactLimitAndRejectsAnExtraByte() {
        val bytes = byteArrayOf(1, 2, 3)
        assertArrayEquals(bytes, bytes.inputStream().readArtworkBytesUpTo(3))
        assertNull((bytes + 4.toByte()).inputStream().readArtworkBytesUpTo(3))
    }
}
