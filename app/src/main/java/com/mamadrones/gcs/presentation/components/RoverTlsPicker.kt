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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mamadrones.gcs.data.transport.RoverTlsSelection
import com.mamadrones.gcs.data.transport.RoverTlsVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Shows the saved identity, or the three file buttons. No path, file name or key bytes are kept here. */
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
    val saved by RoverTlsVault.saved.collectAsStateWithLifecycle()
    var replacing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { RoverTlsVault.refresh() } }
    if (saved && !replacing && selection.empty) {
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Rover certificates are saved in this phone's secure storage. You can delete the three files.",
                modifier = Modifier.weight(1f).testTag("rover-tls-saved"))
            OutlinedButton(onClick = { replacing = true }, enabled = enabled,
                modifier = Modifier.testTag("rover-tls-replace")) { Text("Replace") }
            OutlinedButton(onClick = { scope.launch(Dispatchers.IO) { RoverTlsVault.forget() } }, enabled = enabled,
                modifier = Modifier.testTag("rover-tls-forget")) { Text("Forget") }
        }
        return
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
