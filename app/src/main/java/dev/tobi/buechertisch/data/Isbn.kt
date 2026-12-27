package dev.tobi.buechertisch.data

object Isbn {
    /** Returns the ISBN-13 for a scanned or typed ISBN-10/13, or null if it isn't a valid ISBN. */
    fun normalize(raw: String): String? {
        val s = raw.uppercase().filter { it.isDigit() || it == 'X' }
        return when (s.length) {
            13 -> s.takeIf { (it.startsWith("978") || it.startsWith("979")) && 'X' !in it && check13(it.take(12)) == it[12] }
            10 -> {
                if ('X' in s.take(9)) return null
                val sum = s.mapIndexed { i, c -> (10 - i) * if (c == 'X') 10 else c.digitToInt() }.sum()
                if (sum % 11 != 0) null else "978${s.take(9)}".let { it + check13(it) }
            }
            else -> null
        }
    }

    private fun check13(first12: String): Char {
        val sum = first12.mapIndexed { i, c -> c.digitToInt() * if (i % 2 == 0) 1 else 3 }.sum()
        return '0' + (10 - sum % 10) % 10
    }
}
