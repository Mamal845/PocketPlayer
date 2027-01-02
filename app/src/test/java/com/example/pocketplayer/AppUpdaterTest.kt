package com.example.pocketplayer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.net.URL

class AppUpdaterTest {
    private val valid = """
        {"versionCode":2,"versionName":"1.1","apkUrl":"https://github.com/Mamal845/PocketPlayer/releases/download/v1.1-2/pocketplayer.apk","sizeBytes":1234,"sha256":"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa","mandatory":false,"changelog":"Fixes"}
    """.trimIndent()

    @Test fun parsesValidManifest() {
        val manifest = AppUpdaterMetadata.parseManifest(valid)
        assertEquals(2L, manifest.versionCode)
        assertEquals("1.1", manifest.versionName)
    }

    @Test fun rejectsMalformedJson() {
        assertThrows(Exception::class.java) {
            AppUpdaterMetadata.parseManifest("{")
        }
    }

    @Test fun rejectsInvalidValues() {
        assertThrows(IllegalArgumentException::class.java) {
            AppUpdaterMetadata.validateManifest(0, "1.1", URL("https://github.com/a.apk"), 1, "a".repeat(64), "")
        }
        assertThrows(IllegalArgumentException::class.java) {
            AppUpdaterMetadata.validateManifest(2, "1.1", URL("https://github.com/a.apk"), 0, "a".repeat(64), "")
        }
        assertThrows(IllegalArgumentException::class.java) {
            AppUpdaterMetadata.validateManifest(2, "1.1", URL("https://github.com/a.apk"), AppUpdaterMetadata.MAX_APK_SIZE_BYTES + 1, "a".repeat(64), "")
        }
    }

    @Test fun rejectsOversizedStringsAndChecksum() {
        assertThrows(IllegalArgumentException::class.java) {
            AppUpdaterMetadata.validateManifest(2, "x".repeat(65), URL("https://github.com/a.apk"), 1, "a".repeat(64), "")
        }
        assertThrows(IllegalArgumentException::class.java) {
            AppUpdaterMetadata.validateManifest(2, "1.1", URL("https://github.com/a.apk"), 1, "z".repeat(64), "")
        }
        assertThrows(IllegalArgumentException::class.java) {
            AppUpdaterMetadata.validateManifest(2, "1.1", URL("https://github.com/a.apk"), 1, "a".repeat(64), "x".repeat(4001))
        }
    }

    @Test fun rejectsUnapprovedHostsAndRedirectTargets() {
        assertThrows(IllegalArgumentException::class.java) {
            AppUpdaterMetadata.validateManifest(2, "1.1", URL("https://evil.example/a.apk"), 1, "a".repeat(64), "")
        }
        assertThrows(IllegalArgumentException::class.java) {
            AppUpdaterMetadata.validateRedirect(URL("https://evil.example/a.apk"))
        }
        AppUpdaterMetadata.validateRedirect(URL("https://release-assets.githubusercontent.com/a.apk"))
    }
}
