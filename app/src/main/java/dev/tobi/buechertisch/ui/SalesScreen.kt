package dev.tobi.buechertisch.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import dev.tobi.buechertisch.data.Sale
import dev.tobi.buechertisch.data.formatCents

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalesScreen(vm: AppViewModel, onOpen: (Long) -> Unit) {
    val sales by vm.sales.collectAsStateWithLifecycle()
    val all = sales ?: return
    val (paid, open) = remember(all) { all.partition { it.movement.paid } }
    val months = remember(paid) { paid.groupBy { formatMonth(it.movement.at) } }

    Scaffold(topBar = { TopAppBar({ Text("Verkäufe") }) }) { padding ->
        if (all.isEmpty()) {
            EmptyState("Noch keine Verkäufe", "Sobald du ein Buch als verkauft einträgst, steht es hier.", Modifier.padding(padding))
            return@Scaffold
        }
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (open.isNotEmpty()) {
                item(key = "open") { Header("Noch nicht bezahlt", open) }
                items(open, key = { it.movement.id }) { SaleRow(it, vm, onOpen) }
            }
            months.forEach { (month, list) ->
                item(key = month) { Header(month, list) }
                items(list, key = { it.movement.id }) { SaleRow(it, vm, onOpen) }
            }
        }
    }
}

@Composable
private fun Header(title: String, sales: List<Sale>) = Row(Modifier.fillMaxWidth().padding(16.dp, 20.dp, 16.dp, 4.dp)) {
    Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    val sum = sales.sumOf { it.movement.priceCents ?: 0 }
    Text(
        (if (sales.size == 1) "1 Buch" else "${sales.size} Bücher") + if (sum > 0) ", ${formatCents(sum)}" else "",
        style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SaleRow(s: Sale, vm: AppViewModel, onOpen: (Long) -> Unit) {
    val m = s.movement
    var menu by remember { mutableStateOf(false) }
    var cancel by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clickable { onOpen(m.itemId) }.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(s.displayTitle, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(m.buyer.ifBlank { null }, formatDate(m.at), m.priceCents?.let(::formatCents)).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!m.paid) FilledTonalButton({ vm.markPaid(m.id) }, Modifier.padding(start = 8.dp)) { Text("Ist jetzt bezahlt") }
        Box {
            IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, "Weitere Aktionen") }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem({ Text("Verkauf löschen (war ein Versehen)") }, { menu = false; cancel = true })
            }
        }
    }
    if (cancel) ConfirmDialog("Verkauf löschen?", "„${s.displayTitle}“ wird wieder zum Bestand dazugezählt.", "Löschen", { cancel = false }) { vm.cancelSale(m.id) }
}
