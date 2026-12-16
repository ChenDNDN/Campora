package cn.campora.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import cn.campora.app.school.bupt.SchoolCas

/** Only the configured HTTPS App Link is forwarded. Validation also checks
 * the one-time random state and the school CAS response. */
class SchoolAuthCallbackActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = intent?.data
        if (uri != null && SchoolCas.matchesCallback(uri)) {
            startActivity(
                Intent(this, MainActivity::class.java).setData(uri)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        }
        finish()
    }
}

