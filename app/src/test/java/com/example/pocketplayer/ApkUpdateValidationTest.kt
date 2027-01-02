package com.example.pocketplayer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class ApkUpdateValidationTest {
    @Test
    fun tempFileNameUsesVersionCode() {
        assertEquals(".pocketplayer-42.apk.download", tempFileName(42L))
    }

    @Test
    fun apkFileNameUsesVersionCode() {
        assertEquals("pocketplayer-42.apk", apkFileName(42L))
    }

    @Test
    fun progressEmitsAtIntervalOrPercentageChange() {
        assertFalse(shouldEmitProgress(149L, 12, 12))
        assertTrue(shouldEmitProgress(150L, 12, 12))
        assertTrue(shouldEmitProgress(1L, 12, 13))
    }

    @Test
    fun progressTextShowsBytesAndSpeedWhenAvailable() {
        val mib = 1024L * 1024
        assertEquals("25% · 1.0 / 4.0 MiB · 2.0 MiB/s", formatProgressText(UpdateProgress(mib, 4 * mib, 2 * mib)))
        assertEquals("1.0 MiB downloaded", formatProgressText(UpdateProgress(mib, 0L, 0L)))
    }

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
        assertFalse(UpdateApkValidation.matchesDownload(INVALID_DOWNLOAD_ID, INVALID_DOWNLOAD_ID))
    }
}
