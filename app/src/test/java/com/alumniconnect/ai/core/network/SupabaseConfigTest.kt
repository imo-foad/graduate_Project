package com.alumniconnect.ai.core.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SupabaseConfigTest {
    @Test
    fun configurationIsIncompleteWhenPublicValuesAreMissing() {
        assertFalse(SupabaseConfig(projectUrl = "", anonKey = "").isConfigured)
        assertFalse(
            SupabaseConfig(
                projectUrl = "https://demo.supabase.co",
                anonKey = ""
            ).isConfigured
        )
    }

    @Test
    fun configurationIsReadyWhenBothPublicValuesArePresent() {
        assertTrue(
            SupabaseConfig(
                projectUrl = "https://demo.supabase.co",
                anonKey = "public-anon-key"
            ).isConfigured
        )
    }

    @Test
    fun projectUrlIsNormalizedWithoutTrailingSlashes() {
        val config = SupabaseConfig(
            projectUrl = " https://demo.supabase.co/// ",
            anonKey = "public-anon-key"
        )

        assertEquals("https://demo.supabase.co", config.normalizedProjectUrl)
    }
}
