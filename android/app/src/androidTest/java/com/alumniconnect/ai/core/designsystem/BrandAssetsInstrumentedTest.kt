package com.alumniconnect.ai.core.designsystem

import android.content.Context
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alumniconnect.ai.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BrandAssetsInstrumentedTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun originalLogoAndCampusAssetsArePackagedAtTheirSourceDimensions() {
        val logo = requireNotNull(
            BitmapFactory.decodeResource(context.resources, R.drawable.alumni_connect_logo)
        ) { "Original transparent logo resource must be packaged" }
        val campus = requireNotNull(
            BitmapFactory.decodeResource(context.resources, R.drawable.alumni_connect_campus)
        ) { "Original campus photograph must be packaged" }

        try {
            assertEquals(182, logo.width)
            assertEquals(154, logo.height)
            assertEquals(860, campus.width)
            assertEquals(342, campus.height)
        } finally {
            logo.recycle()
            campus.recycle()
        }
    }
}
