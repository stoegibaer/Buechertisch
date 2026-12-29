package dev.tobi.buechertisch.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import dev.tobi.buechertisch.App
import dev.tobi.buechertisch.data.Backup
import dev.tobi.buechertisch.data.BackupData
import dev.tobi.buechertisch.data.Item
import dev.tobi.buechertisch.data.Sale
import dev.tobi.buechertisch.data.StockItem
import dev.tobi.buechertisch.data.folded
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Availability(val label: String) { ALL("Alle"), IN_STOCK("Vorhanden"), SOLD_OUT("Ausverkauft") }

enum class SortBy(val label: String) {
    TITLE("Titel A–Z"), AUTHOR("Autor A–Z"), NEWEST("Neueste zuerst"), MOST("Größte Stückzahl zuerst"), FEWEST("Kleinste Stückzahl zuerst")
}

data class ListOptions(
    val query: String = "",
    val availability: Availability = Availability.ALL,
    val category: String? = null,
    val sort: SortBy = SortBy.TITLE,
) {
    val isFiltered get() = query.isNotBlank() || availability != Availability.ALL || category != null
}

fun List<StockItem>.apply(o: ListOptions): List<StockItem> {
    val words = o.query.folded().split(' ').filter { it.isNotBlank() }
    val title = compareBy<StockItem> { it.item.title.folded() }
    return filter { s ->
        val i = s.item
        val text = listOf(i.title, i.subtitle, i.authors, i.publisher, i.category, i.isbn.orEmpty(), i.note).joinToString(" ").folded()
        words.all { it in text || it.replace("-", "") in i.isbn.orEmpty() && it.any(Char::isDigit) } &&
            (o.category == null || i.category == o.category) &&
            when (o.availability) {
                Availability.ALL -> true
                Availability.IN_STOCK -> s.quantity > 0
                Availability.SOLD_OUT -> s.quantity <= 0
            }
    }.sortedWith(
        when (o.sort) {
            SortBy.TITLE -> title
            // by surname, i.e. the last word of the first author; books without author last
            SortBy.AUTHOR -> compareBy<StockItem> { it.item.authors.isBlank() }
                .thenBy { it.item.authors.substringBefore(',').trim().substringAfterLast(' ').folded() }.then(title)
            SortBy.NEWEST -> compareByDescending<StockItem> { it.item.createdAt }.then(title)
            SortBy.MOST -> compareByDescending<StockItem> { it.quantity }.then(title)
            SortBy.FEWEST -> compareBy<StockItem> { it.quantity }.then(title)
        }
    )
}

class Message(val text: String, val undo: (suspend () -> Unit)? = null)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val repo = (app as App).repository

    /** null until the database has been read once */
    val stock: StateFlow<List<StockItem>?> = repo.stock.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val sales: StateFlow<List<Sale>?> = repo.sales.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val options = MutableStateFlow(ListOptions())

    private val messageChannel = Channel<Message>(Channel.BUFFERED)
    val messages: Flow<Message> = messageChannel.receiveAsFlow()

    init {
        viewModelScope.launch { repo.cleanCovers() }
    }

    fun setOptions(change: (ListOptions) -> ListOptions) = options.update(change)
    fun say(text: String, undo: (suspend () -> Unit)? = null) { messageChannel.trySend(Message(text, undo)) }
    fun undo(message: Message) = viewModelScope.launch { message.undo?.invoke() }

    fun completePending() = viewModelScope.launch { repo.completePending() }

    fun sell(itemId: Long, paid: Boolean = true, buyer: String = "") = viewModelScope.launch {
        val id = repo.sell(itemId, paid, buyer)
        if (id == null) say("Davon ist kein Stück mehr da")
        else say(if (paid) "Als verkauft eingetragen" else "Verkauft, Geld kommt später") { repo.undo(id) }
    }

    fun purchase(itemId: Long) = viewModelScope.launch {
        val id = repo.purchase(itemId)
        say("1 Stück hinzugefügt") { repo.undo(id) }
    }

    fun correct(itemId: Long, quantity: Int) = viewModelScope.launch { repo.correct(itemId, quantity) }

    fun markPaid(movementId: Long) = viewModelScope.launch {
        repo.setPaid(movementId, true)
        say("Als bezahlt eingetragen") { repo.setPaid(movementId, false) }
    }

    fun cancelSale(movementId: Long) = viewModelScope.launch {
        repo.undo(movementId)
        say("Verkauf gelöscht, das Buch zählt wieder zum Bestand")
    }

    fun delete(itemId: Long) = viewModelScope.launch { repo.deleteItem(itemId); say("Buch gelöscht") }

    /** Calls [done] with the id, or shows why it couldn't be saved. */
    fun save(item: Item, quantity: Int, done: (Long) -> Unit) = viewModelScope.launch {
        val other = item.isbn?.let { repo.byIsbn(it) }
        if (other != null && other.item.id != item.id) say("Diese ISBN gehört schon zu „${other.displayTitle}“")
        else done(repo.save(item, quantity))
    }

    fun setCover(itemId: Long, cover: String) = viewModelScope.launch {
        repo.setCover(itemId, cover)
        say("Titelbild gespeichert")
    }

    /** Stores a taken photo. Calls [done] with it, or [failed] after telling the user. */
    fun savePhoto(photo: Bitmap, failed: () -> Unit, done: (String) -> Unit) = viewModelScope.launch {
        try {
            done(repo.savePhoto(photo))
        } catch (_: Exception) {
            say("Das Bild ließ sich nicht speichern")
            failed()
        }
    }

    /** Copies a picture from the phone's gallery, so it stays even if the original is deleted. */
    fun importPhoto(uri: Uri, done: (String) -> Unit) = viewModelScope.launch {
        try {
            val context = getApplication<Application>()
            // Coil also takes care of the photo's rotation
            val request = ImageRequest.Builder(context).data(uri).size(1200).allowHardware(false).build()
            done(repo.savePhoto((context.imageLoader.execute(request) as SuccessResult).image.toBitmap()))
        } catch (_: Exception) {
            say("Dieses Bild lässt sich nicht verwenden")
        }
    }

    fun exportBackup(uri: Uri) = write(uri, "Sicherung gespeichert") { Backup.toJson(repo.exportData()) }
    fun exportCsv(uri: Uri) = write(uri, "Tabelle gespeichert") { Backup.toCsv(repo.stock.first()) }

    private fun write(uri: Uri, success: String, content: suspend () -> String) = viewModelScope.launch {
        try {
            val bytes = content().toByteArray()
            withContext(Dispatchers.IO) {
                (getApplication<Application>().contentResolver.openOutputStream(uri, "wt") ?: throw IOException()).use { it.write(bytes) }
            }
            say(success)
        } catch (_: Exception) {
            say("Speichern hat nicht geklappt")
        }
    }

    fun readBackup(uri: Uri, done: (BackupData) -> Unit) = viewModelScope.launch {
        try {
            done(withContext(Dispatchers.IO) {
                val text = (getApplication<Application>().contentResolver.openInputStream(uri) ?: throw IOException())
                    .use { it.readBytes().decodeToString() }
                Backup.fromJson(text)
            })
        } catch (_: Exception) {
            say("Diese Datei ist keine lesbare Büchertisch-Sicherung")
        }
    }

    fun restore(data: BackupData) = viewModelScope.launch {
        try {
            repo.restore(data)
            say("Sicherung wiederhergestellt")
        } catch (_: Exception) {
            say("Wiederherstellen hat nicht geklappt, es wurde nichts geändert")
        }
    }
}
