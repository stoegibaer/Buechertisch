package dev.tobi.buechertisch.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import dev.tobi.buechertisch.BuildConfig
import dev.tobi.buechertisch.data.BackupData
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: AppViewModel) {
    var toRestore by remember { mutableStateOf<BackupData?>(null) }
    val backup = rememberLauncherForActivityResult(CreateDocument("application/json")) { it?.let(vm::exportBackup) }
    val csv = rememberLauncherForActivityResult(CreateDocument("text/csv")) { it?.let(vm::exportCsv) }
    val open = rememberLauncherForActivityResult(OpenDocument()) { uri -> uri?.let { vm.readBackup(it) { d -> toRestore = d } } }

    Scaffold(topBar = { TopAppBar({ Text("Sicherung") }) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            Entry(Icons.Outlined.Save, "Alles sichern", "Speichert den ganzen Bestand in eine Datei, zum Beispiel in Google Drive") {
                backup.launch("Buechertisch-Sicherung-${LocalDate.now()}.json")
            }
            Entry(Icons.Outlined.Restore, "Sicherung zurückholen", "Zum Beispiel auf einem neuen Handy. Ersetzt alles, was gerade in der App steht") { open.launch(arrayOf("*/*")) }
            Entry(Icons.Outlined.TableChart, "Liste für Excel speichern", "Alle Bücher mit Stückzahl als Tabelle") {
                csv.launch("Buechertisch-${LocalDate.now()}.csv")
            }
            Text(
                "Automatische Google-Sicherung: Ist sie in den Einstellungen des Handys eingeschaltet, sichert das Handy Bestand und Titelbilder von selbst mit, meist nachts beim Laden im WLAN.\n\n" +
                    "Buchdaten: Deutsche Nationalbibliothek und Open Library\nVersion ${BuildConfig.VERSION_NAME}",
                Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    toRestore?.let { d ->
        ConfirmDialog(
            "Bestand ersetzen?",
            "Die Sicherung enthält ${d.items.size} Titel. Alles, was jetzt in der App steht, wird dadurch ersetzt.",
            "Ersetzen", { toRestore = null },
        ) { vm.restore(d) }
    }
}

@Composable
private fun Entry(icon: ImageVector, title: String, text: String, onClick: () -> Unit) = ListItem(
    headlineContent = { Text(title) }, supportingContent = { Text(text) },
    leadingContent = { Icon(icon, null) }, modifier = Modifier.clickable(onClick = onClick),
)
