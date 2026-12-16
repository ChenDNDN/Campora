package cn.campora.app.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupCodecTest {
    private fun backup(appId: String) = JSONObject()
        .put("app", appId)
        .put("schemaVersion", 1)
        .put("data", JSONObject())
        .toString()
        .toByteArray(Charsets.UTF_8)

    @Test fun acceptsOnlyCurrentCamporaApplicationId() {
        assertNotNull(BackupCodec.decode(backup("cn.campora.app")))
    }

    @Test fun rejectsBackupsFromOtherApplicationIds() {
        listOf("", "org.example.other", "cn.campora.legacy").forEach { appId ->
            assertThrows(IllegalArgumentException::class.java) {
                BackupCodec.decode(backup(appId))
            }
        }
    }

    @Test fun exportsWithCamporaApplicationId() {
        val exported = JSONObject(BackupCodec.encode(JSONObject()).toString(Charsets.UTF_8))
        assertEquals("cn.campora.app", exported.getString("app"))
        assertEquals(1, exported.getInt("schemaVersion"))
    }
}
