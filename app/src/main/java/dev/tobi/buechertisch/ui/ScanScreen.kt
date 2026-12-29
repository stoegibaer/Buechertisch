package dev.tobi.buechertisch.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.tobi.buechertisch.data.Isbn
import dev.tobi.buechertisch.data.StockItem

@Composable
fun ScanScreen(vm: AppViewModel, onBack: () -> Unit, onOpen: (Long) -> Unit, onEdit: (Long) -> Unit, onTakePhoto: (Long) -> Unit, scan: ScanViewModel = viewModel()) {
    val state by scan.state.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    var torch by remember { mutableStateOf(false) }
    var typing by rememberSaveable { mutableStateOf(false) }

    LifecycleResumeEffect(Unit) {
        scan.onCameraBack()
        onPauseOrDispose { }
    }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth().background(Color.Black)) {
            CameraPermission {
                CameraPreview(torch, Modifier.fillMaxSize(), onCode = { code ->
                    if (!typing && scan.onCode(code)) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                })
                Box(
                    Modifier.align(Alignment.Center).fillMaxWidth(0.78f).size(300.dp, 150.dp)
                        .border(3.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
                )
            }
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalIconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") }
                Box(Modifier.weight(1f))
                FilledTonalButton({ typing = true }) { Text("Nummer eintippen") }
                FilledTonalButton({ torch = !torch }) { Text(if (torch) "Licht aus" else "Licht an") }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(
                Modifier.fillMaxWidth().navigationBarsPadding().heightIn(min = 280.dp, max = 460.dp)
                    .verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(!state.series, { scan.setSeries(false) }, SegmentedButtonDefaults.itemShape(0, 2)) { Text("Buch prüfen") }
                    SegmentedButton(state.series, { scan.setSeries(true) }, SegmentedButtonDefaults.itemShape(1, 2)) { Text("Bücher hinzufügen") }
                }
                if (state.series) SeriesBar(state.booked.size, scan::undoLast)
                when (val r = state.result) {
                    ScanResult.None -> Hint(
                        if (state.series) "Jedes gescannte Buch wird sofort zum Bestand dazugezählt.\n\nHast du ein Buch mehrmals, scanne jedes Stück einzeln."
                        else "Halte die Kamera auf den Strichcode hinten auf dem Buch.\n\nDu siehst dann, ob du es schon hast und wie viele davon da sind."
                    )
                    ScanResult.NotABook -> Hint("Das ist kein Buch-Strichcode. Er beginnt mit 978 oder 979.")
                    is ScanResult.Known -> KnownPanel(vm, r.itemId, state.series, onOpen, onEdit, onTakePhoto)
                    is ScanResult.New -> NewPanel(r, onAdd = { scan.addNew(r) }, onOpen = onOpen)
                }
            }
        }
    }
    if (typing) IsbnDialog({ typing = false }) { scan.submit(it) }
}

@Composable
private fun Hint(text: String) = Text(
    text, Modifier.fillMaxWidth().padding(vertical = 24.dp), textAlign = TextAlign.Center,
    style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun SeriesBar(count: Int, onUndo: () -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    Text(if (count == 1) "1 Buch hinzugefügt" else "$count Bücher hinzugefügt", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
    TextButton(onUndo, enabled = count > 0) { Text("Letztes entfernen") }
}

@Composable
private fun BookHead(cover: String?, title: String, authors: String, status: String, highlight: Boolean, onMissing: (Boolean) -> Unit = {}) = Row {
    Cover(cover, 64.dp, onMissing = onMissing)
    Column(Modifier.padding(start = 16.dp)) {
        Text(status, style = MaterialTheme.typography.headlineSmall, color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary)
        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (authors.isNotBlank()) Text(authors, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

fun stockStatus(quantity: Int) = when {
    quantity > 0 -> "$quantity Stück da"
    else -> "Ausverkauft"
}

/** The three things that can happen to a book, worded so that nobody has to guess. */
@Composable
fun StockActions(quantity: Int, onSold: () -> Unit, onSoldLater: () -> Unit, onAdd: () -> Unit) = Column {
    Button(onSold, Modifier.fillMaxWidth(), enabled = quantity > 0) { Text("Verkauft und bezahlt") }
    FilledTonalButton(onSoldLater, Modifier.fillMaxWidth(), enabled = quantity > 0) { Text("Verkauft, Geld kommt später") }
    OutlinedButton(onAdd, Modifier.fillMaxWidth()) { Text("1 Stück zum Bestand hinzufügen") }
}

@Composable
private fun KnownPanel(vm: AppViewModel, id: Long, series: Boolean, onOpen: (Long) -> Unit, onEdit: (Long) -> Unit, onTakePhoto: (Long) -> Unit) {
    val current by remember(id) { vm.repo.observe(id) }.collectAsStateWithLifecycle(null)
    val s: StockItem = current ?: return
    var openSale by rememberSaveable { mutableStateOf(false) }
    val title = when {
        s.item.title.isNotBlank() -> s.item.title
        s.item.lookupPending -> "Titel wird geladen, sobald Internet da ist"
        else -> "Zu dieser ISBN gibt es keine Daten"
    }
    var noCover by remember(id, s.item.coverUrl) { mutableStateOf(s.item.coverUrl == null) }
    BookHead(s.item.coverUrl, title, s.item.authors, stockStatus(s.quantity), s.quantity > 0) { noCover = it }
    if (s.quantity <= 0) Text("Dieses Buch hattest du schon einmal, gerade ist keines da.", style = MaterialTheme.typography.bodyLarge)
    if (s.item.title.isBlank() && !s.item.lookupPending) FilledTonalButton({ onEdit(id) }, Modifier.fillMaxWidth()) { Text("Titel eintragen") }
    // While the book data is still to be loaded, a picture may yet arrive by itself
    if (noCover && !s.item.lookupPending) AddCover(vm, { onTakePhoto(id) }) { vm.setCover(id, it) }
    if (!series) {
        Column {
            StockActions(s.quantity, onSold = { vm.sell(id) }, onSoldLater = { openSale = true }, onAdd = { vm.purchase(id) })
            TextButton({ onOpen(id) }, Modifier.fillMaxWidth()) { Text("Alles zu diesem Buch ansehen") }
        }
    }
    if (openSale) OpenSaleDialog({ openSale = false }) { vm.sell(id, paid = false, buyer = it) }
}

@Composable
private fun NewPanel(r: ScanResult.New, onAdd: () -> Unit, onOpen: (Long) -> Unit) {
    val title = when {
        r.info != null -> r.info.title
        r.loading -> "Suche Buchdaten …"
        r.offline -> "Keine Verbindung. Der Titel wird später geladen."
        else -> "Zu ISBN ${r.isbn} gibt es keine Daten. Den Titel kannst du danach eintragen."
    }
    BookHead(r.info?.coverUrl, title, r.info?.authors.orEmpty(), "Neues Buch", true)
    if (!r.loading) Text("Dieses Buch ist noch nicht in der App.", style = MaterialTheme.typography.bodyLarge)
    if (r.loading) CircularProgressIndicator(Modifier.size(24.dp))
    r.similar?.let { s ->
        Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = RoundedCornerShape(12.dp), onClick = { onOpen(s.item.id) }) {
            Text(
                "Achtung: Diesen Titel gibt es schon in einer anderen Ausgabe (${stockStatus(s.quantity).replaceFirstChar { it.lowercase() }}).",
                Modifier.fillMaxWidth().padding(12.dp), style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
    Button(onAdd, Modifier.fillMaxWidth()) { Text("1 Stück zum Bestand hinzufügen") }
}

@Composable
private fun IsbnDialog(onDismiss: () -> Unit, onIsbn: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val isbn = Isbn.normalize(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buchnummer eintippen") },
        text = {
            OutlinedTextField(
                text, { text = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("ISBN, steht beim Strichcode") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                isError = text.count(Char::isDigit) >= 13 && isbn == null,
                supportingText = { Text(if (text.count(Char::isDigit) >= 13 && isbn == null) "Diese Nummer stimmt nicht ganz, bitte prüfen" else "10 oder 13 Stellen, Striche sind egal") },
            )
        },
        confirmButton = { TextButton({ onDismiss(); onIsbn(isbn!!) }, enabled = isbn != null) { Text("Suchen") } },
        dismissButton = { TextButton(onDismiss) { Text("Abbrechen") } },
    )
}

@Composable
fun CameraPermission(content: @Composable () -> Unit) {
    val context = LocalContext.current
    fun check() = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    var granted by remember { mutableStateOf(check()) }
    var asked by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) {
        if (!granted && !asked) { asked = true; launcher.launch(Manifest.permission.CAMERA) }
    }
    LifecycleResumeEffect(Unit) { granted = check(); onPauseOrDispose { } }
    if (granted) content()
    else Column(Modifier.fillMaxSize().padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Text("Dafür braucht die App die Kamera.", color = Color.White, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
        // Android stops showing its question after two refusals, the settings page always works
        Button(
            { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))) },
            Modifier.padding(top = 16.dp),
        ) { Text("Kamera in den Einstellungen erlauben") }
    }
}
