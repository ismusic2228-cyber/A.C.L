package com.flowshortcuts.app.system

import org.junit.Assert.assertEquals
import org.junit.Test

class OtaManifestParserTest {

    @Test
    fun `parses custom version json and resolves relative apkUrl`() {
        val raw = """
            {
              "versionCode": 2,
              "versionName": "1.0.1",
              "apkUrl": "acl-latest.apk",
              "changelog": "OTA over Wi-Fi"
            }
        """.trimIndent()

        val parsed = OtaManifestParser.parse(raw, "http://192.168.1.90:8765/version.json")
        assertEquals(2, parsed.versionCode)
        assertEquals("1.0.1", parsed.versionName)
        assertEquals("http://192.168.1.90:8765/acl-latest.apk", parsed.apkUrl)
        assertEquals("OTA over Wi-Fi", parsed.changelog)
    }

    @Test
    fun `parses github latest release json with apk asset`() {
        val raw = """
            {
              "tag_name": "v1.2.3",
              "body": "Notes\nversionCode=12",
              "assets": [
                {
                  "name": "app-release.apk",
                  "browser_download_url": "https://example.com/releases/app-release.apk"
                }
              ]
            }
        """.trimIndent()

        val parsed = OtaManifestParser.parse(raw, "https://api.github.com/repos/u/r/releases/latest")
        assertEquals(12, parsed.versionCode)
        assertEquals("1.2.3", parsed.versionName)
        assertEquals("https://example.com/releases/app-release.apk", parsed.apkUrl)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects invalid manifest without apkUrl`() {
        OtaManifestParser.parse("""{"versionCode": 2}""", "http://192.168.1.90:8765/version.json")
    }

    @Test
    fun `normalizes github shorthand and web URLs to latest release API`() {
        assertEquals(
            "https://api.github.com/repos/ivan/acl-app/releases/latest",
            OtaManifestParser.normalizeManifestUrl("ivan/acl-app")
        )
        assertEquals(
            "https://api.github.com/repos/ivan/acl-app/releases/latest",
            OtaManifestParser.normalizeManifestUrl("https://github.com/ivan/acl-app/releases/latest")
        )
        assertEquals(
            "https://example.com/custom/version.json",
            OtaManifestParser.normalizeManifestUrl("https://example.com/custom/version.json")
        )
    }

    @Test
    fun `extracts build versionCode from tag suffix when body omits versionCode`() {
        val raw = """
            {
              "tag_name": "v1.0.2-b7",
              "body": "Bugfixes",
              "assets": [
                {
                  "name": "ACL-v1.0.2.apk",
                  "browser_download_url": "https://github.com/ivan/acl-app/releases/download/v1.0.2-b7/ACL-v1.0.2.apk"
                }
              ]
            }
        """.trimIndent()
        val parsed = OtaManifestParser.parse(raw, "https://api.github.com/repos/ivan/acl-app/releases/latest")
        assertEquals(7, parsed.versionCode)
        assertEquals("1.0.2-b7", parsed.versionName)
    }
}
