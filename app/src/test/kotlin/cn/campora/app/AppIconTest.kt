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
import kotlin.math.abs

class AppIconTest {
    private fun xml(path: String): Element = DocumentBuilderFactory.newInstance()
        .newDocumentBuilder().parse(File("src/main/$path")).documentElement

    @Test fun resourceTreeFollowsDomainDirectoriesAndPrefixes() {
        val resRoot = File("src/main/res")
        val expectedDomains = setOf("brand", "launcher", "notification", "school", "theme", "system")
        val actualEntries = resRoot.listFiles()?.map { it.name }?.toSet().orEmpty()
        assertEquals(expectedDomains, actualEntries)
        assertTrue(resRoot.listFiles()?.all { it.isDirectory } == true)

        fun assertPrefixes(dirPath: String, vararg prefixes: String) {
            val dir = File("src/main/res/$dirPath")
            assertTrue("Missing $dirPath", dir.isDirectory)
            val files = dir.listFiles()?.filter { it.isFile }.orEmpty()
            assertTrue("Empty $dirPath", files.isNotEmpty())
            files.forEach { file ->
                assertTrue(
                    "${file.path} must start with one of ${prefixes.joinToString()}",
                    prefixes.any { file.name.startsWith(it) }
                )
            }
        }
        assertPrefixes("brand/drawable", "brand_")
        assertPrefixes("brand/values", "brand_")
        assertPrefixes("launcher/drawable", "launcher_")
        assertPrefixes("launcher/mipmap-anydpi-v26", "ic_launcher")
        assertPrefixes("notification/drawable", "ic_stat_", "notif_")
        assertPrefixes("school/drawable", "school_")
        assertPrefixes("school/drawable-nodpi", "school_")
    }

    @Test fun allBrandMarksUseSameCanvasPathsAndColorTokens() {
        val colorsDoc = xml("res/brand/values/brand_colors.xml")
        val colorNames = (0 until colorsDoc.getElementsByTagName("color").length).map { i ->
            (colorsDoc.getElementsByTagName("color").item(i) as Element).getAttribute("name")
        }.toSet()
        assertEquals(
            setOf(
                "brand_bg_dark", "brand_fg_dark_left", "brand_fg_dark_right",
                "brand_bg_light", "brand_fg_light_left", "brand_fg_light_right"
            ),
            colorNames
        )

        fun logo(name: String, expectedColors: List<String>?): List<String> {
            val root = xml("res/brand/drawable/$name.xml")
            val intrinsic = if (expectedColors != null) "48dp" else "24dp"
            assertEquals(intrinsic, root.getAttribute("android:width"))
            assertEquals(intrinsic, root.getAttribute("android:height"))
            assertEquals("512", root.getAttribute("android:viewportWidth"))
            assertEquals("512", root.getAttribute("android:viewportHeight"))
            assertEquals(0, root.getElementsByTagName("group").length)
            val paths = root.getElementsByTagName("path")
            assertEquals(if (expectedColors != null) 3 else 2, paths.length)
            return List(paths.length) { i ->
                val path = paths.item(i) as Element
                val fill = path.getAttribute("android:fillColor")
                if (expectedColors != null) assertEquals(expectedColors[i], fill)
                else assertEquals("#FFFFFFFF", fill)
                path.getAttribute("android:pathData")
            }.drop(if (expectedColors != null) 1 else 0)
        }

        val dark = logo(
            "brand_artwork_dark",
            listOf("@color/brand_bg_dark", "@color/brand_fg_dark_left", "@color/brand_fg_dark_right")
        )
        val light = logo(
            "brand_artwork_light",
            listOf("@color/brand_bg_light", "@color/brand_fg_light_left", "@color/brand_fg_light_right")
        )
        val mono = logo("brand_mark_mono", null)
        assertEquals(dark, light)
        assertEquals(dark, mono)
    }

    @Test fun adaptiveLayersUseTheSameInsetExactlyOnce() {
        fun checkLayer(style: String, artwork: String) {
            val layer = xml("res/launcher/drawable/launcher_foreground_$style.xml")
            assertEquals("inset", layer.tagName)
            assertEquals("16.6667%", layer.getAttribute("android:inset"))
            assertEquals("@drawable/$artwork", layer.getAttribute("android:drawable"))
        }
        checkLayer("mono", "brand_mark_mono")
        for ((style, name) in listOf("dark" to "ic_launcher", "light" to "ic_launcher_light")) {
            val icon = xml("res/launcher/mipmap-anydpi-v26/$name.xml")
            fun layer(tag: String) = (icon.getElementsByTagName(tag).item(0) as Element)
                .getAttribute("android:drawable")
            assertEquals("@color/brand_bg_$style", layer("background"))
            assertEquals("@drawable/launcher_foreground_$style", layer("foreground"))
            assertEquals("@drawable/launcher_foreground_mono", layer("monochrome"))
            checkLayer(style, "brand_artwork_$style")
        }
    }

    @Test fun packageAndDefaultLauncherShareAdaptiveIcon() {
        fun checkIcons(node: Element, resource: String) {
            assertEquals(resource, node.getAttribute("android:icon"))
            assertEquals(resource, node.getAttribute("android:roundIcon"))
        }
        val app = xml("AndroidManifest.xml").getElementsByTagName("application").item(0) as Element
        checkIcons(app, "@mipmap/ic_launcher")
        val aliases = app.getElementsByTagName("activity-alias")
        val expected = mapOf(".LauncherDark" to "ic_launcher", ".LauncherLight" to "ic_launcher_light")
        assertEquals(expected.size, aliases.length)
        for (i in 0 until aliases.length) {
            val alias = aliases.item(i) as Element
            checkIcons(alias, "@mipmap/" + expected.getValue(alias.getAttribute("android:name")))
        }
    }

    @Test fun notificationSmallIconMatchesAdaptiveFullCanvasAndCentralSymmetry() {
        val stat = xml("res/notification/drawable/ic_stat_campora.xml")
        assertEquals("24dp", stat.getAttribute("android:width"))
        assertEquals("24dp", stat.getAttribute("android:height"))
        assertEquals("768", stat.getAttribute("android:viewportWidth"))
        assertEquals("768", stat.getAttribute("android:viewportHeight"))
        assertEquals(0, stat.getElementsByTagName("group").length)
        val statPaths = stat.getElementsByTagName("path")
        assertEquals(2, statPaths.length)

        val mono = xml("res/brand/drawable/brand_mark_mono.xml")
        val monoPaths = mono.getElementsByTagName("path")
        assertEquals(2, monoPaths.length)

        data class Segment(val cmd: String, val nums: List<Double>)
        fun parse(data: String): List<Segment> {
            val tokens = data.trim().split(Regex("\\s+"))
            val result = mutableListOf<Segment>()
            var idx = 0
            while (idx < tokens.size) {
                val cmd = tokens[idx++]
                val nums = mutableListOf<Double>()
                while (idx < tokens.size && tokens[idx].toDoubleOrNull() != null) {
                    nums.add(tokens[idx++].toDouble())
                }
                result.add(Segment(cmd, nums))
            }
            return result
        }

        val parsedStat = List(2) { i ->
            val el = statPaths.item(i) as Element
            assertEquals("#FFFFFFFF", el.getAttribute("android:fillColor"))
            parse(el.getAttribute("android:pathData"))
        }
        val parsedMono = List(2) { i ->
            parse((monoPaths.item(i) as Element).getAttribute("android:pathData"))
        }

        // Verify exact +128 translation (512 -> 768 viewport = 66.67% scale, matching 108dp adaptive full canvas).
        for (p in 0..1) {
            assertEquals(parsedMono[p].size, parsedStat[p].size)
            for (k in parsedMono[p].indices) {
                val m = parsedMono[p][k]
                val s = parsedStat[p][k]
                assertEquals(m.cmd, s.cmd)
                assertEquals(m.nums.size, s.nums.size)
                when (m.cmd) {
                    "M", "L" -> {
                        assertEquals(m.nums[0] + 128.0, s.nums[0], 1e-3)
                        assertEquals(m.nums[1] + 128.0, s.nums[1], 1e-3)
                    }
                    "A" -> {
                        for (j in 0..4) assertEquals(m.nums[j], s.nums[j], 1e-6)
                        assertEquals(m.nums[5] + 128.0, s.nums[5], 1e-3)
                        assertEquals(m.nums[6] + 128.0, s.nums[6], 1e-3)
                    }
                }
            }
        }

        // Verify exact 180-degree central symmetry around (384, 384).
        val left = parsedStat[0]
        val right = parsedStat[1]
        assertEquals(left.size, right.size)
        for (k in left.indices) {
            assertEquals(left[k].cmd, right[k].cmd)
            when (left[k].cmd) {
                "M", "L" -> {
                    assertTrue(abs(left[k].nums[0] + right[k].nums[0] - 768.0) < 1e-3)
                    assertTrue(abs(left[k].nums[1] + right[k].nums[1] - 768.0) < 1e-3)
                }
                "A" -> {
                    for (j in 0..4) assertEquals(left[k].nums[j], right[k].nums[j], 1e-6)
                    assertTrue(abs(left[k].nums[5] + right[k].nums[5] - 768.0) < 1e-3)
                    assertTrue(abs(left[k].nums[6] + right[k].nums[6] - 768.0) < 1e-3)
                }
            }
        }

        val reminderCode = File("src/main/kotlin/cn/campora/app/ReminderEngine.kt").readText()
        assertTrue(reminderCode.contains("setSmallIcon(R.drawable.ic_stat_campora)"))
    }

    @Test fun superXUsesOriginalArtworkForBothStyles() {
        assertEquals(R.drawable.brand_artwork_dark, AppIconOption.DARK.artworkRes)
        assertEquals(R.drawable.brand_artwork_light, AppIconOption.LIGHT.artworkRes)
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
