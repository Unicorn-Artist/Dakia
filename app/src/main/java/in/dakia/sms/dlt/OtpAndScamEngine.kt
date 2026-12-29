package `in`.dakia.sms.dlt

import `in`.dakia.sms.model.DltInfo
import `in`.dakia.sms.model.FinancialDetails
import `in`.dakia.sms.model.RiskLevel
import `in`.dakia.sms.model.ScamAssessment
import `in`.dakia.sms.model.SuspiciousLink
import java.net.URI

/**
 * 100% offline regex & heuristic engine for:
 *  - Indian OTP extraction
 *  - Currency / account / balance pill extraction
 *  - Phishing URL & 10-digit impersonation scam detection
 */
object OtpAndScamEngine {

    private val OTP_KEYWORD_REGEX = Regex(
        "(?i)\\b(otp|one[\\s-]?time\\s+password|verification\\s+code|security\\s+code|passcode|login\\s+code|auth\\s+code|secret\\s+code|pin|mpin|cvv)\\b"
    )
    private val OTP_BEFORE_REGEX = Regex(
        "(?i)\\b(\\d{4,8})\\b(?=\\s+(?:is\\s+(?:your|the)|is\\s+otp|otp))"
    )
    private val OTP_AFTER_REGEX = Regex(
        "(?i)(?:otp|one[\\s-]?time\\s+password|verification\\s+code|security\\s+code|passcode|login\\s+code|auth\\s+code|e-kyc\\s+otp|delivery\\s+pin)\\s*(?:is|:|-|for\\s+[^\\d]{0,20})?\\s*(\\d{4,8})\\b"
    )

    private val AMOUNT_REGEX = Regex(
        "(?i)(?:₹|rs\\.?|inr)\\s*([0-9][0-9,]*(?:\\.\\d{1,2})?)"
    )
    private val ACCOUNT_REGEX = Regex(
        "(?i)(?:a/c|acct|account|card)\\s*(?:no\\.?|ending|xx|\\*\\*)?\\s*([x*]{0,4}\\d{3,4})"
    )
    private val BALANCE_REGEX = Regex(
        "(?i)(?:avl\\.?\\s*bal(?:ance)?|available\\s+bal(?:ance)?|bal(?:ance)?)\\s*[:\\s]*(?:₹|rs\\.?|inr)\\s*([0-9][0-9,]*(?:\\.\\d{1,2})?)"
    )

    private val URL_REGEX = Regex(
        "(?i)\\b((?:https?://|www\\.)[^\\s<>\"')]+|(?:[a-z0-9-]+\\.)+(?:com|in|co\\.in|org|net|xyz|top|click|zip|info|ly|me|io|cc|tk|ml|ga|cf|gq|shop|online|site|link|live|app|vip)(?:/[^\\s<>\"')]*)?)"
    )

    private val SHORTENER_DOMAINS = setOf(
        "bit.ly", "tinyurl.com", "rb.gy", "t.co", "goo.gl", "is.gd", "cutt.ly",
        "shorturl.at", "tiny.cc", "ow.ly", "s.id", "rebrand.ly", "clck.ru", "v.gd"
    )

    private val SUSPICIOUS_TLDS = setOf(
        "xyz", "top", "zip", "click", "tk", "ml", "ga", "cf", "gq", "vip", "cfd", "sbs", "icu", "buzz", "rest"
    )

    private val IMPERSONATION_BRANDS = listOf(
        "hdfc", "sbi", "icici", "axis", "kotak", "pnb", "bob", "canara",
        "upi", "paytm", "phonepe", "gpay", "kyc", "pan", "aadhaar", "uidai",
        "electricity", "bescom", "msedcl", "power", "bill", "challan", "customs",
        "fedex", "dhl", "indiapost", "trai", "police", "rbi", "income tax", "epfo"
    )

    private val URGENCY_SCAM_PHRASES = listOf(
        "kyc expired", "kyc pending", "kyc suspended", "update kyc",
        "account will be blocked", "account blocked", "account suspended",
        "electricity will be disconnected", "power will be cut", "tonight at 9",
        "share otp", "send otp", "won lottery", "you have won", "lucky draw",
        "claim prize", "free loan approved", "install apk", "download apk",
        "sim will be blocked", "e-challan pending", "parcel seized"
    )

    private val IPV4_REGEX = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")

    enum class SmartEntityType { PHONE, UPI, EMAIL, REFERENCE, COUPON }
    data class SmartEntity(
        val type: SmartEntityType,
        val value: String,
        val label: String
    )

    private val EMAIL_REGEX = Regex("(?i)\\b([a-z0-9._%+-]+@[a-z0-9.-]+\\.[a-z]{2,})\\b")
    private val UPI_REGEX = Regex("(?i)(?<![a-z0-9._%+-])([a-z0-9._-]{2,64}@[a-z][a-z0-9]{1,20})(?![a-z0-9.]*\\.[a-z]{2,})\\b")
    private val PNR_REGEX = Regex("(?i)\\bPNR\\s*(?:no\\.?|number|:|#|-)?\\s*([A-Z0-9]{6,12})\\b")
    private val REF_ID_REGEX = Regex("(?i)\\b(order|booking|awb|tracking|ref(?:erence)?|ticket|txn|utr)\\s*(?:id|no\\.?|number|#|:|-)?\\s*#?([A-Z0-9][A-Z0-9-]{5,19})\\b")
    private val COUPON_REGEX = Regex("(?i)\\b(?:use|apply|promo|coupon)\\s+code\\s*[:\\-]?\\s*([A-Z0-9]{4,14})\\b")
    private val TOLLFREE_REGEX = Regex("(?<!\\d)(18(?:00|60)[\\s-]?\\d{3}[\\s-]?\\d{3,4}|18(?:00|60)\\d{6,7})(?!\\d)")
    private val IN_MOBILE_REGEX = Regex("(?<!\\d)(?:\\+91[\\s-]?|91[\\s-]|0)?([6-9]\\d{4}[\\s-]?\\d{5})(?!\\d)")
    private val HELPLINE_REGEX = Regex("(?i)(?:call|dial|helpline|report\\s+(?:on|at)|sms\\s+to)\\s*[:\\-]?\\s*(1930|1909|112|198|121|199|139)\\b")

    /**
     * Extracts actionable entities embedded inside an SMS body so the user can
     * tap-to-copy or dial directly from the message bubble:
     *  - Indian mobile / toll-free / helpline phone numbers
     *  - UPI VPAs (e.g. merchant@okhdfcbank)
     *  - Email addresses
     *  - PNR / Order / AWB / UTR / Reference IDs
     *  - Promo / coupon codes
     */
    fun extractSmartEntities(body: String): List<SmartEntity> {
        if (body.isBlank()) return emptyList()
        val results = mutableListOf<SmartEntity>()
        val seenValues = mutableSetOf<String>()
        val reservedSpans = mutableListOf<IntRange>()

        // 1. Emails first (so UPI regex never steals email domains)
        for (m in EMAIL_REGEX.findAll(body)) {
            val email = m.groupValues[1]
            reservedSpans.add(m.range)
            if (seenValues.add(email.lowercase())) {
                results.add(SmartEntity(SmartEntityType.EMAIL, email, "Email"))
            }
        }

        // 2. UPI IDs (excluding any email spans)
        for (m in UPI_REGEX.findAll(body)) {
            if (reservedSpans.any { it.first <= m.range.last && m.range.first <= it.last }) continue
            val upi = m.groupValues[1]
            if (upi.lowercase().endsWith(".com") || upi.lowercase().endsWith(".in")) continue
            reservedSpans.add(m.range)
            if (seenValues.add(upi.lowercase())) {
                results.add(SmartEntity(SmartEntityType.UPI, upi, "UPI"))
            }
        }

        // 3. PNR numbers (reserve spans so 10-digit PNRs aren't misread as mobile numbers!)
        for (m in PNR_REGEX.findAll(body)) {
            val pnr = m.groupValues[1].uppercase()
            reservedSpans.add(m.range)
            if (pnr.any { it.isDigit() } && seenValues.add(pnr)) {
                results.add(SmartEntity(SmartEntityType.REFERENCE, pnr, "PNR"))
            }
        }

        // 4. Order / AWB / UTR / Booking / Reference IDs
        for (m in REF_ID_REGEX.findAll(body)) {
            val kind = m.groupValues[1].lowercase().let {
                when (it) {
                    "awb" -> "AWB"
                    "utr" -> "UTR"
                    "txn" -> "TXN"
                    "reference" -> "Ref"
                    else -> it.replaceFirstChar { ch -> ch.titlecase() }
                }
            }
            val refId = m.groupValues[2].trimEnd('-', '.').uppercase()
            if (refId.any { it.isDigit() } && seenValues.add(refId)) {
                reservedSpans.add(m.range)
                results.add(SmartEntity(SmartEntityType.REFERENCE, refId, kind))
            }
        }

        // 5. Promo / Coupon codes
        for (m in COUPON_REGEX.findAll(body)) {
            val code = m.groupValues[1].uppercase()
            if (code.length >= 4 && seenValues.add(code)) {
                results.add(SmartEntity(SmartEntityType.COUPON, code, "Code"))
            }
        }

        // 6. Toll-free numbers (1800 / 1860)
        for (m in TOLLFREE_REGEX.findAll(body)) {
            if (reservedSpans.any { it.first <= m.range.last && m.range.first <= it.last }) continue
            val clean = m.groupValues[1].replace(Regex("[\\s-]"), "")
            reservedSpans.add(m.range)
            if (seenValues.add(clean)) {
                results.add(SmartEntity(SmartEntityType.PHONE, clean, formatPhoneChip(clean)))
            }
        }

        // 7. Indian 10-digit mobile numbers shared in text
        for (m in IN_MOBILE_REGEX.findAll(body)) {
            if (reservedSpans.any { it.first <= m.range.last && m.range.first <= it.last }) continue
            val digits = m.groupValues[1].replace(Regex("[\\s-]"), "")
            if (digits.length != 10) continue
            val normalized = "+91$digits"
            reservedSpans.add(m.range)
            if (seenValues.add(normalized)) {
                results.add(SmartEntity(SmartEntityType.PHONE, normalized, "+91 ${digits.substring(0, 5)} ${digits.substring(5)}"))
            }
        }

        // 8. Official Indian short helplines mentioned in text (e.g. "Call 1930")
        for (m in HELPLINE_REGEX.findAll(body)) {
            val num = m.groupValues[1]
            if (seenValues.add(num)) {
                results.add(SmartEntity(SmartEntityType.PHONE, num, num))
            }
        }

        return results
    }

    private fun formatPhoneChip(digits: String): String {
        return if (digits.length == 10 && (digits.startsWith("1800") || digits.startsWith("1860"))) {
            "${digits.substring(0, 4)}-${digits.substring(4, 7)}-${digits.substring(7)}"
        } else if (digits.length == 11 && (digits.startsWith("1800") || digits.startsWith("1860"))) {
            "${digits.substring(0, 4)}-${digits.substring(4, 7)}-${digits.substring(7)}"
        } else {
            digits
        }
    }

    fun extractOtp(body: String): Pair<String, String?>? {
        if (body.isBlank()) return null
        if (!OTP_KEYWORD_REGEX.containsMatchIn(body) && !body.contains("delivery pin", ignoreCase = true)) {
            return null
        }

        // Ignore CVV-only mentions without OTP keyword
        val lower = body.lowercase()
        val hasRealOtpWord = lower.contains("otp") ||
            lower.contains("verification code") ||
            lower.contains("passcode") ||
            lower.contains("security code") ||
            lower.contains("login code") ||
            lower.contains("auth code") ||
            lower.contains("one-time") ||
            lower.contains("one time") ||
            lower.contains("delivery pin")
        if (!hasRealOtpWord) return null

        val match = OTP_BEFORE_REGEX.find(body) ?: OTP_AFTER_REGEX.find(body) ?: return null
        val code = match.groupValues[1]

        // Filter obvious years (1990-2035) if they appear alone as 4-digit codes
        if (code.length == 4) {
            val asInt = code.toIntOrNull() ?: return null
            if (asInt in 2020..2035 && !lower.contains("pin")) return null
        }

        val purpose = when {
            lower.contains("swiggy") -> "Swiggy UPI"
            lower.contains("zomato") -> "Zomato"
            lower.contains("digilocker") -> "DigiLocker"
            lower.contains("aadhaar") -> "Aadhaar e-KYC"
            lower.contains("amazon") -> "Amazon"
            lower.contains("flipkart") -> "Flipkart"
            lower.contains("upi") -> "UPI Payment"
            lower.contains("login") -> "Account Login"
            lower.contains("delivery pin") -> "Delivery PIN"
            lower.contains("irctc") -> "IRCTC Booking"
            else -> "Verification"
        }
        return code to purpose
    }

    fun extractFinancialDetails(body: String): FinancialDetails? {
        val amountMatch = AMOUNT_REGEX.find(body)
        val accountMatch = ACCOUNT_REGEX.find(body)
        val balanceMatch = BALANCE_REGEX.find(body)

        if (amountMatch == null && accountMatch == null) return null
        val amt = amountMatch?.groupValues?.get(1)?.let { "₹$it" }
        val acct = accountMatch?.groupValues?.get(1)?.let { raw ->
            val digits = raw.filter { it.isDigit() }
            if (digits.isNotEmpty()) "A/c **$digits" else null
        }
        val bal = balanceMatch?.groupValues?.get(1)?.let { "₹$it" }
        return FinancialDetails(amount = amt, accountHint = acct, balance = bal)
    }

    fun extractUrls(body: String): List<String> {
        return URL_REGEX.findAll(body)
            .map { it.value.trimEnd('.', ',', ';', '!', '?') }
            .distinct()
            .toList()
    }

    fun assessScamRisk(body: String, dltInfo: DltInfo, urls: List<String> = extractUrls(body)): ScamAssessment {
        val lower = body.lowercase()
        val reasons = mutableListOf<String>()
        val suspiciousLinks = mutableListOf<SuspiciousLink>()

        val mentionsBrandOrAuthority = IMPERSONATION_BRANDS.any { lower.contains(it) }
        val hasUrgency = URGENCY_SCAM_PHRASES.any { lower.contains(it) }

        // 1. Personal 10-digit number pretending to be bank/govt/utility
        if (dltInfo.isPersonalNumber && mentionsBrandOrAuthority && (hasUrgency || urls.isNotEmpty() || lower.contains("otp") || lower.contains("call"))) {
            reasons.add("Personal 10-digit number impersonating a bank, KYC, or govt service")
        }

        // 2. Urgency / social-engineering phrases from unverified sender
        if (hasUrgency && !dltInfo.isVerified) {
            reasons.add("Urgency or scam wording detected (e.g. KYC, power cut, APK, prize)")
        }

        // 3. Explicit request to share OTP (ignoring bank disclaimers like "Do not share OTP with anyone")
        val asksToShareOtp = Regex(
            "(?i)(?<!do not )(?<!don't )(?<!never )(?<!not )\\b(?:share|send|tell|give|forward)\\s+(?:your\\s+|the\\s+)?otp\\b"
        ).containsMatchIn(body) && !Regex(
            "(?i)\\b(?:do\\s+not|don't|never)\\s+(?:share|send|tell|give|forward)\\s+(?:your\\s+|the\\s+|this\\s+)?otp\\b"
        ).containsMatchIn(body)
        if (asksToShareOtp) {
            reasons.add("Asks you to share an OTP — real banks never ask for this")
        }

        // 4. Direct APK download mention
        if (lower.contains(".apk")) {
            reasons.add("References an APK download link (common Android banking trojan vector)")
        }

        // 5. Inspect every URL offline
        for (rawUrl in urls) {
            val linkReasons = analyzeUrl(rawUrl)
            if (linkReasons.isNotEmpty()) {
                suspiciousLinks.add(SuspiciousLink(rawUrl, linkReasons))
            }
        }
        if (suspiciousLinks.isNotEmpty()) {
            reasons.add("Contains ${suspiciousLinks.size} suspicious link(s)")
        }

        val riskLevel = when {
            reasons.size >= 2 -> RiskLevel.HIGH
            suspiciousLinks.any { lr -> lr.reasons.any { it.contains("APK") || it.contains("IP") || it.contains("lookalike") } } -> RiskLevel.HIGH
            reasons.isNotEmpty() && dltInfo.isPersonalNumber -> RiskLevel.HIGH
            reasons.isNotEmpty() -> RiskLevel.MEDIUM
            else -> RiskLevel.NONE
        }

        return ScamAssessment(riskLevel = riskLevel, reasons = reasons.distinct(), suspiciousLinks = suspiciousLinks)
    }

    fun analyzeUrl(rawUrl: String): List<String> {
        val reasons = mutableListOf<String>()
        val trimmed = rawUrl.trim()
        val lowerUrl = trimmed.lowercase()

        // Block dangerous schemes (OWASP MASVS-PLATFORM-1)
        if (lowerUrl.startsWith("javascript:") || lowerUrl.startsWith("file:") ||
            lowerUrl.startsWith("content:") || lowerUrl.startsWith("intent:") ||
            lowerUrl.startsWith("data:")
        ) {
            reasons.add("Blocked unsafe link scheme")
            return reasons
        }

        val normalized = if (lowerUrl.startsWith("http://") || lowerUrl.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
        val uri = runCatching { URI(normalized) }.getOrNull()
        val authority = uri?.rawAuthority.orEmpty()
        val host = uri?.host?.lowercase()?.removePrefix("www.").orEmpty()
        val port = uri?.port ?: -1

        if (authority.contains("@")) {
            reasons.add("Deceptive '@' authority tricks you into trusting the wrong domain")
        }
        if (port != -1 && port != 80 && port != 443) {
            reasons.add("Unusual port number (:$port)")
        }
        if (lowerUrl.endsWith(".apk") || lowerUrl.contains(".apk?")) {
            reasons.add("Direct Android APK download")
        }
        if (host.contains("xn--")) {
            reasons.add("Punycode/IDN homograph domain")
        }
        if (IPV4_REGEX.matches(host)) {
            reasons.add("Raw IP address link")
        }
        if (host in SHORTENER_DOMAINS) {
            reasons.add("Shortened link hides real destination")
        }
        val tld = host.substringAfterLast('.', "")
        if (tld in SUSPICIOUS_TLDS) {
            reasons.add("High-risk domain ending (.$tld)")
        }
        val looksLikeBank = listOf("hdfc", "sbi", "icici", "axis", "kotak", "uidai", "kyc", "paytm", "phonepe", "irctc")
            .any { host.contains(it) }
        val isOfficialIndian = host.endsWith(".gov.in") || host.endsWith(".nic.in") ||
            host == "hdfcbank.com" || host == "sbi.co.in" || host == "onlinesbi.sbi" ||
            host == "icicibank.com" || host == "axisbank.com" || host == "kotak.com" ||
            host == "irctc.co.in" || host == "uidai.gov.in" || host == "paytm.com" || host == "phonepe.com"
        if (looksLikeBank && !isOfficialIndian && host.isNotEmpty()) {
            reasons.add("Possible lookalike bank/govt domain ($host)")
        }
        if (lowerUrl.startsWith("http://")) {
            reasons.add("Unencrypted HTTP connection")
        }
        return reasons
    }

    /** Returns sanitized external web URL only if scheme is strictly http or https. */
    fun toSafeWebUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        val lower = trimmed.lowercase()
        if (lower.startsWith("javascript:") || lower.startsWith("file:") ||
            lower.startsWith("content:") || lower.startsWith("intent:") ||
            lower.startsWith("data:") || lower.startsWith("tel:") ||
            lower.startsWith("sms:") || lower.startsWith("mailto:")
        ) return null
        val normalized = if (lower.startsWith("http://") || lower.startsWith("https://")) trimmed else "https://$trimmed"
        val uri = runCatching { URI(normalized) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null
        if (uri.host.isNullOrBlank()) return null
        return normalized
    }

    /** Strips control chars / newlines and caps length for incoming SMS intents & sender fields. */
    fun sanitizeAddress(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw.replace(Regex("[\\r\\n\\t\\p{Cntrl}]"), "")
            .trim()
            .take(32)
    }

    data class SmsSegmentInfo(
        val charCount: Int,
        val segments: Int,
        val remaining: Int,
        val isUnicode: Boolean
    )

    /** Accurately counts SMS segments for both English (GSM-7) and Indian scripts/emoji (UCS-2). */
    fun calculateSmsSegments(text: String): SmsSegmentInfo {
        if (text.isEmpty()) return SmsSegmentInfo(0, 0, 160, false)
        val isUnicode = text.any { ch -> ch.code > 127 }
        val singleLimit = if (isUnicode) 70 else 160
        val multiLimit = if (isUnicode) 67 else 153
        val len = text.length
        return if (len <= singleLimit) {
            SmsSegmentInfo(len, 1, singleLimit - len, isUnicode)
        } else {
            val segs = ((len - 1) / multiLimit) + 1
            val rem = segs * multiLimit - len
            SmsSegmentInfo(len, segs, rem, isUnicode)
        }
    }

    /**
     * Folds Latin diacritics/accents (e.g. café -> cafe) to keep SMS in GSM-7 160-char mode.
     * Preserves Indian scripts (Devanagari, Tamil, Telugu, etc.) intact.
     */
    fun stripLatinAccents(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            if (ch.code in 0x00C0..0x024F) {
                val nfd = java.text.Normalizer.normalize(ch.toString(), java.text.Normalizer.Form.NFD)
                nfd.forEach { c ->
                    if (Character.getType(c) != Character.NON_SPACING_MARK.toInt()) sb.append(c)
                }
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }
}
