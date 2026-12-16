package cn.campora.app.design

import org.junit.Assert.assertEquals
import org.junit.Test

class CampusDesignThemeTest {
    @Test fun migratesPreviousGlassPreference() {
        assertEquals(CampusDesignTheme.LIQUID_GLASS,CampusDesignTheme.fromId("glass"))
        assertEquals(CampusDesignTheme.LIQUID_GLASS,CampusDesignTheme.fromId("liquid_glass"))
        assertEquals("Liquid Glass",CampusDesignTheme.LIQUID_GLASS.label)
        assertEquals(CampusDesignTheme.CLASSIC,CampusDesignTheme.fromId("classic"))
        assertEquals(CampusDesignTheme.CLASSIC,CampusDesignTheme.fromId(null))
        assertEquals(CampusDesignTheme.CLASSIC,CampusDesignTheme.fromId("unknown"))
    }
}
