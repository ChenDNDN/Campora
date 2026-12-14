package com.campus.assistant

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class BackupCodecTest {
    @Test fun acceptsCamporaAndLegacyPackageIds() {
        val appIds = listOf(
            "cn.campora.app",
            "com.campus.assistant",
            "cn.bupt.assistant",
            "com.bupt.assistant",
            "cn.bupt.assistant.nativepreview"
        )
        appIds.forEach { appId ->
            val backup = JSONObject()
                .put("app", appId)
                .put("schemaVersion", 1)
                .put("data", JSONObject())
            assertNotNull(BackupCodec.decode(backup.toString().toByteArray(Charsets.UTF_8)))
        }
    }

    @Test fun exportsWithCamporaApplicationId() {
        val exported = JSONObject(BackupCodec.encode(JSONObject()).toString(Charsets.UTF_8))
        assertEquals("cn.campora.app", exported.getString("app"))
        assertEquals(1, exported.getInt("schemaVersion"))
    }
}
