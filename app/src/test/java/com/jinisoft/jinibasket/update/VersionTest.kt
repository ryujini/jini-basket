package com.jinisoft.jinibasket.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionTest {

    @Test
    fun `태그의 v 를 떼어 낸다`() {
        assertEquals("1.1.1", Version.normalize("v1.1.1"))
        assertEquals("1.1.1", Version.normalize(" V1.1.1 "))
    }

    @Test
    fun `한 칸만 올라가도 새 버전이다`() {
        assertTrue(Version.isNewer("1.1.1", "1.1.0"))
        assertTrue(Version.isNewer("v1.1.2", "1.1.1"))
        assertFalse(Version.isNewer("1.1.1", "1.1.1"))
        assertFalse(Version.isNewer("1.1.0", "1.1.1"))
    }

    @Test
    fun `열 번째 숫자를 글자 순서로 비교하지 않는다`() {
        assertTrue(Version.isNewer("1.10.0", "1.9.9"))
        assertTrue(Version.isNewer("v2.0", "1.99.99"))
        assertFalse(Version.isNewer("1.9.9", "1.10.0"))
    }

    @Test
    fun `자릿수가 모자라면 0 으로 본다`() {
        assertEquals(0, Version.compare("1.2", "1.2.0"))
        assertTrue(Version.isNewer("1.2.1", "1.2"))
    }

    @Test
    fun `미리보기 꼬리는 숫자만 본다`() {
        assertTrue(Version.isNewer("1.2.0-beta", "1.1.9"))
        assertEquals(0, Version.compare("1.2.0-beta", "1.2.0"))
    }
}
