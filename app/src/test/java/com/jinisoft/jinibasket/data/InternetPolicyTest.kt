package com.jinisoft.jinibasket.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 설정의 '외부 인터넷 연결 허용' 스위치(기본 ON·저장·다시 읽기)를 확인합니다. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class InternetPolicyTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("jini_basket_settings", Context.MODE_PRIVATE)
            .edit().clear().commit()
        InternetPolicy.reload(context)
    }

    @Test
    fun internetIsAllowedByDefault() {
        assertTrue("처음 설치하면 외부 인터넷 연결은 켜짐이어야 합니다", InternetPolicy.DEFAULT_ALLOWED)
        assertTrue(InternetPolicy.isAllowed(context))
        assertTrue(InternetPolicy.allowed.value)
    }

    @Test
    fun turningOffIsRemembered() {
        InternetPolicy.setAllowed(context, false)
        assertFalse(InternetPolicy.isAllowed(context))
        assertFalse(InternetPolicy.allowed.value)

        // 앱을 다시 켠 것처럼 저장된 값을 다시 읽어도 꺼져 있어야 합니다.
        InternetPolicy.reload(context)
        assertFalse(InternetPolicy.isAllowed(context))
        assertFalse(InternetPolicy.allowed.value)
    }

    @Test
    fun turningBackOnIsRemembered() {
        InternetPolicy.setAllowed(context, false)
        InternetPolicy.setAllowed(context, true)
        InternetPolicy.reload(context)
        assertTrue(InternetPolicy.isAllowed(context))
        assertTrue(InternetPolicy.allowed.value)
    }

    @Test
    fun blockedMessageMentionsTheSetting() {
        assertTrue(InternetPolicy.BLOCKED_MESSAGE.contains("외부 인터넷 연결 허용"))
    }

    @Test
    fun defaultSettingMatchesStoredValueAfterReload() {
        // 저장된 것이 없으면 기본값으로 돌아옵니다.
        assertEquals(InternetPolicy.DEFAULT_ALLOWED, InternetPolicy.isAllowed(context))
    }
}
