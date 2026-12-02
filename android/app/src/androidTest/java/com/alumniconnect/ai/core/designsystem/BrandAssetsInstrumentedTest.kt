package com.alumniconnect.ai.core.designsystem

import android.content.Context
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alumniconnect.ai.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BrandAssetsInstrumentedTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun originalLogoAndCampusAssetsArePackagedAtTheirSourceDimensions() {
        val logo = BitmapFactory.decodeResource(context.resources, R.drawable.alumni_connect_logo)
        val campus = BitmapFactory.decodeResource(context.resources, R.drawable.alumni_connect_campus)

        assertNotNull("Original transparent logo resource must be packaged", logo)
        assertNotNull("Original campus photograph must be packaged", campus)
        assertEquals(182, logo.width)
        assertEquals(154, logo.height)
        assertEquals(860, campus.width)
        assertEquals(342, campus.height)
        logo.recycle()
        campus.recycle()
    }
}
