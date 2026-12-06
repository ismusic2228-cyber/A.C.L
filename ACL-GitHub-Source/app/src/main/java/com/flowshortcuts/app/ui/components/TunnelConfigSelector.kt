package com.flowshortcuts.app.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.flowshortcuts.app.FlowShortcutsApp
import com.flowshortcuts.app.system.AppMonitorAccessibilityService
import com.flowshortcuts.app.system.SystemIntegrationHelper
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TunnelConfigSelector(
    targetPackage: String,
    value: String,
    label: String,
    isRu: Boolean,
    onValueChange: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val effectivePkg = targetPackage.trim()

    val allTunnels by FlowShortcutsApp.instance.repository.discoveredTunnels.collectAsState()
    val pkgTunnels = if (effectivePkg.isNotEmpty()) {
        allTunnels[effectivePkg].orEmpty()
    } else {
        allTunnels.values.flatten().distinct()
    }

    var isScanning by remember { mutableStateOf(false) }
    var scanStatus by remember { mutableStateOf<String?>(null) }

    val confPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            val names = uris.mapNotNull { extractTunnelNameFromUri(context, it) }
            if (names.isNotEmpty()) {
                FlowShortcutsApp.instance.repository.addDiscoveredTunnels(effectivePkg, names)
                onValueChange(names.first())
                scanStatus = if (isRu) {
                    "Добавлено конфигов: ${names.size}"
                } else {
                    "Added ${names.size} config(s)"
                }
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            leadingIcon = { Icon(Icons.Rounded.VpnKey, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (pkgTunnels.isNotEmpty()) {
            Text(
                text = if (isRu) "Обнаруженные конфиги (нажмите для выбора):" else "Detected tunnel configs:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                pkgTunnels.forEach { tunnel ->
                    val selected = value.equals(tunnel, ignoreCase = false)
                    FilterChip(
                        selected = selected,
                        onClick = { onValueChange(tunnel) },
                        leadingIcon = if (selected) {
                            { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        label = { Text(tunnel) }
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                enabled = !isScanning && effectivePkg.isNotEmpty(),
                onClick = {
                    if (AppMonitorAccessibilityService.instance == null) {
                        scanStatus = if (isRu) {
                            "Включите Спец. возможности (A.C.L), чтобы считать список из VPN"
                        } else {
                            "Enable Accessibility Service (A.C.L) to auto-detect configs"
                        }
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    } else {
                        isScanning = true
                        scanStatus = null
                        scope.launch {
                            val found = SystemIntegrationHelper.scanVpnTunnelsFromApp(context, effectivePkg)
                            isScanning = false
                            if (found.isNotEmpty()) {
                                if (value.isBlank()) onValueChange(found.first())
                                scanStatus = if (isRu) {
                                    "Найдено конфигов: ${found.size}"
                                } else {
                                    "Detected ${found.size} config(s)"
                                }
                            } else {
                                scanStatus = if (isRu) {
                                    "Конфиги на экране не найдены. Выберите .conf файл или введите имя вручную."
                                } else {
                                    "No configs detected on screen. Pick a .conf file or type the name."
                                }
                            }
                        }
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                if (isScanning) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                } else {
                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (isRu) "Найти конфиги" else "Detect Configs",
                    maxLines = 1
                )
            }

            OutlinedButton(
                onClick = { confPickerLauncher.launch(arrayOf("*/*")) },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (isRu) "Из .conf файла" else "From .conf",
                    maxLines = 1
                )
            }
        }

        if (!scanStatus.isNullOrBlank()) {
            Text(
                text = scanStatus!!,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun extractTunnelNameFromUri(context: Context, uri: Uri): String? {
    val rawName = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
        ?: uri.lastPathSegment
        ?: return null
    val fileName = rawName.substringAfterLast('/')
    return fileName.removeSuffix(".conf").removeSuffix(".CONF").trim().ifEmpty { null }
}
