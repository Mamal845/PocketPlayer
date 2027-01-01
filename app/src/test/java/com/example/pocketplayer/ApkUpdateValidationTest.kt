package com.example.pocketplayer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class ApkUpdateValidationTest {
    @Test
    fun acceptsOnlyManifestVersionWithMatchingPackageAndSize() {
        assertTrue(UpdateApkValidation.accepts(42L, 42L, 42L, 42L, "com.example.pocketplayer", "com.example.pocketplayer"))
        assertFalse(UpdateApkValidation.accepts(43L, 42L, 42L, 42L, "com.example.pocketplayer", "com.example.pocketplayer"))
        assertFalse(UpdateApkValidation.accepts(42L, 42L, 42L, 41L, "com.example.pocketplayer", "com.example.pocketplayer"))
        assertTrue(UpdateApkValidation.checksumMatches("a".repeat(64), "a".repeat(64)))
        assertFalse(UpdateApkValidation.checksumMatches("a".repeat(64), "b".repeat(64)))
        assertFalse(UpdateApkValidation.accepts(42L, 42L, 42L, 42L, "com.other.app", "com.example.pocketplayer"))
        assertFalse(UpdateApkValidation.accepts(42L, 42L, 0L, 0L, "com.example.pocketplayer", "com.example.pocketplayer"))
    }

    @Test
    fun rejectsContentUriThatCannotBeProvenToNameDestination() {
        val destination = File("C:/app/files/Download/pocketplayer-42.apk")
        assertNull(UpdateApkValidation.destinationFile("content://downloads/777", destination))
        assertNull(UpdateApkValidation.destinationFile("file:///C:/app/files/Download/other.apk", destination))
        assertEquals(destination.canonicalFile, UpdateApkValidation.destinationFile(destination.toURI().toString(), destination))
    }

    @Test
    fun mapsDownloadManagerTerminalStatesAndTimeout() {
        assertEquals(UpdateDownloadResult.SUCCESS, UpdateApkValidation.result(DownloadState.SUCCESSFUL, false))
        assertEquals(UpdateDownloadResult.FAILED, UpdateApkValidation.result(DownloadState.FAILED, false))
        assertEquals(UpdateDownloadResult.CANCELLED, UpdateApkValidation.result(DownloadState.CANCELLED, false))
        assertEquals(UpdateDownloadResult.TIMEOUT, UpdateApkValidation.result(DownloadState.RUNNING, true))
        assertEquals(UpdateDownloadResult.PENDING, UpdateApkValidation.result(DownloadState.RUNNING, false))
    }

    @Test
    fun computesRemainingDownloadTimeoutFromOverallDeadline() {
        assertEquals(10_000L, UpdateApkValidation.remainingTimeoutMs(1_000L, 21_000L, 30_000L))
        assertEquals(0L, UpdateApkValidation.remainingTimeoutMs(1_000L, 31_000L, 30_000L))
    }

    @Test
    fun onlyAcceptsDownloadIdPersistedForCurrentManifest() {
        assertTrue(UpdateApkValidation.matchesDownload(9L, 9L))
        assertFalse(UpdateApkValidation.matchesDownload(8L, 9L))
        assertFalse(UpdateApkValidation.matchesDownload(DownloadManager.INVALID_ID, DownloadManager.INVALID_ID))
    }
}
