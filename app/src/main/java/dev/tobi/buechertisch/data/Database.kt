package dev.tobi.buechertisch.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** Only books for now; the type leaves room for CDs, cards etc. */
const val TYPE_BOOK = "BOOK"

@Entity(tableName = "items", indices = [Index("isbn", unique = true)])
data class Item(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String = TYPE_BOOK,
    val isbn: String? = null,
    val title: String = "",
    val subtitle: String = "",
    val authors: String = "",
    val publisher: String = "",
    val year: String = "",
    val category: String = "",
    val note: String = "",
    val priceCents: Long? = null,
    /** Price from the library catalogue, only ever offered as a suggestion. */
    val listPriceCents: Long? = null,
    /** Web address, or "covers/….jpg" for the user's own picture, see [CoverStore]. */
    val coverUrl: String? = null,
    /** Scanned without internet: details still have to be fetched. */
    val lookupPending: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

object MovementKind {
    const val PURCHASE = "PURCHASE"
    const val SALE = "SALE"
    const val CORRECTION = "CORRECTION"
}

/** Every change of stock. The quantity of an item is always the sum of its movements. */
@Entity(
    tableName = "movements",
    foreignKeys = [ForeignKey(Item::class, ["id"], ["itemId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("itemId")],
)
data class Movement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemId: Long,
    val kind: String,
    val delta: Int,
    val at: Long = System.currentTimeMillis(),
    /** Sales only: price at the time of the sale. */
    val priceCents: Long? = null,
    /** Sales only: false while the money is still outstanding. */
    val paid: Boolean = true,
    val buyer: String = "",
)

data class StockItem(@Embedded val item: Item, val quantity: Int) {
    val displayTitle get() = item.title.ifBlank { "Titel fehlt" }
}

data class Sale(@Embedded val movement: Movement, val title: String, val isbn: String?) {
    val displayTitle get() = title.ifBlank { isbn?.let { "ISBN $it" } ?: "Titel fehlt" }
}

private const val STOCK =
    "SELECT items.*, (SELECT COALESCE(SUM(delta), 0) FROM movements WHERE itemId = items.id) AS quantity FROM items"

@Dao
interface StockDao {
    @Query(STOCK)
    fun stock(): Flow<List<StockItem>>

    @Query("$STOCK WHERE id = :id")
    fun observe(id: Long): Flow<StockItem?>

    @Query("$STOCK WHERE id = :id")
    suspend fun get(id: Long): StockItem?

    @Query("$STOCK WHERE isbn = :isbn")
    suspend fun byIsbn(isbn: String): StockItem?

    @Query("SELECT * FROM items WHERE lookupPending = 1")
    suspend fun pendingLookups(): List<Item>

    @Query("SELECT * FROM movements WHERE itemId = :itemId ORDER BY at DESC, id DESC")
    fun movements(itemId: Long): Flow<List<Movement>>

    @Query("SELECT movements.*, items.title, items.isbn FROM movements JOIN items ON items.id = itemId WHERE kind = 'SALE' ORDER BY at DESC, movements.id DESC")
    fun sales(): Flow<List<Sale>>

    @Query("SELECT * FROM items")
    suspend fun allItems(): List<Item>

    @Query("SELECT * FROM movements")
    suspend fun allMovements(): List<Movement>

    @Insert suspend fun insert(item: Item): Long
    @Insert suspend fun insert(movement: Movement): Long
    @Insert suspend fun insertItems(items: List<Item>)
    @Insert suspend fun insertMovements(movements: List<Movement>)
    @Update suspend fun update(item: Item)

    @Query("UPDATE items SET coverUrl = :cover WHERE id = :id")
    suspend fun setCover(id: Long, cover: String)

    @Query("UPDATE movements SET paid = :paid WHERE id = :id")
    suspend fun setPaid(id: Long, paid: Boolean)

    @Query("DELETE FROM movements WHERE id = :id")
    suspend fun deleteMovement(id: Long)

    @Query("DELETE FROM items WHERE id = :id")
    suspend fun deleteItem(id: Long)

    @Query("DELETE FROM items WHERE id = :id AND NOT EXISTS (SELECT 1 FROM movements WHERE itemId = :id)")
    suspend fun deleteIfUnused(id: Long)

    @Query("DELETE FROM items")
    suspend fun deleteAll()
}

@Database(entities = [Item::class, Movement::class], version = 1)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): StockDao
}
