package com.jinisoft.jinibasket.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerParseTest {

    private val json = """
        {
          "tag_name": "v1.1.1",
          "html_url": "https://github.com/ryujini/jini-basket/releases/tag/v1.1.1",
          "body": "백그라운드 업데이트 추가",
          "published_at": "2026-12-02T00:00:00Z",
          "assets": [
            {"name": "checksums.txt", "browser_download_url": "https://example.com/checksums.txt", "size": 120},
            {"name": "jini-basket-v1.1.1.apk", "browser_download_url": "https://example.com/jini-basket-v1.1.1.apk", "size": 5242880}
          ]
        }
    """.trimIndent()

    @Test
    fun `릴리스에서 버전과 APK 를 읽는다`() {
        val info = UpdateChecker.parse(json)
        assertNotNull(info)
        assertEquals("v1.1.1", info!!.tag)
        assertEquals("1.1.1", info.version)
        assertEquals("https://github.com/ryujini/jini-basket/releases/tag/v1.1.1", info.pageUrl)
        assertEquals("백그라운드 업데이트 추가", info.notes)
        assertEquals("jini-basket-v1.1.1.apk", info.apk?.name)
        assertEquals("https://example.com/jini-basket-v1.1.1.apk", info.apk?.url)
        assertEquals(5242880L, info.apk?.sizeBytes)
    }

    @Test
    fun `APK 가 없으면 자산은 null 이다`() {
        val info = UpdateChecker.parse("""{"tag_name":"v1.1.2","assets":[]}""")
        assertNotNull(info)
        assertNull(info!!.apk)
    }

    @Test
    fun `이상한 내용은 null`() {
        assertNull(UpdateChecker.parse("not json"))
        assertNull(UpdateChecker.parse("""{"assets":[]}"""))
    }

    @Test
    fun `새 버전 판단에 그대로 쓴다`() {
        val info = UpdateChecker.parse(json)!!
        assertTrue(Version.isNewer(info.version, "1.1.0"))
        assertTrue(!Version.isNewer(info.version, "1.1.1"))
    }
}
