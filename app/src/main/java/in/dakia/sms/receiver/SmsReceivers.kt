package `in`.dakia.sms.receiver

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Telephony
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import `in`.dakia.sms.DakiaApp
import `in`.dakia.sms.MainActivity
import `in`.dakia.sms.R
import `in`.dakia.sms.data.DakiaPreferences
import `in`.dakia.sms.data.SmsRepository
import `in`.dakia.sms.dlt.DltDecoder
import `in`.dakia.sms.dlt.OtpAndScamEngine
import `in`.dakia.sms.model.LockScreenPrivacyMode
import `in`.dakia.sms.model.SmsCategory

/** Handles incoming SMS when Dakia IS the default SMS app (SMS_DELIVER). */
class SmsDeliverReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (messages.isEmpty()) return

        val address = OtpAndScamEngine.sanitizeAddress(messages.first().originatingAddress)
        if (address.isEmpty()) return
        val body = messages.joinToString(separator = "") { it.messageBody.orEmpty() }
        val ts = messages.first().timestampMillis
        // Preserve real multi-SIM subscription ID so dual-SIM badges stay accurate
        val subId = intent.getIntExtra("subscription", intent.getIntExtra("android.telephony.extra.SUBSCRIPTION_INDEX", -1))

        val repo = SmsRepository(context)
        val prefs = repo.prefs
        val settings = prefs.loadSettings()
        val blocked = prefs.getBlockedAddresses().contains(address.uppercase().trim())
        val keywordBlocked = prefs.getSpamKeywords().any { kw -> body.lowercase().contains(kw) }
        val dltCheck = DltDecoder.decode(address, repo.resolveContactName(address))
        val unknownBlocked = settings.blockUnknownSenders &&
            dltCheck.isPersonalNumber &&
            repo.resolveContactName(address) == null
        if (!blocked && !keywordBlocked && !unknownBlocked) {
            runCatching {
                val values = ContentValues().apply {
                    put(Telephony.Sms.Inbox.ADDRESS, address)
                    put(Telephony.Sms.Inbox.BODY, body)
                    put(Telephony.Sms.Inbox.DATE, ts)
                    put(Telephony.Sms.Inbox.READ, 0)
                    if (subId > 0) put(Telephony.Sms.SUBSCRIPTION_ID, subId)
                }
                context.contentResolver.insert(Telephony.Sms.Inbox.CONTENT_URI, values)
            }
            SmsNotificationHelper.showIncoming(context, address, body, subId)
        }
    }
}

/** Handles incoming SMS notification & OTP copy when Dakia is NOT yet the default SMS app. */
class SmsFallbackReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        if (SmsRepository(context).isDefaultSmsApp()) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (messages.isEmpty()) return

        val address = OtpAndScamEngine.sanitizeAddress(messages.first().originatingAddress)
        if (address.isEmpty()) return
        val body = messages.joinToString(separator = "") { it.messageBody.orEmpty() }
        val subId = intent.getIntExtra("subscription", -1)
        val prefs = DakiaPreferences(context)
        if (!prefs.getBlockedAddresses().contains(address.uppercase().trim())) {
            SmsNotificationHelper.showIncoming(context, address, body, subId)
        }
    }
}

/** Tracks sent SMS result codes and marks failed messages in the Telephony provider. */
class SmsSentReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val msgUriStr = intent.getStringExtra("msg_uri") ?: return
        if (!SmsRepository(context).isDefaultSmsApp()) return
        val msgUri = runCatching { Uri.parse(msgUriStr) }.getOrNull() ?: return
        runCatching {
            val values = ContentValues()
            if (resultCode == Activity.RESULT_OK) {
                values.put(Telephony.Sms.STATUS, Telephony.Sms.STATUS_COMPLETE)
                values.put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_SENT)
            } else {
                values.put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_FAILED)
                Toast.makeText(context, "SMS failed to send", Toast.LENGTH_SHORT).show()
            }
            context.contentResolver.update(msgUri, values, null, null)
        }
    }
}

/** Required stub for Android ROLE_SMS default messaging app eligibility. */
class MmsDeliverReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.WAP_PUSH_DELIVER_ACTION) return
        // Offline-first SMS messenger: MMS WAP push acknowledged for ROLE_SMS compliance.
    }
}

/** Handles Copy OTP, Mark Read, and inline Quick Reply actions from notifications. */
class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val notifId = intent.getIntExtra("notif_id", 0)
        val nm = context.getSystemService(NotificationManager::class.java)
        when (intent.action) {
            ACTION_COPY_OTP -> {
                val otp = intent.getStringExtra("otp_code")?.take(12) ?: return
                val cb = context.getSystemService(ClipboardManager::class.java)
                val clip = ClipData.newPlainText("OTP", otp)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    clip.description.extras = android.os.PersistableBundle().apply {
                        putBoolean("android.content.extra.IS_SENSITIVE", true)
                    }
                }
                cb?.setPrimaryClip(clip)
                Toast.makeText(context, "Copied OTP $otp", Toast.LENGTH_SHORT).show()
                if (notifId != 0) nm?.cancel(notifId)
            }
            ACTION_QUICK_REPLY -> {
                val replyText = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(KEY_REPLY)?.toString()
                val address = OtpAndScamEngine.sanitizeAddress(intent.getStringExtra("address"))
                val simSlot = intent.getIntExtra("sim_slot", 0)
                if (!replyText.isNullOrBlank() && address.isNotBlank()) {
                    SmsRepository(context).sendSms(address, replyText, simSlot)
                }
                if (notifId != 0) nm?.cancel(notifId)
            }
            ACTION_MARK_READ -> {
                val address = OtpAndScamEngine.sanitizeAddress(intent.getStringExtra("address"))
                if (address.isNotBlank()) {
                    val repo = SmsRepository(context)
                    if (repo.isDefaultSmsApp()) {
                        runCatching {
                            val values = ContentValues().apply { put(Telephony.Sms.READ, 1) }
                            context.contentResolver.update(
                                Telephony.Sms.Inbox.CONTENT_URI,
                                values,
                                "${Telephony.Sms.ADDRESS} = ? AND ${Telephony.Sms.READ} = 0",
                                arrayOf(address)
                            )
                        }
                    }
                }
                if (notifId != 0) nm?.cancel(notifId)
            }
            ACTION_DISMISS -> {
                if (notifId != 0) nm?.cancel(notifId)
            }
        }
    }

    companion object {
        const val ACTION_COPY_OTP = "in.dakia.sms.ACTION_COPY_OTP"
        const val ACTION_QUICK_REPLY = "in.dakia.sms.ACTION_QUICK_REPLY"
        const val ACTION_MARK_READ = "in.dakia.sms.ACTION_MARK_READ"
        const val ACTION_DISMISS = "in.dakia.sms.ACTION_DISMISS"
        const val KEY_REPLY = "key_quick_reply"
    }
}

class ScheduledSmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra("scheduled_id", -1L)
        if (id <= 0) return
        val repo = SmsRepository(context)
        val list = repo.prefs.getScheduledMessages()
        val item = list.firstOrNull { it.id == id } ?: return
        repo.sendSms(item.address, item.body, item.simSlot)
        repo.prefs.saveScheduledMessages(list.filterNot { it.id == id })
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            SmsRepository(context).rearmAllScheduledAlarms()
        }
    }
}

object SmsNotificationHelper {
    fun showIncoming(context: Context, address: String, body: String, subId: Int = -1) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val prefs = DakiaPreferences(context)
        val settings = prefs.loadSettings()
        val repo = SmsRepository(context)
        val contactName = repo.resolveContactName(address)
        val dlt = DltDecoder.decode(address, contactName)
        val otp = OtpAndScamEngine.extractOtp(body)
        val scam = OtpAndScamEngine.assessScamRisk(body, dlt)
        val simInfo = repo.getActiveSims().firstOrNull { it.subscriptionId == subId }

        val isPromo = dlt.effectiveCategory == SmsCategory.PROMO
        val isMuted = prefs.getMutedAddresses().contains(address.uppercase().trim())

        val channel = when {
            scam.isFlagged -> DakiaApp.CH_SPAM
            isPromo -> DakiaApp.CH_PROMO
            dlt.effectiveCategory == SmsCategory.GOVT -> DakiaApp.CH_GOVT
            otp != null || dlt.suffix.tag == "T" -> DakiaApp.CH_OTP
            dlt.effectiveCategory == SmsCategory.FINANCE -> DakiaApp.CH_SERVICE
            else -> DakiaApp.CH_PERSONAL
        }

        val notifId = address.hashCode() and 0x7fffffff
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_address", address)
        }
        val openPi = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = buildString {
            append(dlt.displayName)
            if (dlt.suffix.badgeText.isNotEmpty()) append(" (${dlt.suffix.badgeText})")
            if (scam.isFlagged) append(" · ⚠ Warning")
        }

        val displayBody = if (otp != null && settings.redactOtpOnLockScreen) {
            body.replace(otp.first, "••••••")
        } else {
            body
        }

        val subText = listOfNotNull(
            address.takeIf { dlt.isDltHeader },
            simInfo?.shortLabel
        ).joinToString(" · ").takeIf { it.isNotEmpty() }

        // 3-mode Lock Screen Privacy: SHOW_ALL / SENDER_ONLY / HIDDEN
        val publicVersion = when (settings.lockScreenMode) {
            LockScreenPrivacyMode.HIDDEN -> NotificationCompat.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_stat_dakia)
                .setContentTitle("Dakia")
                .setContentText("New encrypted SMS received")
                .build()
            LockScreenPrivacyMode.SENDER_ONLY -> NotificationCompat.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_stat_dakia)
                .setContentTitle(title)
                .setContentText("New message")
                .build()
            LockScreenPrivacyMode.SHOW_ALL -> NotificationCompat.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_stat_dakia)
                .setContentTitle(title)
                .setContentText(displayBody)
                .build()
        }

        val notifVisibility = when {
            settings.lockScreenMode == LockScreenPrivacyMode.SHOW_ALL && !(otp != null && settings.redactOtpOnLockScreen) ->
                NotificationCompat.VISIBILITY_PUBLIC
            else -> NotificationCompat.VISIBILITY_PRIVATE
        }

        val builder = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_dakia)
            .setContentTitle(title)
            .setContentText(displayBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(displayBody))
            .setSubText(subText)
            .setContentIntent(openPi)
            .setAutoCancel(true)
            .setSilent(isMuted || (isPromo && settings.mutePromoAlerts) || scam.isFlagged)
            .setVisibility(notifVisibility)
            .setPublicVersion(publicVersion)

        // Mark Read notification action
        val markReadIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_MARK_READ
            putExtra("address", address)
            putExtra("notif_id", notifId)
        }
        val markReadPi = PendingIntent.getBroadcast(
            context,
            notifId + 3,
            markReadIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        builder.addAction(0, "Mark read", markReadPi)

        if (otp != null) {
            val copyIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_COPY_OTP
                putExtra("otp_code", otp.first)
                putExtra("notif_id", notifId)
            }
            val copyPi = PendingIntent.getBroadcast(
                context,
                notifId + 1,
                copyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Copy ${otp.first}", copyPi)
        }

        if (dlt.isPersonalNumber) {
            val remoteInput = RemoteInput.Builder(NotificationActionReceiver.KEY_REPLY)
                .setLabel("Reply")
                .build()
            val replyIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_QUICK_REPLY
                putExtra("address", address)
                putExtra("sim_slot", simInfo?.slotIndex ?: 0)
                putExtra("notif_id", notifId)
            }
            val replyPi = PendingIntent.getBroadcast(
                context,
                notifId + 2,
                replyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            builder.addAction(
                NotificationCompat.Action.Builder(0, "Reply", replyPi)
                    .addRemoteInput(remoteInput)
                    .build()
            )
        }

        runCatching {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm?.notify(notifId, builder.build())
        }
    }
}
