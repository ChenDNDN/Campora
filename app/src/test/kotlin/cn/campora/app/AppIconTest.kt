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

    @Test fun allMarksUseTheSameVisibleCanvasAndPaths() {
        fun logo(name: String, background: Boolean): List<String> {
            val root = xml("res/drawable/$name.xml")
            assertEquals("512", root.getAttribute("android:viewportWidth"))
            assertEquals("512", root.getAttribute("android:viewportHeight"))
            assertEquals(0, root.getElementsByTagName("group").length)
            val paths = root.getElementsByTagName("path")
            assertEquals(if (background) 3 else 2, paths.length)
            return List(paths.length) { i ->
                val path = paths.item(i) as Element
                if (!background) assertEquals("#FFFFFFFF", path.getAttribute("android:fillColor"))
                path.getAttribute("android:pathData")
            }.drop(if (background) 1 else 0)
        }
        val dark = logo("icon_preview_dark", true)
        assertEquals(dark, logo("icon_preview_light", true))
        assertEquals(dark, logo("campora_mark", false))
    }

    @Test fun adaptiveLayersUseTheSameInsetExactlyOnce() {
        fun checkLayer(style: String, artwork: String) {
            val layer = xml("res/drawable/campora_launcher_foreground_$style.xml")
            assertEquals("inset", layer.tagName)
            assertEquals("16.6667%", layer.getAttribute("android:inset"))
            assertEquals("@drawable/$artwork", layer.getAttribute("android:drawable"))
        }
        checkLayer("mono", "campora_mark")
        for ((style, name) in listOf("dark" to "ic_launcher", "light" to "ic_launcher_light")) {
            val icon = xml("res/mipmap-anydpi-v26/$name.xml")
            fun layer(tag: String) = (icon.getElementsByTagName(tag).item(0) as Element)
                .getAttribute("android:drawable")
            assertEquals("@color/ic_launcher_${style}_bg", layer("background"))
            assertEquals("@drawable/campora_launcher_foreground_$style", layer("foreground"))
            assertEquals("@drawable/campora_launcher_foreground_mono", layer("monochrome"))
            checkLayer(style, "icon_preview_$style")
        }
    }

    @Test fun packageAndRoundIconsReuseLauncherResources() {
        fun checkIcons(node: Element, resource: String) {
            assertEquals("@mipmap/$resource", node.getAttribute("android:icon"))
            assertEquals("@mipmap/$resource", node.getAttribute("android:roundIcon"))
        }
        val app = xml("AndroidManifest.xml").getElementsByTagName("application").item(0) as Element
        checkIcons(app, "ic_launcher")
        val aliases = app.getElementsByTagName("activity-alias")
        val expected = mapOf(".LauncherDark" to "ic_launcher", ".LauncherLight" to "ic_launcher_light")
        assertEquals(expected.size, aliases.length)
        for (i in 0 until aliases.length) {
            val alias = aliases.item(i) as Element
            checkIcons(alias, expected.getValue(alias.getAttribute("android:name")))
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
