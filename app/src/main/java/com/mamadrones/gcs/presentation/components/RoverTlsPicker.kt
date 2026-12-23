package com.mamadrones.gcs.presentation.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.mamadrones.gcs.data.transport.RoverTlsSelection

/** No persistable document grant, path, certificate name, or key bytes are retained here. */
@Composable
fun RoverTlsPicker(selection: RoverTlsSelection, enabled: Boolean,
    onPickingChange: (Boolean) -> Unit, onChange: (RoverTlsSelection) -> Unit) {
    val caPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        onPickingChange(false)
        onChange(selection.copy(ca = uri))
    }
    val certPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        onPickingChange(false)
        onChange(selection.copy(clientCert = uri))
    }
    val keyPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        onPickingChange(false)
        onChange(selection.copy(clientKey = uri))
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { onPickingChange(true); caPicker.launch(arrayOf("*/*")) }, enabled = enabled,
            modifier = Modifier.testTag("rover-tls-ca")) {
            Text(if (selection.ca == null) "Select rover CA" else "CA selected")
        }
        OutlinedButton(onClick = { onPickingChange(true); certPicker.launch(arrayOf("*/*")) }, enabled = enabled,
            modifier = Modifier.testTag("rover-tls-cert")) {
            Text(if (selection.clientCert == null) "Select client cert" else "Cert selected")
        }
        OutlinedButton(onClick = { onPickingChange(true); keyPicker.launch(arrayOf("*/*")) }, enabled = enabled,
            modifier = Modifier.testTag("rover-tls-key")) {
            Text(if (selection.clientKey == null) "Select client key" else "Key selected")
        }
    }
}
