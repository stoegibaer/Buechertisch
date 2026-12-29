package dev.tobi.buechertisch

import dev.tobi.buechertisch.data.*
import org.junit.Assert.*
import org.junit.Test

class DataTest {
    private fun dnb(isbn: String, country: String = "AT") =
        Marc.parse(javaClass.getResourceAsStream("/dnb_$isbn.xml")!!.readBytes(), isbn, country)!!

    @Test fun isbn() {
        assertEquals("9783865910004", Isbn.normalize("978-3-86591-000-4"))
        assertEquals("9783865910004", Isbn.normalize("3-86591-000-9"))
        assertNull(Isbn.normalize("9783865910005"))
        assertNull(Isbn.normalize("4006381333931")) // valid EAN, but not a book
        assertNull(Isbn.normalize(""))
    }

    @Test fun dnbRecord() {
        val b = dnb("9783865910004")
        assertEquals("Kreative Lebensplanung", b.title)
        assertEquals("Paul Ch. Donders", b.authors)
        assertEquals(1540L, b.listPriceCents)
        assertEquals(1495L, dnb("9783865910004", "DE").listPriceCents)
    }

    @Test fun dnbCleansControlCharacters() {
        val b = dnb("9783765541285")
        assertEquals("Dem Stern folgen", b.title)
        assertEquals("2011", b.year)
        assertEquals("Brunnen-Verl.", b.publisher)
        assertNull(dnb("9783417254723").listPriceCents) // only a DM price
    }

    @Test fun prices() {
        assertEquals(1290L, parseCents("12,9"))
        assertEquals(1200L, parseCents(" 12 €"))
        assertEquals(1295L, parseCents("12.95"))
        assertNull(parseCents("abc"))
        assertNull(parseCents(""))
    }

    @Test fun search() = assertEquals("uber grosse", "Über Größe".folded())

    @Test fun backupRoundTrip() {
        val data = BackupData(
            listOf(Item(id = 3, isbn = "9783865910004", title = "A \"B\"; ü", priceCents = 990), Item(id = 4, title = "Ohne ISBN")),
            listOf(Movement(id = 1, itemId = 3, kind = MovementKind.PURCHASE, delta = 2),
                Movement(id = 2, itemId = 3, kind = MovementKind.SALE, delta = -1, priceCents = 990, paid = false, buyer = "X")),
        )
        assertEquals(data, Backup.fromJson(Backup.toJson(data)))
        val withPhoto = data.copy(photos = mapOf("covers/a-1.jpg" to "AAEC/w=="))
        assertEquals(withPhoto, Backup.fromJson(Backup.toJson(withPhoto)))
        // files saved by version 0.1 have no photos at all
        assertEquals(data, Backup.fromJson(org.json.JSONObject(Backup.toJson(data)).apply { remove("photos") }.toString()))
        assertThrows(Exception::class.java) { Backup.fromJson("{}") }
    }

    @Test fun csvQuotes() =
        assertTrue(Backup.toCsv(listOf(StockItem(Item(title = "A \"B\"; C", priceCents = 990), 2))).contains("\"A \"\"B\"\"; C\""))

    @Test fun scanGate() {
        val g = ScanGate(2_000)
        assertTrue(g.accept("A", 0)); assertTrue(g.accept("B", 100))
        // both stay in view for ten seconds
        for (t in 200L..10_000L step 200) { assertFalse(g.accept("A", t)); assertFalse(g.accept("B", t + 100)) }
        assertTrue(g.accept("A", 12_100))
        g.hold(13_000); assertFalse(g.accept("A", 14_900))
        // camera was off for a minute, the same book still lies there
        g.resume(75_000); assertFalse(g.accept("A", 75_100)); assertTrue(g.accept("C", 75_100))
    }

    @Test fun ownCovers() {
        val root = java.nio.file.Files.createTempDirectory("covers").toFile()
        val store = CoverStore(root)
        val a = "covers/a.jpg"; val b = "covers/b.jpg"
        store.import(mapOf(a to "AAEC", b to "AAEC", "covers/../../evil.jpg" to "AAEC", "evil.jpg" to "AAEC"))
        assertEquals(listOf("a.jpg", "b.jpg"), root.walk().filter { it.isFile }.map { it.name }.sorted().toList())
        val items = listOf(Item(coverUrl = a), Item(coverUrl = "https://x/covers/c.jpg"))
        assertEquals(mapOf(a to "AAEC"), store.export(items))
        store.clean(items)
        assertTrue(java.io.File(root, b).exists()) // may belong to a book that is not saved yet
        store.clean(items, System.currentTimeMillis() + 2 * 86_400_000L)
        assertFalse(java.io.File(root, b).exists()); assertTrue(java.io.File(root, a).exists())
        root.deleteRecursively()
    }
}
