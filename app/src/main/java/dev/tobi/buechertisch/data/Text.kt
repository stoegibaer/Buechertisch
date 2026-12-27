package dev.tobi.buechertisch.data

import java.text.Normalizer
import java.util.Locale

/** Lower-cased and without accents, so "uberraschung" finds "Überraschung". */
fun String.folded(): String =
    Normalizer.normalize(lowercase(Locale.GERMAN).replace("ß", "ss"), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")

fun formatCents(cents: Long): String = String.format(Locale.GERMAN, "%,.2f €", cents / 100.0)

/** "12", "12,9" and "12.90 €" are valid prices; empty or unreadable text gives null. */
fun parseCents(text: String): Long? {
    val m = Regex("(\\d{1,6})(?:[.,](\\d{1,2}))?").matchEntire(text.replace("€", "").trim()) ?: return null
    return m.groupValues[1].toLong() * 100 + m.groupValues[2].padEnd(2, '0').toLong()
}
