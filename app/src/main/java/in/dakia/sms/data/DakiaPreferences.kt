package `in`.dakia.sms.data

import android.content.Context
import `in`.dakia.sms.model.AccentPreset
import `in`.dakia.sms.model.AutoDeleteOtpMode
import `in`.dakia.sms.model.LockScreenPrivacyMode
import `in`.dakia.sms.model.PrivacySettings
import `in`.dakia.sms.model.ScheduledSms
import `in`.dakia.sms.model.SmsCategory
import `in`.dakia.sms.model.SwipeAction
import `in`.dakia.sms.security.KeystoreVault
import org.json.JSONArray
import org.json.JSONObject

class DakiaPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("dakia_vault_prefs", Context.MODE_PRIVATE)

    fun loadSettings(): PrivacySettings {
        val modeName = prefs.getString("auto_delete_otp", AutoDeleteOtpMode.HOURS_24.name)
        val mode = runCatching { AutoDeleteOtpMode.valueOf(modeName ?: "") }.getOrDefault(AutoDeleteOtpMode.HOURS_24)
        val lsMode = runCatching {
            LockScreenPrivacyMode.valueOf(prefs.getString("lockscreen_mode", LockScreenPrivacyMode.SENDER_ONLY.name) ?: "")
        }.getOrDefault(LockScreenPrivacyMode.SENDER_ONLY)
        val accent = runCatching {
            AccentPreset.valueOf(prefs.getString("accent_preset", AccentPreset.COBALT.name) ?: "")
        }.getOrDefault(AccentPreset.COBALT)
        val swipeRight = runCatching {
            SwipeAction.valueOf(prefs.getString("swipe_right", SwipeAction.PIN.name) ?: "")
        }.getOrDefault(SwipeAction.PIN)
        val swipeLeft = runCatching {
            SwipeAction.valueOf(prefs.getString("swipe_left", SwipeAction.ARCHIVE.name) ?: "")
        }.getOrDefault(SwipeAction.ARCHIVE)
        return PrivacySettings(
            zoomScale = prefs.getFloat("zoom_scale", 1.0f).coerceIn(0.8f, 1.8f),
            biometricLockEnabled = prefs.getBoolean("biometric_lock", false),
            blockScreenshots = prefs.getBoolean("block_screenshots", false),
            autoDeleteOtpMode = mode,
            mutePromoAlerts = prefs.getBoolean("mute_promo", true),
            scamWarningsEnabled = prefs.getBoolean("scam_warnings", true),
            redactOtpOnLockScreen = prefs.getBoolean("redact_otp_lockscreen", true),
            lockScreenMode = lsMode,
            blockUnknownSenders = prefs.getBoolean("block_unknown", false),
            delayedSendEnabled = prefs.getBoolean("delayed_send", true),
            sendOnEnter = prefs.getBoolean("send_on_enter", false),
            stripAccents = prefs.getBoolean("strip_accents", false),
            requestDeliveryReports = prefs.getBoolean("delivery_reports", true),
            accentPreset = accent,
            swipeRightAction = swipeRight,
            swipeLeftAction = swipeLeft,
            amoledPureBlack = prefs.getBoolean("amoled_pure_black", true)
        )
    }

    fun saveSettings(s: PrivacySettings) {
        prefs.edit()
            .putFloat("zoom_scale", s.zoomScale.coerceIn(0.8f, 1.8f))
            .putBoolean("biometric_lock", s.biometricLockEnabled)
            .putBoolean("block_screenshots", s.blockScreenshots)
            .putString("auto_delete_otp", s.autoDeleteOtpMode.name)
            .putBoolean("mute_promo", s.mutePromoAlerts)
            .putBoolean("scam_warnings", s.scamWarningsEnabled)
            .putBoolean("redact_otp_lockscreen", s.redactOtpOnLockScreen)
            .putString("lockscreen_mode", s.lockScreenMode.name)
            .putBoolean("block_unknown", s.blockUnknownSenders)
            .putBoolean("delayed_send", s.delayedSendEnabled)
            .putBoolean("send_on_enter", s.sendOnEnter)
            .putBoolean("strip_accents", s.stripAccents)
            .putBoolean("delivery_reports", s.requestDeliveryReports)
            .putString("accent_preset", s.accentPreset.name)
            .putString("swipe_right", s.swipeRightAction.name)
            .putString("swipe_left", s.swipeLeftAction.name)
            .putBoolean("amoled_pure_black", s.amoledPureBlack)
            .apply()
    }

    fun exportBlockedNumbersText(): String {
        val blocked = getBlockedAddresses().sorted()
        return blocked.joinToString("\n")
    }

    fun importBlockedNumbersText(raw: String): Int {
        val lines = raw.lineSequence()
            .map { it.trim().uppercase() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && it.length <= 32 }
            .toList()
        if (lines.isEmpty()) return 0
        val set = getBlockedAddresses().toMutableSet()
        val before = set.size
        set.addAll(lines)
        prefs.edit().putStringSet("blocked_addresses", set).apply()
        return set.size - before
    }

    fun getPinnedAddresses(): Set<String> =
        prefs.getStringSet("pinned_addresses", emptySet())?.toSet() ?: emptySet()

    fun togglePinned(address: String) {
        val key = address.uppercase().trim()
        val set = getPinnedAddresses().toMutableSet()
        if (!set.add(key)) set.remove(key)
        prefs.edit().putStringSet("pinned_addresses", set).apply()
    }

    fun getBlockedAddresses(): Set<String> =
        prefs.getStringSet("blocked_addresses", emptySet())?.toSet() ?: emptySet()

    fun setBlocked(address: String, blocked: Boolean) {
        val key = address.uppercase().trim()
        val set = getBlockedAddresses().toMutableSet()
        if (blocked) set.add(key) else set.remove(key)
        prefs.edit().putStringSet("blocked_addresses", set).apply()
    }

    fun getMutedAddresses(): Set<String> =
        prefs.getStringSet("muted_addresses", emptySet())?.toSet() ?: emptySet()

    fun setMuted(address: String, muted: Boolean) {
        val key = address.uppercase().trim()
        val set = getMutedAddresses().toMutableSet()
        if (muted) set.add(key) else set.remove(key)
        prefs.edit().putStringSet("muted_addresses", set).apply()
    }

    fun getArchivedAddresses(): Set<String> =
        prefs.getStringSet("archived_addresses", emptySet())?.toSet() ?: emptySet()

    fun setArchived(address: String, archived: Boolean) {
        val key = address.uppercase().trim()
        val set = getArchivedAddresses().toMutableSet()
        if (archived) set.add(key) else set.remove(key)
        prefs.edit().putStringSet("archived_addresses", set).apply()
    }

    fun getSpamKeywords(): Set<String> =
        prefs.getStringSet("spam_keywords", setOf("free loan", "lucky draw", "won lottery", "install apk"))?.toSet() ?: emptySet()

    fun addSpamKeyword(keyword: String) {
        val k = keyword.trim().lowercase()
        if (k.length < 2) return
        val set = getSpamKeywords().toMutableSet()
        set.add(k)
        prefs.edit().putStringSet("spam_keywords", set).apply()
    }

    fun removeSpamKeyword(keyword: String) {
        val set = getSpamKeywords().toMutableSet()
        set.remove(keyword.trim().lowercase())
        prefs.edit().putStringSet("spam_keywords", set).apply()
    }

    fun getCategoryOverrides(): Map<String, SmsCategory> {
        val raw = prefs.getString("category_overrides", "{}") ?: "{}"
        val obj = runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
        val map = mutableMapOf<String, SmsCategory>()
        obj.keys().forEach { key ->
            runCatching { SmsCategory.valueOf(obj.getString(key)) }.getOrNull()?.let { map[key] = it }
        }
        return map
    }

    fun setCategoryOverride(address: String, category: SmsCategory?) {
        val key = address.uppercase().trim()
        val obj = runCatching { JSONObject(prefs.getString("category_overrides", "{}") ?: "{}") }.getOrDefault(JSONObject())
        if (category == null) obj.remove(key) else obj.put(key, category.name)
        prefs.edit().putString("category_overrides", obj.toString()).apply()
    }

    fun getScheduledMessages(): List<ScheduledSms> {
        val raw = prefs.getString("scheduled_sms", "[]") ?: "[]"
        val arr = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
        val list = mutableListOf<ScheduledSms>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val rawBody = o.optString("body")
            val body = runCatching { KeystoreVault.decrypt(rawBody) }.getOrDefault(rawBody)
            list.add(
                ScheduledSms(
                    id = o.optLong("id"),
                    address = o.optString("address"),
                    body = body,
                    simSlot = o.optInt("simSlot", 0),
                    scheduledAtMillis = o.optLong("scheduledAtMillis")
                )
            )
        }
        return list.sortedBy { it.scheduledAtMillis }
    }

    fun saveScheduledMessages(items: List<ScheduledSms>) {
        val arr = JSONArray()
        items.forEach { item ->
            val encBody = runCatching { KeystoreVault.encrypt(item.body) }.getOrDefault(item.body)
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("address", item.address)
                    put("body", encBody)
                    put("simSlot", item.simSlot)
                    put("scheduledAtMillis", item.scheduledAtMillis)
                }
            )
        }
        prefs.edit().putString("scheduled_sms", arr.toString()).apply()
    }

    fun getDraft(address: String): String {
        val key = "draft_${address.uppercase().trim().hashCode()}"
        val stored = prefs.getString(key, "").orEmpty()
        if (stored.isEmpty()) return ""
        return runCatching { KeystoreVault.decrypt(stored) }.getOrDefault("")
    }

    fun saveDraft(address: String, text: String) {
        val key = "draft_${address.uppercase().trim().hashCode()}"
        if (text.isBlank()) {
            prefs.edit().remove(key).apply()
        } else {
            val enc = runCatching { KeystoreVault.encrypt(text) }.getOrDefault(text)
            prefs.edit().putString(key, enc).apply()
        }
    }

    fun exportPreferencesJson(): JSONObject = JSONObject().apply {
        put("pinned", JSONArray(getPinnedAddresses().toList()))
        put("blocked", JSONArray(getBlockedAddresses().toList()))
        put("muted", JSONArray(getMutedAddresses().toList()))
        put("archived", JSONArray(getArchivedAddresses().toList()))
        put("spamKeywords", JSONArray(getSpamKeywords().toList()))
        val catObj = JSONObject()
        getCategoryOverrides().forEach { (k, v) -> catObj.put(k, v.name) }
        put("categoryOverrides", catObj)
        val s = loadSettings()
        put("zoomScale", s.zoomScale.toDouble())
        put("autoDeleteOtpMode", s.autoDeleteOtpMode.name)
        put("mutePromoAlerts", s.mutePromoAlerts)
        put("scamWarningsEnabled", s.scamWarningsEnabled)
        put("redactOtpOnLockScreen", s.redactOtpOnLockScreen)
        put("delayedSendEnabled", s.delayedSendEnabled)
        put("amoledPureBlack", s.amoledPureBlack)
    }

    fun importPreferencesJson(obj: JSONObject) {
        fun readSet(name: String): Set<String> {
            val arr = obj.optJSONArray(name) ?: return emptySet()
            return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }.toSet()
        }
        val editor = prefs.edit()
        if (obj.has("pinned")) editor.putStringSet("pinned_addresses", readSet("pinned"))
        if (obj.has("blocked")) editor.putStringSet("blocked_addresses", readSet("blocked"))
        if (obj.has("muted")) editor.putStringSet("muted_addresses", readSet("muted"))
        if (obj.has("archived")) editor.putStringSet("archived_addresses", readSet("archived"))
        if (obj.has("spamKeywords")) editor.putStringSet("spam_keywords", readSet("spamKeywords"))
        if (obj.has("categoryOverrides")) editor.putString("category_overrides", obj.getJSONObject("categoryOverrides").toString())
        if (obj.has("zoomScale")) editor.putFloat("zoom_scale", obj.optDouble("zoomScale", 1.0).toFloat().coerceIn(0.8f, 1.8f))
        if (obj.has("autoDeleteOtpMode")) editor.putString("auto_delete_otp", obj.optString("autoDeleteOtpMode"))
        if (obj.has("mutePromoAlerts")) editor.putBoolean("mute_promo", obj.optBoolean("mutePromoAlerts", true))
        if (obj.has("scamWarningsEnabled")) editor.putBoolean("scam_warnings", obj.optBoolean("scamWarningsEnabled", true))
        if (obj.has("redactOtpOnLockScreen")) editor.putBoolean("redact_otp_lockscreen", obj.optBoolean("redactOtpOnLockScreen", true))
        if (obj.has("delayedSendEnabled")) editor.putBoolean("delayed_send", obj.optBoolean("delayedSendEnabled", true))
        if (obj.has("amoledPureBlack")) editor.putBoolean("amoled_pure_black", obj.optBoolean("amoledPureBlack", true))
        editor.apply()
    }
}
