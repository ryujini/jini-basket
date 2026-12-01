package com.jinisoft.jinibasket.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateFormatTest {

    @Test
    fun `퍼센트와 크기를 한 줄로 보여 준다`() {
        val total = 6L * 1024 * 1024
        val done = total / 2
        assertEquals("내려받는 중 50% (3.0 MB / 6.0 MB)", UpdateFormat.progressLabel(done, total))
    }

    @Test
    fun `전체 크기를 모르면 받은 양만 보여 준다`() {
        assertEquals("내려받는 중 512 KB", UpdateFormat.progressLabel(512L * 1024, 0L))
    }

    @Test
    fun `퍼센트는 0 과 1 사이로 자른다`() {
        assertEquals(0.5f, UpdateFormat.percent(50, 100)!!, 0.0001f)
        assertEquals(1f, UpdateFormat.percent(120, 100)!!, 0.0001f)
        assertNull(UpdateFormat.percent(10, 0))
    }

    @Test
    fun `크기 글자`() {
        assertEquals("0 B", UpdateFormat.sizeText(0))
        assertEquals("900 B", UpdateFormat.sizeText(900))
        assertEquals("2 KB", UpdateFormat.sizeText(2L * 1024))
        assertEquals("1.5 MB", UpdateFormat.sizeText((1.5 * 1024 * 1024).toLong()))
    }
}
