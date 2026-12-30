package com.cartogenesis.worldgen

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The test JVMs run in one locale, which the root build script gives them, and not in the machine's.
 *
 * Recorded figures are held as formatted text, and a great many tests format theirs in the default
 * locale: where that writes a decimal comma, "0.588" is "0,588" and no longer the record. The format
 * locale is asked for by name, because Windows keeps the region's formats apart from the language.
 */
class TestLocaleTest {

    @Test
    fun `figures are formatted in the build's locale and not the machine's`() {
        assertEquals(Locale.US, Locale.getDefault(Locale.Category.FORMAT), "the locale figures are formatted in")
        assertEquals("0.588 against 1,234.5", "%.3f against %,.1f".format(0.588, 1234.5))
    }
}
