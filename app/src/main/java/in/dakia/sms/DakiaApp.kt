package `in`.dakia.sms

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import `in`.dakia.sms.dlt.TraiDirectory

class DakiaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        // Preload official TRAI 23,190-header directory off the main thread (~35 ms)
        Thread({ TraiDirectory.init(applicationContext) }, "trai-dir-loader").start()
    }

    private fun createNotificationChannels() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val channels = listOf(
            NotificationChannel(CH_OTP, getString(R.string.notif_channel_otp), NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Instant OTPs and bank transaction alerts (-T)"
            },
            NotificationChannel(CH_GOVT, getString(R.string.notif_channel_govt), NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Verified government and utility alerts (-G)"
            },
            NotificationChannel(CH_PERSONAL, getString(R.string.notif_channel_personal), NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Messages from contacts and mobile numbers"
            },
            NotificationChannel(CH_SERVICE, getString(R.string.notif_channel_service), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Deliveries, telecom, and service updates (-S)"
            },
            NotificationChannel(CH_PROMO, getString(R.string.notif_channel_promo), NotificationManager.IMPORTANCE_LOW).apply {
                description = "Promotional offers (-P), silenced by default"
                setSound(null, null)
                enableVibration(false)
            },
            NotificationChannel(CH_SPAM, getString(R.string.notif_channel_spam), NotificationManager.IMPORTANCE_MIN).apply {
                description = "Flagged impersonation and phishing SMS"
                setSound(null, null)
                enableVibration(false)
            }
        )
        nm.createNotificationChannels(channels)
    }

    companion object {
        const val CH_OTP = "dakia_otp"
        const val CH_GOVT = "dakia_govt"
        const val CH_PERSONAL = "dakia_personal"
        const val CH_SERVICE = "dakia_service"
        const val CH_PROMO = "dakia_promo"
        const val CH_SPAM = "dakia_spam"
    }
}
