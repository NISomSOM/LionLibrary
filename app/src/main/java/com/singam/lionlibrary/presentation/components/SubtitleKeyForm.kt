package com.singam.lionlibrary.presentation.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.singam.lionlibrary.R

@Composable
internal fun SubtitleKeyForm(configured: Boolean, enabled: Boolean, onSave: (String) -> Unit) {
    var key by remember { mutableStateOf(TextFieldState()) }
    val uriHandler = LocalUriHandler.current
    val focus = LocalFocusManager.current
    fun save(value: String) {
        focus.clearFocus()
        key = TextFieldState()
        onSave(value)
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(
                if (configured) R.string.subtitle_key_saved else R.string.subtitle_provider_setup
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
        ApiKeyField(
            key,
            stringResource(R.string.subtitle_api_key),
            enabled,
            inputTransformation =
                InputTransformation { if (length > 256) replace(256, length, "") },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { save(key.text.toString()) },
                enabled = enabled && key.text.isNotBlank(),
            ) {
                Text(stringResource(R.string.subtitle_save_key))
            }
            TextButton(onClick = { uriHandler.openUri("https://subdl.com/panel/api") }) {
                Text(stringResource(R.string.subtitle_get_key))
            }
        }
        if (configured)
            TextButton(onClick = { save("") }, enabled = enabled) {
                Text(stringResource(R.string.subtitle_remove_key))
            }
    }
}

@Composable
internal fun ApiKeyField(
    state: TextFieldState,
    label: String,
    enabled: Boolean,
    inputTransformation: InputTransformation? = null,
) {
    var revealed by remember(state) { mutableStateOf(false) }
    OutlinedSecureTextField(
        state = state,
        enabled = enabled,
        inputTransformation = inputTransformation,
        label = { Text(label) },
        textObfuscationMode =
            if (revealed) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
        trailingIcon = {
            IconButton(onClick = { revealed = !revealed }, enabled = enabled) {
                Icon(
                    if (revealed) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    stringResource(if (revealed) R.string.hide_key else R.string.show_key),
                )
            }
        },
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    )
}
