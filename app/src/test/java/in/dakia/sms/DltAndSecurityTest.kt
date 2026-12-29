package `in`.dakia.sms

import `in`.dakia.sms.dlt.DltDecoder
import `in`.dakia.sms.dlt.OtpAndScamEngine
import `in`.dakia.sms.dlt.TraiDirectory
import `in`.dakia.sms.model.DltSuffix
import `in`.dakia.sms.model.RiskLevel
import `in`.dakia.sms.model.SmsCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File
import java.io.FileInputStream

class DltAndSecurityTest {

    companion object {
        @BeforeClass
        @JvmStatic
        fun loadTraiAsset() {
            val asset = File("src/main/assets/trai_headers.tsv")
            if (asset.exists()) {
                FileInputStream(asset).use { TraiDirectory.loadFromStream(it) }
            }
        }
    }

    @Test
    fun decodesHdfcTransactionalHeader() {
        val dlt = DltDecoder.decode("JD-HDFCBK-T")
        assertTrue(dlt.isDltHeader)
        assertTrue(dlt.isVerified)
        assertEquals("J", dlt.operatorCode)
        assertTrue(dlt.operatorName.contains("Reliance Jio"))
        assertEquals("D", dlt.circleCode)
        assertEquals("Delhi", dlt.circleName)
        assertEquals("HDFCBK", dlt.entityCode)
        assertEquals(DltSuffix.T, dlt.suffix)
        assertEquals("HDFC Bank Ltd.", dlt.displayName)
        assertEquals(SmsCategory.FINANCE, dlt.effectiveCategory)
    }

    @Test
    fun verifiesOfficialTraiTableAAndTableBCodes() {
        assertEquals(11, DltDecoder.OPERATORS.size)
        assertEquals(22, DltDecoder.CIRCLES.size)

        // AX-ZOMATO-S -> Airtel / Karnataka (X) / Service
        val zomato = DltDecoder.decode("AX-ZOMATO-S")
        assertTrue(zomato.operatorName.contains("Bharti Airtel"))
        assertEquals("Karnataka", zomato.circleName)
        assertEquals(DltSuffix.S, zomato.suffix)

        // BV-BSNLSL-G -> BSNL / West Bengal (V) / Government
        val bsnl = DltDecoder.decode("BV-BSNLSL-G")
        assertTrue(bsnl.operatorName.contains("BSNL"))
        assertEquals("West Bengal", bsnl.circleName)

        // CW-TESTEX-S -> V-CON / UP-West (W)
        val vcon = DltDecoder.decode("CW-TESTEX-S")
        assertTrue(vcon.operatorName.contains("V-CON"))
        assertEquals("UP-West", vcon.circleName)

        // QY-TESTEX-P -> Quadrant / Madhya Pradesh (Y)
        val quad = DltDecoder.decode("QY-TESTEX-P")
        assertTrue(quad.operatorName.contains("Quadrant"))
        assertEquals("Madhya Pradesh", quad.circleName)

        // TZ-TESTEX-T -> Tata Teleservices / Maharashtra (Z)
        val tata = DltDecoder.decode("TZ-TESTEX-T")
        assertTrue(tata.operatorName.contains("Tata Teleservices"))
        assertEquals("Maharashtra", tata.circleName)

        // AS-TESTEX-S -> Assam (S)
        val assam = DltDecoder.decode("AS-TESTEX-S")
        assertEquals("Assam", assam.circleName)
    }

    @Test
    fun resolvesOfficialTraiPdfHeadersIncludingNumeric() {
        assertTrue("Expected >20,000 TRAI headers loaded, got ${TraiDirectory.size}", TraiDirectory.size > 20_000)

        val bajaj = DltDecoder.decode("80008")
        assertTrue(bajaj.isDltHeader)
        assertEquals("BAJAJ FINANCE LIMITED", bajaj.principalEntity)

        val sbiCard = DltDecoder.decode("100001")
        assertEquals("SBI Cards and Payment Services Limited", sbiCard.principalEntity)

        val zomato = DltDecoder.decode("AX-ZOMATO-S")
        assertEquals("Zomato Order", zomato.displayName)
        assertEquals("Parrot Infosoft Pvt Ltd", zomato.principalEntity)

        val swiggy = DltDecoder.decode("JK-SWIGGY-S")
        assertEquals("Bundl Technologies Private Limited", swiggy.principalEntity)

        val searchResults = TraiDirectory.search("ZERODHA")
        assertTrue(searchResults.any { it.first == "ZRODHA" })
    }

    @Test
    fun extractsSmartEntitiesWithoutOtpOrAmountFalsePositives() {
        val sample = "Your order #ORD984512 is out for delivery. Call Rohan on +91 98201 44190 or support 1800-103-3535, email help@shop.in, or pay merchant@okhdfcbank. OTP: 482910. Use code SAVE50."
        val entities = OtpAndScamEngine.extractSmartEntities(sample)

        assertTrue(entities.any { it.type == OtpAndScamEngine.SmartEntityType.PHONE && it.value == "+919820144190" })
        assertTrue(entities.any { it.type == OtpAndScamEngine.SmartEntityType.PHONE && it.value == "18001033535" })
        assertTrue(entities.any { it.type == OtpAndScamEngine.SmartEntityType.EMAIL && it.value == "help@shop.in" })
        assertTrue(entities.any { it.type == OtpAndScamEngine.SmartEntityType.UPI && it.value == "merchant@okhdfcbank" })
        assertTrue(entities.any { it.type == OtpAndScamEngine.SmartEntityType.REFERENCE && it.value == "ORD984512" })
        assertTrue(entities.any { it.type == OtpAndScamEngine.SmartEntityType.COUPON && it.value == "SAVE50" })

        // Verify 10-digit PNR is NOT also misclassified as a phone number!
        val irctc = OtpAndScamEngine.extractSmartEntities("PNR 9876543210 Confirmed. Call 139 for enquiry.")
        assertTrue(irctc.any { it.type == OtpAndScamEngine.SmartEntityType.REFERENCE && it.value == "9876543210" })
        assertFalse(irctc.any { it.type == OtpAndScamEngine.SmartEntityType.PHONE && it.value.contains("9876543210") })
        assertTrue(irctc.any { it.type == OtpAndScamEngine.SmartEntityType.PHONE && it.value == "139" })

        // Verify OTP alone produces no phone number chip
        val otpOnly = OtpAndScamEngine.extractSmartEntities("482910 is your OTP for INR 2,450.00.")
        assertTrue(otpOnly.isEmpty())
    }

    @Test
    fun decodesUidaiGovtHeader() {
        val dlt = DltDecoder.decode("VM-UIDAI-G")
        assertTrue(dlt.isDltHeader)
        assertTrue(dlt.isVerified)
        assertEquals("V", dlt.operatorCode)
        assertEquals("M", dlt.circleCode)
        assertEquals(DltSuffix.G, dlt.suffix)
        assertEquals(SmsCategory.GOVT, dlt.effectiveCategory)
    }

    @Test
    fun decodesServiceAndPromoSuffixes() {
        val zomato = DltDecoder.decode("AX-ZOMATO-S")
        assertEquals(DltSuffix.S, zomato.suffix)
        assertEquals("Zomato Order", zomato.displayName)

        val myntra = DltDecoder.decode("AD-MYNTRA-P")
        assertEquals(DltSuffix.P, myntra.suffix)
        assertEquals(SmsCategory.PROMO, myntra.effectiveCategory)
    }

    @Test
    fun decodesLegacyUnsuffixedHeaderAndShortCode() {
        val legacy = DltDecoder.decode("VM-HDFCBK")
        assertTrue(legacy.isDltHeader)
        assertEquals("HDFC Bank Ltd.", legacy.displayName)
        assertEquals(DltSuffix.T, legacy.suffix)

        val cyber = DltDecoder.decode("1930")
        assertTrue(cyber.isShortCode)
        assertEquals(SmsCategory.GOVT, cyber.effectiveCategory)
    }

    @Test
    fun identifiesPersonalMobileNumber() {
        val mobile = DltDecoder.decode("+919820144190")
        assertTrue(mobile.isPersonalNumber)
        assertFalse(mobile.isDltHeader)
        assertEquals("+91 98201 44190", mobile.displayName)
    }

    @Test
    fun extractsIndianOtpsAndDeliveryPins() {
        assertEquals("482910", OtpAndScamEngine.extractOtp("482910 is your OTP for UPI transaction of ₹2,450.00 at Swiggy.")?.first)
        assertEquals("914205", OtpAndScamEngine.extractOtp("Aadhaar e-KYC OTP: 914205 for DigiLocker verification.")?.first)
        assertEquals("7741", OtpAndScamEngine.extractOtp("Rohan is 4 mins away. Delivery PIN: 7741.")?.first)
        assertNull(OtpAndScamEngine.extractOtp("Your meeting is scheduled for 2026 at 10 AM."))
    }

    @Test
    fun extractsFinancialDetails() {
        val fin = OtpAndScamEngine.extractFinancialDetails(
            "INR 1,299.00 debited from HDFC Bank A/c **4821 on 29-12-26 to ZOMATO. Avl Bal: INR 42,810.50."
        )
        assertNotNull(fin)
        assertEquals("₹1,299.00", fin?.amount)
        assertEquals("A/c **4821", fin?.accountHint)
        assertEquals("₹42,810.50", fin?.balance)
    }

    @Test
    fun flagsKycApkImpersonationScamAsHighRisk() {
        val dlt = DltDecoder.decode("+919112233445")
        val assessment = OtpAndScamEngine.assessScamRisk(
            "URGENT: Your HDFC Bank KYC expired today. Update KYC now: http://hdfc-kyc-verify.xyz/update.apk",
            dlt
        )
        assertTrue(assessment.isFlagged)
        assertEquals(RiskLevel.HIGH, assessment.riskLevel)
        assertTrue(assessment.suspiciousLinks.isNotEmpty())
    }

    @Test
    fun marksLegitimateBankOtpSafe() {
        val dlt = DltDecoder.decode("JD-HDFCBK-T")
        val assessment = OtpAndScamEngine.assessScamRisk(
            "482910 is your OTP for UPI transaction of ₹2,450.00 at Swiggy. Valid for 5 mins. Do not share OTP with anyone.",
            dlt
        )
        assertFalse(assessment.isFlagged)
        assertEquals(RiskLevel.NONE, assessment.riskLevel)
    }

    @Test
    fun flagsDirectRequestToShareOtp() {
        val dlt = DltDecoder.decode("+919876543210")
        val assessment = OtpAndScamEngine.assessScamRisk(
            "Sir please send your OTP to verify your SBI account right now.",
            dlt
        )
        assertTrue(assessment.isFlagged)
    }

    @Test
    fun blocksDangerousUrlSchemesAndSpoofedAuthority() {
        assertNull(OtpAndScamEngine.toSafeWebUrl("javascript:alert(1)"))
        assertNull(OtpAndScamEngine.toSafeWebUrl("file:///etc/passwd"))
        assertNull(OtpAndScamEngine.toSafeWebUrl("intent://scan/#Intent;scheme=zxing;end"))
        assertNull(OtpAndScamEngine.toSafeWebUrl("content://sms/inbox"))
        assertEquals("https://hdfcbank.com/login", OtpAndScamEngine.toSafeWebUrl("https://hdfcbank.com/login"))

        val spoofReasons = OtpAndScamEngine.analyzeUrl("https://hdfcbank.com@evil.xyz/login")
        assertTrue(spoofReasons.any { it.contains("@") })
    }

    @Test
    fun sanitizesSenderAddressAgainstControlChars() {
        val clean = OtpAndScamEngine.sanitizeAddress("  JD-HDFCBK-T\r\nFAKE  ")
        assertEquals("JD-HDFCBK-TFAKE", clean)
        assertTrue(OtpAndScamEngine.sanitizeAddress("A".repeat(100)).length == 32)
    }

    @Test
    fun calculatesGsm7AndUnicodeIndianScriptSegments() {
        val gsmSingle = OtpAndScamEngine.calculateSmsSegments("Hello India")
        assertFalse(gsmSingle.isUnicode)
        assertEquals(1, gsmSingle.segments)
        assertEquals(149, gsmSingle.remaining)

        val gsmMulti = OtpAndScamEngine.calculateSmsSegments("A".repeat(161))
        assertEquals(2, gsmMulti.segments)

        val hindi = OtpAndScamEngine.calculateSmsSegments("नमस्ते भारत")
        assertTrue(hindi.isUnicode)
        assertEquals(1, hindi.segments)

        val hindiMulti = OtpAndScamEngine.calculateSmsSegments("अ".repeat(71))
        assertTrue(hindiMulti.isUnicode)
        assertEquals(2, hindiMulti.segments)
    }

    @Test
    fun stripsLatinAccentsWithoutBreakingIndicScripts() {
        assertEquals("cafe resume naive", OtpAndScamEngine.stripLatinAccents("café résumé naïve"))
        assertEquals("नमस्ते भारत", OtpAndScamEngine.stripLatinAccents("नमस्ते भारत"))
        val saved = OtpAndScamEngine.stripLatinAccents("Meet at café")
        assertFalse(OtpAndScamEngine.calculateSmsSegments(saved).isUnicode)
    }
}
