package dev.tobi.buechertisch.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tobi.buechertisch.data.Isbn
import dev.tobi.buechertisch.data.Item
import dev.tobi.buechertisch.data.formatCents
import dev.tobi.buechertisch.data.parseCents

private fun priceText(cents: Long?) = cents?.let { formatCents(it).removeSuffix(" €").replace(".", "") }.orEmpty()

/** Edits an item, or creates a new one for id 0; only then [photo] is the cover chosen so far. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditScreen(vm: AppViewModel, id: Long, photo: String?, onTakePhoto: () -> Unit, onPhoto: (String) -> Unit, onBack: () -> Unit) {
    var base by remember { mutableStateOf(if (id == 0L) Item() else null) }
    var loaded by rememberSaveable { mutableStateOf(id == 0L) }
    var title by rememberSaveable { mutableStateOf("") }
    var subtitle by rememberSaveable { mutableStateOf("") }
    var authors by rememberSaveable { mutableStateOf("") }
    var publisher by rememberSaveable { mutableStateOf("") }
    var year by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("") }
    var price by rememberSaveable { mutableStateOf("") }
    var isbn by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var quantity by rememberSaveable { mutableIntStateOf(1) }

    LaunchedEffect(id) {
        if (id == 0L) return@LaunchedEffect
        val i = vm.repo.get(id)?.item ?: return@LaunchedEffect onBack()
        base = i
        if (!loaded) {
            title = i.title; subtitle = i.subtitle; authors = i.authors; publisher = i.publisher; year = i.year
            category = i.category; price = priceText(i.priceCents); isbn = i.isbn.orEmpty(); note = i.note
            loaded = true
        }
    }

    val stock by vm.stock.collectAsStateWithLifecycle()
    val categories = remember(stock) { stock.orEmpty().map { it.item.category }.filter { it.isNotBlank() }.distinct().sorted() }
    val priceBad = price.isNotBlank() && parseCents(price) == null
    val isbnBad = isbn.isNotBlank() && Isbn.normalize(isbn) == null
    val item = base

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (id == 0L) "Buch eintragen" else "Buch bearbeiten") },
                navigationIcon = { IconButton(onBack) { Icon(Icons.Default.Close, "Abbrechen") } },
                actions = {
                    TextButton(
                        enabled = item != null && title.isNotBlank() && !priceBad && !isbnBad,
                        onClick = {
                            vm.save(
                                item!!.copy(
                                    title = title.trim(), subtitle = subtitle.trim(), authors = authors.trim(),
                                    publisher = publisher.trim(), year = year.trim(), category = category.trim(),
                                    priceCents = parseCents(price), isbn = Isbn.normalize(isbn), note = note.trim(),
                                    coverUrl = photo ?: item.coverUrl, lookupPending = false,
                                ),
                                quantity,
                            ) { onBack() }
                        },
                    ) { Text("Speichern") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Field("Titel", title) { title = it }
            Field("Autor", authors, KeyboardCapitalization.Words) { authors = it }
            Field("Kategorie, z. B. Andacht oder Kinder", category) { category = it }
            val suggestions = categories.filter { it != category && it.startsWith(category, ignoreCase = true) }
            if (suggestions.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                suggestions.forEach { SuggestionChip({ category = it }, { Text(it) }) }
            }
            OutlinedTextField(
                price, { price = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Preis in € (freiwillig)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), isError = priceBad,
            )
            item?.listPriceCents?.takeIf { price.isBlank() }?.let { p ->
                SuggestionChip({ price = priceText(p) }, { Text("Neupreis war ${formatCents(p)}, übernehmen") })
            }
            if (id == 0L) {
                Text("Wie viele Stück hast du davon?", style = MaterialTheme.typography.titleMedium)
                Stepper(quantity, 1) { quantity = it }
                if (photo == null) AddCover(vm, onTakePhoto, onPhoto)
                else Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                    Cover(photo, 64.dp)
                    OutlinedButton(onTakePhoto) { Text("Neues Foto machen") }
                }
            }
            Field("Notiz", note, singleLine = false) { note = it }
            Field("Untertitel", subtitle) { subtitle = it }
            Field("Verlag", publisher) { publisher = it }
            Field("Jahr", year, keyboard = KeyboardType.Number) { year = it }
            OutlinedTextField(
                isbn, { isbn = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("ISBN, die Nummer beim Strichcode") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii), isError = isbnBad,
                supportingText = if (isbnBad) { { Text("Diese Nummer stimmt nicht ganz, bitte prüfen") } } else null,
            )
        }
    }
}

@Composable
private fun Field(
    label: String, value: String, capitalization: KeyboardCapitalization = KeyboardCapitalization.Sentences,
    keyboard: KeyboardType = KeyboardType.Text, singleLine: Boolean = true, onChange: (String) -> Unit,
) = OutlinedTextField(
    value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = singleLine,
    keyboardOptions = KeyboardOptions(capitalization = capitalization, keyboardType = keyboard),
)
