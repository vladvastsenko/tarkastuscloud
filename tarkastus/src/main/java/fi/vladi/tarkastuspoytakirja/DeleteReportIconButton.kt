package fi.vladi.tarkastuspoytakirja

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource

@Composable
fun DeleteReportIconButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            painter = painterResource(R.drawable.ic_delete_report),
            contentDescription = stringResource(R.string.ui_delete),
            tint = MaterialTheme.colorScheme.primary
        )
    }
}
