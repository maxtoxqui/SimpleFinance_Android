package com.simpleopen.finance

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SimpleFinanceResourcesTest {

    @Test
    fun `application resources expose expected Simple Open branding`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Simple Finance", context.getString(R.string.app_name))
        assertEquals("Simple Open", context.getString(R.string.suite_name))
        assertEquals("GPLv3", context.getString(R.string.license_gplv3))
        assertTrue(context.getString(R.string.settings_about_foss_note).contains("Open Source"))
    }
}
