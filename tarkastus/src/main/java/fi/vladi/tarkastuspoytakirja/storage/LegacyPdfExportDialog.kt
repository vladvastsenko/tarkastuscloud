package fi.vladi.tarkastuspoytakirja.storage

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import fi.vladi.tarkastuspoytakirja.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun Context.sharePdf(uri: Uri) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri("PDF", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    startActivity(Intent.createChooser(intent, getString(R.string.share_report)))
}

@Composable
fun LegacyPdfExportDialog(uri: Uri?, onDismiss: () -> Unit) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q || uri == null) return
    PdfExportDialog(uri, uri.lastPathSegment?.substringAfterLast('/') ?: "report.pdf", onDismiss)
}

/** The system picker creates a new document; sharing and the app archive stay independent. */
@Composable
internal fun PdfExportDialog(uri: Uri?, suggestedName: String, onDismiss: () -> Unit) {
    if (uri == null) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pickerOpen by rememberSaveable(uri) { mutableStateOf(false) }
    var copying by remember(uri) { mutableStateOf(false) }
    val pending = pickerOpen || copying
    val destination = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { target ->
        pickerOpen = false
        if (target != null) scope.launch {
            copying = true
            try {
                check(target != uri)
                withContext(Dispatchers.IO) {
                    val resolver = context.contentResolver
                    val source = checkNotNull(resolver.openInputStream(uri))
                    source.use { input ->
                        checkNotNull(resolver.openOutputStream(target, "wt")).use { output ->
                            check(input.copyTo(output) > 0)
                        }
                    }
                }
                onDismiss()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                android.util.Log.w("PdfArchive", "Could not save an external PDF copy", error)
                Toast.makeText(context, pdfArchiveFailureMessage(context), Toast.LENGTH_LONG).show()
            } finally {
                copying = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!pending) onDismiss() },
        title = { Text(stringResource(R.string.share_report)) },
        text = { Text(stringResource(R.string.legacy_pdf_save_message)) },
        confirmButton = {
            TextButton(enabled = !pending, onClick = {
                pickerOpen = true
                try {
                    destination.launch(suggestedName)
                } catch (_: android.content.ActivityNotFoundException) {
                    pickerOpen = false
                    Toast.makeText(context, pdfArchiveFailureMessage(context), Toast.LENGTH_LONG).show()
                }
            }) {
                Text(stringResource(R.string.legacy_pdf_save))
            }
        },
        dismissButton = {
            TextButton(enabled = !pending, onClick = {
                context.sharePdf(uri)
                onDismiss()
            }) {
                Text(stringResource(R.string.share_report))
            }
        }
    )
}
