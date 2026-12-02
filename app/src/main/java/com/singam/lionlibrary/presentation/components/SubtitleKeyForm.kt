package com.singam.lionlibrary.presentation.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.singam.lionlibrary.R

@Composable
internal fun SubtitleKeyForm(configured: Boolean, enabled: Boolean, onSave: (String) -> Unit) {
    var key by remember { mutableStateOf("") }
    var revealKey by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val focus = LocalFocusManager.current
    fun save(value: String) {
        focus.clearFocus()
        revealKey = false
        key = ""
        onSave(value)
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(
                if (configured) R.string.subtitle_key_saved else R.string.subtitle_provider_setup
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
        OutlinedTextField(
            value = key,
            onValueChange = { key = it.take(256) },
            label = { Text(stringResource(R.string.subtitle_api_key)) },
            singleLine = true,
            enabled = enabled,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            visualTransformation =
                if (revealKey) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { revealKey = !revealKey }, enabled = enabled) {
                    Icon(
                        if (revealKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        stringResource(if (revealKey) R.string.hide_key else R.string.show_key),
                    )
                }
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { save(key) }, enabled = enabled && key.isNotBlank()) {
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
