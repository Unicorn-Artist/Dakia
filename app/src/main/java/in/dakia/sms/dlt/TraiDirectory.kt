package `in`.dakia.sms.dlt

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.util.Arrays
import java.util.Locale

/**
 * Memory-efficient offline loader for the official TRAI TCCCPR 2018 Principal Entity directory
 * (23,190 registered alphanumeric & numeric headers from TRAI's List_SMS_Headers PDF).
 *
 * Stored as plain UTF-8 TSV inside APK assets (compressed to ~221 KB by the APK zip itself so
 * AAPT2 never double-decompresses or breaks .gz lookup), and indexed as sorted parallel String
 * arrays (~1.2 MB lower heap than HashMap<String, String>) with O(log n) binary search (~15 ops).
 */
object TraiDirectory {
    private const val ASSET_FILE = "trai_headers.tsv"

    @Volatile
    private var headers: Array<String> = emptyArray()

    @Volatile
    private var entities: Array<String> = emptyArray()

    @Volatile
    private var initialized: Boolean = false

    private val _loadedVersion = MutableStateFlow(0)
    val loadedVersion: StateFlow<Int> = _loadedVersion.asStateFlow()

    val size: Int get() = headers.size
    val isLoaded: Boolean get() = initialized && headers.isNotEmpty()

    /** Safe to call from any thread; idempotent once loaded successfully. */
    fun init(context: Context) {
        if (isLoaded) return
        synchronized(this) {
            if (isLoaded) return
            val ok = runCatching {
                context.assets.open(ASSET_FILE).use { stream ->
                    loadFromStream(stream)
                }
            }.isSuccess
            initialized = ok
        }
    }

    /** Loads sorted TSV stream (also used directly by JVM unit tests). */
    fun loadFromStream(inputStream: InputStream) {
        val keys = ArrayList<String>(23500)
        val vals = ArrayList<String>(23500)
        var sorted = true
        var prevKey: String? = null

        BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8), 32 * 1024).useLines { seq ->
            seq.forEach { line ->
                val tab = line.indexOf('\t')
                if (tab > 0 && tab < line.length - 1) {
                    val header = line.substring(0, tab).trim().uppercase(Locale.ROOT)
                    val entity = line.substring(tab + 1).trim()
                    if (header.isNotEmpty() && entity.isNotEmpty()) {
                        if (prevKey != null && header < prevKey!!) sorted = false
                        prevKey = header
                        keys.add(header)
                        vals.add(entity)
                    }
                }
            }
        }

        val finalKeys: Array<String>
        val finalVals: Array<String>
        if (sorted) {
            finalKeys = keys.toTypedArray()
            finalVals = vals.toTypedArray()
        } else {
            val pairs = keys.indices.map { keys[it] to vals[it] }.sortedBy { it.first }
            finalKeys = Array(pairs.size) { pairs[it].first }
            finalVals = Array(pairs.size) { pairs[it].second }
        }

        headers = finalKeys
        entities = finalVals
        initialized = finalKeys.isNotEmpty()
        _loadedVersion.value = finalKeys.size
    }

    fun lookup(entityCode: String): String? {
        if (entityCode.isBlank()) return null
        val h = headers
        if (h.isEmpty()) return null
        val key = entityCode.trim().uppercase(Locale.ROOT)
        val idx = Arrays.binarySearch(h, key)
        return if (idx >= 0) entities[idx] else null
    }

    /**
     * Searches both header codes (exact & prefix) and Principal Entity names (substring).
     * Returns up to [limit] `(headerCode, principalEntityName)` pairs.
     */
    fun search(query: String, limit: Int = 25): List<Pair<String, String>> {
        val h = headers
        val e = entities
        val q = query.trim().uppercase(Locale.ROOT)
        if (q.isEmpty() || h.isEmpty()) return emptyList()

        val exact = mutableListOf<Pair<String, String>>()
        val headerPrefix = mutableListOf<Pair<String, String>>()
        val entityContains = mutableListOf<Pair<String, String>>()

        val exactIdx = Arrays.binarySearch(h, q)
        if (exactIdx >= 0) exact.add(h[exactIdx] to e[exactIdx])

        // Fast binary-search jump to prefix range
        var startIdx = if (exactIdx >= 0) exactIdx + 1 else -(exactIdx + 1)
        while (startIdx < h.size && headerPrefix.size < limit && h[startIdx].startsWith(q)) {
            headerPrefix.add(h[startIdx] to e[startIdx])
            startIdx++
        }

        if (q.length >= 2 && exact.size + headerPrefix.size < limit) {
            for (i in h.indices) {
                if (i == exactIdx || h[i].startsWith(q)) continue
                if (e[i].uppercase(Locale.ROOT).contains(q)) {
                    entityContains.add(h[i] to e[i])
                    if (exact.size + headerPrefix.size + entityContains.size >= limit) break
                }
            }
        }
        return (exact + headerPrefix + entityContains).take(limit)
    }

    /** Converts ALL-CAPS legal names into cleaner title case while keeping acronyms readable. */
    fun formatEntityName(raw: String): String {
        val trimmed = raw.trim().replace(Regex("\\s+"), " ")
        if (trimmed.isEmpty()) return raw
        val keepUpper = setOf(
            "HDFC", "SBI", "ICICI", "IDFC", "PNB", "UPI", "UIDAI", "IRCTC", "EPFO", "LIC", "NTPC",
            "BSNL", "MTNL", "NPCI", "GST", "RBI", "NSDL", "CDSL", "SEBI", "TRAI", "NIC", "BESCOM",
            "MSEDCL", "BSES", "NHAI", "IIFL", "RBL", "KVB", "DCB", "CSB", "TJSB", "SVC", "AU", "YES",
            "AXIS", "OK", "TV", "IT", "HR", "AI", "PVT", "LTD", "LLP", "INC", "CO", "SMS", "USA", "UK"
        )
        if (trimmed.any { it.isLowerCase() }) return trimmed
        return trimmed.split(" ").joinToString(" ") { word ->
            val clean = word.trim('.', ',', '(', ')')
            if (clean in keepUpper || clean.length <= 2) {
                word
            } else {
                word.lowercase(Locale.ROOT).replaceFirstChar { it.titlecase(Locale.ROOT) }
            }
        }
    }
}
