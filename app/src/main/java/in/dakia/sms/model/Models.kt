package `in`.dakia.sms.model

enum class DltSuffix(
    val tag: String,
    val label: String,
    val description: String,
    val defaultCategory: SmsCategory
) {
    T("T", "Transactional", "Bank OTPs, UPI debits, card alerts", SmsCategory.FINANCE),
    S("S", "Service", "Zomato, Airtel, Amazon delivery updates", SmsCategory.FINANCE),
    G("G", "Government", "UIDAI Aadhaar, DigiLocker, IRCTC, EPFO", SmsCategory.GOVT),
    P("P", "Promotional", "Sales, loan offers, marketing blasts", SmsCategory.PROMO),
    NONE("", "Unknown", "No TRAI suffix attached", SmsCategory.PERSONAL);

    val badgeText: String get() = if (this == NONE) "" else "-$tag"
}

enum class SmsCategory(val displayName: String, val tabLabel: String) {
    ALL("All", "All"),
    PERSONAL("Personal", "Personal"),
    FINANCE("Finance", "Finance -S/-T"),
    GOVT("Govt", "Govt -G"),
    PROMO("Promos", "Promos -P"),
    SPAM("Spam", "Spam")
}

enum class BrandIconType {
    BANK,
    UPI,
    GOVT,
    DELIVERY,
    ECOMMERCE,
    TELECOM,
    TRAVEL,
    HEALTH,
    UTILITY,
    PROMO,
    PERSON,
    SHIELD_WARN
}

data class KnownEntity(
    val code: String,
    val displayName: String,
    val shortBadge: String,
    val category: SmsCategory,
    val defaultSuffix: DltSuffix,
    val iconType: BrandIconType,
    val brandColorHex: Long,
    val verified: Boolean = true,
    val note: String = "Verified Offline"
)

data class DltInfo(
    val rawAddress: String,
    val isDltHeader: Boolean,
    val operatorCode: String,
    val operatorName: String,
    val circleCode: String,
    val circleName: String,
    val entityCode: String,
    val suffix: DltSuffix,
    val knownEntity: KnownEntity?,
    val displayName: String,
    val isShortCode: Boolean = false,
    val isPersonalNumber: Boolean = false,
    val principalEntity: String? = null
) {
    val isVerified: Boolean
        get() = knownEntity?.verified == true ||
            (isDltHeader && suffix == DltSuffix.G) ||
            (isDltHeader && principalEntity != null && operatorCode != "-")
    val hasOfficialTraiRecord: Boolean get() = !principalEntity.isNullOrBlank()
    val effectiveCategory: SmsCategory
        get() = when {
            suffix == DltSuffix.G -> SmsCategory.GOVT
            suffix == DltSuffix.P -> SmsCategory.PROMO
            suffix == DltSuffix.T -> SmsCategory.FINANCE
            suffix == DltSuffix.S -> knownEntity?.category ?: SmsCategory.FINANCE
            knownEntity != null -> knownEntity.category
            isShortCode && principalEntity == null -> SmsCategory.GOVT
            else -> SmsCategory.PERSONAL
        }
}

enum class RiskLevel {
    NONE, LOW, MEDIUM, HIGH
}

data class SuspiciousLink(
    val url: String,
    val reasons: List<String>
)

data class ScamAssessment(
    val riskLevel: RiskLevel,
    val reasons: List<String>,
    val suspiciousLinks: List<SuspiciousLink>
) {
    val isFlagged: Boolean get() = riskLevel == RiskLevel.MEDIUM || riskLevel == RiskLevel.HIGH
}

data class FinancialDetails(
    val amount: String?,
    val accountHint: String?,
    val balance: String?
)

data class SmsMessageItem(
    val id: Long,
    val threadId: Long,
    val address: String,
    val body: String,
    val timestamp: Long,
    val isIncoming: Boolean,
    val isRead: Boolean,
    val simSlot: Int,
    val deliveryStatus: Int = 0, // 0 none, 1 sent, 2 delivered, -1 failed
    val otpCode: String? = null,
    val otpPurpose: String? = null,
    val financial: FinancialDetails? = null,
    val scam: ScamAssessment = ScamAssessment(RiskLevel.NONE, emptyList(), emptyList()),
    val links: List<String> = emptyList()
)

data class SmsThread(
    val threadId: Long,
    val address: String,
    val dltInfo: DltInfo,
    val category: SmsCategory,
    val lastMessage: SmsMessageItem,
    val unreadCount: Int,
    val messageCount: Int,
    val isPinned: Boolean,
    val isMuted: Boolean,
    val isArchived: Boolean,
    val isBlocked: Boolean,
    val isSpam: Boolean,
    val hasOtp: Boolean,
    val latestOtp: String?,
    val hasScamWarning: Boolean,
    val simSlot: Int,
    val simLabel: String
)

data class SimInfo(
    val slotIndex: Int,
    val subscriptionId: Int,
    val displayName: String,
    val carrierName: String
) {
    val shortLabel: String get() = "SIM ${slotIndex + 1} · $carrierName"
}

data class ScheduledSms(
    val id: Long,
    val address: String,
    val body: String,
    val simSlot: Int,
    val scheduledAtMillis: Long
)

enum class AutoDeleteOtpMode(val label: String, val maxAgeMillis: Long) {
    OFF("Off", Long.MAX_VALUE),
    HOURS_24("24 hours", 24L * 60 * 60 * 1000),
    DAYS_7("7 days", 7L * 24 * 60 * 60 * 1000)
}

enum class LockScreenPrivacyMode(val label: String, val description: String) {
    SHOW_ALL("Sender & text", "Show sender and message (OTPs masked if enabled)"),
    SENDER_ONLY("Sender only", "Hide message text on the lock screen"),
    HIDDEN("Hide all", "Show only 'New encrypted SMS received'")
}

enum class SwipeAction(val label: String) {
    PIN("Pin / Unpin"),
    ARCHIVE("Archive"),
    MARK_READ("Mark Read"),
    NEW_MESSAGE("New Message"),
    DELETE("Delete"),
    NONE("Disabled")
}

enum class AccentPreset(val label: String, val primaryHex: Long, val onPrimaryHex: Long, val containerHex: Long, val onContainerHex: Long) {
    COBALT("Cobalt", 0xFFADC6FF, 0xFF002E6A, 0xFF4D8EFF, 0xFF001C46),
    MINT("Mint", 0xFF4EDEA3, 0xFF003824, 0xFF00A870, 0xFF002114),
    SKY("Sky", 0xFF7BD0FF, 0xFF00354A, 0xFF1A9BE0, 0xFF001E2E),
    AMBER("Amber", 0xFFFFB95F, 0xFF472A00, 0xFFD98218, 0xFF2B1700),
    VIOLET("Violet", 0xFFDDB7FF, 0xFF490080, 0xFF9C4DF4, 0xFF2B0052)
}

data class PrivacySettings(
    val zoomScale: Float = 1.0f,
    val biometricLockEnabled: Boolean = false,
    val blockScreenshots: Boolean = false,
    val autoDeleteOtpMode: AutoDeleteOtpMode = AutoDeleteOtpMode.HOURS_24,
    val mutePromoAlerts: Boolean = true,
    val scamWarningsEnabled: Boolean = true,
    val redactOtpOnLockScreen: Boolean = true,
    val lockScreenMode: LockScreenPrivacyMode = LockScreenPrivacyMode.SENDER_ONLY,
    val blockUnknownSenders: Boolean = false,
    val delayedSendEnabled: Boolean = true,
    val sendOnEnter: Boolean = false,
    val stripAccents: Boolean = false,
    val requestDeliveryReports: Boolean = true,
    val accentPreset: AccentPreset = AccentPreset.COBALT,
    val swipeRightAction: SwipeAction = SwipeAction.PIN,
    val swipeLeftAction: SwipeAction = SwipeAction.ARCHIVE,
    val amoledPureBlack: Boolean = true
)
