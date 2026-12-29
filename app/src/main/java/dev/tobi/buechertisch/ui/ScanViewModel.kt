package dev.tobi.buechertisch.ui

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.tobi.buechertisch.App
import dev.tobi.buechertisch.data.BookInfo
import dev.tobi.buechertisch.data.Isbn
import dev.tobi.buechertisch.data.Item
import dev.tobi.buechertisch.data.LookupResult
import dev.tobi.buechertisch.data.ScanGate
import dev.tobi.buechertisch.data.StockItem
import dev.tobi.buechertisch.data.folded
import dev.tobi.buechertisch.data.withInfo
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface ScanResult {
    data object None : ScanResult
    data object NotABook : ScanResult
    data class Known(val itemId: Long) : ScanResult
    data class New(
        val isbn: String,
        val loading: Boolean = true,
        val info: BookInfo? = null,
        val offline: Boolean = false,
        /** Same title already in the list under another ISBN, e.g. a different edition. */
        val similar: StockItem? = null,
    ) : ScanResult
}

data class Booking(val movementId: Long, val itemId: Long, val createdItem: Boolean)

data class ScanState(
    /** true: every scan books one copy in; false: only look up */
    val series: Boolean = false,
    val result: ScanResult = ScanResult.None,
    val booked: List<Booking> = emptyList(),
)

class ScanViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as App).repository
    val state = MutableStateFlow(ScanState())

    private val gate = ScanGate()
    private var job: Job? = null

    fun setSeries(on: Boolean) {
        state.update { it.copy(series = on, result = ScanResult.None, booked = emptyList()) }
        // Whatever is still in front of the camera must not be booked by the switch itself
        gate.hold(SystemClock.elapsedRealtime())
    }

    fun onCameraBack() = gate.resume(SystemClock.elapsedRealtime())

    /**
     * Called for every camera frame showing a code. Returns true if it counts as a new scan:
     * the same code has to be out of view for a moment before it is accepted again.
     */
    fun onCode(raw: String): Boolean {
        if (!gate.accept(raw, SystemClock.elapsedRealtime())) return false
        return submit(raw)
    }

    /** Handles a code that was scanned or typed in. */
    fun submit(raw: String): Boolean {
        val isbn = Isbn.normalize(raw)
        if (isbn == null) {
            // The small extra codes and shop labels must not replace a good result
            if (state.value.result !is ScanResult.None) return false
            state.update { it.copy(result = ScanResult.NotABook) }
            return false
        }
        if (state.value.series) bookIn(isbn) else show(isbn)
        return true
    }

    private fun bookIn(isbn: String) = viewModelScope.launch {
        val existed = repo.byIsbn(isbn) != null
        val itemId = repo.findOrCreate(isbn)
        val movement = repo.purchase(itemId)
        state.update { it.copy(result = ScanResult.Known(itemId), booked = it.booked + Booking(movement, itemId, !existed)) }
        if (!existed) repo.completePending()
    }

    fun show(isbn: String) {
        job?.cancel()
        job = viewModelScope.launch {
            repo.byIsbn(isbn)?.let { known ->
                state.update { it.copy(result = ScanResult.Known(known.item.id)) }
                return@launch
            }
            state.update { it.copy(result = ScanResult.New(isbn)) }
            val r = repo.lookup(isbn)
            val info = (r as? LookupResult.Found)?.info
            val similar = info?.let { i -> repo.stock.first().firstOrNull { it.item.title.folded() == i.title.folded() && sameAuthor(it.item, i) } }
            state.update {
                it.copy(result = ScanResult.New(isbn, loading = false, info = info, offline = r is LookupResult.Unavailable, similar = similar))
            }
        }
    }

    private fun sameAuthor(item: Item, info: BookInfo) =
        item.authors.isBlank() || info.authors.isBlank() || item.authors.folded() == info.authors.folded()

    /** Adds the new book shown in the panel with one copy. */
    fun addNew(new: ScanResult.New) {
        job?.cancel()
        // Taken off the panel first, so a double tap can't add it twice
        state.update { it.copy(result = ScanResult.None) }
        viewModelScope.launch {
            val existed = repo.byIsbn(new.isbn) != null
            val base = Item(isbn = new.isbn, lookupPending = new.info == null && (new.loading || new.offline))
            val id = if (existed) repo.findOrCreate(new.isbn) else repo.save(new.info?.let(base::withInfo) ?: base, 0)
            val movement = repo.purchase(id)
            state.update { it.copy(result = ScanResult.Known(id), booked = it.booked + Booking(movement, id, !existed)) }
            if (base.lookupPending) repo.completePending()
        }
    }

    fun undoLast() {
        val last = state.value.booked.lastOrNull() ?: return
        state.update { it.copy(booked = it.booked.dropLast(1), result = ScanResult.None) }
        viewModelScope.launch {
            // A book that only exists because of this scan must not stay behind as "sold out"
            repo.undo(last.movementId)
            if (last.createdItem) repo.deleteIfUnused(last.itemId)
        }
    }
}
