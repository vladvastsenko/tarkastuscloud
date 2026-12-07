package fi.vladi.tarkastuspoytakirja.storage

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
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
fun LegacyPdfExportDialog(uri: Uri?, sizeBytes: Long = 0L, onDismiss: () -> Unit) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q || uri == null) return
    PdfExportDialog(uri, uri.lastPathSegment?.substringAfterLast('/') ?: "report.pdf", sizeBytes, onDismiss)
}

/** The system picker creates a new document; sharing and the app archive stay independent. */
@Composable
internal fun PdfExportDialog(uri: Uri?, suggestedName: String, sizeBytes: Long = 0L, onDismiss: () -> Unit) {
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
                withContext(Dispatchers.IO) { copyToNewPdfDocument(context, uri, target) }
                onDismiss()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                android.util.Log.w("PdfArchive", "Could not save an external PDF copy", error)
                Toast.makeText(context, pdfCopyFailureMessage(context), Toast.LENGTH_LONG).show()
            } finally {
                copying = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!pending) onDismiss() },
        title = { Text(stringResource(R.string.share_report)) },
        text = {
            val instructions = stringResource(R.string.legacy_pdf_save_message)
            val actualSize = if (sizeBytes > 0L) stringResource(
                R.string.pdf_actual_file_size, android.text.format.Formatter.formatFileSize(context, sizeBytes)
            ) else ""
            Text(listOf(instructions, actualSize).filter(String::isNotBlank).joinToString("\n\n"))
        },
        confirmButton = {
            TextButton(enabled = !pending, onClick = {
                pickerOpen = true
                try {
                    destination.launch(suggestedName)
                } catch (_: android.content.ActivityNotFoundException) {
                    pickerOpen = false
                    Toast.makeText(context, pdfCopyFailureMessage(context), Toast.LENGTH_LONG).show()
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


/** Call only for a newly created ACTION_CREATE_DOCUMENT result, never for a selected input. */
private fun copyToNewPdfDocument(context: Context, source: Uri, target: Uri) {
    check(source != target)
    val resolver = context.contentResolver
    var wroteAndClosed = false
    try {
        checkNotNull(resolver.openInputStream(source)).use { input ->
            checkNotNull(resolver.openOutputStream(target, "wt")).use { output ->
                check(input.copyTo(output) > 0)
            }
            wroteAndClosed = true
        }
    } catch (failure: Exception) {
        // If only closing the source failed, the new destination is already complete.
        if (wroteAndClosed) return
        // Only the new picker destination may be removed, and only if its provider permits it.
        // Perform cleanup in the same worker operation as the write, never after a successful close.
        runCatching {
            if (DocumentsContract.isDocumentUri(context, target)) {
                val column = DocumentsContract.Document.COLUMN_FLAGS
                val deletable = resolver.query(target, arrayOf(column), null, null, null)?.use {
                    it.moveToFirst() && (it.getInt(0) and DocumentsContract.Document.FLAG_SUPPORTS_DELETE) != 0
                } == true
                if (deletable) DocumentsContract.deleteDocument(resolver, target)
            }
        }
        throw failure
    }
}
