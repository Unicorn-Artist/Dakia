package `in`.dakia.sms.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import `in`.dakia.sms.data.SmsRepository
import `in`.dakia.sms.dlt.DltDecoder
import `in`.dakia.sms.dlt.OtpAndScamEngine
import `in`.dakia.sms.model.AutoDeleteOtpMode
import `in`.dakia.sms.model.PrivacySettings
import `in`.dakia.sms.model.ScheduledSms
import `in`.dakia.sms.model.SimInfo
import `in`.dakia.sms.model.SmsCategory
import `in`.dakia.sms.model.SmsMessageItem
import `in`.dakia.sms.model.SmsThread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PendingSend(
    val address: String,
    val body: String,
    val simSlot: Int,
    val secondsLeft: Int
)

data class DakiaUiState(
    val threads: List<SmsThread> = emptyList(),
    val activeMessages: List<SmsMessageItem> = emptyList(),
    val activeThread: SmsThread? = null,
    val sims: List<SimInfo> = emptyList(),
    val selectedSimSlot: Int = 0,
    val selectedCategory: SmsCategory = SmsCategory.ALL,
    val filterUnreadOnly: Boolean = false,
    val filterOtpOnly: Boolean = false,
    val filterSimSlot: Int? = null,
    val showArchived: Boolean = false,
    val searchQuery: String = "",
    val settings: PrivacySettings = PrivacySettings(),
    val scheduledMessages: List<ScheduledSms> = emptyList(),
    val blockedAddresses: Set<String> = emptySet(),
    val spamKeywords: Set<String> = emptySet(),
    val hasSmsPermission: Boolean = false,
    val hasContactsPermission: Boolean = false,
    val isDefaultSmsApp: Boolean = false,
    val isLocked: Boolean = false,
    val prefillDraft: String? = null,
    val pendingSend: PendingSend? = null,
    val statusBanner: String? = null
)

class DakiaViewModel(application: Application) : AndroidViewModel(application) {
    val repo = SmsRepository(application)

    private val initialSettings = repo.prefs.loadSettings()
    private val _state = MutableStateFlow(
        DakiaUiState(
            settings = initialSettings,
            isLocked = initialSettings.biometricLockEnabled
        )
    )
    val state: StateFlow<DakiaUiState> = _state.asStateFlow()

    private var pendingSendJob: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val data = withContext(Dispatchers.IO) {
                val hasPerm = repo.hasSmsPermission()
                val hasContacts = repo.hasContactsPermission()
                val isDefault = repo.isDefaultSmsApp()
                val settings = repo.prefs.loadSettings()
                if (isDefault && settings.autoDeleteOtpMode != AutoDeleteOtpMode.OFF) {
                    repo.cleanExpiredOtps(settings.autoDeleteOtpMode)
                }
                val sims = repo.getActiveSims()
                val threads = repo.loadThreads()
                val scheduled = repo.prefs.getScheduledMessages()
                val blocked = repo.prefs.getBlockedAddresses()
                val keywords = repo.prefs.getSpamKeywords()
                Triple(Triple(Pair(hasPerm, hasContacts), isDefault, settings), Triple(sims, threads, scheduled), Pair(blocked, keywords))
            }
            val (flags, collections, sec) = data
            _state.update { curr ->
                val updatedActive = curr.activeThread?.let { active ->
                    collections.second.firstOrNull { it.threadId == active.threadId } ?: active
                }
                curr.copy(
                    hasSmsPermission = flags.first.first,
                    hasContactsPermission = flags.first.second,
                    isDefaultSmsApp = flags.second,
                    settings = flags.third,
                    sims = collections.first,
                    threads = collections.second,
                    scheduledMessages = collections.third,
                    blockedAddresses = sec.first,
                    spamKeywords = sec.second,
                    activeThread = updatedActive
                )
            }
            _state.value.activeThread?.let { openThread(it.threadId) }
        }
    }

    fun openThread(threadId: Long) {
        viewModelScope.launch {
            val thread = _state.value.threads.firstOrNull { it.threadId == threadId }
            val msgs = withContext(Dispatchers.IO) {
                repo.markThreadRead(threadId)
                repo.loadMessages(threadId)
            }
            _state.update { curr ->
                val updatedThreads = curr.threads.map {
                    if (it.threadId == threadId) it.copy(unreadCount = 0) else it
                }
                curr.copy(
                    threads = updatedThreads,
                    activeThread = thread?.copy(unreadCount = 0),
                    activeMessages = msgs,
                    selectedSimSlot = thread?.simSlot ?: curr.selectedSimSlot
                )
            }
        }
    }

    fun openThreadByAddress(address: String, prefillBody: String? = null) {
        val clean = OtpAndScamEngine.sanitizeAddress(address)
        if (clean.isBlank()) return
        val norm = clean.uppercase()
        val existing = _state.value.threads.firstOrNull { it.address.uppercase().trim() == norm }
        if (existing != null) {
            if (!prefillBody.isNullOrBlank()) {
                repo.prefs.saveDraft(existing.address, prefillBody)
            }
            _state.update { it.copy(prefillDraft = prefillBody) }
            openThread(existing.threadId)
        } else {
            val slot = _state.value.selectedSimSlot
            val simLabel = _state.value.sims.firstOrNull { s -> s.slotIndex == slot }?.shortLabel ?: "SIM ${slot + 1}"
            val dltInitial = DltDecoder.decode(clean)
            val placeholderMsg = SmsMessageItem(
                id = -1L,
                threadId = -1L,
                address = clean,
                body = "",
                timestamp = System.currentTimeMillis(),
                isIncoming = true,
                isRead = true,
                simSlot = slot
            )
            if (!prefillBody.isNullOrBlank()) {
                repo.prefs.saveDraft(clean, prefillBody)
            }
            _state.update {
                it.copy(
                    activeThread = SmsThread(
                        threadId = -1L,
                        address = clean,
                        dltInfo = dltInitial,
                        category = dltInitial.effectiveCategory,
                        lastMessage = placeholderMsg,
                        unreadCount = 0,
                        messageCount = 0,
                        isPinned = false,
                        isMuted = false,
                        isArchived = false,
                        isBlocked = false,
                        isSpam = false,
                        hasOtp = false,
                        latestOtp = null,
                        hasScamWarning = false,
                        simSlot = slot,
                        simLabel = simLabel
                    ),
                    activeMessages = emptyList(),
                    prefillDraft = prefillBody
                )
            }
            // Resolve contact name asynchronously off the main thread
            viewModelScope.launch {
                val resolvedName = withContext(Dispatchers.IO) { repo.resolveContactName(clean) }
                if (!resolvedName.isNullOrBlank()) {
                    val updatedDlt = DltDecoder.decode(clean, resolvedName)
                    _state.update { curr ->
                        if (curr.activeThread?.address == clean) {
                            curr.copy(activeThread = curr.activeThread.copy(dltInfo = updatedDlt))
                        } else curr
                    }
                }
            }
        }
    }

    fun clearActiveThread() {
        _state.update { it.copy(activeThread = null, activeMessages = emptyList()) }
    }

    fun markThreadReadOnly(threadId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.markThreadRead(threadId)
            withContext(Dispatchers.Main) {
                _state.update { curr ->
                    curr.copy(
                        threads = curr.threads.map {
                            if (it.threadId == threadId) it.copy(unreadCount = 0) else it
                        },
                        statusBanner = "Marked read"
                    )
                }
            }
        }
    }

    fun consumePrefillDraft() = _state.update { it.copy(prefillDraft = null) }
    fun getDraft(address: String): String = repo.prefs.getDraft(address)
    fun saveDraft(address: String, text: String) = repo.prefs.saveDraft(address, text)
    fun searchContacts(query: String): List<Pair<String, String>> = repo.searchContacts(query)

    suspend fun searchContactsAsync(query: String): List<Pair<String, String>> =
        withContext(Dispatchers.IO) { repo.searchContacts(query) }

    fun lockIfEnabled() {
        if (_state.value.settings.biometricLockEnabled) {
            _state.update { it.copy(isLocked = true) }
        }
    }

    fun markAllRead() {
        viewModelScope.launch(Dispatchers.IO) {
            val count = repo.markAllRead()
            withContext(Dispatchers.Main) {
                _state.update { curr ->
                    curr.copy(
                        threads = curr.threads.map { it.copy(unreadCount = 0) },
                        statusBanner = if (repo.isDefaultSmsApp()) "Marked $count message(s) read"
                        else "Set Dakia as Default SMS app to mark all read"
                    )
                }
                refresh()
            }
        }
    }

    fun deleteMessage(messageId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = repo.deleteMessage(messageId)
            withContext(Dispatchers.Main) {
                if (ok) {
                    _state.update { curr ->
                        curr.copy(
                            activeMessages = curr.activeMessages.filterNot { it.id == messageId },
                            statusBanner = "Message deleted"
                        )
                    }
                    refresh()
                } else {
                    _state.update { it.copy(statusBanner = "Set Dakia as Default SMS app to delete SMS") }
                }
            }
        }
    }

    fun setCategory(cat: SmsCategory) = _state.update { it.copy(selectedCategory = cat) }
    fun toggleUnreadFilter() = _state.update { it.copy(filterUnreadOnly = !it.filterUnreadOnly) }
    fun toggleOtpFilter() = _state.update { it.copy(filterOtpOnly = !it.filterOtpOnly) }
    fun toggleSimFilter(slot: Int) = _state.update {
        it.copy(filterSimSlot = if (it.filterSimSlot == slot) null else slot)
    }
    fun toggleShowArchived() = _state.update { it.copy(showArchived = !it.showArchived) }
    fun setSearchQuery(q: String) = _state.update { it.copy(searchQuery = q) }
    fun selectSimSlot(slot: Int) = _state.update { it.copy(selectedSimSlot = slot) }
    fun unlockApp() = _state.update { it.copy(isLocked = false) }
    fun clearStatus() = _state.update { it.copy(statusBanner = null) }
    fun postStatus(msg: String) = _state.update { it.copy(statusBanner = msg) }

    fun updateZoom(scale: Float) {
        val clamped = ((scale * 10f).toInt() / 10f).coerceIn(0.8f, 1.8f)
        val updated = _state.value.settings.copy(zoomScale = clamped)
        repo.prefs.saveSettings(updated)
        _state.update { it.copy(settings = updated) }
    }

    fun updateSettings(transform: (PrivacySettings) -> PrivacySettings) {
        val updated = transform(_state.value.settings)
        repo.prefs.saveSettings(updated)
        _state.update { it.copy(settings = updated) }
    }

    fun togglePin(address: String) {
        repo.prefs.togglePinned(address)
        refresh()
    }

    fun toggleArchive(address: String) {
        val key = address.uppercase().trim()
        val isArch = repo.prefs.getArchivedAddresses().contains(key)
        repo.prefs.setArchived(address, !isArch)
        _state.update { it.copy(statusBanner = if (isArch) "Restored to inbox" else "Archived conversation") }
        refresh()
    }

    fun toggleMute(address: String) {
        val key = address.uppercase().trim()
        val isMuted = repo.prefs.getMutedAddresses().contains(key)
        repo.prefs.setMuted(address, !isMuted)
        _state.update { it.copy(statusBanner = if (isMuted) "Alerts unmuted" else "Sender muted") }
        refresh()
    }

    fun setBlocked(address: String, blocked: Boolean) {
        repo.prefs.setBlocked(address, blocked)
        _state.update { it.copy(statusBanner = if (blocked) "Sender blocked" else "Sender unblocked") }
        refresh()
    }

    fun setCategoryOverride(address: String, category: SmsCategory?) {
        repo.prefs.setCategoryOverride(address, category)
        _state.update {
            it.copy(statusBanner = if (category != null) "Moved to ${category.displayName}" else "Category reset to auto")
        }
        refresh()
    }

    fun deleteThread(threadId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = repo.deleteThread(threadId)
            withContext(Dispatchers.Main) {
                _state.update {
                    it.copy(statusBanner = if (ok) "Conversation deleted" else "Set Dakia as Default SMS app to delete SMS")
                }
                refresh()
            }
        }
    }

    fun sendSms(address: String, body: String, simSlot: Int, bypassDelay: Boolean = false) {
        if (address.isBlank() || body.isBlank()) return
        val useDelay = _state.value.settings.delayedSendEnabled && !bypassDelay
        if (useDelay) {
            pendingSendJob?.cancel()
            pendingSendJob = viewModelScope.launch {
                for (sec in 5 downTo 1) {
                    _state.update { it.copy(pendingSend = PendingSend(address, body, simSlot, sec)) }
                    delay(1000)
                }
                _state.update { it.copy(pendingSend = null) }
                executeSend(address, body, simSlot)
            }
        } else {
            executeSend(address, body, simSlot)
        }
    }

    fun cancelPendingSend() {
        pendingSendJob?.cancel()
        pendingSendJob = null
        _state.update { it.copy(pendingSend = null, statusBanner = "Send cancelled") }
    }

    private fun executeSend(address: String, body: String, simSlot: Int) {
        viewModelScope.launch {
            if (!repo.hasSmsPermission()) {
                _state.update {
                    it.copy(statusBanner = "Grant SMS permission to send SMS")
                }
                return@launch
            }

            val res = withContext(Dispatchers.IO) { repo.sendSms(address, body, simSlot) }
            res.onSuccess {
                _state.update { it.copy(statusBanner = "SMS sent via SIM ${simSlot + 1}") }
                refresh()
            }.onFailure { err ->
                _state.update { it.copy(statusBanner = err.message ?: "Failed to send SMS") }
            }
        }
    }

    fun scheduleSms(address: String, body: String, simSlot: Int, triggerAtMillis: Long) {
        repo.scheduleSms(address, body, simSlot, triggerAtMillis)
        _state.update { it.copy(statusBanner = "SMS scheduled") }
        refresh()
    }

    fun cancelScheduledSms(id: Long) {
        repo.cancelScheduledSms(id)
        _state.update { it.copy(statusBanner = "Scheduled SMS cancelled") }
        refresh()
    }

    fun addSpamKeyword(keyword: String) {
        repo.prefs.addSpamKeyword(keyword)
        refresh()
    }

    fun removeSpamKeyword(keyword: String) {
        repo.prefs.removeSpamKeyword(keyword)
        refresh()
    }

    fun cleanExpiredOtpsNow() {
        viewModelScope.launch(Dispatchers.IO) {
            val mode = _state.value.settings.autoDeleteOtpMode
            val effectiveMode = if (mode == AutoDeleteOtpMode.OFF) AutoDeleteOtpMode.HOURS_24 else mode
            val count = repo.cleanExpiredOtps(effectiveMode)
            withContext(Dispatchers.Main) {
                val msg = if (!repo.isDefaultSmsApp()) {
                    "Set Dakia as Default SMS app to auto-delete OTPs"
                } else {
                    "Removed $count expired OTP message(s)"
                }
                _state.update { it.copy(statusBanner = msg) }
                refresh()
            }
        }
    }

    fun exportBackup(password: String, onReady: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = repo.exportEncryptedBackup(password)
            withContext(Dispatchers.Main) {
                res.onSuccess(onReady).onFailure { err ->
                    _state.update { it.copy(statusBanner = err.message ?: "Backup failed") }
                }
            }
        }
    }

    fun importBackup(payload: String, password: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = repo.importEncryptedBackup(payload, password)
            withContext(Dispatchers.Main) {
                res.onSuccess { msg ->
                    _state.update { it.copy(statusBanner = msg) }
                    refresh()
                }.onFailure { err ->
                    _state.update { it.copy(statusBanner = "Restore failed: ${err.message ?: "wrong passphrase"}") }
                }
            }
        }
    }

    fun exportPlainJson(onReady: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = repo.exportPlainJsonBackup()
            withContext(Dispatchers.Main) {
                res.onSuccess(onReady).onFailure { err ->
                    _state.update { it.copy(statusBanner = err.message ?: "JSON export failed") }
                }
            }
        }
    }

    fun importPlainJson(rawJson: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = repo.importPlainJsonBackup(rawJson)
            withContext(Dispatchers.Main) {
                res.onSuccess { msg ->
                    _state.update { it.copy(statusBanner = msg) }
                    refresh()
                }.onFailure { err ->
                    _state.update { it.copy(statusBanner = "JSON import failed: ${err.message}") }
                }
            }
        }
    }

    fun exportBlockedNumbersText(): String = repo.prefs.exportBlockedNumbersText()

    fun importBlockedNumbersText(raw: String) {
        val added = repo.prefs.importBlockedNumbersText(raw)
        _state.update { it.copy(statusBanner = "Imported $added blocked number(s)") }
        refresh()
    }

    fun sendToMultiple(recipients: List<String>, body: String, simSlot: Int) {
        val clean = recipients.map { OtpAndScamEngine.sanitizeAddress(it) }.filter { it.isNotBlank() }.distinct()
        if (clean.isEmpty() || body.isBlank()) return
        if (clean.size == 1) {
            openThreadByAddress(clean.first(), body)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            var ok = 0
            clean.forEach { addr ->
                if (repo.sendSms(addr, body, simSlot).isSuccess) ok++
            }
            withContext(Dispatchers.Main) {
                _state.update {
                    it.copy(
                        statusBanner = if (repo.hasSendPermission()) "Sent to $ok/${clean.size} recipients via SIM ${simSlot + 1}"
                        else "Grant SMS permission to send group SMS"
                    )
                }
                refresh()
            }
        }
    }

    fun filteredThreads(): List<SmsThread> {
        val s = _state.value
        val q = s.searchQuery.trim().lowercase()
        return s.threads.filter { t ->
            val archiveOk = if (s.showArchived) t.isArchived else !t.isArchived
            val catOk = when (s.selectedCategory) {
                SmsCategory.ALL -> !t.isSpam || q.isNotEmpty()
                else -> t.category == s.selectedCategory
            }
            val unreadOk = !s.filterUnreadOnly || t.unreadCount > 0
            val otpOk = !s.filterOtpOnly || t.hasOtp
            val simOk = s.filterSimSlot == null || t.simSlot == s.filterSimSlot
            val queryOk = q.isEmpty() ||
                t.dltInfo.displayName.lowercase().contains(q) ||
                t.address.lowercase().contains(q) ||
                t.lastMessage.body.lowercase().contains(q) ||
                (t.latestOtp?.contains(q) == true)
            archiveOk && catOk && unreadOk && otpOk && simOk && queryOk
        }
    }
}
