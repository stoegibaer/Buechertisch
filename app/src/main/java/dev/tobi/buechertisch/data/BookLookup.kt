package dev.tobi.buechertisch.data

import java.io.ByteArrayInputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.text.Normalizer
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.w3c.dom.Element

data class BookInfo(
    val title: String,
    val subtitle: String = "",
    val authors: String = "",
    val publisher: String = "",
    val year: String = "",
    val listPriceCents: Long? = null,
    val coverUrl: String? = null,
)

sealed interface LookupResult {
    data class Found(val info: BookInfo) : LookupResult
    data object NotFound : LookupResult
    /** No connection or service down: worth trying again later. */
    data object Unavailable : LookupResult
}

/** Book details by ISBN: German National Library first, Open Library as fallback. */
class BookLookup {
    suspend fun find(isbn: String): LookupResult = withContext(Dispatchers.IO) {
        var failed = false
        val sources = listOf<(String) -> BookInfo?>(::fromDnb, ::fromOpenLibrary)
        for (source in sources) {
            try {
                source(isbn)?.let { return@withContext LookupResult.Found(it) }
            } catch (_: Exception) {
                failed = true
            }
        }
        if (failed) LookupResult.Unavailable else LookupResult.NotFound
    }

    private fun fromDnb(isbn: String): BookInfo? = Marc.parse(
        get("https://services.dnb.de/sru/dnb?version=1.1&operation=searchRetrieve&query=isbn%3D$isbn&recordSchema=MARC21-xml&maximumRecords=5"),
        isbn,
        Locale.getDefault().country,
    )?.copy(coverUrl = "https://portal.dnb.de/opac/mvb/cover?isbn=$isbn")

    private fun fromOpenLibrary(isbn: String): BookInfo? = parseOpenLibrary(
        get("https://openlibrary.org/api/books?bibkeys=ISBN:$isbn&format=json&jscmd=data").decodeToString(),
        isbn,
    )

    private fun get(url: String): ByteArray {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 8_000
        c.readTimeout = 10_000
        c.setRequestProperty("User-Agent", "Buechertisch-App")
        try {
            if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
            return c.inputStream.use { it.readBytes() }
        } finally {
            c.disconnect()
        }
    }
}

fun parseOpenLibrary(json: String, isbn: String): BookInfo? {
    val o = JSONObject(json).optJSONObject("ISBN:$isbn") ?: return null
    fun names(key: String) = o.optJSONArray(key)?.let { a ->
        (0 until a.length()).joinToString(", ") { a.getJSONObject(it).optString("name") }
    }.orEmpty()
    return BookInfo(
        title = o.optString("title").ifBlank { return null },
        subtitle = o.optString("subtitle"),
        authors = names("authors"),
        publisher = names("publishers"),
        year = Regex("\\d{4}").find(o.optString("publish_date"))?.value.orEmpty(),
        coverUrl = o.optJSONObject("cover")?.optString("medium")?.ifBlank { null },
    )
}

/** Reads the library exchange format MARC21-XML. */
object Marc {
    fun parse(xml: ByteArray, isbn: String, country: String): BookInfo? {
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val doc = factory.newDocumentBuilder().parse(ByteArrayInputStream(xml))
        val records = doc.getElementsByTagNameNS("*", "record").elements()
            .filter { it.getAttribute("type") == "Bibliographic" }
        // Entries can list several editions, prefer one that names exactly this ISBN
        val record = records.firstOrNull { r -> r.fields("020").any { it.sub("a") == isbn } }
            ?: records.firstOrNull() ?: return null

        val titleField = record.fields("245").firstOrNull() ?: return null
        val part = listOfNotNull(titleField.sub("n"), titleField.sub("p")).joinToString(": ")
        val title = listOfNotNull(titleField.sub("a"), part.ifBlank { null }).joinToString(" – ")
        if (title.isBlank()) return null

        val published = (record.fields("264") + record.fields("260")).firstOrNull()
        val authors = (record.fields("100") + record.fields("700").filter { "aut" in it.subs("4") })
            .mapNotNull { it.sub("a") }.map(::firstNameFirst).distinct()
        val price = record.fields("020").filter { it.sub("a") == isbn }
            .firstNotNullOfOrNull { f -> f.sub("c")?.let { euroPrice(it, country) } }

        return BookInfo(
            title = title,
            subtitle = titleField.sub("b").orEmpty(),
            authors = authors.take(3).joinToString(", "),
            publisher = published?.sub("b").orEmpty(),
            year = published?.sub("c")?.let { Regex("\\d{4}").find(it)?.value }.orEmpty(),
            listPriceCents = price,
        )
    }

    /** "kart. : EUR 14.95 (DE), EUR 15.40 (AT)" -> price for the given country, else the first one. */
    fun euroPrice(text: String, country: String): Long? {
        val prices = Regex("EUR (\\d+\\.\\d{2})(?: \\((\\w+)\\))?").findAll(text).toList()
        val match = prices.firstOrNull { it.groupValues[2] == country } ?: prices.firstOrNull()
        return match?.let { parseCents(it.groupValues[1]) }
    }

    private fun firstNameFirst(name: String) =
        name.split(", ", limit = 2).let { if (it.size == 2) "${it[1]} ${it[0]}" else name }

    private fun Element.fields(tag: String) =
        getElementsByTagNameNS("*", "datafield").elements().filter { it.getAttribute("tag") == tag }

    private fun Element.subs(code: String) =
        getElementsByTagNameNS("*", "subfield").elements().filter { it.getAttribute("code") == code }.map { clean(it.textContent) }

    private fun Element.sub(code: String) = subs(code).firstOrNull()?.ifBlank { null }

    /** Drops the "non-sorting" control characters and joins separated umlauts. */
    private fun clean(s: String) = Normalizer.normalize(s, Normalizer.Form.NFC)
        .replace(Regex("[\\u0080-\\u009F]"), "").replace(Regex("\\s+"), " ").trim()

    private fun org.w3c.dom.NodeList.elements() = (0 until length).map { item(it) as Element }
}
