package com.example.agrimarket.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@Composable
fun ChangePasswordDialog(
    isSaving: Boolean,
    message: String?,
    isError: Boolean,
    isSuccess: Boolean,
    onDismiss: () -> Unit,
    onInputChanged: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var newPassword by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var showNewPassword by rememberSaveable { mutableStateOf(false) }
    var showConfirmPassword by rememberSaveable { mutableStateOf(false) }
    val newPasswordBytes = newPassword.toByteArray(Charsets.UTF_8).size
    val validationMessage = when {
        newPassword.isNotEmpty() && newPassword.length < 8 -> "Use a password with at least 8 characters."
        newPasswordBytes > 72 -> "Password is too long. Choose a shorter password."
        confirmPassword.isNotEmpty() && newPassword != confirmPassword -> "The passwords do not match."
        else -> null
    }
    val canSubmit = newPassword.length >= 8 && newPasswordBytes <= 72 &&
        confirmPassword.isNotBlank() && newPassword == confirmPassword && !isSaving

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text(if (isSuccess) "Password updated" else "Change password") },
        text = {
            Column {
                if (!isSuccess) {
                    Text(
                        "Set a new password for this account. This replaces the temporary password provided by the Admin.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    OutlinedTextField(
                        value = newPassword,
                        onValueChange = {
                            newPassword = it
                            onInputChanged()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("New password") },
                        singleLine = true,
                        enabled = !isSaving,
                        visualTransformation = if (showNewPassword) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = { showNewPassword = !showNewPassword }, enabled = !isSaving) {
                                Icon(
                                    imageVector = if (showNewPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showNewPassword) "Hide password" else "Show password"
                                )
                            }
                        },
                        supportingText = { Text("Use at least 8 characters. Avoid very long passwords.") }
                    )
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = {
                            confirmPassword = it
                            onInputChanged()
                        },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        label = { Text("Confirm new password") },
                        singleLine = true,
                        enabled = !isSaving,
                        visualTransformation = if (showConfirmPassword) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = { showConfirmPassword = !showConfirmPassword }, enabled = !isSaving) {
                                Icon(
                                    imageVector = if (showConfirmPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showConfirmPassword) "Hide password" else "Show password"
                                )
                            }
                        }
                    )
                }
                val visibleMessage = message ?: validationMessage
                if (!visibleMessage.isNullOrBlank()) {
                    Text(
                        text = visibleMessage,
                        color = if (isError && message != null || validationMessage != null) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (isSuccess) onDismiss() else onSubmit(newPassword) },
                enabled = if (isSuccess) true else canSubmit
            ) {
                Text(if (isSuccess) "Done" else if (isSaving) "Saving…" else "Change password")
            }
        },
        dismissButton = {
            if (!isSuccess) TextButton(onClick = onDismiss, enabled = !isSaving) { Text("Cancel") }
        }
    )
}
