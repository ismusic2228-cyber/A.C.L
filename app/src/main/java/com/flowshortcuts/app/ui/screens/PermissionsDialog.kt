package com.flowshortcuts.app.ui.screens

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.nfc.NfcAdapter
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.flowshortcuts.app.data.AppLanguage
import com.flowshortcuts.app.system.AppMonitorAccessibilityService
import com.flowshortcuts.app.ui.UiStrings

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PermissionsDialog(
    currentLanguage: AppLanguage,
    strings: UiStrings,
    onChangeLanguage: (AppLanguage) -> Unit,
    onRequestRuntimePermissions: () -> Unit,
    onOpenGuide: () -> Unit = {},
    onOpenOtaUpdates: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    val canWriteSettings = Settings.System.canWrite(context)
    val dndGranted = nm.isNotificationPolicyAccessGranted
    val accessibilityEnabled = AppMonitorAccessibilityService.instance != null
    val ignoringBattery = pm.isIgnoringBatteryOptimizations(context.packageName)
    val exactAlarmGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.canScheduleExactAlarms() else true
    val canDrawOverlays = Settings.canDrawOverlays(context)
    val locationGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    val callPhoneGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) ==
        PackageManager.PERMISSION_GRANTED
    val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    } else true
    val tunnelPermissions = listOf(
        "org.amnezia.awg.permission.CONTROL_TUNNELS",
        "com.wireguard.android.permission.CONTROL_TUNNELS"
    ).filter { perm -> runCatching { context.packageManager.getPermissionInfo(perm, 0) }.isSuccess }
    val tunnelsGranted = tunnelPermissions.isEmpty() || tunnelPermissions.all { perm ->
        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.permissions) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (strings.isRu) "Язык интерфейса" else "App Language",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = currentLanguage == AppLanguage.SYSTEM,
                        onClick = { onChangeLanguage(AppLanguage.SYSTEM) },
                        label = { Text(if (strings.isRu) "Система" else "System") }
                    )
                    FilterChip(
                        selected = currentLanguage == AppLanguage.RUSSIAN,
                        onClick = { onChangeLanguage(AppLanguage.RUSSIAN) },
                        label = { Text("Русский") }
                    )
                    FilterChip(
                        selected = currentLanguage == AppLanguage.ENGLISH,
                        onClick = { onChangeLanguage(AppLanguage.ENGLISH) },
                        label = { Text("English") }
                    )
                }

                OutlinedButton(
                    onClick = onOpenGuide,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (strings.isRu) "Открыть путеводитель по возможностям" else "Open A.C.L Features Guide")
                }

                OutlinedButton(
                    onClick = onOpenOtaUpdates,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (strings.isRu) "Обновление по воздуху (OTA)" else "Over-The-Air Update (OTA)")
                }

                HorizontalDivider()

                PermissionRow(
                    title = if (strings.isRu) "Уведомления, геолокация и звонки" else "Notifications, Location & Phone Calls",
                    granted = notifGranted && locationGranted && callPhoneGranted && tunnelsGranted,
                    strings = strings,
                    onClick = onRequestRuntimePermissions
                )

                if (tunnelPermissions.isNotEmpty()) {
                    PermissionRow(
                        title = if (strings.isRu) "Управление туннелями VPN (AmneziaWG / WireGuard)" else "Control VPN Tunnels (AmneziaWG / WireGuard)",
                        granted = tunnelsGranted,
                        strings = strings,
                        onClick = onRequestRuntimePermissions
                    )
                }

                PermissionRow(
                    title = if (strings.isRu) "Изменение системных настроек (Яркость)" else "Modify System Settings (Brightness)",
                    granted = canWriteSettings,
                    strings = strings,
                    onClick = {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                                Uri.parse("package:${context.packageName}")
                            )
                        )
                    }
                )

                PermissionRow(
                    title = if (strings.isRu) "Доступ к «Не беспокоить» (DND)" else "Do Not Disturb Access",
                    granted = dndGranted,
                    strings = strings,
                    onClick = {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                    }
                )

                PermissionRow(
                    title = if (strings.isRu) "Спец. возможности (Запуск приложений / Скриншот)" else "Accessibility (App Triggers / Screenshot)",
                    granted = accessibilityEnabled,
                    strings = strings,
                    onClick = {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    }
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    PermissionRow(
                        title = if (strings.isRu) "Точные будильники (Триггеры по времени)" else "Exact Alarms (Time Triggers)",
                        granted = exactAlarmGranted,
                        strings = strings,
                        onClick = {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                    Uri.parse("package:${context.packageName}")
                                )
                            )
                        }
                    )
                }

                PermissionRow(
                    title = if (strings.isRu) "Поверх других окон (Автозвонки и запуск из фона)" else "Display Over Other Apps (Background Launch)",
                    granted = canDrawOverlays,
                    strings = strings,
                    onClick = {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                        )
                    }
                )

                PermissionRow(
                    title = if (strings.isRu) "Работа в фоне (Без ограничений батареи)" else "Ignore Battery Optimizations",
                    granted = ignoringBattery,
                    strings = strings,
                    onClick = {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                Uri.parse("package:${context.packageName}")
                            )
                        )
                    }
                )

                val canInstallUnknown = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.packageManager.canRequestPackageInstalls()
                } else true
                PermissionRow(
                    title = if (strings.isRu) "Установка обновлений по воздуху (OTA APK)" else "Install OTA Updates (Unknown Apps)",
                    granted = canInstallUnknown,
                    strings = strings,
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:${context.packageName}")
                                )
                            )
                        }
                    }
                )

                val nfcAdapter = NfcAdapter.getDefaultAdapter(context)
                if (nfcAdapter != null) {
                    PermissionRow(
                        title = if (strings.isRu) "Модуль NFC (сканирование и запись)" else "NFC Adapter (Scan & Write)",
                        granted = nfcAdapter.isEnabled,
                        strings = strings,
                        onClick = {
                            context.startActivity(Intent(Settings.ACTION_NFC_SETTINGS))
                        }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings.close) }
        }
    )
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    strings: UiStrings,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = if (granted) {
                    if (strings.isRu) "Разрешено" else "Granted"
                } else {
                    if (strings.isRu) "Требуется настройка" else "Action needed"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (granted) Color(0xFF16A34A) else MaterialTheme.colorScheme.error
            )
        }
        OutlinedButton(onClick = onClick) {
            Text(if (strings.isRu) "Открыть" else "Open")
        }
    }
}
