package com.cartogenesis.desktop

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * Where the desktop keeps its settings, and what it says when that folder cannot be made.
 *
 * Nothing here touches the profile of whoever runs it: [configDirectoryFor] is asked what a machine
 * with a given environment is given, which makes no folder, and the stores are built on files in a
 * temporary folder.
 */
class ConfigDirectoryTest {

    private val root: File = Files.createTempDirectory("cartogenesis-config").toFile()
    private val home: String = File(root, "home").path

    @AfterTest
    fun cleanUp() {
        root.deleteRecursively()
    }

    /**
     * An empty `XDG_CONFIG_HOME` was taken at its word and put the settings in `/cartogenesis`, and
     * a relative one put them wherever the application happened to be started from. The absolute
     * folder is a temporary one, because what counts as absolute is the host's to say.
     */
    @Test
    fun `a folder variable that is empty or relative is treated as unset`() {
        val chosen = File(root, "chosen").absolutePath

        fun onLinux(value: String?) = configDirectoryFor("Linux", home) { name -> value.takeIf { name == "XDG_CONFIG_HOME" } }
        val unsetOnLinux = File("$home/.config", "cartogenesis")
        assertEquals(unsetOnLinux, onLinux(null))
        assertEquals(unsetOnLinux, onLinux(""), "an empty XDG_CONFIG_HOME was used as a folder")
        assertEquals(unsetOnLinux, onLinux("config"), "a relative XDG_CONFIG_HOME was used as a folder")
        assertEquals(unsetOnLinux, onLinux("./config"), "a relative XDG_CONFIG_HOME was used as a folder")
        assertEquals(File(chosen, "cartogenesis"), onLinux(chosen))

        fun onWindows(value: String?) = configDirectoryFor("Windows 11", home) { name -> value.takeIf { name == "APPDATA" } }
        val unsetOnWindows = File("$home\\AppData\\Roaming", "Cartogenesis")
        assertEquals(unsetOnWindows, onWindows(null))
        assertEquals(unsetOnWindows, onWindows(""), "an empty APPDATA was used as a folder")
        assertEquals(unsetOnWindows, onWindows("Roaming"), "a relative APPDATA was used as a folder")
        assertEquals(File(chosen, "Cartogenesis"), onWindows(chosen))
    }

    /**
     * The folder that cannot be made is one inside a regular file, which no system makes for any
     * user; a folder nobody may write in would do on a workstation and not for an administrator.
     */
    @Test
    fun `a settings folder that cannot be made is reported, and stops being once it can be`() = runBlocking {
        val inTheWay = File(root, "in-the-way").apply { writeText("a file where a folder is wanted") }
        val folder = File(inTheWay, "cartogenesis")
        val store = FileSettings(File(folder, "settings.json"))

        val reason = assertNotNull(store.notKeptBecause, "a settings folder that could not be made was not reported")
        assertTrue(folder.path in reason, reason)
        store.write("{\"theme\":\"DARK\"}")
        assertNotNull(store.notKeptBecause, "a write into a folder that is not there was not reported")
        assertNull(store.read())

        assertTrue(inTheWay.delete())
        store.write("{\"theme\":\"DARK\"}")
        assertNull(store.notKeptBecause, "the store still reports a folder it has since made")
        assertEquals("{\"theme\":\"DARK\"}", store.read())
    }
}
