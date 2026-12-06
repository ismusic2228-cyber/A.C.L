package com.flowshortcuts.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.flowshortcuts.app.engine.ExecutionUiBridge
import com.flowshortcuts.app.engine.InteractivePrompt
import com.flowshortcuts.app.ui.UiStrings

@Composable
fun InteractivePromptOverlay(
    strings: UiStrings,
    onDismissed: () -> Unit = {}
) {
    val prompt by ExecutionUiBridge.activePrompt.collectAsState()

    when (val current = prompt) {
        is InteractivePrompt.TextInput -> {
            var value by remember(current.requestId) { mutableStateOf(current.defaultValue) }
            AlertDialog(
                onDismissRequest = {
                    ExecutionUiBridge.submitResponse(null)
                    onDismissed()
                },
                title = { Text(current.prompt) },
                text = {
                    OutlinedTextField(
                        value = value,
                        onValueChange = { value = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = false,
                        maxLines = 5
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        ExecutionUiBridge.submitResponse(value)
                        onDismissed()
                    }) {
                        Text(strings.ok)
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        ExecutionUiBridge.submitResponse(null)
                        onDismissed()
                    }) {
                        Text(strings.cancel)
                    }
                }
            )
        }

        is InteractivePrompt.MenuChoice -> {
            AlertDialog(
                onDismissRequest = {
                    ExecutionUiBridge.submitResponse(null)
                    onDismissed()
                },
                title = { Text(current.prompt) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        current.options.forEachIndexed { index, option ->
                            if (index > 0) HorizontalDivider()
                            ListItem(
                                headlineContent = { Text(option) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        ExecutionUiBridge.submitResponse(option)
                                        onDismissed()
                                    }
                            )
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = {
                        ExecutionUiBridge.submitResponse(null)
                        onDismissed()
                    }) {
                        Text(strings.cancel)
                    }
                }
            )
        }

        is InteractivePrompt.AlertMessage -> {
            AlertDialog(
                onDismissRequest = {
                    ExecutionUiBridge.submitResponse("ok")
                    onDismissed()
                },
                title = { Text(current.title) },
                text = {
                    Text(
                        text = current.message,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        ExecutionUiBridge.submitResponse("ok")
                        onDismissed()
                    }) {
                        Text(strings.ok)
                    }
                }
            )
        }

        is InteractivePrompt.NfcScan -> {
            AlertDialog(
                onDismissRequest = {
                    ExecutionUiBridge.submitResponse(null)
                    onDismissed()
                },
                title = { Text(if (strings.isRu) "Сканирование NFC" else "Scan NFC Tag") },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            color = Color(0xFFEC4899).copy(alpha = 0.16f),
                            shape = CircleShape,
                            modifier = Modifier.size(72.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.Nfc,
                                    contentDescription = null,
                                    tint = Color(0xFFEC4899),
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = current.prompt,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = {
                        ExecutionUiBridge.submitResponse(null)
                        onDismissed()
                    }) {
                        Text(strings.cancel)
                    }
                }
            )
        }

        is InteractivePrompt.NfcWrite -> {
            AlertDialog(
                onDismissRequest = {
                    ExecutionUiBridge.submitResponse(null)
                    onDismissed()
                },
                title = { Text(if (strings.isRu) "Запись на NFC-метку" else "Write NFC Tag") },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            color = Color(0xFF3B5BDB).copy(alpha = 0.16f),
                            shape = CircleShape,
                            modifier = Modifier.size(72.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.Nfc,
                                    contentDescription = null,
                                    tint = Color(0xFF3B5BDB),
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = current.prompt,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = current.content.take(100),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = {
                        ExecutionUiBridge.submitResponse(null)
                        onDismissed()
                    }) {
                        Text(strings.cancel)
                    }
                }
            )
        }

        null -> Unit
    }
}
