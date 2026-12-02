package com.alumniconnect.ai.core.localization

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class LanguageResolverTest {

    @Test
    fun persistedPreferenceWinsOverSystemLanguage() {
        val resolved = LanguageResolver.resolve(AppLanguage.ARABIC, listOf(Locale.ENGLISH))

        assertEquals(AppLanguage.ARABIC, resolved)
    }

    @Test
    fun systemArabicIsDetectedIncludingRegionalVariants() {
        val resolved = LanguageResolver.resolve(null, listOf(Locale.forLanguageTag("ar-EG")))

        assertEquals(AppLanguage.ARABIC, resolved)
    }

    @Test
    fun englishSystemLanguageIsUsed() {
        val resolved = LanguageResolver.resolve(null, listOf(Locale.ENGLISH))

        assertEquals(AppLanguage.ENGLISH, resolved)
    }

    @Test
    fun unsupportedSystemLanguageFallsBackToEnglish() {
        assertEquals(
            AppLanguage.ENGLISH,
            LanguageResolver.resolve(null, listOf(Locale.FRENCH, Locale.GERMAN))
        )
        assertEquals(AppLanguage.ENGLISH, LanguageResolver.resolve(null, emptyList()))
    }

    @Test
    fun secondSupportedSystemLocaleIsUsedWhenTheFirstIsUnsupported() {
        val resolved = LanguageResolver.resolve(null, listOf(Locale.FRENCH, Locale.forLanguageTag("ar-SA")))

        assertEquals(AppLanguage.ARABIC, resolved)
    }

    @Test
    fun arabicIsRtlAndEnglishIsLtr() {
        assertTrue(AppLanguage.ARABIC.isRtl)
        assertFalse(AppLanguage.ENGLISH.isRtl)
    }

    @Test
    fun tagsAreMatchedCaseInsensitivelyAndByPrefix() {
        assertEquals(AppLanguage.ARABIC, AppLanguage.fromTag("AR"))
        assertEquals(AppLanguage.ARABIC, AppLanguage.fromTag("ar-eg"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag("en-GB"))
        assertNull(AppLanguage.fromTag("de"))
        assertNull(AppLanguage.fromTag(null))
        assertNull(AppLanguage.fromTag("   "))
    }

    @Test
    fun tagsFollowTheExpectedBcp47Values() {
        assertEquals("ar", AppLanguage.ARABIC.tag)
        assertEquals("en", AppLanguage.ENGLISH.tag)
    }
}
