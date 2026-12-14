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
    @Test fun reminderUsesTheBrandPathsWithoutTheOpaqueBackground() {
        val parser = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        fun vector(name: String): List<Element> {
            val root = parser.parse(File("src/main/res/drawable/$name.xml")).documentElement
            assertEquals("512", root.getAttribute("android:viewportWidth"))
            assertEquals("512", root.getAttribute("android:viewportHeight"))
            val paths = root.getElementsByTagName("path")
            return List(paths.length) { paths.item(it) as Element }
        }
        val mask = vector("ic_reminder")
        assertEquals(2, mask.size)
        assertTrue(mask.all { it.getAttribute("android:fillColor") == "#FFFFFFFF" })
        for (style in listOf("dark", "light")) {
            val logo = vector("icon_preview_$style").drop(1)
            assertEquals(logo.map { it.getAttribute("android:pathData") },
                mask.map { it.getAttribute("android:pathData") })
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
