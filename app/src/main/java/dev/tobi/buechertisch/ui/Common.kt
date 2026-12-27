package dev.tobi.buechertisch.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun Cover(url: String?, width: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(width, width * 1.45f).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        // Stays visible when there is no picture for this book
        Icon(Icons.AutoMirrored.Outlined.MenuBook, null, Modifier.size(width / 2), tint = MaterialTheme.colorScheme.outline)
        if (url != null) AsyncImage(url, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
fun QuantityBadge(quantity: Int, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val inStock = quantity > 0
    Surface(modifier, shape = RoundedCornerShape(8.dp), color = if (inStock) c.primaryContainer else c.surfaceContainerHighest) {
        Text(
            "${quantity.coerceAtLeast(0)} Stück",
            Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.titleMedium,
            color = if (inStock) c.onPrimaryContainer else c.onSurfaceVariant,
        )
    }
}

@Composable
fun EmptyState(title: String, text: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
            text, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = { Text(text) },
    confirmButton = { TextButton({ onDismiss(); onConfirm() }) { Text(confirm) } },
    dismissButton = { TextButton(onDismiss) { Text("Abbrechen") } },
)

/** Sale where the money comes later; the name is optional. */
@Composable
fun OpenSaleDialog(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Verkauft, Geld kommt später") },
        text = {
            OutlinedTextField(
                name, { name = it }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("Wer hat das Buch? (freiwillig)") },
            )
        },
        confirmButton = { TextButton({ onDismiss(); onConfirm(name) }) { Text("Eintragen") } },
        dismissButton = { TextButton(onDismiss) { Text("Abbrechen") } },
    )
}

fun formatDate(at: Long): String = SimpleDateFormat("d. MMMM yyyy", Locale.GERMAN).format(Date(at))
fun formatMonth(at: Long): String = SimpleDateFormat("MMMM yyyy", Locale.GERMAN).format(Date(at))
