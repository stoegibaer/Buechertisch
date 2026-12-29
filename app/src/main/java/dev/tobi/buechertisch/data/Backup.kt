package dev.tobi.buechertisch.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

/** [photos] holds the user's own cover pictures as Base64, keyed by [Item.coverUrl]. */
data class BackupData(val items: List<Item>, val movements: List<Movement>, val photos: Map<String, String> = emptyMap())

object Backup {
    private const val FORMAT = "buechertisch"
    private const val VERSION = 1

    fun toJson(data: BackupData): String = JSONObject()
        .put("format", FORMAT)
        .put("version", VERSION)
        .put("items", JSONArray(data.items.map {
            JSONObject().put("id", it.id).put("type", it.type).put("isbn", it.isbn)
                .put("title", it.title).put("subtitle", it.subtitle).put("authors", it.authors)
                .put("publisher", it.publisher).put("year", it.year).put("category", it.category)
                .put("note", it.note).put("priceCents", it.priceCents).put("listPriceCents", it.listPriceCents)
                .put("coverUrl", it.coverUrl).put("lookupPending", it.lookupPending).put("createdAt", it.createdAt)
        }))
        .put("movements", JSONArray(data.movements.map {
            JSONObject().put("id", it.id).put("itemId", it.itemId).put("kind", it.kind).put("delta", it.delta)
                .put("at", it.at).put("priceCents", it.priceCents).put("paid", it.paid).put("buyer", it.buyer)
        }))
        .put("photos", JSONObject(data.photos))
        .toString(1)

    /** Throws if the file isn't a readable backup, before anything has been changed. */
    fun fromJson(json: String): BackupData {
        val root = JSONObject(json)
        require(root.optString("format") == FORMAT) { "Keine Büchertisch-Sicherung" }
        require(root.getInt("version") <= VERSION) { "Sicherung stammt aus einer neueren App-Version" }
        return BackupData(
            root.getJSONArray("items").objects().map {
                Item(
                    id = it.getLong("id"), type = it.getString("type"), isbn = it.stringOrNull("isbn"),
                    title = it.getString("title"), subtitle = it.getString("subtitle"),
                    authors = it.getString("authors"), publisher = it.getString("publisher"),
                    year = it.getString("year"), category = it.getString("category"), note = it.getString("note"),
                    priceCents = it.longOrNull("priceCents"), listPriceCents = it.longOrNull("listPriceCents"),
                    coverUrl = it.stringOrNull("coverUrl"), lookupPending = it.getBoolean("lookupPending"),
                    createdAt = it.getLong("createdAt"),
                )
            },
            root.getJSONArray("movements").objects().map {
                Movement(
                    id = it.getLong("id"), itemId = it.getLong("itemId"), kind = it.getString("kind"),
                    delta = it.getInt("delta"), at = it.getLong("at"), priceCents = it.longOrNull("priceCents"),
                    paid = it.getBoolean("paid"), buyer = it.getString("buyer"),
                )
            },
            // Missing in backups made before version 0.2
            root.optJSONObject("photos")?.let { p -> p.keys().asSequence().associateWith { p.getString(it) } }.orEmpty(),
        )
    }

    /** Semicolons, decimal commas and a BOM so that a German Excel opens it correctly. */
    fun toCsv(stock: List<StockItem>): String {
        val date = SimpleDateFormat("dd.MM.yyyy", Locale.GERMAN)
        val rows = listOf(listOf("Titel", "Untertitel", "Autor", "Verlag", "Jahr", "Kategorie", "ISBN", "Bestand", "Preis", "Notiz", "Erfasst am")) +
            stock.sortedBy { it.item.title.folded() }.map { (i, q) ->
                listOf(
                    i.title, i.subtitle, i.authors, i.publisher, i.year, i.category, i.isbn.orEmpty(), q.toString(),
                    i.priceCents?.let { String.format(Locale.GERMAN, "%.2f", it / 100.0) }.orEmpty(),
                    i.note, date.format(Date(i.createdAt)),
                )
            }
        return "\uFEFF" + rows.joinToString("\r\n") { r -> r.joinToString(";") { "\"" + it.replace("\"", "\"\"") + "\"" } } + "\r\n"
    }

    private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
    private fun JSONObject.stringOrNull(key: String) = if (isNull(key)) null else getString(key)
    private fun JSONObject.longOrNull(key: String) = if (isNull(key)) null else getLong(key)
}
