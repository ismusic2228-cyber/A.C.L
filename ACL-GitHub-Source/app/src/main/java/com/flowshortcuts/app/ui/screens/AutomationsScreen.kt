package com.flowshortcuts.app.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.nfc.NfcAdapter
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NetworkCell
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.flowshortcuts.app.domain.catalog.ActionCatalog
import com.flowshortcuts.app.domain.model.ActionStep
import com.flowshortcuts.app.domain.model.ActionType
import com.flowshortcuts.app.domain.model.AutomationRule
import com.flowshortcuts.app.domain.model.BatteryComparison
import com.flowshortcuts.app.domain.model.ExtraCondition
import com.flowshortcuts.app.domain.model.RingerModeType
import com.flowshortcuts.app.domain.model.ScreenEventType
import com.flowshortcuts.app.domain.model.Shortcut
import com.flowshortcuts.app.domain.model.TriggerConfig
import com.flowshortcuts.app.domain.model.VolumeStream
import com.flowshortcuts.app.system.AppMonitorAccessibilityService
import com.flowshortcuts.app.system.InstalledAppInfo
import com.flowshortcuts.app.system.NfcTagScanResult
import com.flowshortcuts.app.system.PairedBluetoothInfo
import com.flowshortcuts.app.system.SystemIntegrationHelper
import com.flowshortcuts.app.ui.UiStrings
import com.flowshortcuts.app.ui.components.TunnelConfigSelector
import com.flowshortcuts.app.ui.theme.LiquidGlassCard
import com.flowshortcuts.app.ui.theme.LiquidGlassPillSurface
import java.util.Locale

private enum class TriggerKind {
    APP_OPENED,
    WIFI,
    VOLUME,
    BLUETOOTH,
    TIME,
    BATTERY,
    CHARGER,
    RINGER,
    DND,
    HEADSET,
    SCREEN,
    AIRPLANE,
    POWER_SAVER,
    MOBILE_DATA,
    SHAKE,
    NFC,
    GEOFENCE,
    BOOT
}

private enum class QuickThenKind {
    VPN_CONNECT,
    CALL_NUMBER,
    CONNECT_BLUETOOTH,
    SET_RINGER_MODE,
    SET_VOLUME,
    SET_DND,
    SET_BRIGHTNESS,
    MEDIA_CONTROL,
    OPEN_APP,
    OPEN_URL,
    SHOW_NOTIFICATION,
    CUSTOM_ACTION,
    EXISTING_SHORTCUT
}

private data class BuilderPreset(
    val triggerKind: TriggerKind,
    val thenKind: QuickThenKind,
    val defaultHour: String = "16",
    val defaultMinute: String = "38",
    val defaultBattery: String = "20",
    val defaultVolMin: String = "50",
    val defaultVolMax: String = "60"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutomationsScreen(
    automations: List<AutomationRule>,
    shortcuts: List<Shortcut>,
    lastScannedNfcTag: NfcTagScanResult?,
    strings: UiStrings,
    onSaveRule: (AutomationRule) -> Unit,
    onCreateRuleWithNewShortcut: (Shortcut, AutomationRule) -> Unit,
    onDeleteRule: (AutomationRule) -> Unit,
    onTestShortcut: (Shortcut) -> Unit,
    onEditShortcut: (Shortcut) -> Unit,
    onRequestRuntimePermissions: () -> Unit
) {
    var activePreset by remember { mutableStateOf<BuilderPreset?>(null) }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                ),
                title = { Text(strings.tabAutomation, fontWeight = FontWeight.Bold) }
            )
        },
        floatingActionButton = {
            LiquidGlassPillSurface(
                shape = CircleShape,
                tintColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(bottom = 84.dp)
                    .size(58.dp)
                    .clip(CircleShape)
                    .clickable {
                        activePreset = BuilderPreset(TriggerKind.WIFI, QuickThenKind.VPN_CONNECT)
                    }
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Add, contentDescription = strings.newAutomation, tint = Color.White, modifier = Modifier.size(28.dp))
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = if (strings.isRu) "Быстрые сценарии (в 2 нажатия)" else "Quick Automation Recipes",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RecipeCard(
                        icon = Icons.Rounded.Nfc,
                        color = Color(0xFFEC4899),
                        title = if (strings.isRu) "NFC-метка → Действие" else "NFC Tag → Action",
                        subtitle = if (strings.isRu) "Приложите метку → запуск VPN, звонка или света" else "Tap NFC tag → launch VPN, call, or toggle",
                        onClick = {
                            activePreset = BuilderPreset(TriggerKind.NFC, QuickThenKind.VPN_CONNECT)
                        }
                    )
                    RecipeCard(
                        icon = Icons.Rounded.Wifi,
                        color = Color(0xFF0284C7),
                        title = if (strings.isRu) "Wi-Fi точка → Действие" else "Wi-Fi SSID → Action",
                        subtitle = if (strings.isRu) "При подключении к сети → звонок / VPN / звук" else "On Wi-Fi connect → call, VPN, or mute",
                        onClick = {
                            activePreset = BuilderPreset(TriggerKind.WIFI, QuickThenKind.SET_RINGER_MODE)
                        }
                    )
                    RecipeCard(
                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                        color = Color(0xFF2563EB),
                        title = if (strings.isRu) "Громкость 50–60% → Колонка" else "Volume 50–60% → Speaker",
                        subtitle = if (strings.isRu) "Подключиться к Bluetooth при нужной громкости" else "Connect Bluetooth speaker in volume range",
                        onClick = {
                            activePreset = BuilderPreset(TriggerKind.VOLUME, QuickThenKind.CONNECT_BLUETOOTH)
                        }
                    )
                    RecipeCard(
                        icon = Icons.Rounded.VpnKey,
                        color = Color(0xFF0EA5E9),
                        title = if (strings.isRu) "Приложение → VPN" else "App → Auto VPN",
                        subtitle = if (strings.isRu) "Напр. YouTube открыт → включить VPN" else "e.g. YouTube opens → turn on VPN",
                        onClick = {
                            activePreset = BuilderPreset(TriggerKind.APP_OPENED, QuickThenKind.VPN_CONNECT)
                        }
                    )
                    RecipeCard(
                        icon = Icons.Rounded.Call,
                        color = Color(0xFF16A34A),
                        title = if (strings.isRu) "Время → Звонок" else "Time → Call Number",
                        subtitle = if (strings.isRu) "Напр. в 16:38 позвонить на номер" else "e.g. at 16:38 call a number",
                        onClick = {
                            activePreset = BuilderPreset(TriggerKind.TIME, QuickThenKind.CALL_NUMBER)
                        }
                    )
                    RecipeCard(
                        icon = Icons.Rounded.Headphones,
                        color = Color(0xFF8B5CF6),
                        title = if (strings.isRu) "Наушники → Плеер" else "Headset → Media",
                        subtitle = if (strings.isRu) "При подключении наушников включить музыку" else "Play media when headset plugged",
                        onClick = {
                            activePreset = BuilderPreset(TriggerKind.HEADSET, QuickThenKind.MEDIA_CONTROL)
                        }
                    )
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (strings.isRu) "Мои правила (${automations.size})" else "My Rules (${automations.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            if (automations.isEmpty()) {
                item {
                    LiquidGlassCard(
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = strings.emptyAutomations,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                items(automations, key = { it.id }) { rule ->
                    val targetShortcut = shortcuts.firstOrNull { it.id == rule.shortcutId }
                    AutomationRuleCard(
                        rule = rule,
                        targetShortcut = targetShortcut,
                        strings = strings,
                        onToggleEnabled = { onSaveRule(rule.copy(enabled = it)) },
                        onToggleAsk = { onSaveRule(rule.copy(askBeforeRunning = it)) },
                        onToggleRevert = { onSaveRule(rule.copy(revertWhenInactive = it)) },
                        onTest = { targetShortcut?.let(onTestShortcut) },
                        onEditSteps = { targetShortcut?.let(onEditShortcut) },
                        onDelete = { onDeleteRule(rule) },
                        onRequestRuntimePermissions = onRequestRuntimePermissions
                    )
                }
            }
        }
    }

    activePreset?.let { preset ->
        AutomationConstructorSheet(
            preset = preset,
            shortcuts = shortcuts,
            lastScannedNfcTag = lastScannedNfcTag,
            strings = strings,
            onRequestRuntimePermissions = onRequestRuntimePermissions,
            onSaveExistingShortcutRule = { rule ->
                onSaveRule(rule)
                activePreset = null
            },
            onCreateShortcutAndRule = { newShortcut, newRule ->
                onCreateRuleWithNewShortcut(newShortcut, newRule)
                activePreset = null
            },
            onDismiss = { activePreset = null }
        )
    }
}

@Composable
private fun RecipeCard(
    icon: ImageVector,
    color: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    LiquidGlassCard(
        modifier = Modifier.width(215.dp),
        shape = RoundedCornerShape(22.dp),
        tintColor = color,
        elevation = 6.dp,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                color = Color.White.copy(alpha = 0.28f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
            Text(title, color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 2
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AutomationRuleCard(
    rule: AutomationRule,
    targetShortcut: Shortcut?,
    strings: UiStrings,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleAsk: (Boolean) -> Unit,
    onToggleRevert: (Boolean) -> Unit,
    onTest: () -> Unit,
    onEditSteps: () -> Unit,
    onDelete: () -> Unit,
    onRequestRuntimePermissions: () -> Unit
) {
    val context = LocalContext.current
    val (icon, color, description) = describeTrigger(rule.trigger, strings.isRu)
    val permissionHint = remember(rule, targetShortcut) {
        detectMissingPermission(context, rule, targetShortcut, strings.isRu)
    }

    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        elevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    color = color,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = rule.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${if (strings.isRu) "ЕСЛИ:" else "IF:"} $description",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (rule.extraConditions.isNotEmpty()) {
                        Text(
                            text = "${if (strings.isRu) "И:" else "AND:"} ${rule.extraConditions.joinToString("; ") { describeExtraCondition(it, strings.isRu) }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    if (rule.exceptConditions.isNotEmpty()) {
                        Text(
                            text = "${if (strings.isRu) "КРОМЕ:" else "EXCEPT:"} ${rule.exceptConditions.joinToString("; ") { describeExtraCondition(it, strings.isRu) }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Text(
                        text = "${if (strings.isRu) "ТО:" else "THEN:"} ${targetShortcut?.name ?: (if (strings.isRu) "Команда удалена" else "Deleted")}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Switch(checked = rule.enabled, onCheckedChange = onToggleEnabled)
            }

            if (permissionHint != null) {
                AssistChip(
                    onClick = { permissionHint.openSettings(context, onRequestRuntimePermissions) },
                    leadingIcon = {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = Color(0xFFD97706))
                    },
                    label = { Text(permissionHint.label) },
                    colors = AssistChipDefaults.assistChipColors(containerColor = Color(0xFFFEF3C7))
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.Center
            ) {
                FilterChip(
                    selected = rule.askBeforeRunning,
                    onClick = { onToggleAsk(!rule.askBeforeRunning) },
                    label = { Text(if (strings.isRu) "Спрашивать" else "Ask first") }
                )
                FilterChip(
                    selected = rule.revertWhenInactive,
                    onClick = { onToggleRevert(!rule.revertWhenInactive) },
                    label = { Text(if (strings.isRu) "Авто-откат" else "Auto-revert") }
                )
                if (targetShortcut != null) {
                    AssistChip(
                        onClick = onTest,
                        leadingIcon = { Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (strings.isRu) "Тест" else "Test") }
                    )
                    AssistChip(
                        onClick = onEditSteps,
                        leadingIcon = { Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (strings.isRu) "Шаги" else "Steps") }
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.Delete, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

private data class MissingPermissionHint(
    val label: String,
    val openSettings: (Context, () -> Unit) -> Unit
)

private fun detectMissingPermission(
    context: Context,
    rule: AutomationRule,
    shortcut: Shortcut?,
    isRu: Boolean
): MissingPermissionHint? {
    val allExtraAndExceptions = rule.extraConditions + rule.exceptConditions
    val needsAccessibility = rule.trigger is TriggerConfig.AppOpened ||
        allExtraAndExceptions.any { it is ExtraCondition.ForegroundApp } ||
        shortcut?.steps?.any {
            it.type == ActionType.CONTROL_VPN ||
                it.type == ActionType.CLICK_UI_TEXT ||
                it.type == ActionType.ACCESSIBILITY_ACTION
        } == true

    if (needsAccessibility && AppMonitorAccessibilityService.instance == null) {
        return MissingPermissionHint(
            label = if (isRu) "Включить Спец. возможности" else "Enable Accessibility Service",
            openSettings = { ctx, _ -> ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        )
    }

    val vpnStep = shortcut?.steps?.firstOrNull {
        it.type == ActionType.CONTROL_VPN && it.parameters["mode"] == "WIREGUARD_TUNNEL"
    }
    if (vpnStep != null) {
        val pkg = vpnStep.parameters["packageName"].orEmpty()
        val matchingPerms = SystemIntegrationHelper.getDeclaredVpnTunnelPermissions(context).filter { perm ->
            pkg.isBlank() || perm.startsWith(pkg, ignoreCase = true) ||
                (pkg.contains("wireguard", ignoreCase = true) && perm.contains("wireguard", ignoreCase = true)) ||
                (pkg.contains("amnezia", ignoreCase = true) && perm.contains("amnezia", ignoreCase = true))
        }
        val missingAny = matchingPerms.any { perm ->
            ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED
        }
        if (missingAny) {
            return MissingPermissionHint(
                label = if (isRu) "Выдать разрешение на управление VPN" else "Grant VPN Control permission",
                openSettings = { _, req -> req() }
            )
        }
    }

    val needsLocation = (rule.trigger is TriggerConfig.WifiState && rule.trigger.ssidFilter.isNotBlank()) ||
        allExtraAndExceptions.any { it is ExtraCondition.WifiRequired && it.ssidFilter.isNotBlank() } ||
        rule.trigger is TriggerConfig.Geofence
    if (needsLocation &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED
    ) {
        return MissingPermissionHint(
            label = if (isRu) "Разрешить геолокацию (для SSID Wi-Fi / геозоны)" else "Grant Location (for Wi-Fi SSID / Geofence)",
            openSettings = { _, req -> req() }
        )
    }

    val needsBtConnect = (rule.trigger is TriggerConfig.BluetoothDevice ||
        shortcut?.steps?.any { it.type == ActionType.CONNECT_BLUETOOTH } == true) &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    if (needsBtConnect &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
    ) {
        return MissingPermissionHint(
            label = if (isRu) "Разрешить доступ к Bluetooth" else "Grant Bluetooth Connect permission",
            openSettings = { _, req -> req() }
        )
    }

    val needsCallPhone = shortcut?.steps?.any {
        it.type == ActionType.CALL_NUMBER && (it.parameters["mode"] ?: "DIRECT") == "DIRECT"
    } == true
    if (needsCallPhone &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED
    ) {
        return MissingPermissionHint(
            label = if (isRu) "Выдать разрешение на звонки" else "Grant Phone Call permission",
            openSettings = { _, req -> req() }
        )
    }

    val needsDnd = shortcut?.steps?.any {
        it.type == ActionType.SET_DND ||
            (it.type == ActionType.SET_RINGER_MODE && it.parameters["mode"] == "SILENT")
    } == true
    if (needsDnd) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.isNotificationPolicyAccessGranted) {
            return MissingPermissionHint(
                label = if (isRu) "Разрешить управление «Не беспокоить»" else "Grant DND Access",
                openSettings = { ctx, _ -> ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
            )
        }
    }

    if (rule.trigger is TriggerConfig.TimeOfDay && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (!am.canScheduleExactAlarms()) {
            return MissingPermissionHint(
                label = if (isRu) "Разрешить точные будильники" else "Allow Exact Alarms",
                openSettings = { ctx, _ ->
                    ctx.startActivity(
                        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${ctx.packageName}"))
                    )
                }
            )
        }
    }

    return null
}

@SuppressLint("MissingPermission")
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AutomationConstructorSheet(
    preset: BuilderPreset,
    shortcuts: List<Shortcut>,
    lastScannedNfcTag: NfcTagScanResult?,
    strings: UiStrings,
    onRequestRuntimePermissions: () -> Unit,
    onSaveExistingShortcutRule: (AutomationRule) -> Unit,
    onCreateShortcutAndRule: (Shortcut, AutomationRule) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val installedApps = remember { SystemIntegrationHelper.getLaunchableApps(context) }
    val pairedBtDevices = remember { SystemIntegrationHelper.getPairedBluetoothDevices(context) }

    // === Block 1: Trigger state ===
    var kind by remember { mutableStateOf(preset.triggerKind) }
    var hour by remember { mutableStateOf(preset.defaultHour) }
    var minute by remember { mutableStateOf(preset.defaultMinute) }
    var daysOfWeek by remember { mutableStateOf(listOf(1, 2, 3, 4, 5, 6, 7)) }

    var batteryThreshold by remember { mutableStateOf(preset.defaultBattery) }
    var batteryMaxThreshold by remember { mutableStateOf("80") }
    var batteryComparison by remember { mutableStateOf(BatteryComparison.BELOW_OR_EQUAL) }

    var chargerConnected by remember { mutableStateOf(true) }
    var wifiConnected by remember { mutableStateOf(true) }
    var wifiSsid by remember { mutableStateOf("") }

    var btConnected by remember { mutableStateOf(true) }
    var btFilter by remember { mutableStateOf("") }
    var btTriggerAddr by remember { mutableStateOf("") }
    var showBtTriggerPicker by remember { mutableStateOf(false) }

    var volStream by remember { mutableStateOf(VolumeStream.MEDIA) }
    var volMin by remember { mutableStateOf(preset.defaultVolMin) }
    var volMax by remember { mutableStateOf(preset.defaultVolMax) }

    var ringerTriggerMode by remember { mutableStateOf(RingerModeType.SILENT) }
    var dndTriggerOn by remember { mutableStateOf(true) }
    var headsetConnected by remember { mutableStateOf(true) }
    var screenEvent by remember { mutableStateOf(ScreenEventType.USER_UNLOCKED) }
    var airplaneOn by remember { mutableStateOf(true) }
    var powerSaverOn by remember { mutableStateOf(true) }
    var mobileDataOn by remember { mutableStateOf(true) }
    var shakeSensitivity by remember { mutableStateOf("15") }

    var triggerPkg by remember { mutableStateOf("") }
    var triggerAppLabel by remember { mutableStateOf("") }
    var showTriggerAppPicker by remember { mutableStateOf(false) }

    var nfcTagId by remember(lastScannedNfcTag?.tagId) { mutableStateOf(lastScannedNfcTag?.tagId.orEmpty()) }
    var nfcLabel by remember { mutableStateOf("") }
    var geoLat by remember { mutableStateOf("55.7558") }
    var geoLon by remember { mutableStateOf("37.6173") }
    var geoRadius by remember { mutableStateOf("150") }
    var geoOnEnter by remember { mutableStateOf(true) }
    var geoLabel by remember { mutableStateOf(if (strings.isRu) "Дом" else "Home") }

    // === Extra compound conditions & exceptions ===
    var extraConditions by remember { mutableStateOf<List<ExtraCondition>>(emptyList()) }
    var exceptConditions by remember { mutableStateOf<List<ExtraCondition>>(emptyList()) }
    var showAddExtraCondDialog by remember { mutableStateOf(false) }
    var showAddExceptionDialog by remember { mutableStateOf(false) }

    // === Block 2: Action (THEN) state ===
    var thenKind by remember { mutableStateOf(preset.thenKind) }
    var selectedShortcutId by remember { mutableStateOf(shortcuts.firstOrNull()?.id.orEmpty()) }
    var shortcutDropdown by remember { mutableStateOf(false) }

    var vpnPkg by remember { mutableStateOf("") }
    var vpnAppLabel by remember { mutableStateOf("") }
    var vpnMode by remember { mutableStateOf("QUICK_TILE_TOGGLE") }
    var vpnTileKeywords by remember {
        mutableStateOf("VPN,WireGuard,Amnezia,v2rayNG,Outline,AdGuard,Happ")
    }
    var vpnTunnelName by remember { mutableStateOf("") }
    var vpnBroadcastAction by remember { mutableStateOf("com.adguard.android.action.START_PROTECTION") }
    var vpnButtonText by remember { mutableStateOf("Подключить,Connect,Start,Включить") }
    var vpnReturnBack by remember { mutableStateOf(true) }
    var showVpnAppPicker by remember { mutableStateOf(false) }

    var callNumber by remember { mutableStateOf("+7") }
    var callDirect by remember { mutableStateOf(true) }

    var targetBtMode by remember { mutableStateOf("ENABLE_AND_CONNECT") }
    var targetBtName by remember { mutableStateOf("") }
    var targetBtAddr by remember { mutableStateOf("") }
    var showBtActionPicker by remember { mutableStateOf(false) }

    var actionRingerMode by remember { mutableStateOf("SILENT") }
    var actionVolStream by remember { mutableStateOf("MEDIA") }
    var actionVolLevel by remember { mutableStateOf("0") }
    var actionMediaCmd by remember { mutableStateOf("PLAY_PAUSE") }
    var dndMode by remember { mutableStateOf("ON") }
    var brightnessLevel by remember { mutableStateOf("20") }
    var notifTitle by remember { mutableStateOf(if (strings.isRu) "Автоматизация" else "Automation") }
    var notifBody by remember { mutableStateOf(if (strings.isRu) "Условие сработало!" else "Rule triggered!") }

    var openActionPkg by remember { mutableStateOf("") }
    var openActionLabel by remember { mutableStateOf("") }
    var showActionAppPicker by remember { mutableStateOf(false) }

    var openUrlText by remember { mutableStateOf("https://") }
    var openUrlBrowserPkg by remember { mutableStateOf("") }
    var openUrlBrowserLabel by remember { mutableStateOf("") }
    var showUrlBrowserPicker by remember { mutableStateOf(false) }

    var customActionStep by remember {
        mutableStateOf(ActionCatalog.createDefaultStep(ActionType.TOGGLE_FLASHLIGHT))
    }
    var showCustomActionPicker by remember { mutableStateOf(false) }

    var customRuleName by remember { mutableStateOf("") }
    var askBeforeRunning by remember { mutableStateOf(false) }
    var revertWhenInactive by remember { mutableStateOf(true) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (strings.isRu) "Конструктор правила «Если → То»" else "When → Then Automation Builder",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            // === BLOCK 1: WHEN (TRIGGER) ===
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (strings.isRu) "1. КОГДА (Любое событие системы или приложения)" else "1. WHEN (System or App Event)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TriggerKind.entries.forEach { tk ->
                            FilterChip(
                                selected = kind == tk,
                                onClick = { kind = tk },
                                label = { Text(triggerKindLabel(tk, strings.isRu)) }
                            )
                        }
                    }

                    when (kind) {
                        TriggerKind.APP_OPENED -> {
                            val selectedApp = installedApps.firstOrNull { it.packageName == triggerPkg }
                            AppSelectionCard(
                                title = if (strings.isRu) "Выбранное приложение" else "Selected App",
                                appInfo = selectedApp,
                                fallbackText = triggerAppLabel.ifBlank { triggerPkg.ifBlank { strings.pickApp } },
                                onClick = { showTriggerAppPicker = true }
                            )
                            if (AppMonitorAccessibilityService.instance == null) {
                                OutlinedButton(
                                    onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(if (strings.isRu) "Включить Спец. возможности" else "Enable Accessibility Monitor")
                                }
                            }
                        }

                        TriggerKind.WIFI -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = wifiConnected, onClick = { wifiConnected = true }, label = { Text(if (strings.isRu) "Подключён" else "Connected") })
                                FilterChip(selected = !wifiConnected, onClick = { wifiConnected = false }, label = { Text(if (strings.isRu) "Отключён" else "Disconnected") })
                            }
                            OutlinedTextField(
                                value = wifiSsid,
                                onValueChange = { wifiSsid = it },
                                label = { Text(if (strings.isRu) "Имя точки Wi-Fi (пусто = любая)" else "Wi-Fi SSID (blank = any)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (wifiConnected) {
                                OutlinedButton(
                                    onClick = {
                                        val current = SystemIntegrationHelper.getCurrentWifiSsid(context)
                                        if (current.isNotEmpty()) {
                                            wifiSsid = current
                                        } else {
                                            onRequestRuntimePermissions()
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(if (strings.isRu) "Подставить текущую сеть Wi-Fi" else "Use Current Wi-Fi SSID")
                                }
                            }
                        }

                        TriggerKind.VOLUME -> {
                            Text(
                                text = if (strings.isRu) "Канал громкости:" else "Volume Stream:",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                VolumeStream.entries.forEach { st ->
                                    FilterChip(
                                        selected = volStream == st,
                                        onClick = { volStream = st },
                                        label = { Text(volumeStreamLabel(st, strings.isRu)) }
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = volMin,
                                    onValueChange = { volMin = it.filter { c -> c.isDigit() }.take(3) },
                                    label = { Text(if (strings.isRu) "От (%)" else "Min (%)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = volMax,
                                    onValueChange = { volMax = it.filter { c -> c.isDigit() }.take(3) },
                                    label = { Text(if (strings.isRu) "До (%)" else "Max (%)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        TriggerKind.BLUETOOTH -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = btConnected, onClick = { btConnected = true }, label = { Text(if (strings.isRu) "Подключено" else "Connected") })
                                FilterChip(selected = !btConnected, onClick = { btConnected = false }, label = { Text(if (strings.isRu) "Отключено" else "Disconnected") })
                            }
                            OutlinedTextField(
                                value = btFilter,
                                onValueChange = { btFilter = it; btTriggerAddr = "" },
                                label = { Text(if (strings.isRu) "Имя устройства (пусто = любое)" else "Device name (blank = any)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedButton(
                                onClick = {
                                    if (pairedBtDevices.isEmpty()) onRequestRuntimePermissions()
                                    else showBtTriggerPicker = true
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (strings.isRu) "Выбрать из сопряжённых устройств" else "Pick Paired Bluetooth Device")
                            }
                        }

                        TriggerKind.TIME -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = hour,
                                    onValueChange = { hour = it.filter { c -> c.isDigit() }.take(2) },
                                    label = { Text(if (strings.isRu) "Часы (0-23)" else "Hour (0-23)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = minute,
                                    onValueChange = { minute = it.filter { c -> c.isDigit() }.take(2) },
                                    label = { Text(if (strings.isRu) "Минуты (0-59)" else "Min (0-59)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            val dayNames = if (strings.isRu) {
                                listOf(1 to "Пн", 2 to "Вт", 3 to "Ср", 4 to "Чт", 5 to "Пт", 6 to "Сб", 7 to "Вс")
                            } else {
                                listOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat", 7 to "Sun")
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                dayNames.forEach { (isoDay, label) ->
                                    val active = isoDay in daysOfWeek
                                    FilterChip(
                                        selected = active,
                                        onClick = {
                                            daysOfWeek = if (active && daysOfWeek.size > 1) daysOfWeek - isoDay
                                            else if (!active) (daysOfWeek + isoDay).sorted()
                                            else daysOfWeek
                                        },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }

                        TriggerKind.BATTERY -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = batteryComparison == BatteryComparison.BELOW_OR_EQUAL,
                                    onClick = { batteryComparison = BatteryComparison.BELOW_OR_EQUAL },
                                    label = { Text(if (strings.isRu) "≤" else "Below") }
                                )
                                FilterChip(
                                    selected = batteryComparison == BatteryComparison.ABOVE_OR_EQUAL,
                                    onClick = { batteryComparison = BatteryComparison.ABOVE_OR_EQUAL },
                                    label = { Text(if (strings.isRu) "≥" else "Above") }
                                )
                                FilterChip(
                                    selected = batteryComparison == BatteryComparison.IN_RANGE,
                                    onClick = { batteryComparison = BatteryComparison.IN_RANGE },
                                    label = { Text(if (strings.isRu) "Диапазон" else "Range") }
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = batteryThreshold,
                                    onValueChange = { batteryThreshold = it.filter { c -> c.isDigit() }.take(3) },
                                    label = { Text(if (batteryComparison == BatteryComparison.IN_RANGE) (if (strings.isRu) "От (%)" else "Min (%)") else (if (strings.isRu) "Заряд (%)" else "Level (%)")) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                if (batteryComparison == BatteryComparison.IN_RANGE) {
                                    OutlinedTextField(
                                        value = batteryMaxThreshold,
                                        onValueChange = { batteryMaxThreshold = it.filter { c -> c.isDigit() }.take(3) },
                                        label = { Text(if (strings.isRu) "До (%)" else "Max (%)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        TriggerKind.CHARGER -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = chargerConnected, onClick = { chargerConnected = true }, label = { Text(if (strings.isRu) "Подключено" else "Connected") })
                                FilterChip(selected = !chargerConnected, onClick = { chargerConnected = false }, label = { Text(if (strings.isRu) "Отключено" else "Disconnected") })
                            }
                        }

                        TriggerKind.RINGER -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(selected = ringerTriggerMode == RingerModeType.NORMAL, onClick = { ringerTriggerMode = RingerModeType.NORMAL }, label = { Text(if (strings.isRu) "Звук" else "Normal") })
                                FilterChip(selected = ringerTriggerMode == RingerModeType.VIBRATE, onClick = { ringerTriggerMode = RingerModeType.VIBRATE }, label = { Text(if (strings.isRu) "Вибрация" else "Vibrate") })
                                FilterChip(selected = ringerTriggerMode == RingerModeType.SILENT, onClick = { ringerTriggerMode = RingerModeType.SILENT }, label = { Text(if (strings.isRu) "Без звука" else "Silent") })
                            }
                        }

                        TriggerKind.DND -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = dndTriggerOn, onClick = { dndTriggerOn = true }, label = { Text(if (strings.isRu) "Включён" else "Enabled") })
                                FilterChip(selected = !dndTriggerOn, onClick = { dndTriggerOn = false }, label = { Text(if (strings.isRu) "Выключен" else "Disabled") })
                            }
                        }

                        TriggerKind.HEADSET -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = headsetConnected, onClick = { headsetConnected = true }, label = { Text(if (strings.isRu) "Подключены" else "Plugged In") })
                                FilterChip(selected = !headsetConnected, onClick = { headsetConnected = false }, label = { Text(if (strings.isRu) "Отключены" else "Unplugged") })
                            }
                        }

                        TriggerKind.SCREEN -> {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(selected = screenEvent == ScreenEventType.USER_UNLOCKED, onClick = { screenEvent = ScreenEventType.USER_UNLOCKED }, label = { Text(if (strings.isRu) "Разблокирован" else "Unlocked") })
                                FilterChip(selected = screenEvent == ScreenEventType.SCREEN_ON, onClick = { screenEvent = ScreenEventType.SCREEN_ON }, label = { Text(if (strings.isRu) "Включён" else "Screen On") })
                                FilterChip(selected = screenEvent == ScreenEventType.SCREEN_OFF, onClick = { screenEvent = ScreenEventType.SCREEN_OFF }, label = { Text(if (strings.isRu) "Выключен" else "Screen Off") })
                            }
                        }

                        TriggerKind.AIRPLANE -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = airplaneOn, onClick = { airplaneOn = true }, label = { Text(if (strings.isRu) "Включён" else "On") })
                                FilterChip(selected = !airplaneOn, onClick = { airplaneOn = false }, label = { Text(if (strings.isRu) "Выключен" else "Off") })
                            }
                        }

                        TriggerKind.POWER_SAVER -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = powerSaverOn, onClick = { powerSaverOn = true }, label = { Text(if (strings.isRu) "Включено" else "On") })
                                FilterChip(selected = !powerSaverOn, onClick = { powerSaverOn = false }, label = { Text(if (strings.isRu) "Выключено" else "Off") })
                            }
                        }

                        TriggerKind.MOBILE_DATA -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = mobileDataOn, onClick = { mobileDataOn = true }, label = { Text(if (strings.isRu) "Подключён" else "Connected") })
                                FilterChip(selected = !mobileDataOn, onClick = { mobileDataOn = false }, label = { Text(if (strings.isRu) "Отключён" else "Disconnected") })
                            }
                        }

                        TriggerKind.SHAKE -> {
                            OutlinedTextField(
                                value = shakeSensitivity,
                                onValueChange = { shakeSensitivity = it.filter { c -> c.isDigit() }.take(2) },
                                label = { Text(if (strings.isRu) "Порог встряхивания (10–30, ниже = чувствительнее)" else "Threshold (10–30)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        TriggerKind.NFC -> {
                            val nfcAdapter = remember { NfcAdapter.getDefaultAdapter(context) }
                            val nfcEnabled = nfcAdapter?.isEnabled == true
                            if (nfcAdapter == null) {
                                Text(
                                    text = if (strings.isRu) "На этом устройстве нет модуля NFC." else "No NFC hardware on this device.",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            } else if (!nfcEnabled) {
                                OutlinedButton(
                                    onClick = { context.startActivity(Intent(Settings.ACTION_NFC_SETTINGS)) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(if (strings.isRu) "Включить NFC в настройках" else "Enable NFC in Settings")
                                }
                            } else {
                                Surface(
                                    color = Color(0xFFEC4899).copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = if (strings.isRu) "NFC активен — приложите метку к задней крышке телефона" else "NFC Ready — tap a tag to auto-fill its ID",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFFBE185D)
                                        )
                                        if (lastScannedNfcTag != null) {
                                            Text(
                                                text = "ID: ${lastScannedNfcTag.tagId} (${lastScannedNfcTag.techList.joinToString(", ")})",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                            if (lastScannedNfcTag.payloadText.isNotBlank()) {
                                                Text(
                                                    text = "NDEF: ${lastScannedNfcTag.payloadText.take(80)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = nfcTagId,
                                onValueChange = { nfcTagId = it },
                                label = { Text("NFC Tag ID (Hex, пусто = любая)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = nfcLabel,
                                onValueChange = { nfcLabel = it },
                                label = { Text(if (strings.isRu) "Название метки (напр. Рабочий стол)" else "Tag Label (e.g. Desk)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        TriggerKind.GEOFENCE -> {
                            OutlinedTextField(
                                value = geoLabel,
                                onValueChange = { geoLabel = it },
                                label = { Text(if (strings.isRu) "Название места" else "Place Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = geoLat, onValueChange = { geoLat = it }, label = { Text("Lat") }, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = geoLon, onValueChange = { geoLon = it }, label = { Text("Lon") }, modifier = Modifier.weight(1f))
                            }
                            OutlinedButton(
                                onClick = {
                                    val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                    if (hasPerm) {
                                        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
                                        val loc = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                                            ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                                        if (loc != null) {
                                            geoLat = String.format(Locale.US, "%.6f", loc.latitude)
                                            geoLon = String.format(Locale.US, "%.6f", loc.longitude)
                                        }
                                    } else {
                                        onRequestRuntimePermissions()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (strings.isRu) "Подставить мои координаты" else "Use Current Coordinates")
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = geoOnEnter, onClick = { geoOnEnter = true }, label = { Text(if (strings.isRu) "При входе" else "On Enter") })
                                FilterChip(selected = !geoOnEnter, onClick = { geoOnEnter = false }, label = { Text(if (strings.isRu) "При выходе" else "On Exit") })
                            }
                        }

                        TriggerKind.BOOT -> {
                            Text(
                                text = if (strings.isRu) "Сработает автоматически сразу после включения и загрузки Android." else "Runs automatically after Android boots.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    // Extra compound conditions
                    HorizontalDivider()
                    Text(
                        text = if (strings.isRu) "Дополнительные ограничения (необязательно):" else "Extra Conditions (optional):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (extraConditions.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            extraConditions.forEachIndexed { idx, cond ->
                                AssistChip(
                                    onClick = { extraConditions = extraConditions.filterIndexed { i, _ -> i != idx } },
                                    label = { Text(describeExtraCondition(cond, strings.isRu)) },
                                    trailingIcon = { Icon(Icons.Rounded.Close, null, modifier = Modifier.size(16.dp)) }
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { showAddExtraCondDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (strings.isRu) "Добавить дополнительное условие" else "Add Extra Condition")
                    }

                    HorizontalDivider()
                    Text(
                        text = if (strings.isRu) "Исключения — НЕ запускать, если (необязательно):" else "Exceptions — skip / stop if (optional):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error
                    )
                    if (exceptConditions.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            exceptConditions.forEachIndexed { idx, cond ->
                                AssistChip(
                                    onClick = { exceptConditions = exceptConditions.filterIndexed { i, _ -> i != idx } },
                                    label = { Text(describeExtraCondition(cond, strings.isRu)) },
                                    trailingIcon = { Icon(Icons.Rounded.Close, null, modifier = Modifier.size(16.dp)) },
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                                    )
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { showAddExceptionDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (strings.isRu) "Добавить исключение" else "Add Exception")
                    }
                }
            }

            // === BLOCK 2: THEN (ACTION) ===
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (strings.isRu) "2. ТО (Что выполнить)" else "2. THEN (Action to Run)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        QuickThenKind.entries.forEach { qk ->
                            FilterChip(
                                selected = thenKind == qk,
                                onClick = { thenKind = qk },
                                label = { Text(quickThenLabel(qk, strings.isRu)) }
                            )
                        }
                    }

                    when (thenKind) {
                        QuickThenKind.VPN_CONNECT -> {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = vpnMode == "QUICK_TILE_TOGGLE",
                                    onClick = { vpnMode = "QUICK_TILE_TOGGLE" },
                                    label = { Text(if (strings.isRu) "Плитка шторки (без окна)" else "Quick Tile (No App UI)") }
                                )
                                FilterChip(
                                    selected = vpnMode == "WIREGUARD_TUNNEL",
                                    onClick = { vpnMode = "WIREGUARD_TUNNEL" },
                                    label = { Text(if (strings.isRu) "В фоне: WireGuard / AWG" else "Silent: WireGuard / AWG") }
                                )
                                FilterChip(
                                    selected = vpnMode == "SILENT_BROADCAST",
                                    onClick = { vpnMode = "SILENT_BROADCAST" },
                                    label = { Text(if (strings.isRu) "В фоне: Broadcast" else "Silent: Broadcast") }
                                )
                                FilterChip(
                                    selected = vpnMode == "AUTO_TAP_APP",
                                    onClick = { vpnMode = "AUTO_TAP_APP" },
                                    label = { Text(if (strings.isRu) "Через окно VPN" else "Open VPN App") }
                                )
                            }

                            when (vpnMode) {
                                "QUICK_TILE_TOGGLE" -> {
                                    Text(
                                        text = if (strings.isRu) {
                                            "Не открывает само приложение VPN: проверяет, не включён ли уже VPN, нажимает плитку в шторке и сразу закрывает её."
                                        } else {
                                            "Never opens the VPN app: checks if VPN is already active, taps your VPN Quick Settings tile, and closes the shade."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    OutlinedTextField(
                                        value = vpnTileKeywords,
                                        onValueChange = { vpnTileKeywords = it },
                                        label = { Text(if (strings.isRu) "Имя плитки VPN в шторке (через запятую)" else "VPN Quick Tile name(s)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                "WIREGUARD_TUNNEL" -> {
                                    Text(
                                        text = if (strings.isRu) {
                                            "100% в фоне без окон. В настройках WireGuard / AmneziaWG включите «Разрешить удалённое управление» и укажите имя туннеля."
                                        } else {
                                            "100% silent in background. Enable 'Allow remote control apps' in WireGuard / AmneziaWG settings and enter tunnel name."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    val selectedVpn = installedApps.firstOrNull { it.packageName == vpnPkg }
                                    AppSelectionCard(
                                        title = if (strings.isRu) "Приложение (WireGuard / AmneziaWG)" else "App (WireGuard / AmneziaWG)",
                                        appInfo = selectedVpn,
                                        fallbackText = vpnAppLabel.ifBlank { "WireGuard / AmneziaWG" },
                                        onClick = { showVpnAppPicker = true }
                                    )
                                    TunnelConfigSelector(
                                        targetPackage = vpnPkg,
                                        value = vpnTunnelName,
                                        label = if (strings.isRu) "Имя туннеля (точное название конфига)" else "Tunnel Name",
                                        isRu = strings.isRu,
                                        onValueChange = { vpnTunnelName = it }
                                    )
                                }

                                "SILENT_BROADCAST" -> {
                                    Text(
                                        text = if (strings.isRu) {
                                            "Отправляет фоновый Broadcast без открытия окна (например, AdGuard: com.adguard.android.action.START_PROTECTION)."
                                        } else {
                                            "Sends a background broadcast with zero UI (e.g. AdGuard: com.adguard.android.action.START_PROTECTION)."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    val selectedVpn = installedApps.firstOrNull { it.packageName == vpnPkg }
                                    AppSelectionCard(
                                        title = if (strings.isRu) "Целевое приложение" else "Target App",
                                        appInfo = selectedVpn,
                                        fallbackText = vpnAppLabel.ifBlank { if (strings.isRu) "Выбрать приложение" else "Select App" },
                                        onClick = { showVpnAppPicker = true }
                                    )
                                    OutlinedTextField(
                                        value = vpnBroadcastAction,
                                        onValueChange = { vpnBroadcastAction = it },
                                        label = { Text("Broadcast Action") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                else -> {
                                    val selectedVpn = installedApps.firstOrNull { it.packageName == vpnPkg }
                                    AppSelectionCard(
                                        title = if (strings.isRu) "Какой VPN запускать" else "VPN Application",
                                        appInfo = selectedVpn,
                                        fallbackText = vpnAppLabel.ifBlank { if (strings.isRu) "Выбрать VPN-приложение" else "Select VPN App" },
                                        onClick = { showVpnAppPicker = true }
                                    )
                                    OutlinedTextField(
                                        value = vpnButtonText,
                                        onValueChange = { vpnButtonText = it },
                                        label = { Text(if (strings.isRu) "Текст кнопки (через запятую)" else "Button text keywords") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    FilterChip(
                                        selected = vpnReturnBack,
                                        onClick = { vpnReturnBack = !vpnReturnBack },
                                        label = { Text(if (strings.isRu) "Вернуться обратно после включения" else "Return to previous app") }
                                    )
                                }
                            }
                        }

                        QuickThenKind.CALL_NUMBER -> {
                            OutlinedTextField(
                                value = callNumber,
                                onValueChange = { callNumber = it },
                                label = { Text(if (strings.isRu) "Номер телефона" else "Phone Number") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = callDirect, onClick = { callDirect = true }, label = { Text(if (strings.isRu) "Позвонить сразу" else "Call immediately") })
                                FilterChip(selected = !callDirect, onClick = { callDirect = false }, label = { Text(if (strings.isRu) "Открыть набор" else "Open dialer") })
                            }
                        }

                        QuickThenKind.CONNECT_BLUETOOTH -> {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    "ENABLE_AND_CONNECT" to (if (strings.isRu) "Вкл. и подключить" else "Enable & Connect"),
                                    "DISCONNECT_AND_DISABLE" to (if (strings.isRu) "Откл. и выключить" else "Disconnect & Off"),
                                    "ENABLE" to (if (strings.isRu) "Включить BT" else "Turn On BT"),
                                    "DISABLE" to (if (strings.isRu) "Выключить BT" else "Turn Off BT"),
                                    "CONNECT" to (if (strings.isRu) "Подключить" else "Connect"),
                                    "DISCONNECT" to (if (strings.isRu) "Отключить" else "Disconnect")
                                ).forEach { (mKey, mLabel) ->
                                    FilterChip(
                                        selected = targetBtMode == mKey,
                                        onClick = { targetBtMode = mKey },
                                        label = { Text(mLabel) }
                                    )
                                }
                            }
                            if (targetBtMode == "ENABLE_AND_CONNECT") {
                                Text(
                                    text = if (strings.isRu) {
                                        "Включит Bluetooth и подключится к устройству. При авто-откате (например, закрытии приложения) отключит устройство и выключит Bluetooth."
                                    } else {
                                        "Turns Bluetooth on and connects. On auto-revert (e.g. app closed), disconnects and turns Bluetooth off."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (targetBtMode != "ENABLE" && targetBtMode != "DISABLE") {
                                OutlinedTextField(
                                    value = targetBtName,
                                    onValueChange = { targetBtName = it; targetBtAddr = "" },
                                    label = { Text(if (strings.isRu) "Имя Bluetooth-колонки / наушников" else "Bluetooth Device Name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedButton(
                                    onClick = {
                                        if (pairedBtDevices.isEmpty()) onRequestRuntimePermissions()
                                        else showBtActionPicker = true
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(if (strings.isRu) "Выбрать колонку / наушники из списка" else "Pick Paired Bluetooth Speaker")
                                }
                            }
                        }

                        QuickThenKind.SET_RINGER_MODE -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(selected = actionRingerMode == "SILENT", onClick = { actionRingerMode = "SILENT" }, label = { Text(if (strings.isRu) "Выкл. звук" else "Silent") })
                                FilterChip(selected = actionRingerMode == "VIBRATE", onClick = { actionRingerMode = "VIBRATE" }, label = { Text(if (strings.isRu) "Вибрация" else "Vibrate") })
                                FilterChip(selected = actionRingerMode == "NORMAL", onClick = { actionRingerMode = "NORMAL" }, label = { Text(if (strings.isRu) "Вкл. звук" else "Normal") })
                            }
                        }

                        QuickThenKind.SET_VOLUME -> {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "MEDIA" to (if (strings.isRu) "Мультимедиа" else "Media"),
                                    "RING" to (if (strings.isRu) "Звонок" else "Ring"),
                                    "ALARM" to (if (strings.isRu) "Будильник" else "Alarm"),
                                    "NOTIFICATION" to (if (strings.isRu) "Уведомления" else "Notif")
                                ).forEach { (key, label) ->
                                    FilterChip(selected = actionVolStream == key, onClick = { actionVolStream = key }, label = { Text(label) })
                                }
                            }
                            OutlinedTextField(
                                value = actionVolLevel,
                                onValueChange = { actionVolLevel = it.filter { c -> c.isDigit() }.take(3) },
                                label = { Text(if (strings.isRu) "Громкость (0-100%, 0 = выкл.)" else "Level (0-100%)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        QuickThenKind.SET_DND -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = dndMode == "ON", onClick = { dndMode = "ON" }, label = { Text(if (strings.isRu) "Включить" else "On") })
                                FilterChip(selected = dndMode == "OFF", onClick = { dndMode = "OFF" }, label = { Text(if (strings.isRu) "Выключить" else "Off") })
                                FilterChip(selected = dndMode == "TOGGLE", onClick = { dndMode = "TOGGLE" }, label = { Text(if (strings.isRu) "Переключить" else "Toggle") })
                            }
                        }

                        QuickThenKind.SET_BRIGHTNESS -> {
                            OutlinedTextField(
                                value = brightnessLevel,
                                onValueChange = { brightnessLevel = it.filter { c -> c.isDigit() }.take(3) },
                                label = { Text(if (strings.isRu) "Яркость (0-100%)" else "Brightness (0-100%)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        QuickThenKind.MEDIA_CONTROL -> {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    "PLAY_PAUSE" to (if (strings.isRu) "Пуск / Пауза" else "Play / Pause"),
                                    "NEXT" to (if (strings.isRu) "Следующий" else "Next"),
                                    "PREVIOUS" to (if (strings.isRu) "Предыдущий" else "Previous"),
                                    "STOP" to (if (strings.isRu) "Стоп" else "Stop")
                                ).forEach { (cmd, label) ->
                                    FilterChip(selected = actionMediaCmd == cmd, onClick = { actionMediaCmd = cmd }, label = { Text(label) })
                                }
                            }
                        }

                        QuickThenKind.OPEN_APP -> {
                            val selectedApp = installedApps.firstOrNull { it.packageName == openActionPkg }
                            AppSelectionCard(
                                title = if (strings.isRu) "Приложение для запуска" else "App to Launch",
                                appInfo = selectedApp,
                                fallbackText = openActionLabel.ifBlank { strings.pickApp },
                                onClick = { showActionAppPicker = true }
                            )
                        }

                        QuickThenKind.OPEN_URL -> {
                            OutlinedTextField(
                                value = openUrlText,
                                onValueChange = { openUrlText = it },
                                label = { Text(if (strings.isRu) "Ссылка (URL или deep-link)" else "URL or Deep Link") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            val browserApp = installedApps.firstOrNull { it.packageName == openUrlBrowserPkg }
                            AppSelectionCard(
                                title = if (strings.isRu) "Браузер / приложение (необязательно)" else "Browser / App (optional)",
                                appInfo = browserApp,
                                fallbackText = openUrlBrowserLabel.ifBlank {
                                    if (strings.isRu) "По умолчанию (системный)" else "System default"
                                },
                                onClick = { showUrlBrowserPicker = true }
                            )
                            if (openUrlBrowserPkg.isNotEmpty()) {
                                TextButton(onClick = {
                                    openUrlBrowserPkg = ""
                                    openUrlBrowserLabel = ""
                                }) {
                                    Text(if (strings.isRu) "Сбросить выбранное приложение" else "Clear selected app")
                                }
                            }
                        }

                        QuickThenKind.SHOW_NOTIFICATION -> {
                            OutlinedTextField(value = notifTitle, onValueChange = { notifTitle = it }, label = { Text(if (strings.isRu) "Заголовок" else "Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = notifBody, onValueChange = { notifBody = it }, label = { Text(if (strings.isRu) "Текст" else "Message") }, modifier = Modifier.fillMaxWidth())
                        }

                        QuickThenKind.CUSTOM_ACTION -> {
                            val meta = ActionCatalog.get(customActionStep.type)
                            OutlinedButton(
                                onClick = { showCustomActionPicker = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("${meta.title(strings.isRu)} (${if (strings.isRu) "выбрать другое…" else "change…"})")
                            }
                            meta.params.forEach { spec ->
                                ParameterField(
                                    spec = spec,
                                    value = customActionStep.parameters[spec.key] ?: spec.defaultValue,
                                    isRu = strings.isRu,
                                    strings = strings,
                                    installedApps = installedApps,
                                    allShortcuts = shortcuts,
                                    associatedPackage = customActionStep.parameters["packageName"].orEmpty(),
                                    onValueChange = { newVal ->
                                        customActionStep = customActionStep.copy(
                                            parameters = customActionStep.parameters + (spec.key to newVal)
                                        )
                                    }
                                )
                            }
                        }

                        QuickThenKind.EXISTING_SHORTCUT -> {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                val selectedName = shortcuts.firstOrNull { it.id == selectedShortcutId }?.name ?: strings.pickShortcut
                                OutlinedCard(modifier = Modifier.fillMaxWidth().clickable { shortcutDropdown = true }) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(selectedName, style = MaterialTheme.typography.bodyMedium)
                                        Icon(Icons.Rounded.ArrowDropDown, null)
                                    }
                                }
                                DropdownMenu(expanded = shortcutDropdown, onDismissRequest = { shortcutDropdown = false }) {
                                    shortcuts.forEach { sc ->
                                        DropdownMenuItem(
                                            text = { Text(sc.name) },
                                            onClick = {
                                                selectedShortcutId = sc.id
                                                shortcutDropdown = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = customRuleName,
                onValueChange = { customRuleName = it },
                label = { Text(if (strings.isRu) "Название правила (необязательно)" else "Rule name (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            FilterChip(
                selected = askBeforeRunning,
                onClick = { askBeforeRunning = !askBeforeRunning },
                label = { Text(if (strings.isRu) "Спрашивать подтверждение перед запуском" else "Ask Before Running") }
            )

            FilterChip(
                selected = revertWhenInactive,
                onClick = { revertWhenInactive = !revertWhenInactive },
                label = {
                    Text(
                        if (strings.isRu) "Останавливать, если условие неактуально (откат)"
                        else "Stop & revert when condition ends"
                    )
                }
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text(strings.cancel)
                }
                val triggerValid = kind != TriggerKind.APP_OPENED || triggerPkg.isNotBlank()
                val actionValid = when (thenKind) {
                    QuickThenKind.EXISTING_SHORTCUT -> selectedShortcutId.isNotEmpty()
                    QuickThenKind.OPEN_APP -> openActionPkg.isNotBlank()
                    QuickThenKind.OPEN_URL -> openUrlText.trim().let { it.isNotEmpty() && it != "https://" }
                    QuickThenKind.VPN_CONNECT -> when (vpnMode) {
                        "WIREGUARD_TUNNEL", "AUTO_TAP_APP" -> vpnPkg.isNotBlank()
                        else -> true
                    }
                    else -> true
                }
                Button(
                    modifier = Modifier.weight(1f),
                    enabled = triggerValid && actionValid,
                    onClick = {
                        val trigger = when (kind) {
                            TriggerKind.APP_OPENED -> TriggerConfig.AppOpened(triggerPkg, triggerAppLabel)
                            TriggerKind.WIFI -> TriggerConfig.WifiState(wifiConnected, wifiSsid.trim())
                            TriggerKind.VOLUME -> TriggerConfig.VolumeLevel(
                                stream = volStream,
                                minPercent = volMin.toIntOrNull()?.coerceIn(0, 100) ?: 50,
                                maxPercent = volMax.toIntOrNull()?.coerceIn(0, 100) ?: 60
                            )
                            TriggerKind.BLUETOOTH -> TriggerConfig.BluetoothDevice(btFilter.trim(), btConnected, btTriggerAddr.trim())
                            TriggerKind.TIME -> TriggerConfig.TimeOfDay(
                                hour = hour.toIntOrNull()?.coerceIn(0, 23) ?: 16,
                                minute = minute.toIntOrNull()?.coerceIn(0, 59) ?: 38,
                                daysOfWeek = daysOfWeek
                            )
                            TriggerKind.BATTERY -> TriggerConfig.BatteryLevel(
                                threshold = batteryThreshold.toIntOrNull()?.coerceIn(1, 100) ?: 20,
                                comparison = batteryComparison,
                                maxThreshold = batteryMaxThreshold.toIntOrNull()?.coerceIn(1, 100) ?: 80
                            )
                            TriggerKind.CHARGER -> TriggerConfig.ChargerState(chargerConnected)
                            TriggerKind.RINGER -> TriggerConfig.RingerMode(ringerTriggerMode)
                            TriggerKind.DND -> TriggerConfig.DndState(dndTriggerOn)
                            TriggerKind.HEADSET -> TriggerConfig.HeadsetState(headsetConnected)
                            TriggerKind.SCREEN -> TriggerConfig.ScreenState(screenEvent)
                            TriggerKind.AIRPLANE -> TriggerConfig.AirplaneMode(airplaneOn)
                            TriggerKind.POWER_SAVER -> TriggerConfig.PowerSaverState(powerSaverOn)
                            TriggerKind.MOBILE_DATA -> TriggerConfig.MobileDataState(mobileDataOn)
                            TriggerKind.SHAKE -> TriggerConfig.ShakeGesture(shakeSensitivity.toIntOrNull()?.coerceIn(8, 35) ?: 15)
                            TriggerKind.NFC -> TriggerConfig.NfcTag(nfcTagId.trim(), nfcLabel.trim())
                            TriggerKind.GEOFENCE -> TriggerConfig.Geofence(
                                latitude = geoLat.toDoubleOrNull() ?: 55.7558,
                                longitude = geoLon.toDoubleOrNull() ?: 37.6173,
                                radiusMeters = geoRadius.toFloatOrNull()?.coerceIn(50f, 5000f) ?: 150f,
                                onEnter = geoOnEnter,
                                label = geoLabel.trim()
                            )
                            TriggerKind.BOOT -> TriggerConfig.DeviceBoot
                        }

                        val (_, _, triggerSummary) = describeTrigger(trigger, strings.isRu)
                        val autoName = customRuleName.trim().ifEmpty {
                            "$triggerSummary → ${quickThenLabel(thenKind, strings.isRu)}"
                        }

                        if (thenKind == QuickThenKind.EXISTING_SHORTCUT) {
                            onSaveExistingShortcutRule(
                                AutomationRule(
                                    name = autoName,
                                    shortcutId = selectedShortcutId,
                                    askBeforeRunning = askBeforeRunning,
                                    revertWhenInactive = revertWhenInactive,
                                    trigger = trigger,
                                    extraConditions = extraConditions,
                                    exceptConditions = exceptConditions
                                )
                            )
                        } else {
                            val generatedShortcut = when (thenKind) {
                                QuickThenKind.VPN_CONNECT -> Shortcut(
                                    name = if (strings.isRu) "Включить VPN${if (vpnAppLabel.isNotBlank()) " ($vpnAppLabel)" else ""}" else "Connect VPN",
                                    iconName = "vpn_key",
                                    colorHex = 0xFF0284C7,
                                    steps = listOf(
                                        ActionStep(
                                            type = ActionType.CONTROL_VPN,
                                            parameters = mapOf(
                                                "mode" to vpnMode,
                                                "tileKeywords" to vpnTileKeywords,
                                                "packageName" to vpnPkg,
                                                "tunnelName" to vpnTunnelName,
                                                "broadcastAction" to vpnBroadcastAction,
                                                "buttonText" to vpnButtonText,
                                                "returnBack" to vpnReturnBack.toString()
                                            )
                                        )
                                    )
                                )
                                QuickThenKind.CALL_NUMBER -> Shortcut(
                                    name = if (strings.isRu) "Позвонить $callNumber" else "Call $callNumber",
                                    iconName = "call",
                                    colorHex = 0xFF16A34A,
                                    steps = listOf(
                                        ActionStep(
                                            type = ActionType.CALL_NUMBER,
                                            parameters = mapOf("phoneNumber" to callNumber.trim(), "mode" to if (callDirect) "DIRECT" else "DIAL")
                                        )
                                    )
                                )
                                QuickThenKind.CONNECT_BLUETOOTH -> Shortcut(
                                    name = when (targetBtMode) {
                                        "ENABLE" -> if (strings.isRu) "Включить Bluetooth" else "Enable Bluetooth"
                                        "DISABLE" -> if (strings.isRu) "Выключить Bluetooth" else "Disable Bluetooth"
                                        "DISCONNECT" -> if (strings.isRu) "Отключить BT: ${targetBtName.ifBlank { "устройство" }}" else "Disconnect ${targetBtName.ifBlank { "BT" }}"
                                        "DISCONNECT_AND_DISABLE" -> if (strings.isRu) "Откл. и выкл. BT" else "Disconnect & Off BT"
                                        "ENABLE_AND_CONNECT" -> if (strings.isRu) "Вкл. и подкл. BT: ${targetBtName.ifBlank { "устройство" }}" else "Enable & Connect ${targetBtName.ifBlank { "BT" }}"
                                        else -> if (strings.isRu) "Bluetooth: ${targetBtName.ifBlank { "Колонка" }}" else "Connect ${targetBtName.ifBlank { "BT" }}"
                                    },
                                    iconName = "bluetooth",
                                    colorHex = 0xFF2563EB,
                                    steps = listOf(
                                        ActionStep(
                                            type = ActionType.CONNECT_BLUETOOTH,
                                            parameters = mapOf(
                                                "mode" to targetBtMode,
                                                "deviceName" to targetBtName.trim(),
                                                "deviceAddress" to targetBtAddr.trim()
                                            )
                                        )
                                    )
                                )
                                QuickThenKind.SET_RINGER_MODE -> Shortcut(
                                    name = if (strings.isRu) "Звук: $actionRingerMode" else "Sound: $actionRingerMode",
                                    iconName = "notifications",
                                    colorHex = 0xFFEC4899,
                                    steps = listOf(
                                        ActionStep(type = ActionType.SET_RINGER_MODE, parameters = mapOf("mode" to actionRingerMode))
                                    )
                                )
                                QuickThenKind.SET_VOLUME -> Shortcut(
                                    name = if (strings.isRu) "Громкость $actionVolLevel%" else "Volume $actionVolLevel%",
                                    iconName = "music_note",
                                    colorHex = 0xFFEC4899,
                                    steps = listOf(
                                        ActionStep(type = ActionType.SET_VOLUME, parameters = mapOf("stream" to actionVolStream, "level" to actionVolLevel.ifBlank { "0" }))
                                    )
                                )
                                QuickThenKind.SET_DND -> Shortcut(
                                    name = if (strings.isRu) "Не беспокоить ($dndMode)" else "DND ($dndMode)",
                                    iconName = "nightlight",
                                    colorHex = 0xFF7C3AED,
                                    steps = listOf(ActionStep(type = ActionType.SET_DND, parameters = mapOf("mode" to dndMode)))
                                )
                                QuickThenKind.SET_BRIGHTNESS -> Shortcut(
                                    name = if (strings.isRu) "Яркость $brightnessLevel%" else "Brightness $brightnessLevel%",
                                    iconName = "wb_sunny",
                                    colorHex = 0xFFF59E0B,
                                    steps = listOf(ActionStep(type = ActionType.SET_BRIGHTNESS, parameters = mapOf("level" to brightnessLevel.ifBlank { "20" })))
                                )
                                QuickThenKind.MEDIA_CONTROL -> Shortcut(
                                    name = if (strings.isRu) "Плеер: $actionMediaCmd" else "Media: $actionMediaCmd",
                                    iconName = "music_note",
                                    colorHex = 0xFF8B5CF6,
                                    steps = listOf(ActionStep(type = ActionType.MEDIA_CONTROL, parameters = mapOf("command" to actionMediaCmd)))
                                )
                                QuickThenKind.OPEN_APP -> Shortcut(
                                    name = if (strings.isRu) "Открыть $openActionLabel" else "Open $openActionLabel",
                                    iconName = "bolt",
                                    colorHex = 0xFF2563EB,
                                    steps = listOf(ActionStep(type = ActionType.OPEN_APP, parameters = mapOf("packageName" to openActionPkg)))
                                )
                                QuickThenKind.OPEN_URL -> Shortcut(
                                    name = if (strings.isRu) "Открыть ссылку" else "Open Link",
                                    iconName = "bolt",
                                    colorHex = 0xFF2563EB,
                                    steps = listOf(
                                        ActionStep(
                                            type = ActionType.OPEN_URL,
                                            parameters = mapOf(
                                                "url" to openUrlText.trim(),
                                                "packageName" to openUrlBrowserPkg
                                            )
                                        )
                                    )
                                )
                                QuickThenKind.SHOW_NOTIFICATION -> Shortcut(
                                    name = notifTitle.ifBlank { "Notification" },
                                    iconName = "notifications",
                                    colorHex = 0xFFEF4444,
                                    steps = listOf(ActionStep(type = ActionType.SHOW_NOTIFICATION, parameters = mapOf("title" to notifTitle, "body" to notifBody)))
                                )
                                QuickThenKind.CUSTOM_ACTION -> {
                                    val meta = ActionCatalog.get(customActionStep.type)
                                    Shortcut(
                                        name = meta.title(strings.isRu),
                                        iconName = "bolt",
                                        colorHex = meta.colorHex,
                                        steps = listOf(customActionStep)
                                    )
                                }
                                QuickThenKind.EXISTING_SHORTCUT -> error("unreachable")
                            }

                            val rule = AutomationRule(
                                name = autoName,
                                shortcutId = generatedShortcut.id,
                                askBeforeRunning = askBeforeRunning,
                                revertWhenInactive = revertWhenInactive,
                                trigger = trigger,
                                extraConditions = extraConditions,
                                exceptConditions = exceptConditions
                            )
                            onCreateShortcutAndRule(generatedShortcut, rule)
                        }
                    }
                ) {
                    Text(if (strings.isRu) "Создать правило" else "Create Rule")
                }
            }
        }
    }

    if (showTriggerAppPicker) {
        AppPickerDialog(
            apps = installedApps,
            strings = strings,
            onSelect = {
                triggerPkg = it.packageName
                triggerAppLabel = it.label
                showTriggerAppPicker = false
            },
            onDismiss = { showTriggerAppPicker = false }
        )
    }

    if (showVpnAppPicker) {
        AppPickerDialog(
            apps = installedApps,
            strings = strings,
            onlyVpnDefault = installedApps.any { it.isVpnLikely },
            onSelect = {
                vpnPkg = it.packageName
                vpnAppLabel = it.label
                if (it.label.isNotBlank() && !vpnTileKeywords.contains(it.label, ignoreCase = true)) {
                    vpnTileKeywords = "${it.label},$vpnTileKeywords"
                }
                if (it.packageName.contains("wireguard", ignoreCase = true) ||
                    it.packageName.contains("amnezia.awg", ignoreCase = true)
                ) {
                    vpnMode = "WIREGUARD_TUNNEL"
                }
                showVpnAppPicker = false
            },
            onDismiss = { showVpnAppPicker = false }
        )
    }

    if (showActionAppPicker) {
        AppPickerDialog(
            apps = installedApps,
            strings = strings,
            onSelect = {
                openActionPkg = it.packageName
                openActionLabel = it.label
                showActionAppPicker = false
            },
            onDismiss = { showActionAppPicker = false }
        )
    }

    if (showUrlBrowserPicker) {
        AppPickerDialog(
            apps = installedApps,
            strings = strings,
            onSelect = {
                openUrlBrowserPkg = it.packageName
                openUrlBrowserLabel = it.label
                showUrlBrowserPicker = false
            },
            onDismiss = { showUrlBrowserPicker = false }
        )
    }

    if (showBtTriggerPicker) {
        BluetoothPickerDialog(
            devices = pairedBtDevices,
            strings = strings,
            onSelect = {
                btFilter = it.name
                btTriggerAddr = it.address
                showBtTriggerPicker = false
            },
            onDismiss = { showBtTriggerPicker = false }
        )
    }

    if (showBtActionPicker) {
        BluetoothPickerDialog(
            devices = pairedBtDevices,
            strings = strings,
            onSelect = {
                targetBtName = it.name
                targetBtAddr = it.address
                showBtActionPicker = false
            },
            onDismiss = { showBtActionPicker = false }
        )
    }

    if (showCustomActionPicker) {
        ActionPickerBottomSheet(
            strings = strings,
            onDismiss = { showCustomActionPicker = false },
            onSelectAction = { type ->
                customActionStep = ActionCatalog.createDefaultStep(type)
                showCustomActionPicker = false
            }
        )
    }

    if (showAddExtraCondDialog) {
        AddExtraConditionDialog(
            isException = false,
            installedApps = installedApps,
            strings = strings,
            onAdd = { cond ->
                extraConditions = extraConditions + cond
                showAddExtraCondDialog = false
            },
            onDismiss = { showAddExtraCondDialog = false }
        )
    }

    if (showAddExceptionDialog) {
        AddExtraConditionDialog(
            isException = true,
            installedApps = installedApps,
            strings = strings,
            onAdd = { cond ->
                exceptConditions = exceptConditions + cond
                showAddExceptionDialog = false
            },
            onDismiss = { showAddExceptionDialog = false }
        )
    }
}

@Composable
private fun BluetoothPickerDialog(
    devices: List<PairedBluetoothInfo>,
    strings: UiStrings,
    onSelect: (PairedBluetoothInfo) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (strings.isRu) "Сопряжённые Bluetooth-устройства" else "Paired Bluetooth Devices") },
        text = {
            if (devices.isEmpty()) {
                Text(if (strings.isRu) "Нет сопряжённых устройств или не выдано разрешение Bluetooth." else "No paired devices or missing permission.")
            } else {
                LazyColumn(modifier = Modifier.height(300.dp)) {
                    items(devices, key = { it.address }) { dev ->
                        ListItem(
                            leadingContent = { Icon(Icons.Rounded.Bluetooth, null) },
                            headlineContent = { Text(dev.name) },
                            supportingContent = { Text(dev.address, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.clickable { onSelect(dev) }
                        )
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddExtraConditionDialog(
    isException: Boolean,
    installedApps: List<InstalledAppInfo>,
    strings: UiStrings,
    onAdd: (ExtraCondition) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedType by remember { mutableStateOf(0) } // 0=Time, 1=Battery, 2=Charging, 3=Wifi, 4=DND, 5=Volume, 6=App
    var startH by remember { mutableStateOf("09") }
    var endH by remember { mutableStateOf("22") }
    var minBat by remember { mutableStateOf("20") }
    var maxBat by remember { mutableStateOf("100") }
    var reqCharging by remember { mutableStateOf(true) }
    var reqWifiSsid by remember { mutableStateOf("") }
    var reqDnd by remember { mutableStateOf(false) }
    var minVol by remember { mutableStateOf("50") }
    var maxVol by remember { mutableStateOf("60") }
    var selectedAppPkg by remember { mutableStateOf(installedApps.firstOrNull()?.packageName.orEmpty()) }
    var selectedAppLabel by remember { mutableStateOf(installedApps.firstOrNull()?.label.orEmpty()) }
    var showAppPicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isException) {
                    if (strings.isRu) "Добавить исключение" else "Add Exception"
                } else {
                    if (strings.isRu) "Добавить условие-фильтр" else "Add Extra Condition"
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        0 to (if (strings.isRu) "Время" else "Time Window"),
                        1 to (if (strings.isRu) "Батарея" else "Battery"),
                        2 to (if (strings.isRu) "Зарядка" else "Charging"),
                        3 to "Wi-Fi",
                        4 to "DND",
                        5 to (if (strings.isRu) "Громкость" else "Volume"),
                        6 to (if (strings.isRu) "Приложение" else "App")
                    ).forEach { (idx, label) ->
                        FilterChip(selected = selectedType == idx, onClick = { selectedType = idx }, label = { Text(label) })
                    }
                }

                when (selectedType) {
                    0 -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = startH, onValueChange = { startH = it.filter { c -> c.isDigit() }.take(2) }, label = { Text(if (strings.isRu) "С часа" else "From h") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = endH, onValueChange = { endH = it.filter { c -> c.isDigit() }.take(2) }, label = { Text(if (strings.isRu) "До часа" else "To h") }, modifier = Modifier.weight(1f))
                    }
                    1 -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = minBat, onValueChange = { minBat = it.filter { c -> c.isDigit() }.take(3) }, label = { Text("Min %") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = maxBat, onValueChange = { maxBat = it.filter { c -> c.isDigit() }.take(3) }, label = { Text("Max %") }, modifier = Modifier.weight(1f))
                    }
                    2 -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = reqCharging, onClick = { reqCharging = true }, label = { Text(if (strings.isRu) "На зарядке" else "Charging") })
                        FilterChip(selected = !reqCharging, onClick = { reqCharging = false }, label = { Text(if (strings.isRu) "От батареи" else "Discharging") })
                    }
                    3 -> OutlinedTextField(
                        value = reqWifiSsid,
                        onValueChange = { reqWifiSsid = it },
                        label = { Text(if (strings.isRu) "Wi-Fi SSID (пусто = любой)" else "Wi-Fi SSID") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    4 -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = reqDnd, onClick = { reqDnd = true }, label = { Text(if (strings.isRu) "DND вкл." else "DND On") })
                        FilterChip(selected = !reqDnd, onClick = { reqDnd = false }, label = { Text(if (strings.isRu) "DND выкл." else "DND Off") })
                    }
                    5 -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = minVol, onValueChange = { minVol = it.filter { c -> c.isDigit() }.take(3) }, label = { Text("Min %") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = maxVol, onValueChange = { maxVol = it.filter { c -> c.isDigit() }.take(3) }, label = { Text("Max %") }, modifier = Modifier.weight(1f))
                    }
                    6 -> {
                        val appInfo = installedApps.firstOrNull { it.packageName == selectedAppPkg }
                        AppSelectionCard(
                            title = if (isException) {
                                if (strings.isRu) "Исключить, когда открыто" else "Exclude when app is open"
                            } else {
                                if (strings.isRu) "Только когда открыто" else "Only when app is open"
                            },
                            appInfo = appInfo,
                            fallbackText = selectedAppLabel.ifBlank { selectedAppPkg.ifBlank { strings.pickApp } },
                            onClick = { showAppPicker = true }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedType != 6 || selectedAppPkg.isNotBlank(),
                onClick = {
                    val cond = when (selectedType) {
                        0 -> ExtraCondition.TimeWindow(
                            startHour = startH.toIntOrNull()?.coerceIn(0, 23) ?: 9,
                            startMinute = 0,
                            endHour = endH.toIntOrNull()?.coerceIn(0, 23) ?: 22,
                            endMinute = 59
                        )
                        1 -> ExtraCondition.BatteryRange(
                            minPct = minBat.toIntOrNull()?.coerceIn(0, 100) ?: 20,
                            maxPct = maxBat.toIntOrNull()?.coerceIn(0, 100) ?: 100
                        )
                        2 -> ExtraCondition.ChargingState(reqCharging)
                        3 -> ExtraCondition.WifiRequired(connected = true, ssidFilter = reqWifiSsid.trim())
                        4 -> ExtraCondition.DndRequired(reqDnd)
                        5 -> ExtraCondition.VolumeRange(
                            stream = VolumeStream.MEDIA,
                            minPct = minVol.toIntOrNull()?.coerceIn(0, 100) ?: 50,
                            maxPct = maxVol.toIntOrNull()?.coerceIn(0, 100) ?: 60
                        )
                        else -> ExtraCondition.ForegroundApp(
                            packageName = selectedAppPkg,
                            appLabel = selectedAppLabel
                        )
                    }
                    onAdd(cond)
                }
            ) {
                Text(strings.add)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )

    if (showAppPicker) {
        AppPickerDialog(
            apps = installedApps,
            strings = strings,
            onSelect = {
                selectedAppPkg = it.packageName
                selectedAppLabel = it.label
                showAppPicker = false
            },
            onDismiss = { showAppPicker = false }
        )
    }
}

@Composable
private fun AppSelectionCard(
    title: String,
    appInfo: InstalledAppInfo?,
    fallbackText: String,
    onClick: () -> Unit
) {
    val bitmap = remember(appInfo?.packageName) {
        runCatching { appInfo?.icon?.toBitmap(72, 72)?.asImageBitmap() }.getOrNull()
    }
    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = null,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Column {
                    Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(appInfo?.label ?: fallbackText, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                }
            }
            Icon(Icons.Rounded.ArrowDropDown, null)
        }
    }
}

private fun volumeStreamLabel(stream: VolumeStream, isRu: Boolean): String = when (stream) {
    VolumeStream.MEDIA -> if (isRu) "Мультимедиа" else "Media"
    VolumeStream.RING -> if (isRu) "Звонок" else "Ring"
    VolumeStream.ALARM -> if (isRu) "Будильник" else "Alarm"
    VolumeStream.NOTIFICATION -> if (isRu) "Уведомления" else "Notifications"
}

private fun triggerKindLabel(kind: TriggerKind, isRu: Boolean): String = when (kind) {
    TriggerKind.APP_OPENED -> if (isRu) "Приложение" else "App Opened"
    TriggerKind.WIFI -> "Wi-Fi"
    TriggerKind.VOLUME -> if (isRu) "Громкость" else "Volume"
    TriggerKind.BLUETOOTH -> "Bluetooth"
    TriggerKind.TIME -> if (isRu) "Время" else "Time"
    TriggerKind.BATTERY -> if (isRu) "Батарея" else "Battery"
    TriggerKind.CHARGER -> if (isRu) "Зарядка" else "Charger"
    TriggerKind.RINGER -> if (isRu) "Режим звука" else "Ringer Mode"
    TriggerKind.DND -> if (isRu) "Не беспокоить" else "DND"
    TriggerKind.HEADSET -> if (isRu) "Наушники" else "Headset"
    TriggerKind.SCREEN -> if (isRu) "Экран" else "Screen"
    TriggerKind.AIRPLANE -> if (isRu) "Авиарежим" else "Airplane"
    TriggerKind.POWER_SAVER -> if (isRu) "Энергосбережение" else "Power Saver"
    TriggerKind.MOBILE_DATA -> if (isRu) "Мобильная сеть" else "Mobile Data"
    TriggerKind.SHAKE -> if (isRu) "Встряхивание" else "Shake"
    TriggerKind.NFC -> "NFC"
    TriggerKind.GEOFENCE -> if (isRu) "Геозона" else "Location"
    TriggerKind.BOOT -> if (isRu) "Загрузка ОС" else "Boot"
}

private fun quickThenLabel(kind: QuickThenKind, isRu: Boolean): String = when (kind) {
    QuickThenKind.VPN_CONNECT -> if (isRu) "Включить VPN" else "Turn On VPN"
    QuickThenKind.CALL_NUMBER -> if (isRu) "Позвонить" else "Call Number"
    QuickThenKind.CONNECT_BLUETOOTH -> if (isRu) "Bluetooth" else "Bluetooth"
    QuickThenKind.SET_RINGER_MODE -> if (isRu) "Режим звука" else "Sound Mode"
    QuickThenKind.SET_VOLUME -> if (isRu) "Громкость" else "Set Volume"
    QuickThenKind.SET_DND -> if (isRu) "Не беспокоить" else "DND"
    QuickThenKind.SET_BRIGHTNESS -> if (isRu) "Яркость" else "Brightness"
    QuickThenKind.MEDIA_CONTROL -> if (isRu) "Плеер" else "Media"
    QuickThenKind.OPEN_APP -> if (isRu) "Открыть приложение" else "Open App"
    QuickThenKind.OPEN_URL -> if (isRu) "Открыть ссылку" else "Open Link"
    QuickThenKind.SHOW_NOTIFICATION -> if (isRu) "Уведомление" else "Notification"
    QuickThenKind.CUSTOM_ACTION -> if (stringsLabelIsRu(isRu)) "Любое действие (${ActionCatalog.all.size})…" else "Any Action (${ActionCatalog.all.size})…"
    QuickThenKind.EXISTING_SHORTCUT -> if (isRu) "Своя команда…" else "Existing Shortcut…"
}

private fun stringsLabelIsRu(isRu: Boolean): Boolean = isRu

private fun describeExtraCondition(cond: ExtraCondition, isRu: Boolean): String = when (cond) {
    is ExtraCondition.BatteryRange ->
        if (isRu) "Батарея ${cond.minPct}–${cond.maxPct}%" else "Battery ${cond.minPct}–${cond.maxPct}%"
    is ExtraCondition.ChargingState ->
        if (cond.isCharging) (if (isRu) "На зарядке" else "Charging") else (if (isRu) "Без зарядки" else "Not charging")
    is ExtraCondition.TimeWindow ->
        String.format(Locale.US, "%02d:%02d–%02d:%02d", cond.startHour, cond.startMinute, cond.endHour, cond.endMinute)
    is ExtraCondition.WifiRequired ->
        if (cond.ssidFilter.isBlank()) "Wi-Fi" else "Wi-Fi: ${cond.ssidFilter}"
    is ExtraCondition.DndRequired ->
        if (cond.enabled) (if (isRu) "DND вкл." else "DND On") else (if (isRu) "DND выкл." else "DND Off")
    is ExtraCondition.VolumeRange ->
        if (isRu) "Громкость ${cond.minPct}–${cond.maxPct}%" else "Vol ${cond.minPct}–${cond.maxPct}%"
    is ExtraCondition.ForegroundApp ->
        if (isRu) "Открыто: ${cond.appLabel.ifBlank { cond.packageName }}" else "App: ${cond.appLabel.ifBlank { cond.packageName }}"
}

private fun describeTrigger(trigger: TriggerConfig, isRu: Boolean): Triple<ImageVector, Color, String> {
    return when (trigger) {
        is TriggerConfig.TimeOfDay -> Triple(
            Icons.Rounded.Schedule,
            Color(0xFFF59E0B),
            String.format(Locale.US, if (isRu) "В %02d:%02d" else "At %02d:%02d", trigger.hour, trigger.minute)
        )
        is TriggerConfig.BatteryLevel -> Triple(
            Icons.Rounded.BatteryChargingFull,
            Color(0xFF10B981),
            when (trigger.comparison) {
                BatteryComparison.BELOW_OR_EQUAL ->
                    if (isRu) "Заряд ≤ ${trigger.threshold}%" else "Battery ≤ ${trigger.threshold}%"
                BatteryComparison.ABOVE_OR_EQUAL ->
                    if (isRu) "Заряд ≥ ${trigger.threshold}%" else "Battery ≥ ${trigger.threshold}%"
                BatteryComparison.IN_RANGE ->
                    if (isRu) "Заряд ${trigger.threshold}–${trigger.maxThreshold}%" else "Battery ${trigger.threshold}–${trigger.maxThreshold}%"
            }
        )
        is TriggerConfig.ChargerState -> Triple(
            Icons.Rounded.Power,
            Color(0xFF16A34A),
            if (trigger.connected) (if (isRu) "Зарядка подключена" else "Charger connected")
            else (if (isRu) "Зарядка отключена" else "Charger disconnected")
        )
        is TriggerConfig.WifiState -> Triple(
            Icons.Rounded.Wifi,
            Color(0xFF0284C7),
            buildString {
                append(if (trigger.connected) (if (isRu) "Wi-Fi подключён" else "Wi-Fi connected") else (if (isRu) "Wi-Fi отключён" else "Wi-Fi disconnected"))
                if (trigger.ssidFilter.isNotBlank()) append(" (${trigger.ssidFilter})")
            }
        )
        is TriggerConfig.BluetoothDevice -> Triple(
            Icons.Rounded.Bluetooth,
            Color(0xFF2563EB),
            buildString {
                append(if (trigger.connected) (if (isRu) "Bluetooth подключён" else "Bluetooth connected") else (if (isRu) "Bluetooth отключён" else "Bluetooth disconnected"))
                if (trigger.deviceNameFilter.isNotBlank()) append(" (${trigger.deviceNameFilter})")
            }
        )
        is TriggerConfig.VolumeLevel -> Triple(
            Icons.AutoMirrored.Rounded.VolumeUp,
            Color(0xFF6366F1),
            if (isRu) "Громкость ${volumeStreamLabel(trigger.stream, true)} ${trigger.minPercent}–${trigger.maxPercent}%"
            else "${volumeStreamLabel(trigger.stream, false)} Volume ${trigger.minPercent}–${trigger.maxPercent}%"
        )
        is TriggerConfig.RingerMode -> Triple(
            Icons.AutoMirrored.Rounded.VolumeUp,
            Color(0xFFEC4899),
            if (isRu) "Режим звука: ${trigger.mode.name}" else "Ringer: ${trigger.mode.name}"
        )
        is TriggerConfig.DndState -> Triple(
            Icons.Rounded.DoNotDisturbOn,
            Color(0xFF7C3AED),
            if (trigger.enabled) (if (isRu) "«Не беспокоить» включён" else "DND Enabled")
            else (if (isRu) "«Не беспокоить» выключен" else "DND Disabled")
        )
        is TriggerConfig.HeadsetState -> Triple(
            Icons.Rounded.Headphones,
            Color(0xFF8B5CF6),
            if (trigger.connected) (if (isRu) "Наушники подключены" else "Headset plugged in")
            else (if (isRu) "Наушники отключены" else "Headset unplugged")
        )
        is TriggerConfig.ScreenState -> Triple(
            Icons.Rounded.PhoneAndroid,
            Color(0xFF475569),
            when (trigger.event) {
                ScreenEventType.SCREEN_ON -> if (isRu) "Экран включён" else "Screen On"
                ScreenEventType.SCREEN_OFF -> if (isRu) "Экран выключен" else "Screen Off"
                ScreenEventType.USER_UNLOCKED -> if (isRu) "Телефон разблокирован" else "Device Unlocked"
            }
        )
        is TriggerConfig.AirplaneMode -> Triple(
            Icons.Rounded.AirplanemodeActive,
            Color(0xFF0EA5E9),
            if (trigger.enabled) (if (isRu) "Авиарежим включён" else "Airplane Mode On")
            else (if (isRu) "Авиарежим выключен" else "Airplane Mode Off")
        )
        is TriggerConfig.PowerSaverState -> Triple(
            Icons.Rounded.BatterySaver,
            Color(0xFFF97316),
            if (trigger.enabled) (if (isRu) "Энергосбережение вкл." else "Power Saver On")
            else (if (isRu) "Энергосбережение выкл." else "Power Saver Off")
        )
        is TriggerConfig.MobileDataState -> Triple(
            Icons.Rounded.NetworkCell,
            Color(0xFF14B8A6),
            if (trigger.connected) (if (isRu) "Мобильный интернет вкл." else "Mobile Data Connected")
            else (if (isRu) "Мобильный интернет выкл." else "Mobile Data Disconnected")
        )
        is TriggerConfig.ShakeGesture -> Triple(
            Icons.Rounded.ScreenRotation,
            Color(0xFFEF4444),
            if (isRu) "Встряхивание телефона" else "Device Shaken"
        )
        is TriggerConfig.DeviceBoot -> Triple(
            Icons.Rounded.PowerSettingsNew,
            Color(0xFF16A34A),
            if (isRu) "После включения устройства" else "On Device Boot"
        )
        is TriggerConfig.AppOpened -> Triple(
            Icons.Rounded.Apps,
            Color(0xFF8B5CF6),
            if (isRu) "Открыто «${trigger.appLabel.ifEmpty { trigger.packageName }}»"
            else "When opening '${trigger.appLabel.ifEmpty { trigger.packageName }}'"
        )
        is TriggerConfig.NfcTag -> Triple(
            Icons.Rounded.Nfc,
            Color(0xFFEC4899),
            if (isRu) "NFC-метка ${trigger.tagLabel.ifEmpty { trigger.tagId.ifEmpty { "(любая)" } }}"
            else "NFC Tag ${trigger.tagLabel.ifEmpty { trigger.tagId.ifEmpty { "(any)" } }}"
        )
        is TriggerConfig.Geofence -> Triple(
            Icons.Rounded.LocationOn,
            Color(0xFFEF4444),
            if (trigger.onEnter) {
                if (isRu) "Вход в «${trigger.label}» (${trigger.radiusMeters.toInt()}м)"
                else "Enter '${trigger.label}' (${trigger.radiusMeters.toInt()}m)"
            } else {
                if (isRu) "Выход из «${trigger.label}» (${trigger.radiusMeters.toInt()}м)"
                else "Leave '${trigger.label}' (${trigger.radiusMeters.toInt()}m)"
            }
        )
    }
}
