package `in`.dakia.sms

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.ContactsContract
import android.provider.Telephony
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import `in`.dakia.sms.dlt.OtpAndScamEngine
import `in`.dakia.sms.ui.DakiaViewModel
import `in`.dakia.sms.ui.screens.InboxScreen
import `in`.dakia.sms.ui.screens.MessageThreadScreen
import `in`.dakia.sms.ui.screens.PrivacyZoomScreen
import `in`.dakia.sms.ui.screens.SenderLookupScreen
import `in`.dakia.sms.ui.theme.DakiaAppTheme
import `in`.dakia.sms.ui.theme.DakiaTheme

class MainActivity : FragmentActivity() {
    private val vm: DakiaViewModel by viewModels()
    private var suppressRelock = false
    private var latestIntent by mutableStateOf<Intent?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        latestIntent = intent
    }

    override fun onStop() {
        super.onStop()
        // OWASP MASVS-AUTH-2: re-lock vault whenever user backgrounds Dakia
        if (!suppressRelock && !isChangingConfigurations) {
            vm.lockIfEnabled()
        }
        suppressRelock = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        latestIntent = intent
        // OWASP MASVS-PLATFORM-3: reject touches when obscured by overlay windows (anti-tapjacking)
        window.decorView.filterTouchesWhenObscured = true

        var pendingBackupContent: String? = null
        var pendingBackupLabel = "backup"
        var pendingRestorePassword: String? = null
        var pendingImportMode = "encrypted" // encrypted | json | blocked

        val exportLauncher = registerForActivityResult(
            ActivityResultContracts.CreateDocument("application/octet-stream")
        ) { uri ->
            val content = pendingBackupContent ?: return@registerForActivityResult
            if (uri != null) {
                val res = runCatching {
                    contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray(Charsets.UTF_8)) }
                }
                vm.postStatus(if (res.isSuccess) "Saved $pendingBackupLabel offline" else "Failed to save $pendingBackupLabel")
            }
            pendingBackupContent = null
        }

        val importLauncher = registerForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri ->
            val pw = pendingRestorePassword
            val mode = pendingImportMode
            if (uri != null) {
                val payload = runCatching {
                    contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
                if (!payload.isNullOrBlank()) {
                    when (mode) {
                        "json" -> vm.importPlainJson(payload)
                        "blocked" -> vm.importBlockedNumbersText(payload)
                        else -> if (pw != null) vm.importBackup(payload, pw)
                    }
                } else {
                    vm.postStatus("Selected file is empty or unreadable")
                }
            }
            pendingRestorePassword = null
        }

        setContent {
            val state by vm.state.collectAsState()
            val snackbarHost = remember { SnackbarHostState() }
            var lookupHeader by remember { mutableStateOf<String?>(null) }

            // Enforce FLAG_SECURE screenshot blocking when toggled on
            LaunchedEffect(state.settings.blockScreenshots) {
                if (state.settings.blockScreenshots) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            // Show toast/snackbar messages
            LaunchedEffect(state.statusBanner) {
                state.statusBanner?.let {
                    snackbarHost.showSnackbar(it)
                    vm.clearStatus()
                }
            }

            val roleLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.StartActivityForResult()
            ) { vm.refresh() }

            val permissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) { vm.refresh() }

            val contactsPermLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { vm.refresh() }

            val contactPickerLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.StartActivityForResult()
            ) { result ->
                val uri = result.data?.data ?: return@rememberLauncherForActivityResult
                val pickedNumber = runCatching {
                    contentResolver.query(
                        uri,
                        arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                        null, null, null
                    )?.use { c ->
                        if (c.moveToFirst()) c.getString(0) else null
                    }
                }.getOrNull()
                val clean = OtpAndScamEngine.sanitizeAddress(pickedNumber)
                if (clean.isNotBlank()) {
                    vm.openThreadByAddress(clean)
                    latestIntent = Intent(this@MainActivity, MainActivity::class.java).apply {
                        putExtra("open_address", clean)
                    }
                }
            }

            fun openNativeContactPicker() {
                suppressRelock = true
                val pick = Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
                runCatching { contactPickerLauncher.launch(pick) }
                    .onFailure { vm.postStatus("No Contacts app available") }
            }

            fun requestContactsAccess() {
                suppressRelock = true
                contactsPermLauncher.launch(Manifest.permission.READ_CONTACTS)
            }

            fun requestSmsAccess() {
                suppressRelock = true
                val perms = buildList {
                    add(Manifest.permission.READ_SMS)
                    add(Manifest.permission.SEND_SMS)
                    add(Manifest.permission.RECEIVE_SMS)
                    add(Manifest.permission.READ_CONTACTS)
                    add(Manifest.permission.READ_PHONE_STATE)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }.toTypedArray()
                permissionLauncher.launch(perms)
            }

            fun requestDefaultSmsRole() {
                suppressRelock = true
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val rm = getSystemService(RoleManager::class.java)
                    if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_SMS) && !rm.isRoleHeld(RoleManager.ROLE_SMS)) {
                        roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_SMS))
                    }
                } else {
                    val intent = Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT).apply {
                        putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, packageName)
                    }
                    roleLauncher.launch(intent)
                }
            }

            DakiaAppTheme(
                amoledPureBlack = state.settings.amoledPureBlack,
                accentPreset = state.settings.accentPreset
            ) {
                if (state.isLocked) {
                    VaultLockScreen(
                        onUnlockClick = { showBiometricPrompt { vm.unlockApp() } }
                    )
                    LaunchedEffect(Unit) {
                        showBiometricPrompt { vm.unlockApp() }
                    }
                } else {
                    val navController = rememberNavController()

                    // Handle deep-link from notification tap or sms:/smsto: intent (including singleTop onNewIntent)
                    val activeIntent = latestIntent
                    LaunchedEffect(activeIntent) {
                        val rawAddr = activeIntent?.getStringExtra("open_address")
                            ?: activeIntent?.data?.schemeSpecificPart?.substringBefore("?")
                        val cleanAddr = OtpAndScamEngine.sanitizeAddress(rawAddr)
                        val bodyExtra = (activeIntent?.getStringExtra("sms_body")
                            ?: activeIntent?.data?.getQueryParameter("body")
                            ?: activeIntent?.getStringExtra(Intent.EXTRA_TEXT))?.take(2000)
                        val validScheme = activeIntent?.data?.scheme?.lowercase() in setOf(null, "sms", "smsto", "mms", "mmsto")
                        if (validScheme && cleanAddr.isNotBlank()) {
                            vm.openThreadByAddress(cleanAddr, bodyExtra)
                            navController.navigate("thread") { launchSingleTop = true }
                            latestIntent = null
                        }
                    }

                    Scaffold(
                        containerColor = DakiaTheme.colors.background,
                        snackbarHost = { SnackbarHost(snackbarHost) }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .consumeWindowInsets(innerPadding)
                                .imePadding()
                        ) {
                            NavHost(
                                navController = navController,
                                startDestination = "inbox",
                                enterTransition = { fadeIn(animationSpec = tween(140)) },
                                exitTransition = { fadeOut(animationSpec = tween(110)) },
                                popEnterTransition = { fadeIn(animationSpec = tween(140)) },
                                popExitTransition = { fadeOut(animationSpec = tween(110)) }
                            ) {
                                composable("inbox") {
                                    val filtered = remember(
                                        state.threads,
                                        state.selectedCategory,
                                        state.filterUnreadOnly,
                                        state.filterOtpOnly,
                                        state.filterSimSlot,
                                        state.showArchived,
                                        state.searchQuery
                                    ) { vm.filteredThreads() }
                                    InboxScreen(
                                        state = state,
                                        filteredThreads = filtered,
                                        onOpenThread = { tid ->
                                            vm.openThread(tid)
                                            navController.navigate("thread")
                                        },
                                        onOpenLookup = { header ->
                                            lookupHeader = header
                                            navController.navigate("lookup")
                                        },
                                        onOpenSettings = { navController.navigate("settings") },
                                        onSelectCategory = vm::setCategory,
                                        onToggleUnread = vm::toggleUnreadFilter,
                                        onToggleOtp = vm::toggleOtpFilter,
                                        onToggleSim = vm::toggleSimFilter,
                                        onSearchChange = vm::setSearchQuery,
                                        onTogglePin = vm::togglePin,
                                        onToggleArchive = vm::toggleArchive,
                                        onToggleMute = vm::toggleMute,
                                        onToggleBlock = vm::setBlocked,
                                        onDeleteThread = vm::deleteThread,
                                        onZoomChange = vm::updateZoom,
                                        onRequestPermissions = {
                                            if (!state.hasSmsPermission) requestSmsAccess() else requestDefaultSmsRole()
                                        },
                                        onNewCompose = { recipient ->
                                            vm.openThreadByAddress(recipient)
                                            navController.navigate("thread")
                                        },
                                        onSendGroupSms = vm::sendToMultiple,
                                        onToggleShowArchived = vm::toggleShowArchived,
                                        onMarkAllRead = vm::markAllRead,
                                        onMarkThreadRead = vm::markThreadReadOnly,
                                        onSearchContactsAsync = vm::searchContactsAsync,
                                        onPickContact = { openNativeContactPicker() },
                                        onRequestContactsPermission = { requestContactsAccess() }
                                    )
                                }

                                composable("thread") {
                                    MessageThreadScreen(
                                        state = state,
                                        onBack = {
                                            vm.clearActiveThread()
                                            navController.popBackStack()
                                        },
                                        onOpenLookup = { header ->
                                            lookupHeader = header
                                            navController.navigate("lookup")
                                        },
                                        onZoomChange = vm::updateZoom,
                                        onSelectSim = vm::selectSimSlot,
                                        onSendSms = { addr, body, sim -> vm.sendSms(addr, body, sim) },
                                        onCancelPendingSend = vm::cancelPendingSend,
                                        onScheduleSms = vm::scheduleSms,
                                        onDeleteMessage = vm::deleteMessage,
                                        onForwardMessage = { text ->
                                            val sendIntent = Intent(Intent.ACTION_SENDTO).apply {
                                                data = android.net.Uri.parse("smsto:")
                                                putExtra("sms_body", text)
                                            }
                                            runCatching { startActivity(sendIntent) }
                                        },
                                        onLoadDraft = vm::getDraft,
                                        onSaveDraft = vm::saveDraft,
                                        onConsumePrefillDraft = vm::consumePrefillDraft,
                                        onStatus = vm::postStatus
                                    )
                                }

                                composable("lookup") {
                                    SenderLookupScreen(
                                        initialHeader = lookupHeader,
                                        state = state,
                                        onBack = { navController.popBackStack() },
                                        onMoveToCategory = vm::setCategoryOverride,
                                        onToggleBlock = vm::setBlocked
                                    )
                                }

                                composable("settings") {
                                    PrivacyZoomScreen(
                                        state = state,
                                        onBack = { navController.popBackStack() },
                                        onZoomChange = vm::updateZoom,
                                        onUpdateSettings = vm::updateSettings,
                                        onCleanOtpsNow = vm::cleanExpiredOtpsNow,
                                        onRequestDefaultSms = { requestDefaultSmsRole() },
                                        onAddSpamKeyword = vm::addSpamKeyword,
                                        onRemoveSpamKeyword = vm::removeSpamKeyword,
                                        onUnblockSender = { addr -> vm.setBlocked(addr, false) },
                                        onCancelScheduled = vm::cancelScheduledSms,
                                        onExportBackup = { pw ->
                                            vm.exportBackup(pw) { encrypted ->
                                                pendingBackupContent = encrypted
                                                pendingBackupLabel = ".dakia encrypted backup"
                                                suppressRelock = true
                                                exportLauncher.launch("dakia-backup-${System.currentTimeMillis()}.dakia")
                                            }
                                        },
                                        onImportBackup = { pw ->
                                            pendingRestorePassword = pw
                                            pendingImportMode = "encrypted"
                                            suppressRelock = true
                                            importLauncher.launch(arrayOf("*/*"))
                                        },
                                        onExportPlainJson = {
                                            vm.exportPlainJson { json ->
                                                pendingBackupContent = json
                                                pendingBackupLabel = "JSON SMS backup"
                                                suppressRelock = true
                                                exportLauncher.launch("dakia-sms-${System.currentTimeMillis()}.json")
                                            }
                                        },
                                        onImportPlainJson = {
                                            pendingImportMode = "json"
                                            suppressRelock = true
                                            importLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                                        },
                                        onExportBlocked = {
                                            pendingBackupContent = vm.exportBlockedNumbersText()
                                            pendingBackupLabel = "blocked senders list"
                                            suppressRelock = true
                                            exportLauncher.launch("dakia-blocked-${System.currentTimeMillis()}.txt")
                                        },
                                        onImportBlocked = {
                                            pendingImportMode = "blocked"
                                            suppressRelock = true
                                            importLauncher.launch(arrayOf("text/plain", "*/*"))
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun showBiometricPrompt(onSuccess: () -> Unit) {
        val manager = BiometricManager.from(this)
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (manager.canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            onSuccess()
            return
        }
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock Dakia Vault")
            .setSubtitle("Verify to access your offline messages")
            .setAllowedAuthenticators(authenticators)
            .build()
        prompt.authenticate(info)
    }
}

@Composable
private fun VaultLockScreen(onUnlockClick: () -> Unit) {
    val c = DakiaTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(c.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = c.onPrimaryContainer, modifier = Modifier.size(34.dp))
        }
        Text("Dakia Vault Locked", style = MaterialTheme.typography.headlineMedium, color = c.onSurface)
        Text(
            "100% offline SMS storage protected by device lock.",
            style = MaterialTheme.typography.bodyMedium,
            color = c.onSurfaceVariant
        )
        Button(
            onClick = onUnlockClick,
            colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
            shape = CircleShape
        ) {
            Text("Unlock")
        }
    }
}
