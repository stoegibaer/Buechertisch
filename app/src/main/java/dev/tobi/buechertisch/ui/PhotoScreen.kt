package dev.tobi.buechertisch.ui

import android.graphics.Bitmap
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.asFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Width of the book frame for a camera picture of this size, in the same unit. */
private fun frameWidth(width: Float, height: Float) = minOf(width * 0.85f, height * 0.94f / COVER_RATIO)

/** Takes a cover picture: what is inside the frame becomes the picture. */
@Composable
fun PhotoScreen(vm: AppViewModel, onBack: () -> Unit, onPhoto: (String) -> Unit) {
    val context = LocalContext.current
    val view = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    var torch by remember { mutableStateOf(false) }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var saving by remember { mutableStateOf(false) }
    val taken = photo
    // Until the camera picture is there, a tap would do nothing
    val stream by view.previewStreamState.asFlow().collectAsStateWithLifecycle(PreviewView.StreamState.IDLE)

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp), Arrangement.SpaceBetween) {
            FilledTonalIconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") }
            if (taken == null) FilledTonalButton({ torch = !torch }) { Text(if (torch) "Licht aus" else "Licht an") }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val width = frameWidth(maxWidth.value, maxHeight.value).dp
            if (taken == null) CameraPermission {
                CameraPreview(torch, Modifier.fillMaxSize(), view)
                Box(Modifier.align(Alignment.Center).size(width, width * COVER_RATIO).border(3.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(8.dp)))
            }
            else Image(taken.asImageBitmap(), "Aufgenommenes Foto", Modifier.size(width, width * COVER_RATIO))
        }
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), Arrangement.spacedBy(8.dp)) {
                Text(
                    if (taken == null) "Die Vorderseite des Buchs soll den Rahmen ausfüllen." else "Ist das Bild gut geworden?",
                    Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
                )
                if (taken == null) Button({ photo = view.bitmap?.let(::cropToFrame) }, Modifier.fillMaxWidth(), enabled = stream == PreviewView.StreamState.STREAMING) { Text("Foto machen") }
                else {
                    Button({ saving = true; vm.savePhoto(taken, { saving = false }, onPhoto) }, Modifier.fillMaxWidth(), enabled = !saving) { Text("Ja, dieses Bild verwenden") }
                    OutlinedButton({ torch = false; photo = null }, Modifier.fillMaxWidth(), enabled = !saving) { Text("Nein, neues Foto machen") }
                }
            }
        }
    }
}

private fun cropToFrame(b: Bitmap): Bitmap {
    val w = frameWidth(b.width.toFloat(), b.height.toFloat()).toInt()
    val h = (w * COVER_RATIO).toInt()
    return Bitmap.createBitmap(b, (b.width - w) / 2, (b.height - h) / 2, w, h)
}
