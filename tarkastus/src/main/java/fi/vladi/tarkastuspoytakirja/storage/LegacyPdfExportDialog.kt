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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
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

/** Safe for PDF operations completing from a background worker. */
internal fun Context.pdfToast(message: String) {
    val context = applicationContext
    val main = android.os.Looper.getMainLooper()
    val show = { Toast.makeText(context, message, Toast.LENGTH_LONG).show() }
    if (android.os.Looper.myLooper() == main) show()
    else android.os.Handler(main).post { show() }
}

@Composable
fun LegacyPdfExportDialog(uri: Uri?, onDismiss: () -> Unit) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q || uri == null) return
    PdfExportDialog(uri, uri.lastPathSegment?.substringAfterLast('/') ?: "report.pdf", onDismiss)
}

/** Save is local on every tier. The separate Share button may open Android's share sheet. */
@Composable
internal fun PdfExportDialog(uri: Uri?, suggestedName: String, onDismiss: () -> Unit) {
    if (uri == null) return

    val context = LocalContext.current
    val requestWork = fi.vladi.tarkastuspoytakirja.LocalRequestWork.current
    val scope = rememberCoroutineScope()
    var awaitingPermission by rememberSaveable(uri) { mutableStateOf(false) }
    var copying by remember(uri) { mutableStateOf(false) }
    val pending = awaitingPermission || copying
    fun saveLocally() {
        if (copying || !requestWork()) return
        copying = true
        scope.launch {
            try {
                val saved = withContext(Dispatchers.IO) { LocalPdfCopy.save(context, uri, suggestedName) }
                withContext(Dispatchers.Main.immediate) {
                    context.pdfToast(context.getString(R.string.pdf_local_saved,
                        "Download/${LocalPdfCopy.FOLDER}/${saved.name}"))
                    onDismiss()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                android.util.Log.w("PdfArchive", "Could not save an on-device PDF copy", error)
                context.pdfToast(pdfCopyFailureMessage(context))
            } finally {
                copying = false
            }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        awaitingPermission = false
        if (!LocalPdfCopy.needsLegacyPermission(context)) saveLocally()
        else context.pdfToast(context.getString(R.string.pdf_local_permission_denied))
    }

    AlertDialog(
        onDismissRequest = { if (!pending) onDismiss() },
        title = { Text(stringResource(R.string.share_report)) },
        text = { Text(stringResource(R.string.legacy_pdf_save_message) + "\nDownload/${LocalPdfCopy.FOLDER}") },
        confirmButton = {
            TextButton(modifier = Modifier.testTag("pdf-save-local"), enabled = !pending, onClick = {
                if (!requestWork()) return@TextButton
                if (LocalPdfCopy.needsLegacyPermission(context)) {
                    awaitingPermission = true
                    permission.launch(LocalPdfCopy.legacyPermissions())
                } else saveLocally()
            }) {
                Text(stringResource(R.string.legacy_pdf_save))
            }
        },
        dismissButton = {
            TextButton(modifier = Modifier.testTag("pdf-share"), enabled = !pending, onClick = {
                if (!requestWork()) return@TextButton
                context.sharePdf(uri)
                onDismiss()
            }) {
                Text(stringResource(R.string.share_report))
            }
        }
    )
}
