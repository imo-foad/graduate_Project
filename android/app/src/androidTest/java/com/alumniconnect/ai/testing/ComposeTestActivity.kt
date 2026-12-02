package com.alumniconnect.ai.testing

import androidx.activity.ComponentActivity

/**
 * Isolated host for Compose screen tests.
 *
 * MainActivity already calls setContent for the real application, so screen-level
 * tests need a clean activity rather than replacing the production content.
 */
class ComposeTestActivity : ComponentActivity()
