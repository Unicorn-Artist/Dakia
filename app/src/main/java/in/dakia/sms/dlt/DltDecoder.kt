package `in`.dakia.sms.dlt

import `in`.dakia.sms.model.BrandIconType
import `in`.dakia.sms.model.DltInfo
import `in`.dakia.sms.model.DltSuffix
import `in`.dakia.sms.model.KnownEntity
import `in`.dakia.sms.model.SmsCategory
import java.util.Locale

/**
 * Offline Indian TRAI TCCCPR 2018 / DLT sender ID decoder.
 * Format: [X][Y]-[ABCDEF]-[Suffix] (or legacy [X][Y]-[ABCDEF] / numeric 1-6 digit headers).
 * Operator (Table A) & Service Area (Table B) codes match TRAI's official Detail_Header_Prefixes PDF.
 * Principal Entity names are resolved offline from the bundled 23,190-entry List_SMS_Headers DB.
 */
object DltDecoder {

    private val SUFFIXED_HEADER_REGEX = Regex("^([A-Z]{2})-([A-Z0-9]{1,11})-([TSGP])$")
    private val LEGACY_HEADER_REGEX = Regex("^([A-Z]{2})-([A-Z0-9]{1,11})$")
    private val BARE_ALPHA_REGEX = Regex("^[A-Z0-9]*[A-Z][A-Z0-9]{2,10}$")
    private val INDIAN_MOBILE_REGEX = Regex("^(?:\\+91|91|0)?([6-9]\\d{9})$")
    private val SHORT_CODE_REGEX = Regex("^\\d{1,6}$")

    /** Official TRAI TCCCPR 2018 Table A: List of Codes for Service Providers ('X') */
    val OPERATORS = mapOf(
        "D" to "Aircel Ltd / Dishnet Wireless Ltd",
        "A" to "Bharti Airtel Ltd / Bharti Hexacom Ltd",
        "B" to "Bharat Sanchar Nigam Ltd (BSNL)",
        "Q" to "Quadrant Televentures Limited",
        "M" to "Mahanagar Telephone Nigam Ltd (MTNL)",
        "R" to "Reliance Communications Ltd",
        "J" to "Reliance Jio Infocomm Ltd",
        "E" to "Reliance Telecom Ltd",
        "T" to "Tata Teleservices Ltd / (Mah) Ltd",
        "V" to "Vodafone Idea Ltd.",
        "C" to "V-CON Mobile & Infra Private Ltd."
    )

    /** Official TRAI TCCCPR 2018 Table B: List of Codes for Service Area ('Y') */
    val CIRCLES = mapOf(
        "A" to "Andhra Pradesh",
        "S" to "Assam",
        "B" to "Bihar",
        "D" to "Delhi",
        "G" to "Gujarat",
        "H" to "Haryana",
        "I" to "Himachal Pradesh",
        "J" to "Jammu & Kashmir",
        "X" to "Karnataka",
        "L" to "Kerala",
        "K" to "Kolkata",
        "Y" to "Madhya Pradesh",
        "Z" to "Maharashtra",
        "M" to "Mumbai",
        "N" to "North East",
        "O" to "Orissa (Odisha)",
        "P" to "Punjab",
        "R" to "Rajasthan",
        "T" to "Tamil Nadu (incl. Chennai)",
        "E" to "UP-East",
        "W" to "UP-West",
        "V" to "West Bengal"
    )

    val KNOWN_ENTITIES: List<KnownEntity> = listOf(
        // Banks & Finance
        KnownEntity("HDFCBK", "HDFC Bank Ltd.", "HD", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.BANK, 0xFF004C8F),
        KnownEntity("HDFCCC", "HDFC Credit Card", "HD", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.BANK, 0xFF004C8F),
        KnownEntity("SBIINB", "State Bank of India", "SB", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.BANK, 0xFF1A4F9C),
        KnownEntity("SBIPSG", "SBI Alerts", "SB", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.BANK, 0xFF1A4F9C),
        KnownEntity("SBICRD", "SBI Card", "SB", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.BANK, 0xFF1A4F9C),
        KnownEntity("CBSSBI", "State Bank of India", "SB", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.BANK, 0xFF1A4F9C),
        KnownEntity("ICICIB", "ICICI Bank", "IC", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.BANK, 0xFFB02A30),
        KnownEntity("ICICIT", "ICICI Transactions", "IC", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.BANK, 0xFFB02A30),
        KnownEntity("AXISBK", "Axis Bank", "AX", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.BANK, 0xFF97144D),
        KnownEntity("KOTAKB", "Kotak Mahindra Bank", "KB", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.BANK, 0xFFED1C24),
        KnownEntity("PNBSMS", "Punjab National Bank", "PN", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.BANK, 0xFFA20A3A),
        KnownEntity("BOBTXN", "Bank of Baroda", "BB", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.BANK, 0xFFF26522),
        KnownEntity("CANBNK", "Canara Bank", "CB", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.BANK, 0xFF009FE3),
        KnownEntity("INDUSB", "IndusInd Bank", "IB", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.BANK, 0xFF8C1D24),
        KnownEntity("YESBNK", "YES Bank", "YB", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.BANK, 0xFF005DAA),
        KnownEntity("IDFCFB", "IDFC FIRST Bank", "IF", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.BANK, 0xFF9B1B30),
        KnownEntity("FEDBNK", "Federal Bank", "FB", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.BANK, 0xFF004C97),
        KnownEntity("UNIONB", "Union Bank of India", "UB", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.BANK, 0xFF004990),
        KnownEntity("IOBSMS", "Indian Overseas Bank", "IO", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.BANK, 0xFF0055A4),
        KnownEntity("CENTBK", "Central Bank of India", "CE", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.BANK, 0xFF0057A8),
        KnownEntity("BOIIND", "Bank of India", "BI", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.BANK, 0xFF00599D),
        KnownEntity("RBLBNK", "RBL Bank", "RB", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.BANK, 0xFF213D77),
        KnownEntity("SCBLIN", "Standard Chartered", "SC", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.BANK, 0xFF0072AA),
        KnownEntity("CITIBK", "Citibank India", "CI", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.BANK, 0xFF003B70),
        KnownEntity("HSBCIN", "HSBC India", "HS", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.BANK, 0xFFDB0011),
        KnownEntity("AMEXIN", "American Express", "AM", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.BANK, 0xFF006FCF),

        // UPI, Fintech & Investing
        KnownEntity("PAYTMB", "Paytm Payments", "PT", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.UPI, 0xFF00BAF2),
        KnownEntity("PYTMTP", "Paytm Alerts", "PT", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.UPI, 0xFF00BAF2),
        KnownEntity("PHPEIN", "PhonePe", "PP", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.UPI, 0xFF5F259F),
        KnownEntity("PHONEP", "PhonePe", "PP", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.UPI, 0xFF5F259F),
        KnownEntity("GOOGLE", "Google Pay / Google", "GP", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.UPI, 0xFF1A73E8),
        KnownEntity("GPAYIN", "Google Pay", "GP", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.UPI, 0xFF1A73E8),
        KnownEntity("CREDCL", "CRED", "CR", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.UPI, 0xFF2A2E35),
        KnownEntity("CREDIN", "CRED", "CR", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.UPI, 0xFF2A2E35),
        KnownEntity("RZPAYX", "Razorpay", "RZ", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.UPI, 0xFF072654),
        KnownEntity("ZERODH", "Zerodha", "ZR", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.UPI, 0xFF387ED1),
        KnownEntity("GROWWX", "Groww", "GW", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.UPI, 0xFF00D09C),
        KnownEntity("UPSTOX", "Upstox", "UX", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.UPI, 0xFF5A298B),
        KnownEntity("SLICEP", "Slice", "SL", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.UPI, 0xFF6B2CF5),
        KnownEntity("LAZYPAY", "LazyPay", "LP", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.UPI, 0xFFE31837),
        KnownEntity("BAJAJF", "Bajaj Finserv", "BF", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.BANK, 0xFF005DA6),
        KnownEntity("LICIND", "LIC of India", "LI", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.BANK, 0xFF00549F),
        KnownEntity("NPCIUP", "NPCI UPI", "NP", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.UPI, 0xFF0F766E),

        // Government & Public Utilities (-G)
        KnownEntity("UIDAI", "UIDAI Aadhaar", "UI", SmsCategory.GOVT, DltSuffix.G, BrandIconType.GOVT, 0xFF004C69, note = "Govt Verified"),
        KnownEntity("AADHAR", "UIDAI Aadhaar", "UI", SmsCategory.GOVT, DltSuffix.G, BrandIconType.GOVT, 0xFF004C69, note = "Govt Verified"),
        KnownEntity("DIGILK", "DigiLocker", "DL", SmsCategory.GOVT, DltSuffix.G, BrandIconType.GOVT, 0xFF0052CC, note = "Govt Verified"),
        KnownEntity("EPFOHO", "EPFO India", "EP", SmsCategory.GOVT, DltSuffix.G, BrandIconType.GOVT, 0xFF005A8D, note = "Govt Verified"),
        KnownEntity("ITDCPC", "Income Tax India", "IT", SmsCategory.GOVT, DltSuffix.G, BrandIconType.GOVT, 0xFF1D4E89, note = "Govt Verified"),
        KnownEntity("INCOMT", "Income Tax Dept", "IT", SmsCategory.GOVT, DltSuffix.G, BrandIconType.GOVT, 0xFF1D4E89, note = "Govt Verified"),
        KnownEntity("GSTIND", "GST Portal India", "GS", SmsCategory.GOVT, DltSuffix.G, BrandIconType.GOVT, 0xFF1B5E7A, note = "Govt Verified"),
        KnownEntity("IRCTCI", "IRCTC Rail", "IR", SmsCategory.GOVT, DltSuffix.G, BrandIconType.TRAVEL, 0xFF0B4F8A, note = "Govt Verified"),
        KnownEntity("IRCTC", "IRCTC Rail", "IR", SmsCategory.GOVT, DltSuffix.G, BrandIconType.TRAVEL, 0xFF0B4F8A, note = "Govt Verified"),
        KnownEntity("COWIN", "CoWIN Health", "CW", SmsCategory.GOVT, DltSuffix.G, BrandIconType.GOVT, 0xFF006D77, note = "Govt Verified"),
        KnownEntity("PARVHN", "Parivahan Sewa", "PV", SmsCategory.GOVT, DltSuffix.G, BrandIconType.GOVT, 0xFF004C69, note = "Govt Verified"),
        KnownEntity("MORTH", "MoRTH Transport", "MT", SmsCategory.GOVT, DltSuffix.G, BrandIconType.GOVT, 0xFF004C69, note = "Govt Verified"),
        KnownEntity("TRAIIN", "TRAI India", "TR", SmsCategory.GOVT, DltSuffix.G, BrandIconType.GOVT, 0xFF004C69, note = "Govt Verified"),
        KnownEntity("MYGOVI", "MyGov India", "MG", SmsCategory.GOVT, DltSuffix.G, BrandIconType.GOVT, 0xFF004C69, note = "Govt Verified"),
        KnownEntity("UMANG", "UMANG Portal", "UM", SmsCategory.GOVT, DltSuffix.G, BrandIconType.GOVT, 0xFF005B96, note = "Govt Verified"),
        KnownEntity("PASSP", "Passport Seva", "PS", SmsCategory.GOVT, DltSuffix.G, BrandIconType.GOVT, 0xFF1E3A8A, note = "Govt Verified"),
        KnownEntity("NSDLEP", "NSDL e-Gov", "NS", SmsCategory.GOVT, DltSuffix.G, BrandIconType.GOVT, 0xFF1E40AF, note = "Govt Verified"),
        KnownEntity("IPPOST", "India Post", "IP", SmsCategory.GOVT, DltSuffix.G, BrandIconType.DELIVERY, 0xFF991B1B, note = "Govt Verified"),
        KnownEntity("BESCOM", "BESCOM Electricity", "BE", SmsCategory.GOVT, DltSuffix.S, BrandIconType.UTILITY, 0xFF653E00, note = "Utility Verified"),
        KnownEntity("MSEDCL", "MSEDCL Mahavitaran", "MS", SmsCategory.GOVT, DltSuffix.S, BrandIconType.UTILITY, 0xFF653E00, note = "Utility Verified"),
        KnownEntity("TATAPL", "Tata Power", "TP", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.UTILITY, 0xFF1E40AF),
        KnownEntity("BSESDL", "BSES Delhi", "BS", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.UTILITY, 0xFF653E00),
        KnownEntity("INDANE", "Indane Gas", "IN", SmsCategory.GOVT, DltSuffix.S, BrandIconType.UTILITY, 0xFF004C69),
        KnownEntity("HPGAS", "HP Gas", "HP", SmsCategory.GOVT, DltSuffix.S, BrandIconType.UTILITY, 0xFF004C69),

        // Food, Delivery & E-Commerce
        KnownEntity("ZOMATO", "Zomato Order", "ZM", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.DELIVERY, 0xFFE23744, note = "Service Alert"),
        KnownEntity("SWIGGY", "Swiggy", "SW", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.DELIVERY, 0xFFFC8019, note = "Service Alert"),
        KnownEntity("BLINKT", "Blinkit", "BL", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.DELIVERY, 0xFF7A5B00, note = "Service Alert"),
        KnownEntity("ZEPTO", "Zepto", "ZP", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.DELIVERY, 0xFF4C1D95, note = "Service Alert"),
        KnownEntity("BIGBSK", "BigBasket", "BB", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.DELIVERY, 0xFF4D7C0F, note = "Service Alert"),
        KnownEntity("AMAZON", "Amazon India", "AZ", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.ECOMMERCE, 0xFF232F3E),
        KnownEntity("AMZNIN", "Amazon India", "AZ", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.ECOMMERCE, 0xFF232F3E),
        KnownEntity("FLPKRT", "Flipkart", "FK", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.ECOMMERCE, 0xFF2874F0),
        KnownEntity("MYNTRA", "Myntra", "MY", SmsCategory.PROMO, DltSuffix.P, BrandIconType.PROMO, 0xFFFF3F6C, note = "Promo Muted"),
        KnownEntity("AJIOIN", "AJIO", "AJ", SmsCategory.PROMO, DltSuffix.P, BrandIconType.PROMO, 0xFF2C4152),
        KnownEntity("MEESHO", "Meesho", "ME", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.ECOMMERCE, 0xFF9F2089),
        KnownEntity("NYKAA", "Nykaa", "NY", SmsCategory.PROMO, DltSuffix.P, BrandIconType.PROMO, 0xFFFC2779),
        KnownEntity("DLHVRY", "Delhivery", "DV", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.DELIVERY, 0xFFDC2626),
        KnownEntity("BLUDRT", "Blue Dart", "BD", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.DELIVERY, 0xFF0033A0),
        KnownEntity("EKARTL", "Ekart Logistics", "EK", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.DELIVERY, 0xFF2874F0),

        // Telecom
        KnownEntity("JIOINF", "Reliance Jio", "JI", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.TELECOM, 0xFF0A2885),
        KnownEntity("JIOPAY", "Jio Pay", "JI", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.TELECOM, 0xFF0A2885),
        KnownEntity("AIRTEL", "Bharti Airtel", "AT", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.TELECOM, 0xFFE40000),
        KnownEntity("AIRBNK", "Airtel Payments Bank", "AT", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.BANK, 0xFFE40000),
        KnownEntity("VICARE", "Vodafone Idea (Vi)", "VI", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.TELECOM, 0xFFEE2737),
        KnownEntity("BSNLSL", "BSNL", "BS", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.TELECOM, 0xFF005DAA),

        // Travel & Healthcare
        KnownEntity("INDIGO", "IndiGo Airlines", "6E", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.TRAVEL, 0xFF001B94),
        KnownEntity("AIRIND", "Air India", "AI", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.TRAVEL, 0xFFDA0E29),
        KnownEntity("MMTRIP", "MakeMyTrip", "MM", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.TRAVEL, 0xFFEB2026),
        KnownEntity("UBERIN", "Uber India", "UB", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.TRAVEL, 0xFF262B33),
        KnownEntity("OLACAB", "Ola Cabs", "OL", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.TRAVEL, 0xFF4D7C0F),
        KnownEntity("RAPIDO", "Rapido", "RP", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.TRAVEL, 0xFF7A5B00),
        KnownEntity("APOLLO", "Apollo 24/7", "AP", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.HEALTH, 0xFF007C91),
        KnownEntity("PRACTO", "Practo", "PR", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.HEALTH, 0xFF28328C),
        KnownEntity("TATA1M", "Tata 1mg", "1M", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.HEALTH, 0xFFFF6F61),
        KnownEntity("PHARME", "PharmEasy", "PE", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.HEALTH, 0xFF10847E),

        // Social / Tech OTPs
        KnownEntity("WHATSAP", "WhatsApp", "WA", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.UPI, 0xFF075E54),
        KnownEntity("MSFTIN", "Microsoft", "MS", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.UPI, 0xFF0078D4),
        KnownEntity("APPLEI", "Apple", "AP", SmsCategory.FINANCE, DltSuffix.T, BrandIconType.UPI, 0xFF374151)
    )

    private val ENTITY_MAP: Map<String, KnownEntity> = KNOWN_ENTITIES.associateBy { it.code }

    private val SHORT_CODES: Map<String, KnownEntity> = mapOf(
        "1909" to KnownEntity("1909", "TRAI DND Complaint", "TD", SmsCategory.GOVT, DltSuffix.G, BrandIconType.GOVT, 0xFF004C69, note = "Official Short Code"),
        "1930" to KnownEntity("1930", "Cyber Crime Helpline", "CC", SmsCategory.GOVT, DltSuffix.G, BrandIconType.GOVT, 0xFF004C69, note = "Official Short Code"),
        "112" to KnownEntity("112", "Emergency India", "112", SmsCategory.GOVT, DltSuffix.G, BrandIconType.GOVT, 0xFF93000A, note = "Emergency"),
        "198" to KnownEntity("198", "Telecom Complaint", "TC", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.TELECOM, 0xFF653E00, note = "Operator Short Code"),
        "121" to KnownEntity("121", "Airtel Care", "AT", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.TELECOM, 0xFFE40000, note = "Operator Short Code"),
        "199" to KnownEntity("199", "Jio / Vi Care", "CC", SmsCategory.FINANCE, DltSuffix.S, BrandIconType.TELECOM, 0xFF0A2885, note = "Operator Short Code")
    )

    fun decode(rawAddress: String, contactName: String? = null): DltInfo {
        val cleaned = rawAddress.trim()
        val upper = cleaned.uppercase(Locale.ROOT).replace(" ", "")

        // 1. Short code or official TRAI numeric header (e.g., 1909, 1930, 80008, 100001, 650001)
        if (SHORT_CODE_REGEX.matches(upper)) {
            val shortEntity = SHORT_CODES[upper]
            val traiPrincipal = TraiDirectory.lookup(upper)
            if (shortEntity != null) {
                return DltInfo(
                    rawAddress = cleaned,
                    isDltHeader = false,
                    operatorCode = "-",
                    operatorName = "National Short Code",
                    circleCode = "-",
                    circleName = "Pan-India",
                    entityCode = upper,
                    suffix = shortEntity.defaultSuffix,
                    knownEntity = shortEntity,
                    displayName = shortEntity.displayName,
                    isShortCode = true,
                    principalEntity = traiPrincipal
                )
            }
            if (traiPrincipal != null) {
                val inferred = inferKnownEntityFromPrincipal(upper, traiPrincipal, DltSuffix.S)
                return DltInfo(
                    rawAddress = cleaned,
                    isDltHeader = true,
                    operatorCode = "-",
                    operatorName = "TRAI Numeric Header",
                    circleCode = "-",
                    circleName = "Pan-India",
                    entityCode = upper,
                    suffix = inferred.defaultSuffix,
                    knownEntity = inferred,
                    displayName = inferred.displayName,
                    isShortCode = true,
                    principalEntity = traiPrincipal
                )
            }
            return DltInfo(
                rawAddress = cleaned,
                isDltHeader = false,
                operatorCode = "-",
                operatorName = "Short Code",
                circleCode = "-",
                circleName = "India",
                entityCode = upper,
                suffix = DltSuffix.NONE,
                knownEntity = null,
                displayName = contactName?.takeIf { it.isNotBlank() } ?: cleaned,
                isShortCode = true
            )
        }

        // 2. Standard 2025 TRAI DLT Header with suffix: e.g. JD-HDFCBK-T
        SUFFIXED_HEADER_REGEX.matchEntire(upper)?.let { m ->
            val prefix = m.groupValues[1]
            val entityCode = m.groupValues[2]
            val suffix = when (m.groupValues[3]) {
                "T" -> DltSuffix.T
                "S" -> DltSuffix.S
                "G" -> DltSuffix.G
                "P" -> DltSuffix.P
                else -> DltSuffix.NONE
            }
            return buildDltInfo(cleaned, prefix, entityCode, suffix, contactName)
        }

        // 3. Legacy DLT Header without suffix: e.g. VM-HDFCBK
        LEGACY_HEADER_REGEX.matchEntire(upper)?.let { m ->
            val prefix = m.groupValues[1]
            val entityCode = m.groupValues[2]
            val entity = lookupEntity(entityCode)
            return buildDltInfo(cleaned, prefix, entityCode, entity?.defaultSuffix ?: DltSuffix.NONE, contactName)
        }

        // 4. Personal 10-digit Indian mobile number
        if (INDIAN_MOBILE_REGEX.matches(upper)) {
            return DltInfo(
                rawAddress = cleaned,
                isDltHeader = false,
                operatorCode = "-",
                operatorName = "Personal SIM",
                circleCode = "-",
                circleName = "India (+91)",
                entityCode = upper.takeLast(10),
                suffix = DltSuffix.NONE,
                knownEntity = null,
                displayName = contactName?.takeIf { it.isNotBlank() } ?: formatIndianPhone(cleaned),
                isPersonalNumber = true
            )
        }

        // 5. Bare alphanumeric header (no operator prefix): e.g. HDFCBK
        if (BARE_ALPHA_REGEX.matches(upper)) {
            val traiPrincipal = TraiDirectory.lookup(upper)
            val entity = lookupEntity(upper, allowFuzzy = traiPrincipal == null)
                ?: traiPrincipal?.let { inferKnownEntityFromPrincipal(upper, it, DltSuffix.NONE) }
            return DltInfo(
                rawAddress = cleaned,
                isDltHeader = true,
                operatorCode = "-",
                operatorName = "Unprefixed Header",
                circleCode = "-",
                circleName = "India",
                entityCode = upper,
                suffix = entity?.defaultSuffix ?: DltSuffix.NONE,
                knownEntity = entity,
                displayName = entity?.displayName ?: contactName ?: upper,
                principalEntity = traiPrincipal
            )
        }

        // Fallback (international or other format)
        return DltInfo(
            rawAddress = cleaned,
            isDltHeader = false,
            operatorCode = "-",
            operatorName = "Standard SMS",
            circleCode = "-",
            circleName = "Unknown",
            entityCode = upper,
            suffix = DltSuffix.NONE,
            knownEntity = null,
            displayName = contactName?.takeIf { it.isNotBlank() } ?: cleaned
        )
    }

    private fun buildDltInfo(
        rawAddress: String,
        prefix: String,
        entityCode: String,
        suffix: DltSuffix,
        contactName: String?
    ): DltInfo {
        val opCode = prefix.substring(0, 1)
        val cirCode = prefix.substring(1, 2)
        val traiPrincipal = TraiDirectory.lookup(entityCode)
        val curated = lookupEntity(entityCode, allowFuzzy = traiPrincipal == null)
        val entity = curated ?: traiPrincipal?.let { inferKnownEntityFromPrincipal(entityCode, it, suffix) }
        val opName = OPERATORS[opCode] ?: "Unknown Operator ($opCode)"
        val cirName = CIRCLES[cirCode] ?: "Service Area ($cirCode)"
        val display = curated?.displayName
            ?: traiPrincipal?.let { TraiDirectory.formatEntityName(it) }
            ?: contactName?.takeIf { it.isNotBlank() }
            ?: entityCode
        return DltInfo(
            rawAddress = rawAddress,
            isDltHeader = true,
            operatorCode = opCode,
            operatorName = opName,
            circleCode = cirCode,
            circleName = cirName,
            entityCode = entityCode,
            suffix = suffix,
            knownEntity = entity,
            displayName = display,
            principalEntity = traiPrincipal
        )
    }

    private fun lookupEntity(entityCode: String, allowFuzzy: Boolean = true): KnownEntity? {
        ENTITY_MAP[entityCode]?.let { return it }
        if (!allowFuzzy) return null
        return KNOWN_ENTITIES.firstOrNull { known ->
            entityCode.startsWith(known.code) || (known.code.length >= 5 && entityCode.length >= 5 && known.code.startsWith(entityCode))
        }
    }

    private fun inferKnownEntityFromPrincipal(
        code: String,
        principalName: String,
        suffix: DltSuffix
    ): KnownEntity {
        val upper = principalName.uppercase(Locale.ROOT)
        val cleanName = TraiDirectory.formatEntityName(principalName)
        val (icon, category, color) = when {
            listOf("MINISTRY", "GOVERNMENT", "NATIONAL INFORMATICS", "MUNICIPAL", "DIRECTORATE", "COMMISSION", "POLICE", "TAX").any { upper.contains(it) } ->
                Triple(BrandIconType.GOVT, SmsCategory.GOVT, 0xFF004C69L)
            listOf("RAILWAY", "AIRLINE", "AIRWAYS", "INTERGLOBE", "TRAVEL", "TOURISM", "IRCTC", "LOGISTIC", "TRANSPORT", "CAB", "BUS").any { upper.contains(it) } ->
                Triple(BrandIconType.TRAVEL, SmsCategory.FINANCE, 0xFF0B4F8AL)
            listOf("EXPRESS", "COURIER", "DELHIVERY", "BLUE DART", "SHIP", "PARCEL", "POST", "E-COMMERCE", "TECHNOLOGIES PRIVATE").any { upper.contains(it) } &&
                listOf("EXPRESS", "COURIER", "DELHIVERY", "BLUE DART", "SHIP", "PARCEL", "POST").any { upper.contains(it) } ->
                Triple(BrandIconType.DELIVERY, SmsCategory.FINANCE, 0xFF1D4ED8L)
            listOf("ELECTRICITY", "POWER", "ENERGY", "GAS", "WATER", "DISCOM", "UTILITY").any { upper.contains(it) } ->
                Triple(BrandIconType.UTILITY, SmsCategory.FINANCE, 0xFF653E00L)
            listOf("TELECOM", "AIRTEL", "JIO", "VODAFONE", "BSNL", "MTNL", "BROADBAND", "COMMUNICATIONS").any { upper.contains(it) } ->
                Triple(BrandIconType.TELECOM, SmsCategory.FINANCE, 0xFF0A2885L)
            listOf("HOSPITAL", "HEALTH", "PHARMA", "MEDICAL", "CLINIC", "DIAGNOSTIC", "LABS").any { upper.contains(it) } ->
                Triple(BrandIconType.HEALTH, SmsCategory.FINANCE, 0xFF007C91L)
            listOf("PAYMENTS", "PHONEPE", "PAYTM", "RAZORPAY", "FINTECH", "UPI", "WALLET", "BROKING", "SECURITIES", "MUTUAL FUND", "CAPITAL").any { upper.contains(it) } ->
                Triple(BrandIconType.UPI, SmsCategory.FINANCE, 0xFF0F766EL)
            listOf("BANK", "FINANCE", "FINANCIAL", "FINSERV", "CREDIT", "CARD", "INSURANCE", "LOAN", "MICROFINANCE").any { upper.contains(it) } ->
                Triple(BrandIconType.BANK, SmsCategory.FINANCE, 0xFF004C8FL)
            listOf("RETAIL", "DESIGNS", "FASHION", "SHOP", "STORE", "FLIPKART", "COMMERCE", "MARKETING").any { upper.contains(it) } ->
                Triple(BrandIconType.ECOMMERCE, if (suffix == DltSuffix.P) SmsCategory.PROMO else SmsCategory.FINANCE, 0xFF2874F0L)
            else -> Triple(BrandIconType.BANK, if (suffix == DltSuffix.P) SmsCategory.PROMO else SmsCategory.FINANCE, 0xFF334155L)
        }
        val effectiveSuffix = if (suffix != DltSuffix.NONE) suffix else when (category) {
            SmsCategory.GOVT -> DltSuffix.G
            SmsCategory.PROMO -> DltSuffix.P
            else -> DltSuffix.S
        }
        val shortBadge = code.filter { it.isLetterOrDigit() }.take(2).ifEmpty { "TR" }
        return KnownEntity(
            code = code,
            displayName = cleanName,
            shortBadge = shortBadge,
            category = category,
            defaultSuffix = effectiveSuffix,
            iconType = icon,
            brandColorHex = color,
            verified = true,
            note = "TRAI TCCCPR 2018 Registered"
        )
    }

    fun formatIndianPhone(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        val ten = if (digits.length >= 10) digits.takeLast(10) else return raw
        return "+91 ${ten.substring(0, 5)} ${ten.substring(5)}"
    }

    fun searchEntities(query: String): List<KnownEntity> {
        val q = query.trim().uppercase(Locale.ROOT)
        if (q.isEmpty()) return KNOWN_ENTITIES
        val curatedMatches = KNOWN_ENTITIES.filter {
            it.code.contains(q) || it.displayName.uppercase(Locale.ROOT).contains(q)
        }
        val seenCodes = curatedMatches.map { it.code }.toHashSet()
        val traiMatches = TraiDirectory.search(q, limit = 25)
            .filterNot { (code, _) -> code in seenCodes }
            .map { (code, principal) -> inferKnownEntityFromPrincipal(code, principal, DltSuffix.NONE) }
        return curatedMatches + traiMatches
    }
}
