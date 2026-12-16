package cn.campora.app.design

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import cn.campora.app.data.*

class GlassSettingsMigrationTest {
    @Test fun removesOnlyTheRetiredOverrideOnce() = runBlocking {
        val retired = booleanPreferencesKey("liquid_glass_reduce_transparency")
        val style = stringPreferencesKey("tab_bar_style")
        val haptics = booleanPreferencesKey("haptics_enabled")
        for (bar in listOf("classic", "liquid_glass")) {
            for (enabled in listOf(true, false)) {
                val old = preferencesOf(retired to enabled, style to bar, haptics to false)
                assertTrue(GlassSettingsMigration.shouldMigrate(old))
                val updated = GlassSettingsMigration.migrate(old)
                assertEquals(preferencesOf(style to bar, haptics to false), updated)
                assertFalse(GlassSettingsMigration.shouldMigrate(updated))
            }
        }
    }

    @Test fun newInstallSkipsMigration() = runBlocking {
        assertFalse(GlassSettingsMigration.shouldMigrate(preferencesOf()))
    }
}
