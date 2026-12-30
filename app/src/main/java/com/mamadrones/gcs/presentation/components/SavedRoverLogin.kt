package com.mamadrones.gcs.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mamadrones.gcs.data.transport.RoverLoginVault

@Composable
internal fun roverTokenSaved(): Boolean = RoverLoginVault.saved.collectAsStateWithLifecycle().value.token

/** Says that a detail is saved, without showing it, and lets the operator type another one. */
@Composable
internal fun SavedDetailRow(text: String, tag: String, enabled: Boolean = true, onChange: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text, Modifier.weight(1f).testTag("$tag-saved"))
        OutlinedButton(onChange, Modifier.testTag("$tag-change"), enabled = enabled) { Text("Change") }
    }
}

/** The token field, or one line when the token is saved. An empty [token] then means "use the saved one". */
@Composable
internal fun RoverTokenEntry(token: String, onToken: (String) -> Unit, saved: Boolean, typing: Boolean,
    onType: () -> Unit, tag: String, enabled: Boolean = true) {
    if (saved && !typing) {
        SavedDetailRow("The rover command token is saved on this phone.", tag, enabled, onType)
        return
    }
    OutlinedTextField(token, { if (it.length <= 128) onToken(it) }, label = { Text("Rover command token") },
        enabled = enabled, singleLine = true, visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth().testTag(tag))
}
