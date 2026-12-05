package com.flowshortcuts.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.flowshortcuts.app.BuildConfig
import com.flowshortcuts.app.system.OtaState
import com.flowshortcuts.app.system.OtaUpdateInfo
import com.flowshortcuts.app.ui.UiStrings
import java.io.File
import java.util.Locale

@Composable
fun OtaUpdateDialog(
    otaState: OtaState,
    otaUrl: String,
    otaAutoCheck: Boolean,
    canInstallPackages: Boolean,
    strings: UiStrings,
    onToggleAutoCheck: (Boolean) -> Unit,
    onCheckNow: (String) -> Unit,
    onDownloadAndInstall: (OtaUpdateInfo) -> Unit,
    onLaunchInstaller: (File) -> Unit,
    onDismiss: () -> Unit
) {
    val isRu = strings.isRu
    val context = LocalContext.current
    val hasConfiguredSource = otaUrl.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(if (isRu) "Обновление приложения" else "App Updates")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isRu) "Текущая версия:" else "Installed version:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "v${BuildConfig.VERSION_NAME} (#${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                when (otaState) {
                    is OtaState.Idle -> {
                        Text(
                            text = if (!hasConfiguredSource) {
                                if (isRu) "Официальный облачный репозиторий обновлений ещё не привязан к этой сборке."
                                else "Official cloud update repository is not linked to this build yet."
                            } else {
                                if (isRu) "Нажмите «Проверить обновления», чтобы загрузить последнюю версию по интернету."
                                else "Tap Check for Updates to download the latest version over the internet."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    is OtaState.Checking -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text(if (isRu) "Проверяем наличие обновлений…" else "Checking for updates…")
                        }
                    }

                    is OtaState.UpToDate -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, null, tint = Color(0xFF16A34A), modifier = Modifier.size(20.dp))
                            Text(
                                text = if (isRu) "У вас установлена актуальная версия!"
                                else "You are on the latest version!",
                                color = Color(0xFF16A34A),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    is OtaState.Available -> {
                        val info = otaState.info
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (isRu) "Доступна версия v${info.versionName} (#${info.versionCode})"
                                    else "New version v${info.versionName} (#${info.versionCode}) available",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (info.changelog.isNotBlank()) {
                                    Text(
                                        text = info.changelog,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Button(
                                    onClick = { onDownloadAndInstall(info) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.CloudDownload, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isRu) "Скачать и установить" else "Download & Install")
                                }
                            }
                        }
                    }

                    is OtaState.Downloading -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val mbDone = otaState.downloadedBytes / (1024f * 1024f)
                            val label = if (otaState.progressPct >= 0) {
                                String.format(Locale.US, "%d%% (%.1f MB)", otaState.progressPct, mbDone)
                            } else {
                                String.format(Locale.US, "%.1f MB", mbDone)
                            }
                            Text(
                                text = if (isRu) "Загрузка обновления: $label" else "Downloading update: $label",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                            if (otaState.progressPct >= 0) {
                                LinearProgressIndicator(
                                    progress = { otaState.progressPct / 100f },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }

                    is OtaState.ReadyToInstall -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (isRu) "Обновление v${otaState.info.versionName} готово к установке!"
                                else "Update v${otaState.info.versionName} is ready to install!",
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF16A34A)
                            )
                            if (!canInstallPackages && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                OutlinedButton(
                                    onClick = {
                                        context.startActivity(
                                            Intent(
                                                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                                Uri.parse("package:${context.packageName}")
                                            )
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(if (isRu) "Разрешить установку обновлений" else "Allow Installing Updates")
                                }
                            }
                            Button(
                                onClick = { onLaunchInstaller(otaState.apkFile) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (isRu) "Установить обновление" else "Install Update")
                            }
                        }
                    }

                    is OtaState.Error -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.WarningAmber, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                            Text(
                                text = otaState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                HorizontalDivider()

                FilterChip(
                    selected = otaAutoCheck,
                    onClick = { onToggleAutoCheck(!otaAutoCheck) },
                    label = {
                        Text(
                            if (isRu) "Проверять обновления при запуске"
                            else "Check for updates automatically"
                        )
                    }
                )
            }
        },
        confirmButton = {
            Button(
                enabled = hasConfiguredSource && otaState !is OtaState.Checking && otaState !is OtaState.Downloading,
                onClick = { onCheckNow(otaUrl) }
            ) {
                Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isRu) "Проверить" else "Check Now")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.close)
            }
        }
    )
}
