package cn.campora.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

class AppIconTest {
    private fun xml(path: String): Element = DocumentBuilderFactory.newInstance()
        .newDocumentBuilder().parse(File("src/main/$path")).documentElement

    @Test fun notificationArtIsCenteredAndUsesEightyPercentOfTheOriginalScale() {
        fun vector(name: String, side: Int): List<Element> {
            val root = xml("res/drawable/$name.xml")
            assertEquals(side.toString(), root.getAttribute("android:viewportWidth"))
            assertEquals(side.toString(), root.getAttribute("android:viewportHeight"))
            if (side > 512) {
                val group = root.getElementsByTagName("group").item(0) as Element
                val margin = ((side - 512) / 2).toString()
                assertEquals(margin, group.getAttribute("android:translateX"))
                assertEquals(margin, group.getAttribute("android:translateY"))
            }
            val paths = root.getElementsByTagName("path")
            return List(paths.length) { paths.item(it) as Element }
        }
        // 512 / 640 = 0.8. The central two thirds of 960 are the same 640 units.
        val mask = vector("ic_reminder", 640)
        val color = vector("ic_campora_system_foreground", 960)
        val dark = vector("icon_preview_dark", 512).drop(1)
        val light = vector("icon_preview_light", 512).drop(1)
        assertEquals(2, mask.size)
        assertTrue(mask.all { it.getAttribute("android:fillColor") == "#FFFFFFFF" })
        assertEquals(dark.map { it.getAttribute("android:fillColor") },
            color.map { it.getAttribute("android:fillColor") })
        for (logo in listOf(dark, light, color)) {
            assertEquals(logo.map { it.getAttribute("android:pathData") },
                mask.map { it.getAttribute("android:pathData") })
        }
    }

    @Test fun systemIconIsIndependentOfLauncherAliases() {
        val app = xml("AndroidManifest.xml").getElementsByTagName("application").item(0) as Element
        assertEquals("@mipmap/ic_campora_system", app.getAttribute("android:icon"))
        assertEquals("@mipmap/ic_campora_system", app.getAttribute("android:roundIcon"))
        val aliases = app.getElementsByTagName("activity-alias")
        assertEquals(2, aliases.length)
        for (i in 0 until aliases.length) {
            val alias = aliases.item(i) as Element
            val suffix = if (alias.getAttribute("android:name") == ".LauncherLight") "_light" else ""
            assertEquals("@mipmap/ic_launcher$suffix", alias.getAttribute("android:icon"))
            assertEquals("@mipmap/ic_launcher${suffix}_round", alias.getAttribute("android:roundIcon"))
        }
    }

    @Test fun superXIconTracksLauncherStyle() {
        assertEquals(R.mipmap.ic_launcher, AppIconOption.DARK.launcherRes)
        assertEquals(R.mipmap.ic_launcher_light, AppIconOption.LIGHT.launcherRes)
    }

    @Test fun fromIdDefaultsToDark() {
        assertEquals(AppIconOption.DARK, AppIconOption.fromId(null))
        assertEquals(AppIconOption.DARK, AppIconOption.fromId(""))
        assertEquals(AppIconOption.DARK, AppIconOption.fromId("unknown"))
        assertEquals(AppIconOption.DARK, AppIconOption.fromId("dark"))
        assertEquals(AppIconOption.LIGHT, AppIconOption.fromId("light"))
    }

    @Test fun transitionNoOpWhenAlreadyActive() {
        assertNull(resolveIconTransition(AppIconOption.DARK, AppIconOption.DARK))
        assertNull(resolveIconTransition(AppIconOption.LIGHT, AppIconOption.LIGHT))
    }

    @Test fun transitionEnablesDesiredAndDisablesOthers() {
        val toLight = resolveIconTransition(AppIconOption.DARK, AppIconOption.LIGHT)
        assertNotNull(toLight)
        assertEquals(AppIconOption.LIGHT.aliasClassName, toLight!!.enableAlias)
        assertEquals(listOf(AppIconOption.DARK.aliasClassName), toLight.disableAliases)
        assertFalse(toLight.enableAlias in toLight.disableAliases)

        val toDark = resolveIconTransition(AppIconOption.LIGHT, AppIconOption.DARK)
        assertNotNull(toDark)
        assertEquals(AppIconOption.DARK.aliasClassName, toDark!!.enableAlias)
        assertEquals(listOf(AppIconOption.LIGHT.aliasClassName), toDark.disableAliases)
        assertFalse(toDark.enableAlias in toDark.disableAliases)

        assertTrue(AppIconOption.entries.map { it.aliasClassName }.distinct().size == AppIconOption.entries.size)
    }
}
