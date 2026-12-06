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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.flowshortcuts.app.data.AppLanguage
import com.flowshortcuts.app.domain.catalog.ActionCatalog
import com.flowshortcuts.app.system.AppMonitorAccessibilityService
import com.flowshortcuts.app.system.SystemIntegrationHelper
import com.flowshortcuts.app.ui.ShortcutIcons
import com.flowshortcuts.app.ui.UiStrings
import com.flowshortcuts.app.ui.theme.LiquidGlassCard
import com.flowshortcuts.app.ui.theme.LiquidGlassPillSurface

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
    val dark = isSystemInDarkTheme()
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
    val btGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
    } else true
    val vpnStatus = remember(accessibilityEnabled) {
        SystemIntegrationHelper.getUniversalVpnControlStatus(context)
    }
    val tunnelsGranted = vpnStatus.missingTunnelPermissions.isEmpty()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LiquidGlassCard(
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .heightIn(max = 700.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = strings.permissions,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (strings.isRu) "Язык, обновления и доступы" else "Language, updates & permissions",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    LiquidGlassPillSurface(
                        shape = CircleShape,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable { onDismiss() }
                    ) {
                        Box(modifier = Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = strings.close,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Scrollable settings content
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Language selector card
                    GlassSectionCard(dark = dark) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Translate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (strings.isRu) "Язык интерфейса" else "App Language",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                AppLanguage.SYSTEM to (if (strings.isRu) "Система" else "System"),
                                AppLanguage.RUSSIAN to "Русский",
                                AppLanguage.ENGLISH to "English"
                            ).forEach { (lang, label) ->
                                val selected = currentLanguage == lang
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (dark) 0.45f else 0.7f)
                                    },
                                    border = if (!selected) {
                                        BorderStroke(1.dp, Color.White.copy(alpha = if (dark) 0.14f else 0.7f))
                                    } else null,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onChangeLanguage(lang) }
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Quick links & tools card
                    GlassSectionCard(dark = dark) {
                        GlassMenuActionRow(
                            icon = Icons.Rounded.AutoAwesome,
                            iconTint = Color(0xFF8B5CF6),
                            title = if (strings.isRu) "Путеводитель по возможностям" else "A.C.L Features Guide",
                            subtitle = if (strings.isRu) "Обзор всех ${ActionCatalog.all.size} блоков и 18 триггеров" else "Tour of ${ActionCatalog.all.size} actions & 18 triggers",
                            onClick = onOpenGuide
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                        )
                        GlassMenuActionRow(
                            icon = Icons.Rounded.SystemUpdate,
                            iconTint = Color(0xFF0EA5E9),
                            title = if (strings.isRu) "Обновление по воздуху (OTA)" else "Over-The-Air Update (OTA)",
                            subtitle = if (strings.isRu) "Проверка новых версий на GitHub" else "Check GitHub Releases for updates",
                            onClick = onOpenOtaUpdates
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                        )
                        GlassMenuActionRow(
                            icon = ShortcutIcons.telegramIcon,
                            iconTint = Color(0xFF26A5E4),
                            title = if (strings.isRu) "Telegram-канал @itfish54" else "Telegram Channel @itfish54",
                            subtitle = if (strings.isRu) "Новости проекта и готовые сценарии" else "Updates & community scripts",
                            onClick = {
                                val tgIntent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://t.me/itfish54")
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                runCatching { context.startActivity(tgIntent) }
                            }
                        )
                    }

                    Text(
                        text = if (strings.isRu) "Системные разрешения" else "System Permissions",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 2.dp, start = 4.dp)
                    )

                    GlassPermissionRow(
                        icon = Icons.Rounded.NotificationsActive,
                        title = if (strings.isRu) "Уведомления, Bluetooth, геолокация и звонки" else "Notifications, Bluetooth, Location & Calls",
                        granted = notifGranted && btGranted && locationGranted && callPhoneGranted && tunnelsGranted,
                        strings = strings,
                        dark = dark,
                        onClick = onRequestRuntimePermissions
                    )

                    val vpnAppNames = vpnStatus.installedVpnApps.take(4).joinToString(", ") { it.label }
                    val vpnSubtitle = when {
                        !tunnelsGranted -> if (strings.isRu) {
                            "Требуется выдать доступ к туннелям ($vpnAppNames)"
                        } else {
                            "Grant tunnel control permission ($vpnAppNames)"
                        }
                        !vpnStatus.accessibilityEnabled -> if (strings.isRu) {
                            "Включите Спец. возможности для авто-управления любым VPN"
                        } else {
                            "Enable Accessibility Service for universal VPN automation"
                        }
                        vpnAppNames.isNotEmpty() -> if (strings.isRu) {
                            "Готово для любых VPN ($vpnAppNames)"
                        } else {
                            "Ready for all VPN apps ($vpnAppNames)"
                        }
                        else -> if (strings.isRu) {
                            "Готово: плитка шторки, Broadcast и авто-нажатие"
                        } else {
                            "Ready: Quick Tile, Broadcast & Auto-tap"
                        }
                    }
                    GlassPermissionRow(
                        icon = Icons.Rounded.VpnKey,
                        title = if (strings.isRu) "Универсальное управление VPN" else "Universal VPN Control",
                        subtitle = vpnSubtitle,
                        granted = vpnStatus.isReady,
                        strings = strings,
                        dark = dark,
                        onClick = {
                            when {
                                !tunnelsGranted -> onRequestRuntimePermissions()
                                !vpnStatus.accessibilityEnabled -> context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                                else -> context.startActivity(Intent(Settings.ACTION_VPN_SETTINGS))
                            }
                        }
                    )

                    GlassPermissionRow(
                        icon = Icons.Rounded.Brightness6,
                        title = if (strings.isRu) "Изменение системных настроек (Яркость)" else "Modify System Settings (Brightness)",
                        granted = canWriteSettings,
                        strings = strings,
                        dark = dark,
                        onClick = {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_WRITE_SETTINGS,
                                    Uri.parse("package:${context.packageName}")
                                )
                            )
                        }
                    )

                    GlassPermissionRow(
                        icon = Icons.Rounded.DoNotDisturbOn,
                        title = if (strings.isRu) "Доступ к «Не беспокоить» (DND)" else "Do Not Disturb Access",
                        granted = dndGranted,
                        strings = strings,
                        dark = dark,
                        onClick = {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                        }
                    )

                    GlassPermissionRow(
                        icon = Icons.Rounded.AccessibilityNew,
                        title = if (strings.isRu) "Спец. возможности (Запуск приложений / Скриншот)" else "Accessibility (App Triggers / Screenshot)",
                        granted = accessibilityEnabled,
                        strings = strings,
                        dark = dark,
                        onClick = {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }
                    )

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        GlassPermissionRow(
                            icon = Icons.Rounded.Alarm,
                            title = if (strings.isRu) "Точные будильники (Триггеры по времени)" else "Exact Alarms (Time Triggers)",
                            granted = exactAlarmGranted,
                            strings = strings,
                            dark = dark,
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

                    GlassPermissionRow(
                        icon = Icons.Rounded.Layers,
                        title = if (strings.isRu) "Поверх других окон (Автозвонки и запуск из фона)" else "Display Over Other Apps (Background Launch)",
                        granted = canDrawOverlays,
                        strings = strings,
                        dark = dark,
                        onClick = {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                )
                            )
                        }
                    )

                    GlassPermissionRow(
                        icon = Icons.Rounded.BatteryChargingFull,
                        title = if (strings.isRu) "Работа в фоне (Без ограничений батареи)" else "Ignore Battery Optimizations",
                        granted = ignoringBattery,
                        strings = strings,
                        dark = dark,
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
                    GlassPermissionRow(
                        icon = Icons.Rounded.SystemUpdate,
                        title = if (strings.isRu) "Установка обновлений по воздуху (OTA APK)" else "Install OTA Updates (Unknown Apps)",
                        granted = canInstallUnknown,
                        strings = strings,
                        dark = dark,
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
                        GlassPermissionRow(
                            icon = Icons.Rounded.Nfc,
                            title = if (strings.isRu) "Модуль NFC (сканирование и запись)" else "NFC Adapter (Scan & Write)",
                            granted = nfcAdapter.isEnabled,
                            strings = strings,
                            dark = dark,
                            onClick = {
                                context.startActivity(Intent(Settings.ACTION_NFC_SETTINGS))
                            }
                        )
                    }
                }

                // Bottom Liquid Glass action button
                LiquidGlassPillSurface(
                    shape = CircleShape,
                    tintColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .clip(CircleShape)
                        .clickable { onDismiss() }
                ) {
                    Box(modifier = Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = strings.close,
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassSectionCard(
    dark: Boolean,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (dark) Color(0xFF1A233A).copy(alpha = 0.65f) else Color.White.copy(alpha = 0.62f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = if (dark) 0.16f else 0.85f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun GlassMenuActionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconTint.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(19.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun GlassPermissionRow(
    icon: ImageVector,
    title: String,
    granted: Boolean,
    strings: UiStrings,
    dark: Boolean,
    subtitle: String? = null,
    onClick: () -> Unit
) {
    val accent = if (granted) Color(0xFF16A34A) else MaterialTheme.colorScheme.error
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (dark) Color(0xFF1A233A).copy(alpha = 0.56f) else Color.White.copy(alpha = 0.58f),
        border = BorderStroke(
            1.dp,
            if (granted) Color.White.copy(alpha = if (dark) 0.14f else 0.85f)
            else MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (granted) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = if (granted) {
                            if (strings.isRu) "Разрешено" else "Granted"
                        } else {
                            if (strings.isRu) "Требуется настройка" else "Action needed"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = accent
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = if (dark) 0.22f else 0.12f)
            ) {
                Text(
                    text = if (strings.isRu) "Открыть" else "Open",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}
