package dev.tobi.buechertisch.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tobi.buechertisch.data.Movement
import dev.tobi.buechertisch.data.MovementKind
import dev.tobi.buechertisch.data.formatCents

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemScreen(vm: AppViewModel, id: Long, onBack: () -> Unit, onEdit: () -> Unit, onTakePhoto: () -> Unit) {
    val current by remember(id) { vm.repo.observe(id) }.collectAsStateWithLifecycle(null)
    val movements by remember(id) { vm.repo.movements(id) }.collectAsStateWithLifecycle(emptyList())
    var menu by remember { mutableStateOf(false) }
    var dialog by rememberSaveable { mutableStateOf("") }
    val s = current
    val pickImage = rememberImagePicker(vm) { vm.setCover(id, it) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") } },
                actions = {
                    TextButton(onEdit) { Text("Bearbeiten") }
                    Box {
                        IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, "Weitere Aktionen") }
                        DropdownMenu(menu, { menu = false }) {
                            DropdownMenuItem({ Text("Titelbild fotografieren") }, { menu = false; onTakePhoto() })
                            DropdownMenuItem({ Text("Gespeichertes Bild als Titelbild") }, { menu = false; pickImage() })
                            DropdownMenuItem({ Text("Stückzahl berichtigen") }, { menu = false; dialog = "correct" })
                            DropdownMenuItem({ Text("Buch ganz löschen") }, { menu = false; dialog = "delete" })
                        }
                    }
                },
            )
        },
    ) { padding ->
        if (s == null) return@Scaffold
        val i = s.item
        var noCover by remember(i.coverUrl) { mutableStateOf(i.coverUrl == null) }
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row {
                Cover(i.coverUrl, 104.dp, onMissing = { noCover = it })
                Column(Modifier.padding(start = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(s.displayTitle, style = MaterialTheme.typography.headlineSmall)
                    if (i.subtitle.isNotBlank()) Text(i.subtitle, style = MaterialTheme.typography.bodyMedium)
                    if (i.authors.isNotBlank()) Text(i.authors, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (noCover) AddCover(vm, onTakePhoto) { vm.setCover(id, it) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stockStatus(s.quantity), Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium,
                    color = if (s.quantity > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                )
                i.priceCents?.let { Text(formatCents(it), style = MaterialTheme.typography.titleLarge) }
            }
            StockActions(s.quantity, onSold = { vm.sell(id) }, onSoldLater = { dialog = "open" }, onAdd = { vm.purchase(id) })
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Fact("Kategorie", i.category)
                Fact("Verlag", listOf(i.publisher, i.year).filter { it.isNotBlank() }.joinToString(", "))
                Fact("ISBN", i.isbn.orEmpty())
                Fact("Notiz", i.note)
            }
            if (movements.isNotEmpty()) Column {
                Text("Was bisher geschah", Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.titleMedium)
                movements.forEach { m ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    MovementRow(m)
                }
            }
        }
    }

    if (s != null) when (dialog) {
        "open" -> OpenSaleDialog({ dialog = "" }) { vm.sell(id, paid = false, buyer = it) }
        "correct" -> CorrectDialog(s.quantity, { dialog = "" }) { vm.correct(id, it) }
        "delete" -> ConfirmDialog(
            "Buch löschen?",
            "Das Buch und alle seine Verkäufe verschwinden aus der App.\n\nIst es nur ausverkauft? Dann lösche es nicht. So erkennt die App es beim nächsten Einkauf wieder.",
            "Löschen", { dialog = "" },
        ) { vm.delete(id); onBack() }
    }
}

@Composable
private fun Fact(label: String, value: String) {
    if (value.isNotBlank()) Row {
        Text(label, Modifier.weight(0.3f), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, Modifier.weight(0.7f), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun MovementRow(m: Movement) = Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
    Column(Modifier.weight(1f)) {
        Text(
            when (m.kind) {
                MovementKind.SALE -> "Verkauft" + (if (m.buyer.isNotBlank()) " an ${m.buyer}" else "") + (if (!m.paid) ", noch nicht bezahlt" else "")
                MovementKind.PURCHASE -> "Zum Bestand hinzugefügt"
                else -> "Stückzahl berichtigt"
            },
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(formatDate(m.at), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Text(if (m.delta > 0) "+${m.delta}" else "−${-m.delta}", style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun CorrectDialog(current: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var n by rememberSaveable { mutableIntStateOf(current.coerceAtLeast(0)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Wie viele Stück sind wirklich da?") },
        text = { Stepper(n, 0) { n = it } },
        confirmButton = { TextButton({ onDismiss(); onConfirm(n) }) { Text("Speichern") } },
        dismissButton = { TextButton(onDismiss) { Text("Abbrechen") } },
    )
}

@Composable
fun Stepper(value: Int, min: Int, onChange: (Int) -> Unit) =
    Row(Modifier.fillMaxWidth(), Arrangement.Center, Alignment.CenterVertically) {
        FilledTonalIconButton({ onChange(value - 1) }, enabled = value > min) { Icon(Icons.Default.Remove, "Eins weniger") }
        Text("$value", Modifier.padding(horizontal = 28.dp), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        FilledTonalIconButton({ onChange(value + 1) }) { Icon(Icons.Default.Add, "Eins mehr") }
    }
