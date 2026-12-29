package `in`.dakia.sms.data

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.app.role.RoleManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.provider.Telephony
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat
import `in`.dakia.sms.dlt.DltDecoder
import `in`.dakia.sms.dlt.OtpAndScamEngine
import `in`.dakia.sms.dlt.TraiDirectory
import `in`.dakia.sms.model.AutoDeleteOtpMode
import `in`.dakia.sms.model.DltInfo
import `in`.dakia.sms.model.ScheduledSms
import `in`.dakia.sms.model.SimInfo
import `in`.dakia.sms.model.SmsCategory
import `in`.dakia.sms.model.SmsMessageItem
import `in`.dakia.sms.model.SmsThread
import `in`.dakia.sms.receiver.ScheduledSmsReceiver
import `in`.dakia.sms.receiver.SmsSentReceiver
import `in`.dakia.sms.security.DakiaCrypto
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

class SmsRepository(private val context: Context) {

    val prefs = DakiaPreferences(context)
    // Thread-safe cache; "" sentinel represents "no matching contact found"
    private val contactCache = ConcurrentHashMap<String, String>()

    fun hasSmsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
    }

    fun hasContactsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
    }

    fun hasSendPermission(): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED
    }

    fun isDefaultSmsApp(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            rm?.isRoleHeld(RoleManager.ROLE_SMS) == true
        } else {
            Telephony.Sms.getDefaultSmsPackage(context) == context.packageName
        }
    }

    @SuppressLint("MissingPermission")
    fun getActiveSims(): List<SimInfo> {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            return listOf(SimInfo(0, -1, "SIM 1", "Primary"))
        }
        return runCatching {
            val sm = context.getSystemService(SubscriptionManager::class.java)
            val subs = sm?.activeSubscriptionInfoList.orEmpty()
            if (subs.isEmpty()) {
                listOf(SimInfo(0, -1, "SIM 1", "Primary"))
            } else {
                subs.mapIndexed { idx, info ->
                    val carrier = info.carrierName?.toString()?.takeIf { it.isNotBlank() } ?: "Carrier ${idx + 1}"
                    SimInfo(
                        slotIndex = info.simSlotIndex.coerceAtLeast(0),
                        subscriptionId = info.subscriptionId,
                        displayName = "SIM ${info.simSlotIndex + 1}",
                        carrierName = carrier
                    )
                }.sortedBy { it.slotIndex }
            }
        }.getOrElse { listOf(SimInfo(0, -1, "SIM 1", "Primary")) }
    }

    fun loadThreads(): List<SmsThread> {
        // Ensure official 23,190-header TRAI directory is loaded before decoding senders
        TraiDirectory.init(context)
        if (!hasSmsPermission()) {
            return emptyList()
        }

        val settings = prefs.loadSettings()
        val pinned = prefs.getPinnedAddresses()
        val blocked = prefs.getBlockedAddresses()
        val muted = prefs.getMutedAddresses()
        val archived = prefs.getArchivedAddresses()
        val overrides = prefs.getCategoryOverrides()
        val keywords = prefs.getSpamKeywords()
        val sims = getActiveSims().associateBy { it.subscriptionId }
        val dltCache = HashMap<String, DltInfo>()

        val projection = arrayOf(
            Telephony.Sms._ID,
            Telephony.Sms.THREAD_ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE,
            Telephony.Sms.TYPE,
            Telephony.Sms.READ,
            Telephony.Sms.STATUS,
            Telephony.Sms.SUBSCRIPTION_ID
        )

        val threadMap = linkedMapOf<Long, MutableList<SmsMessageItem>>()
        val unreadCounts = mutableMapOf<Long, Int>()
        val totalCounts = mutableMapOf<Long, Int>()
        runCatching {
            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                projection,
                null,
                null,
                "${Telephony.Sms.DATE} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(Telephony.Sms._ID)
                val tidIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.THREAD_ID)
                val addrIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
                val bodyIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
                val dateIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)
                val typeIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.TYPE)
                val readIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.READ)
                val statusIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.STATUS)
                val subIdx = cursor.getColumnIndex(Telephony.Sms.SUBSCRIPTION_ID)

                var count = 0
                while (cursor.moveToNext() && count < 2000) {
                    count++
                    val addr = cursor.getString(addrIdx)?.takeIf { it.isNotBlank() } ?: continue
                    val tid = cursor.getLong(tidIdx)
                    val body = cursor.getString(bodyIdx).orEmpty()
                    val ts = cursor.getLong(dateIdx)
                    val type = cursor.getInt(typeIdx)
                    val read = cursor.getInt(readIdx) == 1
                    val status = cursor.getInt(statusIdx)
                    val subId = if (subIdx >= 0) cursor.getInt(subIdx) else -1
                    val simSlot = sims[subId]?.slotIndex ?: 0

                    totalCounts[tid] = (totalCounts[tid] ?: 0) + 1
                    if (type == Telephony.Sms.MESSAGE_TYPE_INBOX && !read) {
                        unreadCounts[tid] = (unreadCounts[tid] ?: 0) + 1
                    }

                    val list = threadMap.getOrPut(tid) { mutableListOf() }
                    if (list.size < 10) {
                        val isLatest = list.isEmpty()
                        val isIncoming = type == Telephony.Sms.MESSAGE_TYPE_INBOX
                        val dlt = dltCache.getOrPut(addr) { DltDecoder.decode(addr, resolveContactName(addr)) }
                        // Run full regex suite only on the thread's latest message; older messages only check OTP
                        val otp = if (isIncoming) OtpAndScamEngine.extractOtp(body) else null
                        val fin = if (isLatest) OtpAndScamEngine.extractFinancialDetails(body) else null
                        val urls = if (isLatest && isIncoming) OtpAndScamEngine.extractUrls(body) else emptyList()
                        val scam = if (isLatest && isIncoming) {
                            OtpAndScamEngine.assessScamRisk(body, dlt, urls)
                        } else {
                            `in`.dakia.sms.model.ScamAssessment(`in`.dakia.sms.model.RiskLevel.NONE, emptyList(), emptyList())
                        }
                        list.add(
                            SmsMessageItem(
                                id = cursor.getLong(idIdx),
                                threadId = tid,
                                address = addr,
                                body = body,
                                timestamp = ts,
                                isIncoming = isIncoming,
                                isRead = read,
                                simSlot = simSlot,
                                deliveryStatus = when {
                                    type == Telephony.Sms.MESSAGE_TYPE_FAILED -> -1
                                    status == Telephony.Sms.STATUS_COMPLETE -> 2
                                    type == Telephony.Sms.MESSAGE_TYPE_SENT -> 1
                                    else -> 0
                                },
                                otpCode = otp?.first,
                                otpPurpose = otp?.second,
                                financial = fin,
                                scam = scam,
                                links = urls
                            )
                        )
                    }
                }
            }
        }

        return threadMap.mapNotNull { (tid, msgs) ->
            val last = msgs.firstOrNull() ?: return@mapNotNull null
            val addr = last.address
            val key = addr.uppercase().trim()
            val dlt = dltCache.getOrPut(addr) { DltDecoder.decode(addr, resolveContactName(addr)) }
            val latestOtp = msgs.firstOrNull { it.otpCode != null && it.isIncoming }?.otpCode
            val hasKeywordSpam = keywords.any { kw -> last.body.lowercase().contains(kw) }
            val hasScam = msgs.any { it.scam.isFlagged } || hasKeywordSpam
            val category = when {
                overrides.containsKey(key) -> overrides[key]!!
                hasScam || key in blocked -> SmsCategory.SPAM
                else -> dlt.effectiveCategory
            }
            val simInfo = sims.values.firstOrNull { it.slotIndex == last.simSlot }
            SmsThread(
                threadId = tid,
                address = addr,
                dltInfo = dlt,
                category = category,
                lastMessage = last,
                unreadCount = unreadCounts[tid] ?: msgs.count { it.isIncoming && !it.isRead },
                messageCount = totalCounts[tid] ?: msgs.size,
                isPinned = key in pinned,
                isMuted = key in muted || (settings.mutePromoAlerts && category == SmsCategory.PROMO),
                isArchived = key in archived,
                isBlocked = key in blocked,
                isSpam = category == SmsCategory.SPAM,
                hasOtp = latestOtp != null,
                latestOtp = latestOtp,
                hasScamWarning = hasScam,
                simSlot = last.simSlot,
                simLabel = simInfo?.shortLabel ?: "SIM ${last.simSlot + 1}"
            )
        }.sortedWith(compareByDescending<SmsThread> { it.isPinned }.thenByDescending { it.lastMessage.timestamp })
    }

    fun loadMessages(threadId: Long): List<SmsMessageItem> {
        if (!hasSmsPermission()) {
            return emptyList()
        }
        val sims = getActiveSims().associateBy { it.subscriptionId }
        val projection = arrayOf(
            Telephony.Sms._ID,
            Telephony.Sms.THREAD_ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE,
            Telephony.Sms.TYPE,
            Telephony.Sms.READ,
            Telephony.Sms.STATUS,
            Telephony.Sms.SUBSCRIPTION_ID
        )
        val result = mutableListOf<SmsMessageItem>()
        runCatching {
            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                projection,
                "${Telephony.Sms.THREAD_ID} = ?",
                arrayOf(threadId.toString()),
                "${Telephony.Sms.DATE} ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(Telephony.Sms._ID)
                val tidIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.THREAD_ID)
                val addrIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
                val bodyIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
                val dateIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)
                val typeIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.TYPE)
                val readIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.READ)
                val statusIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.STATUS)
                val subIdx = cursor.getColumnIndex(Telephony.Sms.SUBSCRIPTION_ID)

                while (cursor.moveToNext()) {
                    val addr = cursor.getString(addrIdx).orEmpty()
                    val body = cursor.getString(bodyIdx).orEmpty()
                    val dlt = DltDecoder.decode(addr, resolveContactName(addr))
                    val otp = OtpAndScamEngine.extractOtp(body)
                    val fin = OtpAndScamEngine.extractFinancialDetails(body)
                    val urls = OtpAndScamEngine.extractUrls(body)
                    val scam = OtpAndScamEngine.assessScamRisk(body, dlt, urls)
                    val type = cursor.getInt(typeIdx)
                    val status = cursor.getInt(statusIdx)
                    val subId = if (subIdx >= 0) cursor.getInt(subIdx) else -1
                    val simSlot = sims[subId]?.slotIndex ?: 0
                    result.add(
                        SmsMessageItem(
                            id = cursor.getLong(idIdx),
                            threadId = cursor.getLong(tidIdx),
                            address = addr,
                            body = body,
                            timestamp = cursor.getLong(dateIdx),
                            isIncoming = type == Telephony.Sms.MESSAGE_TYPE_INBOX,
                            isRead = cursor.getInt(readIdx) == 1,
                            simSlot = simSlot,
                            deliveryStatus = when {
                                type == Telephony.Sms.MESSAGE_TYPE_FAILED -> -1
                                status == Telephony.Sms.STATUS_COMPLETE -> 2
                                type == Telephony.Sms.MESSAGE_TYPE_SENT -> 1
                                else -> 0
                            },
                            otpCode = otp?.first,
                            otpPurpose = otp?.second,
                            financial = fin,
                            scam = scam,
                            links = urls
                        )
                    )
                }
            }
        }
        return result
    }

    fun markThreadRead(threadId: Long) {
        if (!hasSmsPermission() || !isDefaultSmsApp()) return
        runCatching {
            val values = ContentValues().apply { put(Telephony.Sms.READ, 1) }
            context.contentResolver.update(
                Telephony.Sms.Inbox.CONTENT_URI,
                values,
                "${Telephony.Sms.THREAD_ID} = ? AND ${Telephony.Sms.READ} = 0",
                arrayOf(threadId.toString())
            )
        }
    }

    fun markAllRead(): Int {
        if (!hasSmsPermission() || !isDefaultSmsApp()) return 0
        return runCatching {
            val values = ContentValues().apply { put(Telephony.Sms.READ, 1) }
            context.contentResolver.update(
                Telephony.Sms.Inbox.CONTENT_URI,
                values,
                "${Telephony.Sms.READ} = 0",
                null
            )
        }.getOrDefault(0)
    }

    fun deleteThread(threadId: Long): Boolean {
        if (!isDefaultSmsApp()) return false
        return runCatching {
            context.contentResolver.delete(
                Telephony.Sms.CONTENT_URI,
                "${Telephony.Sms.THREAD_ID} = ?",
                arrayOf(threadId.toString())
            ) > 0
        }.getOrDefault(false)
    }

    fun deleteMessage(messageId: Long): Boolean {
        if (!isDefaultSmsApp()) return false
        return runCatching {
            context.contentResolver.delete(
                Uri.withAppendedPath(Telephony.Sms.CONTENT_URI, messageId.toString()),
                null,
                null
            ) > 0
        }.getOrDefault(false)
    }

    fun sendSms(address: String, body: String, simSlot: Int): Result<Long> {
        val cleanAddress = OtpAndScamEngine.sanitizeAddress(address)
        if (cleanAddress.isBlank() || body.isBlank()) return Result.failure(IllegalArgumentException("Empty recipient or message"))
        if (!hasSendPermission()) return Result.failure(SecurityException("SMS send permission not granted"))

        return runCatching {
            val sims = getActiveSims()
            val chosenSubId = sims.firstOrNull { it.slotIndex == simSlot }?.subscriptionId ?: -1
            val smsManager: SmsManager = if (chosenSubId > 0) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.getSystemService(SmsManager::class.java).createForSubscriptionId(chosenSubId)
                } else {
                    @Suppress("DEPRECATION")
                    SmsManager.getSmsManagerForSubscriptionId(chosenSubId)
                }
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.getSystemService(SmsManager::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    SmsManager.getDefault()
                }
            }

            val settings = prefs.loadSettings()
            val preparedBody = if (settings.stripAccents) OtpAndScamEngine.stripLatinAccents(body) else body

            // Write sent SMS first so we can attach the URI to the sent-status callback
            val insertedUri = if (isDefaultSmsApp()) {
                val values = ContentValues().apply {
                    put(Telephony.Sms.ADDRESS, cleanAddress)
                    put(Telephony.Sms.BODY, preparedBody)
                    put(Telephony.Sms.DATE, System.currentTimeMillis())
                    put(Telephony.Sms.READ, 1)
                    put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_SENT)
                    if (chosenSubId > 0) put(Telephony.Sms.SUBSCRIPTION_ID, chosenSubId)
                }
                context.contentResolver.insert(Telephony.Sms.Sent.CONTENT_URI, values)
            } else null

            val sentPi = if (settings.requestDeliveryReports) {
                val sentIntent = Intent(context, SmsSentReceiver::class.java).apply {
                    insertedUri?.let { putExtra("msg_uri", it.toString()) }
                }
                PendingIntent.getBroadcast(
                    context,
                    (System.currentTimeMillis() and 0xffff).toInt(),
                    sentIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            } else null

            val parts = smsManager.divideMessage(preparedBody)
            if (parts.size > 1) {
                val sentIntents = sentPi?.let { pi -> ArrayList<PendingIntent>(parts.size).apply { repeat(parts.size) { add(pi) } } }
                smsManager.sendMultipartTextMessage(cleanAddress, null, parts, sentIntents, null)
            } else {
                smsManager.sendTextMessage(cleanAddress, null, preparedBody, sentPi, null)
            }
            System.currentTimeMillis()
        }
    }

    fun scheduleSms(address: String, body: String, simSlot: Int, triggerAtMillis: Long): ScheduledSms {
        val item = ScheduledSms(
            id = System.currentTimeMillis(),
            address = address.trim(),
            body = body.trim(),
            simSlot = simSlot,
            scheduledAtMillis = triggerAtMillis
        )
        val current = prefs.getScheduledMessages().toMutableList()
        current.add(item)
        prefs.saveScheduledMessages(current)
        armAlarm(item)
        return item
    }

    fun cancelScheduledSms(id: Long) {
        val current = prefs.getScheduledMessages().filterNot { it.id == id }
        prefs.saveScheduledMessages(current)
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(
            context,
            id.toInt(),
            Intent(context, ScheduledSmsReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.cancel(pi)
    }

    fun rearmAllScheduledAlarms() {
        val now = System.currentTimeMillis()
        prefs.getScheduledMessages().forEach { item ->
            if (item.scheduledAtMillis > now) armAlarm(item)
        }
    }

    private fun armAlarm(item: ScheduledSms) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(context, ScheduledSmsReceiver::class.java).apply {
            putExtra("scheduled_id", item.id)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            item.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, item.scheduledAtMillis, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, item.scheduledAtMillis, pi)
            }
        }
    }

    /**
     * Deletes expired OTP messages when Dakia is the default SMS app.
     * Returns number of deleted messages.
     */
    fun cleanExpiredOtps(mode: AutoDeleteOtpMode): Int {
        if (mode == AutoDeleteOtpMode.OFF || !isDefaultSmsApp() || !hasSmsPermission()) return 0
        val cutoff = System.currentTimeMillis() - mode.maxAgeMillis
        val toDelete = mutableListOf<Long>()
        runCatching {
            context.contentResolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                arrayOf(Telephony.Sms._ID, Telephony.Sms.BODY, Telephony.Sms.DATE),
                "${Telephony.Sms.DATE} < ?",
                arrayOf(cutoff.toString()),
                null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(Telephony.Sms._ID)
                val bodyIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
                while (cursor.moveToNext()) {
                    val body = cursor.getString(bodyIdx).orEmpty()
                    if (OtpAndScamEngine.extractOtp(body) != null) {
                        toDelete.add(cursor.getLong(idIdx))
                    }
                }
            }
        }
        var deleted = 0
        toDelete.forEach { id -> if (deleteMessage(id)) deleted++ }
        return deleted
    }

    /** Creates a plain JSON SMS backup payload. */
    fun exportPlainJsonBackup(): Result<String> = runCatching {
        buildBackupJson().toString(2)
    }

    /** Restores preferences and deduplicated SMS messages from a plain JSON export. */
    fun importPlainJsonBackup(rawJson: String): Result<String> = runCatching {
        require(rawJson.length <= 20 * 1024 * 1024) { "JSON file exceeds maximum safe size" }
        restoreFromJsonObject(JSONObject(rawJson))
    }

    /**
     * Creates a password-encrypted AES-256-GCM offline backup payload (.dakia).
     */
    fun exportEncryptedBackup(password: String): Result<String> = runCatching {
        DakiaCrypto.encryptBackup(buildBackupJson().toString(), password)
    }

    /**
     * Restores preferences (and deduplicated messages when default SMS app) from an encrypted .dakia backup.
     */
    fun importEncryptedBackup(payload: String, password: String): Result<String> = runCatching {
        restoreFromJsonObject(JSONObject(DakiaCrypto.decryptBackup(payload, password)))
    }

    private fun buildBackupJson(): JSONObject = JSONObject().apply {
        put("app", "Dakia")
        put("version", 2)
        put("exportedAt", System.currentTimeMillis())
        put("preferences", prefs.exportPreferencesJson())
        val messagesArr = JSONArray()
        if (hasSmsPermission()) {
            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                arrayOf(
                    Telephony.Sms.ADDRESS,
                    Telephony.Sms.BODY,
                    Telephony.Sms.DATE,
                    Telephony.Sms.TYPE,
                    Telephony.Sms.READ,
                    Telephony.Sms.SUBSCRIPTION_ID
                ),
                null,
                null,
                "${Telephony.Sms.DATE} DESC"
            )?.use { c ->
                var count = 0
                while (c.moveToNext() && count < 5000) {
                    count++
                    messagesArr.put(
                        JSONObject().apply {
                            put("address", c.getString(0).orEmpty())
                            put("body", c.getString(1).orEmpty())
                            put("date", c.getLong(2))
                            put("type", c.getInt(3))
                            put("read", c.getInt(4))
                            put("subId", c.getInt(5))
                        }
                    )
                }
            }
        }
        put("messages", messagesArr)
    }

    private fun restoreFromJsonObject(json: JSONObject): String {
        json.optJSONObject("preferences")?.let { prefs.importPreferencesJson(it) }
        val msgs = json.optJSONArray("messages") ?: JSONArray()
        val cap = msgs.length().coerceAtMost(5000)
        var restored = 0
        var skipped = 0
        if (isDefaultSmsApp() && cap > 0) {
            val existing = HashSet<String>()
            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.DATE, Telephony.Sms.BODY),
                null, null, null
            )?.use { c ->
                while (c.moveToNext()) {
                    existing.add("${c.getString(0).orEmpty()}|${c.getLong(1)}|${c.getString(2).orEmpty().hashCode()}")
                }
            }
            for (i in 0 until cap) {
                val o = msgs.optJSONObject(i) ?: continue
                val addr = OtpAndScamEngine.sanitizeAddress(o.optString("address"))
                val body = o.optString("body")
                val date = o.optLong("date")
                if (addr.isEmpty()) continue
                val key = "$addr|$date|${body.hashCode()}"
                if (key in existing) {
                    skipped++
                    continue
                }
                val subId = o.optInt("subId", -1)
                val values = ContentValues().apply {
                    put(Telephony.Sms.ADDRESS, addr)
                    put(Telephony.Sms.BODY, body)
                    put(Telephony.Sms.DATE, date)
                    put(Telephony.Sms.TYPE, o.optInt("type", Telephony.Sms.MESSAGE_TYPE_INBOX))
                    put(Telephony.Sms.READ, o.optInt("read", 1))
                    if (subId > 0) put(Telephony.Sms.SUBSCRIPTION_ID, subId)
                }
                if (context.contentResolver.insert(Telephony.Sms.CONTENT_URI, values) != null) {
                    existing.add(key)
                    restored++
                }
            }
        }
        return "Restored settings, $restored new SMS ($skipped duplicate(s) skipped)"
    }

    /** Offline contact autocomplete for New SMS dialog (returns empty if READ_CONTACTS not granted). */
    fun searchContacts(query: String): List<Pair<String, String>> {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return emptyList()
        }
        val q = query.trim()
        val results = mutableListOf<Pair<String, String>>()
        val seen = HashSet<String>()
        runCatching {
            val uri = if (q.isNotEmpty()) {
                Uri.withAppendedPath(ContactsContract.CommonDataKinds.Phone.CONTENT_FILTER_URI, Uri.encode(q))
            } else {
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI
            }
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
                null, null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { c ->
                while (c.moveToNext() && results.size < 20) {
                    val name = c.getString(0)?.takeIf { it.isNotBlank() } ?: continue
                    val number = OtpAndScamEngine.sanitizeAddress(c.getString(1))
                    if (number.isNotEmpty() && seen.add(number.filter { it.isDigit() }.takeLast(10))) {
                        results.add(name to number)
                    }
                }
            }
        }
        return results
    }

    fun resolveContactName(address: String): String? {
        if (address.isBlank()) return null
        contactCache[address]?.let { return it.ifEmpty { null } }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return null
        }
        val name = runCatching {
            val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(address))
            context.contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
        contactCache[address] = name.orEmpty()
        return name
    }
}
