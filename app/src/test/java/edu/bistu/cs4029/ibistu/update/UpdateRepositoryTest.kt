package edu.bistu.cs4029.ibistu.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateRepositoryTest {

    @Test
    fun normalizeFeedUrl_convertsGithubRepoAndKeepsCustomJson() {
        assertEquals(
            "https://api.github.com/repos/alice/bisitu/releases/latest",
            UpdateRepository.normalizeFeedUrl("https://github.com/alice/bisitu")
        )
        assertEquals(
            "https://api.github.com/repos/alice/bisitu/releases/latest",
            UpdateRepository.normalizeFeedUrl("https://github.com/alice/bisitu/releases/latest/")
        )
        assertEquals(
            "https://example.com/bisitu/latest.json",
            UpdateRepository.normalizeFeedUrl("https://example.com/bisitu/latest.json")
        )
    }

    @Test
    fun parseReleaseJson_parsesGithubReleaseAndCustomLatestJson() {
        val githubJson = """
            {
              "tag_name": "v1.2.0",
              "published_at": "2026-12-21T10:00:00Z",
              "html_url": "https://github.com/alice/bisitu/releases/tag/v1.2.0",
              "body": "versionCode=3\n优化课表与成绩单",
              "assets": [
                {"name": "notes.txt", "browser_download_url": "https://github.com/alice/bisitu/releases/download/v1.2.0/notes.txt", "size": 100},
                {"name": "bisitu-1.2.0.apk", "browser_download_url": "https://github.com/alice/bisitu/releases/download/v1.2.0/bisitu-1.2.0.apk", "size": 12345678}
              ]
            }
        """.trimIndent()
        val gh = UpdateRepository.parseReleaseJson(githubJson)
        assertNotNull(gh)
        assertEquals("1.2.0", gh!!.versionName)
        assertEquals(3L, gh.versionCode)
        assertEquals("2026-12-21", gh.publishedAt)
        assertEquals(12345678L, gh.fileSizeBytes)
        assertTrue(gh.apkUrl.endsWith(".apk"))

        val customJson = """
            {
              "versionCode": 2,
              "versionName": "1.0.1",
              "apkUrl": "https://cdn.example.com/bisitu-1.0.1.apk",
              "changelog": "修复若干 Bug",
              "publishedAt": "2026-12-22",
              "fileSize": 8888888,
              "sha256": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
            }
        """.trimIndent()
        val custom = UpdateRepository.parseReleaseJson(customJson)
        assertNotNull(custom)
        assertEquals(2L, custom!!.versionCode)
        assertEquals("1.0.1", custom.versionName)
        assertEquals("修复若干 Bug", custom.changelog)
        assertEquals(64, custom.sha256.length)
    }

    @Test
    fun isNewerVersion_andMirrorWrap_workCorrectly() {
        val byCode = AppReleaseInfo(versionCode = 2L, versionName = "1.0.0", apkUrl = "https://x.com/a.apk")
        assertTrue(UpdateRepository.isNewerVersion(1L, "1.0.0", byCode))
        assertFalse(UpdateRepository.isNewerVersion(2L, "1.0.0", byCode))

        val bySemVer = AppReleaseInfo(versionCode = 0L, versionName = "1.10.0", apkUrl = "https://x.com/a.apk")
        assertTrue(UpdateRepository.isNewerVersion(1L, "1.2.0", bySemVer))
        assertFalse(UpdateRepository.isNewerVersion(1L, "1.10.0", bySemVer))

        val ghUrl = "https://github.com/alice/bisitu/releases/download/v1.0.1/app.apk"
        assertEquals("https://ghfast.top/$ghUrl", UpdateRepository.wrapMirrorUrl(ghUrl, true))
        assertEquals(ghUrl, UpdateRepository.wrapMirrorUrl(ghUrl, false))
        val cdnUrl = "https://cdn.example.com/app.apk"
        assertEquals(cdnUrl, UpdateRepository.wrapMirrorUrl(cdnUrl, true))
    }

    @Test
    fun shouldPromptUpdate_respectsCurrentAndDismissedVersions() {
        val newer = AppReleaseInfo(versionCode = 4L, versionName = "1.1.2", apkUrl = "https://x.com/a.apk")
        assertTrue(UpdateRepository.shouldPromptUpdate(3L, "1.1.1", newer, ""))
        assertFalse(UpdateRepository.shouldPromptUpdate(4L, "1.1.2", newer, ""))
        assertFalse(UpdateRepository.shouldPromptUpdate(3L, "1.1.1", newer, "1.1.2"))
        assertFalse(UpdateRepository.shouldPromptUpdate(3L, "1.1.1", newer, "v1.1.2"))
        assertTrue(UpdateRepository.shouldPromptUpdate(3L, "1.1.1", newer, "1.1.2", force = true))
        assertTrue(UpdateRepository.shouldPromptUpdate(3L, "1.1.1", newer, "1.1.1"))
    }
}
