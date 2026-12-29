package `in`.dakia.sms.service

import android.app.Service
import android.content.Intent
import android.net.Uri
import android.os.IBinder
import `in`.dakia.sms.data.SmsRepository
import `in`.dakia.sms.dlt.OtpAndScamEngine

/**
 * Required for Android ROLE_SMS default SMS app role (quick reply from incoming call screen).
 */
class HeadlessSmsSendService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "android.intent.action.RESPOND_VIA_MESSAGE") {
            val uri: Uri? = intent.data
            val scheme = uri?.scheme?.lowercase()
            if (scheme in setOf("sms", "smsto", "mms", "mmsto")) {
                val address = OtpAndScamEngine.sanitizeAddress(uri?.schemeSpecificPart?.substringBefore("?"))
                val message = intent.getStringExtra(Intent.EXTRA_TEXT)?.take(1000).orEmpty()
                if (address.isNotBlank() && message.isNotBlank()) {
                    SmsRepository(this).sendSms(address, message, 0)
                }
            }
        }
        stopSelf(startId)
        return START_NOT_STICKY
    }
}
