package dev.tobi.buechertisch.data

import android.graphics.Bitmap
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class Repository(private val db: AppDatabase, private val lookup: BookLookup, private val covers: CoverStore) {
    private val dao = db.dao()
    private val lookupMutex = Mutex()

    val stock = dao.stock()
    val sales = dao.sales()
    fun observe(id: Long) = dao.observe(id)
    fun movements(id: Long) = dao.movements(id)
    suspend fun byIsbn(isbn: String) = dao.byIsbn(isbn)
    suspend fun get(id: Long) = dao.get(id)
    suspend fun lookup(isbn: String) = lookup.find(isbn)

    /** Books one or more copies in and returns the movement id for undo. */
    suspend fun purchase(itemId: Long, count: Int = 1): Long =
        dao.insert(Movement(itemId = itemId, kind = MovementKind.PURCHASE, delta = count))

    /** Returns null if there is no copy left to sell. */
    suspend fun sell(itemId: Long, paid: Boolean, buyer: String = ""): Long? = db.withTransaction {
        val s = dao.get(itemId)?.takeIf { it.quantity > 0 } ?: return@withTransaction null
        dao.insert(
            Movement(
                itemId = itemId, kind = MovementKind.SALE, delta = -1,
                priceCents = s.item.priceCents, paid = paid, buyer = buyer.trim(),
            )
        )
    }

    suspend fun correct(itemId: Long, newQuantity: Int) = db.withTransaction {
        val delta = newQuantity - (dao.get(itemId)?.quantity ?: return@withTransaction)
        if (delta != 0) dao.insert(Movement(itemId = itemId, kind = MovementKind.CORRECTION, delta = delta))
    }

    /** Stores a picture and returns the value for [Item.coverUrl]. */
    suspend fun savePhoto(bitmap: Bitmap) = withContext(Dispatchers.IO) { covers.save(bitmap) }
    suspend fun setCover(itemId: Long, cover: String) = dao.setCover(itemId, cover)
    suspend fun cleanCovers() = withContext(Dispatchers.IO) { covers.clean(dao.allItems()) }

    suspend fun undo(movementId: Long) = dao.deleteMovement(movementId)
    suspend fun setPaid(movementId: Long, paid: Boolean) = dao.setPaid(movementId, paid)
    /** Deletes an item only if nothing was ever booked on it, so no sales can get lost. */
    suspend fun deleteIfUnused(id: Long) = dao.deleteIfUnused(id)
    suspend fun deleteItem(id: Long) = dao.deleteItem(id)

    /** Saves a new or edited item; quantity is only used for new ones. */
    suspend fun save(item: Item, initialQuantity: Int): Long = db.withTransaction {
        if (item.id != 0L) {
            dao.update(item)
            item.id
        } else {
            val id = dao.insert(item)
            if (initialQuantity > 0) purchase(id, initialQuantity)
            id
        }
    }

    /** Creates the item for a scanned ISBN if needed; details may still have to be loaded. */
    suspend fun findOrCreate(isbn: String): Long = db.withTransaction {
        dao.byIsbn(isbn)?.item?.id ?: dao.insert(Item(isbn = isbn, lookupPending = true))
    }

    /** Loads missing details for books that were scanned without internet. */
    suspend fun completePending() = lookupMutex.withLock {
        for (item in dao.pendingLookups()) {
            when (val r = lookup.find(item.isbn ?: continue)) {
                is LookupResult.Found -> applyLookup(item.id) { it.withInfo(r.info) }
                LookupResult.NotFound -> applyLookup(item.id) { it.copy(lookupPending = false) }
                LookupResult.Unavailable -> return@withLock
            }
        }
    }

    /** Re-reads the item so that edits made during the download are not overwritten. */
    private suspend fun applyLookup(id: Long, change: (Item) -> Item) = db.withTransaction {
        dao.get(id)?.item?.takeIf { it.lookupPending }?.let { dao.update(change(it)) }
    }

    suspend fun exportData(): BackupData {
        val data = db.withTransaction { BackupData(dao.allItems(), dao.allMovements()) }
        return withContext(Dispatchers.IO) { data.copy(photos = covers.export(data.items)) }
    }

    suspend fun restore(data: BackupData) {
        // Pictures first: if that fails, the stock is still untouched
        withContext(Dispatchers.IO) { covers.import(data.photos) }
        db.withTransaction {
            dao.deleteAll()
            dao.insertItems(data.items)
            dao.insertMovements(data.movements)
        }
    }
}

/** Fills in details, keeping everything that was already entered by hand. */
fun Item.withInfo(info: BookInfo) = copy(
    title = title.ifBlank { info.title },
    subtitle = subtitle.ifBlank { info.subtitle },
    authors = authors.ifBlank { info.authors },
    publisher = publisher.ifBlank { info.publisher },
    year = year.ifBlank { info.year },
    listPriceCents = listPriceCents ?: info.listPriceCents,
    coverUrl = coverUrl ?: info.coverUrl,
    lookupPending = false,
)
