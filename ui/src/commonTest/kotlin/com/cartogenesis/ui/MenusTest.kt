package com.cartogenesis.ui

import androidx.compose.ui.input.key.Key
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * What the three menus offer, checked against the specification rather than against themselves.
 *
 * The list is written out here in full and in order on purpose. A test that asked "does File
 * contain what `Menus.file` returns?" would pass whatever either of them said; this one fails if an
 * item is dropped, renamed or reordered, which is exactly the change nobody notices in a diff.
 */
class MenusTest {

    @Test
    fun `File offers the seven document actions, and Quit only where there is something to quit`() {
        val browser = FakePlatform(canQuit = false)
        val desktop = FakePlatform(canQuit = true)

        assertEquals(
            listOf(
                MenuCommand.NEW_WORLD,
                MenuCommand.OPEN_LIBRARY,
                MenuCommand.SAVE,
                MenuCommand.SAVE_AS,
                MenuCommand.EXPORT,
                MenuCommand.COPY_LINK,
                MenuCommand.SETTINGS
            ),
            Menus.file(browser)
        )
        assertEquals(
            Menus.file(browser) + MenuCommand.QUIT,
            Menus.file(desktop),
            "the desktop's File menu is the same one with Quit at the foot"
        )
    }

    @Test
    fun `Help offers the update check, the bug report and About`() {
        assertEquals(
            listOf(MenuCommand.CHECK_UPDATES, MenuCommand.REPORT_BUG, MenuCommand.ABOUT),
            Menus.help
        )
        // A bug report is about the world on screen, and it is still offered with none: a reader
        // reporting that nothing generates has no world to report and the most to say.
        assertFalse(MenuCommand.REPORT_BUG.needsWorld)
        assertNull(MenuCommand.REPORT_BUG.shortcut)
    }

    @Test
    fun `View offers every chrome, every panel section and the toolbar`() {
        assertEquals(ThemeChoice.entries.toList(), Menus.themes)
        assertEquals(PANEL_SECTIONS, Menus.sections)
        assertEquals(6, Menus.sections.size)
        // The toolbar toggle is a command like any other, so the keyboard and the strip agree.
        assertTrue(MenuCommand.TOOLBAR.label.isNotBlank())
        assertNull(MenuCommand.TOOLBAR.shortcut)
    }

    /**
     * The three shelves the sixteen chromes are offered on, and what they must not have changed.
     *
     * A grouping is the one change to a list of settings that can silently lose one: drop a chrome
     * from every group and it disappears from the picker and from the View menu while the enum,
     * the stored value and every other test go on saying it exists. So this asserts a *partition* —
     * every chrome in exactly one group, no chrome twice, nothing invented — rather than asserting
     * the three lists, which would be the grouping checked against itself.
     */
    @Test
    fun `the theme groups are a partition of the themes, with every name unchanged`() {
        val grouped = Menus.themeGroups.flatMap { it.second }
        assertEquals(
            Menus.themes.size,
            grouped.size,
            "the picker shows ${grouped.size} of ${Menus.themes.size} chromes"
        )
        assertEquals(Menus.themes.toSet(), grouped.toSet(), "a chrome is in no group, or in two")
        assertEquals(grouped.size, grouped.toSet().size, "a chrome appears in two groups")
        assertEquals(ThemeGroup.entries.size, Menus.themeGroups.size, "a group came out empty")

        // Within a shelf the chromes keep the enum's own order, so nothing a reader learned the
        // position of has moved further than its heading.
        Menus.themeGroups.forEach { (group, chromes) ->
            assertEquals(
                Menus.themes.filter { it.group() == group },
                chromes,
                "${group.label} is not in the list's own order"
            )
        }

        // And the two that carry a published promise are the ones under Accessible.
        assertEquals(
            listOf(ThemeChoice.HIGH_CONTRAST, ThemeChoice.COLORBLIND),
            Menus.themeGroups.first { it.first == ThemeGroup.ACCESSIBLE }.second
        )
        assertEquals(
            listOf(ThemeChoice.SYSTEM, ThemeChoice.LIGHT, ThemeChoice.DARK),
            Menus.themeGroups.first { it.first == ThemeGroup.STANDARD }.second
        )
    }

    @Test
    fun `the items that need a world say so, and the ones that do not, do not`() {
        assertTrue(MenuCommand.SAVE.needsWorld)
        assertTrue(MenuCommand.SAVE_AS.needsWorld)
        assertTrue(MenuCommand.EXPORT.needsWorld)
        assertTrue(MenuCommand.COPY_LINK.needsWorld)
        assertFalse(MenuCommand.NEW_WORLD.needsWorld)
        assertFalse(MenuCommand.SETTINGS.needsWorld)
        assertFalse(MenuCommand.ABOUT.needsWorld)
    }

    @Test
    fun `no two shortcuts are the same keystroke`() {
        val strokes = MenuCommand.entries.mapNotNull { it.shortcut }.map { it.key to it.shift }
        assertEquals(strokes.size, strokes.toSet().size, "two menu items share a keystroke")
        // Save and Save as differ by shift alone, which is the convention and also the case a
        // match on the key alone would get wrong.
        val save = requireNotNull(MenuCommand.SAVE.shortcut)
        val saveAs = requireNotNull(MenuCommand.SAVE_AS.shortcut)
        assertEquals(save.key, saveAs.key)
        assertFalse(save.shift)
        assertTrue(saveAs.shift)
    }

    /**
     * Windows reports AltGr as Ctrl and Alt together, and a layout that types a letter with it
     * sends that letter's key: AltGr+Q is @ on a German keyboard, AltGr+N is ń on a Polish one.
     * Neither may reach Quit or Random world.
     */
    @Test
    fun `a keystroke with Alt held is no shortcut, so AltGr types its letter`() {
        val available = Menus.shortcuts(FakePlatform(canQuit = true))
        fun pressed(key: Key, alt: Boolean, shift: Boolean = false) =
            Menus.match(key, ctrlOrCommand = true, alt = alt, shift = shift, available = available)

        assertEquals(MenuCommand.QUIT, pressed(Key.Q, alt = false))
        assertEquals(MenuCommand.SAVE_AS, pressed(Key.S, alt = false, shift = true))
        available.forEach { command ->
            val shortcut = requireNotNull(command.shortcut)
            assertNull(
                pressed(shortcut.key, alt = true, shift = shortcut.shift),
                "${shortcut.label} with Alt held still fires ${command.label}"
            )
        }
        assertNull(
            Menus.match(Key.S, ctrlOrCommand = false, alt = false, shift = false, available = available),
            "a bare letter fires a command"
        )
    }

    @Test
    fun `the keyboard is the desktop's, and it is the File menu's`() {
        val desktop = FakePlatform(canQuit = true)
        val browser = FakePlatform(canQuit = false)

        assertEquals(Menus.file(desktop), Menus.shortcuts(desktop))
        assertTrue(
            Menus.shortcuts(browser).isEmpty(),
            "the browser owns Ctrl+N, Ctrl+O and Ctrl+S; the page must not take them"
        )
    }

    @Test
    fun `every shortcut prints the keystroke it actually listens for`() {
        val newWorld = requireNotNull(MenuCommand.NEW_WORLD.shortcut)
        val settings = requireNotNull(MenuCommand.SETTINGS.shortcut)
        assertEquals("Ctrl+N", newWorld.label)
        assertEquals(Key.N, newWorld.key)
        assertEquals("Ctrl+Shift+S", requireNotNull(MenuCommand.SAVE_AS.shortcut).label)
        assertEquals("Ctrl+,", settings.label)
        assertEquals(Key.Comma, settings.key)
        assertEquals("Ctrl+Q", requireNotNull(MenuCommand.QUIT.shortcut).label)
    }
}
