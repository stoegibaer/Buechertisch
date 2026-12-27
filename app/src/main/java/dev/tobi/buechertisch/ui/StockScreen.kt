package dev.tobi.buechertisch.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tobi.buechertisch.data.StockItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockScreen(vm: AppViewModel, onOpen: (Long) -> Unit, onScan: () -> Unit, onAdd: () -> Unit) {
    val stock by vm.stock.collectAsStateWithLifecycle()
    val options by vm.options.collectAsStateWithLifecycle()
    val all = stock ?: return
    val shown = remember(all, options) { all.apply(options) }
    val categories = remember(all) { all.map { it.item.category }.filter { it.isNotBlank() }.distinct().sorted() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Büchertisch")
                        if (all.isNotEmpty()) Text(
                            all.sumOf { it.quantity.coerceAtLeast(0) }.let { if (it == 1) "1 Buch" else "$it Bücher" } +
                                ", " + all.count { it.quantity > 0 }.let { if (it == 1) "1 Titel" else "$it verschiedene Titel" },
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    TextButton(onAdd) {
                        Icon(Icons.Default.Add, null)
                        Text("Von Hand eintragen", Modifier.padding(start = 4.dp))
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onScan, icon = { Icon(Icons.Default.QrCodeScanner, "Buch scannen") }, text = { Text("Buch scannen") },
                containerColor = MaterialTheme.colorScheme.primary,
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (all.isEmpty()) {
                EmptyState("Noch keine Bücher", "Tippe auf „Buch scannen“ und halte die Kamera auf den Strichcode hinten auf dem Buch.")
                return@Column
            }
            OutlinedTextField(
                options.query, { q -> vm.setOptions { it.copy(query = q) } },
                Modifier.fillMaxWidth().padding(horizontal = 16.dp), singleLine = true,
                shape = RoundedCornerShape(12.dp),
                placeholder = { Text("Titel, Autor, Verlag …") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = {
                    if (options.query.isNotEmpty()) IconButton({ vm.setOptions { it.copy(query = "") } }) { Icon(Icons.Default.Close, "Suche leeren") }
                },
            )
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Availability.entries.forEach { a ->
                    FilterChip(options.availability == a, { vm.setOptions { it.copy(availability = a) } }, { Text(a.label) })
                }
                if (categories.isNotEmpty()) CategoryChip(categories, options.category) { c -> vm.setOptions { it.copy(category = c) } }
            }
            SortMenu(options.sort) { s -> vm.setOptions { it.copy(sort = s) } }
            if (shown.isEmpty()) EmptyState("Nichts gefunden", "Kein Buch passt zu Suche und Filter.")
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
                items(shown, key = { it.item.id }) { s ->
                    BookRow(s, Modifier.clickable { onOpen(s.item.id) })
                    HorizontalDivider(Modifier.padding(start = 80.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
            }
        }
    }
}

@Composable
private fun BookRow(s: StockItem, modifier: Modifier) {
    val i = s.item
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Cover(i.coverUrl, 48.dp)
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Text(
                s.displayTitle, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                color = if (s.quantity > 0) MaterialTheme.colorScheme.onSurface else muted,
            )
            val second = i.authors.ifBlank { if (i.title.isBlank()) "ISBN ${i.isbn.orEmpty()}" else i.publisher }
            if (second.isNotBlank()) Text(second, style = MaterialTheme.typography.bodyMedium, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        QuantityBadge(s.quantity)
    }
}

@Composable
private fun SortMenu(current: SortBy, onSelect: (SortBy) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton({ open = true }, Modifier.padding(horizontal = 4.dp)) {
            Icon(Icons.AutoMirrored.Filled.Sort, null)
            Text("Sortiert nach: ${current.label}", Modifier.padding(start = 8.dp))
        }
        DropdownMenu(open, { open = false }) {
            SortBy.entries.forEach {
                DropdownMenuItem(
                    { Text(it.label) }, { open = false; onSelect(it) },
                    trailingIcon = { if (it == current) Icon(Icons.Default.Check, "ausgewählt") },
                )
            }
        }
    }
}

@Composable
private fun CategoryChip(categories: List<String>, current: String?, onSelect: (String?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilterChip(current != null, { open = true }, { Text(current ?: "Kategorie") }, trailingIcon = { Icon(Icons.Default.ArrowDropDown, null) })
        DropdownMenu(open, { open = false }) {
            DropdownMenuItem({ Text("Alle Kategorien") }, { open = false; onSelect(null) })
            categories.forEach { DropdownMenuItem({ Text(it) }, { open = false; onSelect(it) }) }
        }
    }
}
