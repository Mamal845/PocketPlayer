package com.example.pocketplayer

import org.junit.Assert.assertEquals
import org.junit.Test

class ApkUpdateValidationTest {
    @Test
    fun downloadResultNamesRemainStable() {
        assertEquals(UpdateDownloadResult.SUCCESS.name, "SUCCESS")
        assertEquals(UpdateDownloadResult.INVALID_CHECKSUM.name, "INVALID_CHECKSUM")
        assertEquals(UpdateDownloadResult.INVALID_PACKAGE.name, "INVALID_PACKAGE")
        assertEquals(UpdateDownloadResult.INVALID_VERSION.name, "INVALID_VERSION")
    }
}
