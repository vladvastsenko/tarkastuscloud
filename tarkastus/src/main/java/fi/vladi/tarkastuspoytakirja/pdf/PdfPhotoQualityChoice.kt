package fi.vladi.tarkastuspoytakirja.pdf

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import fi.vladi.tarkastuspoytakirja.R

@Composable
fun PdfPhotoQualityChoice(quality: PdfPhotoQuality, enabled: Boolean, onChange: (PdfPhotoQuality) -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    Text(stringResource(R.string.pdf_photo_quality))
    Box {
        OutlinedButton(onClick = { menuOpen = true }, modifier = Modifier.fillMaxWidth(), enabled = enabled) {
            Text(stringResource(quality.label()) + " ▾")
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            PdfPhotoQuality.entries.forEach { option ->
                DropdownMenuItem(text = { Text(stringResource(option.label())) }, onClick = {
                    menuOpen = false
                    onChange(option)
                })
            }
        }
    }
}

private fun PdfPhotoQuality.label(): Int = when (this) {
    PdfPhotoQuality.STANDARD -> R.string.pdf_photo_quality_standard
    PdfPhotoQuality.HIGH -> R.string.pdf_photo_quality_high
}
