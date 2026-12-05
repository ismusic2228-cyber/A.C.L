package com.flowshortcuts.app.ui

import android.Manifest
import android.app.PendingIntent
import android.content.Intent
import android.nfc.NfcAdapter
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.flowshortcuts.app.FlowShortcutsApp
import com.flowshortcuts.app.data.AppLanguage
import com.flowshortcuts.app.domain.model.ExecutionStatus
import com.flowshortcuts.app.domain.model.Shortcut
import com.flowshortcuts.app.engine.ExecutionUiBridge
import com.flowshortcuts.app.engine.InteractivePrompt
import com.flowshortcuts.app.system.NfcHelper
import com.flowshortcuts.app.system.NfcTagScanResult
import com.flowshortcuts.app.system.OtaState
import com.flowshortcuts.app.system.ShortcutWidgetProvider
import com.flowshortcuts.app.system.SystemIntegrationHelper
import com.flowshortcuts.app.ui.components.InteractivePromptOverlay
import com.flowshortcuts.app.ui.screens.AutomationsScreen
import com.flowshortcuts.app.ui.screens.GalleryScreen
import com.flowshortcuts.app.ui.screens.LogsScreen
import com.flowshortcuts.app.ui.screens.OnboardingScreen
import com.flowshortcuts.app.ui.screens.OtaUpdateDialog
import com.flowshortcuts.app.ui.screens.PermissionsDialog
import com.flowshortcuts.app.ui.screens.ShortcutEditorScreen
import com.flowshortcuts.app.ui.screens.ShortcutsGridScreen
import com.flowshortcuts.app.ui.theme.FloatingLiquidGlassNavBar
import com.flowshortcuts.app.ui.theme.FlowShortcutsTheme
import com.flowshortcuts.app.ui.theme.GlassNavItem
import com.flowshortcuts.app.ui.theme.LiquidGlassBackdrop
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

class MainActivity : ComponentActivity() {

    private val app by lazy { FlowShortcutsApp.instance }
    private var nfcAdapter: NfcAdapter? = null

    private var pendingShareText = mutableStateOf<String?>(null)
    private var lastScannedNfcTag = mutableStateOf<NfcTagScanResult?>(null)
    private var pendingNfcWriteShortcut = mutableStateOf<Shortcut?>(null)
    private var statusMessage = mutableStateOf<String?>(null)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        app.automationCoordinator.syncAllTriggers()
    }

    private val importJsonLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val content = runCatching {
                contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (!content.isNullOrBlank()) {
                lifecycleScope.launch {
                    val result = app.repository.importBundleJson(content)
                    val isRu = app.repository.isRussianActive()
                    statusMessage.value = result.fold(
                        onSuccess = { count ->
                            ShortcutWidgetProvider.requestRefresh(this@MainActivity)
                            app.automationCoordinator.syncAllTriggers()
                            if (isRu) "Импортировано команд: $count" else "Imported $count shortcut(s)"
                        },
                        onFailure = { err ->
                            if (isRu) "Ошибка импорта: ${err.message}" else "Import failed: ${err.message}"
                        }
                    )
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        nfcAdapter = NfcAdapter.getDefaultAdapter(this)
        handleIncomingIntent(intent)

        setContent {
            val shortcuts by app.repository.shortcuts.collectAsState()
            val automations by app.repository.automations.collectAsState()
            val logs by app.repository.logs.collectAsState()
            val language by app.repository.language.collectAsState()
            val onboardingCompleted by app.repository.onboardingCompleted.collectAsState()
            val otaUrl by app.repository.otaUrl.collectAsState()
            val otaAutoCheck by app.repository.otaAutoCheck.collectAsState()
            val otaState by app.otaUpdateManager.state.collectAsState()
            val runningId by app.shortcutRunner.runningShortcutId.collectAsState()
            val lastResult by app.shortcutRunner.lastRunResult.collectAsState()

            val isRu = when (language) {
                AppLanguage.RUSSIAN -> true
                AppLanguage.ENGLISH -> false
                AppLanguage.SYSTEM -> Locale.getDefault().language.equals("ru", ignoreCase = true)
            }
            val strings = remember(isRu) { UiStrings(isRu) }

            var selectedTab by remember { mutableIntStateOf(0) }
            var editingShortcut by remember { mutableStateOf<Shortcut?>(null) }
            var showPermissions by remember { mutableStateOf(false) }
            var showOtaDialog by remember { mutableStateOf(false) }
            var replayOnboarding by remember { mutableStateOf(false) }

            val snackbarHostState = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()

            LaunchedEffect(otaAutoCheck) {
                if (otaAutoCheck) {
                    app.otaUpdateManager.checkForUpdate(otaUrl, silentOnError = true)
                }
            }

            LaunchedEffect(otaState) {
                if (otaState is OtaState.Available && onboardingCompleted && !replayOnboarding) {
                    showOtaDialog = true
                }
            }

            LaunchedEffect(lastResult) {
                lastResult?.let { log ->
                    val msg = when (log.status) {
                        ExecutionStatus.SUCCESS ->
                            if (isRu) "«${log.shortcutName}»: выполнено за ${log.durationMs} мс"
                            else "'${log.shortcutName}' completed in ${log.durationMs} ms"
                        ExecutionStatus.FAILED ->
                            if (isRu) "Ошибка «${log.shortcutName}»: ${log.errorMessage}"
                            else "'${log.shortcutName}' failed: ${log.errorMessage}"
                        ExecutionStatus.CANCELLED ->
                            if (isRu) "Отменено" else "Cancelled"
                    }
                    snackbarHostState.showSnackbar(msg)
                    app.shortcutRunner.clearLastResult()
                }
            }

            val toastMsg by statusMessage
            LaunchedEffect(toastMsg) {
                toastMsg?.let {
                    snackbarHostState.showSnackbar(it)
                    statusMessage.value = null
                }
            }

            FlowShortcutsTheme {
                LiquidGlassBackdrop {
                    if (editingShortcut != null) {
                        ShortcutEditorScreen(
                            initialShortcut = editingShortcut!!,
                            allShortcuts = shortcuts,
                            strings = strings,
                            onSave = { updated ->
                                scope.launch {
                                    app.repository.upsertShortcut(updated)
                                    ShortcutWidgetProvider.requestRefresh(this@MainActivity)
                                    editingShortcut = null
                                }
                            },
                            onRunPreview = { preview ->
                                scope.launch {
                                    app.shortcutRunner.runShortcutSync(preview, "Editor Preview")
                                }
                            },
                            onBack = { editingShortcut = null }
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize()) {
                            when (selectedTab) {
                                0 -> ShortcutsGridScreen(
                                    shortcuts = shortcuts,
                                    runningShortcutId = runningId,
                                    strings = strings,
                                    onRunShortcut = { sc ->
                                        app.shortcutRunner.runShortcutAsync(sc.id, "Manual")
                                    },
                                    onEditShortcut = { sc -> editingShortcut = sc },
                                    onCreateShortcut = {
                                        editingShortcut = Shortcut(name = strings.newShortcut)
                                    },
                                    onDuplicateShortcut = { sc ->
                                        scope.launch {
                                            app.repository.duplicateShortcut(sc)
                                            ShortcutWidgetProvider.requestRefresh(this@MainActivity)
                                        }
                                    },
                                    onDeleteShortcut = { sc ->
                                        scope.launch {
                                            app.repository.deleteShortcut(sc.id)
                                            ShortcutWidgetProvider.requestRefresh(this@MainActivity)
                                            app.automationCoordinator.syncAllTriggers()
                                        }
                                    },
                                    onPinShortcut = { sc ->
                                        val pinned = SystemIntegrationHelper.pinShortcutToHome(this@MainActivity, sc)
                                        statusMessage.value = if (pinned) {
                                            if (isRu) "Ярлык добавлен на экран «Домой»" else "Pinned to Home Screen"
                                        } else {
                                            if (isRu) "Лаунчер не поддерживает закрепление" else "Launcher does not support pinning"
                                        }
                                    },
                                    onWriteToNfc = { sc ->
                                        pendingNfcWriteShortcut.value = sc
                                    },
                                    onExportJson = { exportShortcutsJson() },
                                    onImportJson = { importJsonLauncher.launch("*/*") },
                                    onOpenPermissions = { showPermissions = true },
                                    onOpenOnboarding = { replayOnboarding = true },
                                    onOpenOtaUpdates = { showOtaDialog = true },
                                    hasOtaUpdate = otaState is OtaState.Available || otaState is OtaState.ReadyToInstall
                                )

                                1 -> AutomationsScreen(
                                    automations = automations,
                                    shortcuts = shortcuts,
                                    lastScannedNfcTag = lastScannedNfcTag.value,
                                    strings = strings,
                                    onSaveRule = { rule ->
                                        scope.launch {
                                            app.repository.upsertAutomation(rule)
                                            app.automationCoordinator.syncAllTriggers()
                                        }
                                    },
                                    onCreateRuleWithNewShortcut = { newShortcut, newRule ->
                                        scope.launch {
                                            app.repository.upsertShortcut(newShortcut)
                                            app.repository.upsertAutomation(newRule)
                                            ShortcutWidgetProvider.requestRefresh(this@MainActivity)
                                            app.automationCoordinator.syncAllTriggers()
                                        }
                                    },
                                    onDeleteRule = { rule ->
                                        scope.launch {
                                            app.repository.deleteAutomation(rule.id)
                                            app.automationCoordinator.syncAllTriggers()
                                        }
                                    },
                                    onTestShortcut = { sc ->
                                        app.shortcutRunner.runShortcutAsync(sc.id, "Automation Test")
                                    },
                                    onEditShortcut = { sc ->
                                        editingShortcut = sc
                                    },
                                    onRequestRuntimePermissions = {
                                        requestAllRuntimePermissions()
                                    }
                                )

                                2 -> GalleryScreen(
                                    strings = strings,
                                    onAddTemplate = { tpl ->
                                        scope.launch {
                                            val built = tpl.builder(isRu)
                                            app.repository.upsertShortcut(built)
                                            ShortcutWidgetProvider.requestRefresh(this@MainActivity)
                                            statusMessage.value = if (isRu) {
                                                "Команда «${built.name}» добавлена"
                                            } else {
                                                "Added '${built.name}' to Shortcuts"
                                            }
                                            selectedTab = 0
                                        }
                                    }
                                )

                                3 -> LogsScreen(
                                    logs = logs,
                                    strings = strings,
                                    onClearLogs = {
                                        scope.launch { app.repository.clearLogs() }
                                    }
                                )
                            }

                            SnackbarHost(
                                hostState = snackbarHostState,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                                    .padding(bottom = 86.dp)
                            )

                            FloatingLiquidGlassNavBar(
                                items = listOf(
                                    GlassNavItem(strings.tabShortcuts, ShortcutIcons.comLabIcon),
                                    GlassNavItem(strings.tabAutomation, Icons.Rounded.Schedule),
                                    GlassNavItem(strings.tabGallery, Icons.Rounded.AutoAwesome),
                                    GlassNavItem(strings.tabActivity, Icons.Rounded.History)
                                ),
                                selectedIndex = selectedTab,
                                onSelect = { selectedTab = it },
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                    }

                    if (showPermissions) {
                        PermissionsDialog(
                            currentLanguage = language,
                            strings = strings,
                            onChangeLanguage = { app.repository.setLanguage(it) },
                            onRequestRuntimePermissions = { requestAllRuntimePermissions() },
                            onOpenGuide = {
                                showPermissions = false
                                replayOnboarding = true
                            },
                            onOpenOtaUpdates = {
                                showPermissions = false
                                showOtaDialog = true
                            },
                            onDismiss = { showPermissions = false }
                        )
                    }

                    if (showOtaDialog) {
                        OtaUpdateDialog(
                            otaState = otaState,
                            otaUrl = otaUrl,
                            otaAutoCheck = otaAutoCheck,
                            canInstallPackages = app.otaUpdateManager.canRequestPackageInstalls(),
                            strings = strings,
                            onToggleAutoCheck = { app.repository.setOtaAutoCheck(it) },
                            onCheckNow = { url ->
                                scope.launch { app.otaUpdateManager.checkForUpdate(url, silentOnError = false) }
                            },
                            onDownloadAndInstall = { info ->
                                scope.launch { app.otaUpdateManager.downloadAndInstall(info) }
                            },
                            onLaunchInstaller = { apkFile ->
                                app.otaUpdateManager.launchInstaller(apkFile)
                            },
                            onDismiss = { showOtaDialog = false }
                        )
                    }

                    val nfcWriteSc = pendingNfcWriteShortcut.value
                    if (nfcWriteSc != null) {
                        val nfcReady = nfcAdapter?.isEnabled == true
                        AlertDialog(
                            onDismissRequest = { pendingNfcWriteShortcut.value = null },
                            title = {
                                Text(if (isRu) "Запись на NFC-метку" else "Write Shortcut to NFC")
                            },
                            text = {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Surface(
                                        color = Color(0xFFEC4899).copy(alpha = 0.16f),
                                        shape = CircleShape,
                                        modifier = Modifier.size(70.dp)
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
                                        text = if (isRu) {
                                            "Приложите NFC-метку к телефону, чтобы записать команду «${nfcWriteSc.name}». После этого метка будет запускать её автоматически!"
                                        } else {
                                            "Hold an NFC tag to your phone to write '${nfcWriteSc.name}'. Tapping the tag anytime will launch this shortcut!"
                                        },
                                        textAlign = TextAlign.Center,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    if (!nfcReady) {
                                        Spacer(Modifier.height(12.dp))
                                        OutlinedButton(
                                            onClick = { startActivity(Intent(Settings.ACTION_NFC_SETTINGS)) }
                                        ) {
                                            Text(if (isRu) "Включить NFC" else "Enable NFC")
                                        }
                                    }
                                }
                            },
                            confirmButton = {},
                            dismissButton = {
                                TextButton(onClick = { pendingNfcWriteShortcut.value = null }) {
                                    Text(strings.cancel)
                                }
                            }
                        )
                    }

                    val sharePayload = pendingShareText.value
                    if (sharePayload != null) {
                        val shareTargets = shortcuts.filter { it.showInShareSheet }
                        AlertDialog(
                            onDismissRequest = { pendingShareText.value = null },
                            title = {
                                Text(if (isRu) "Запустить команду с текстом" else "Run Shortcut on Shared Text")
                            },
                            text = {
                                Column {
                                    Text(
                                        text = sharePayload.take(120),
                                        modifier = Modifier.padding(bottom = 8.dp)
                                    )
                                    HorizontalDivider()
                                    LazyColumn {
                                        items(shareTargets, key = { it.id }) { sc ->
                                            ListItem(
                                                headlineContent = { Text(sc.name) },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        pendingShareText.value = null
                                                        app.shortcutRunner.runShortcutAsync(
                                                            shortcutId = sc.id,
                                                            triggerSource = "Share Sheet",
                                                            extraVariables = mapOf(
                                                                "ShareInput" to sharePayload,
                                                                "PreviousOutput" to sharePayload
                                                            )
                                                        )
                                                    }
                                            )
                                        }
                                    }
                                }
                            },
                            confirmButton = {},
                            dismissButton = {
                                TextButton(onClick = { pendingShareText.value = null }) {
                                    Text(strings.cancel)
                                }
                            }
                        )
                    }

                    InteractivePromptOverlay(strings = strings)

                    AnimatedVisibility(
                        visible = !onboardingCompleted || replayOnboarding,
                        enter = fadeIn(tween(420)) + scaleIn(initialScale = 0.96f, animationSpec = tween(420)),
                        exit = fadeOut(tween(320)) + scaleOut(targetScale = 1.04f, animationSpec = tween(320))
                    ) {
                        OnboardingScreen(
                            strings = strings,
                            onFinish = {
                                app.repository.markOnboardingCompleted()
                                replayOnboarding = false
                            },
                            onFinishAndOpenPermissions = {
                                app.repository.markOnboardingCompleted()
                                replayOnboarding = false
                                showPermissions = true
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        ExecutionUiBridge.isUiForeground = true
        enableNfcForegroundDispatch()
    }

    override fun onPause() {
        ExecutionUiBridge.isUiForeground = false
        disableNfcForegroundDispatch()
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        intent ?: return
        val isRu = app.repository.isRussianActive()
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (!text.isNullOrBlank()) {
                    pendingShareText.value = text
                }
            }
            Intent.ACTION_VIEW -> {
                val data = intent.data
                if (data?.scheme == "flowshortcuts" && data.host == "run") {
                    val shortcutId = data.pathSegments.firstOrNull()
                    if (!shortcutId.isNullOrBlank()) {
                        app.shortcutRunner.runShortcutAsync(shortcutId, "Deep Link")
                    }
                }
            }
            NfcAdapter.ACTION_NDEF_DISCOVERED,
            NfcAdapter.ACTION_TAG_DISCOVERED,
            NfcAdapter.ACTION_TECH_DISCOVERED -> {
                val tag = NfcHelper.extractTagFromIntent(intent) ?: return

                // 1. Interactive workflow NFC Scan / Write step
                when (val activePrompt = ExecutionUiBridge.activePrompt.value) {
                    is InteractivePrompt.NfcScan -> {
                        val parsed = NfcHelper.parseTag(tag, intent)
                        lastScannedNfcTag.value = parsed
                        ExecutionUiBridge.submitNfcScanResult(parsed)
                        return
                    }
                    is InteractivePrompt.NfcWrite -> {
                        val res = NfcHelper.writeTextOrUriToTag(tag, activePrompt.content, activePrompt.asUri)
                        ExecutionUiBridge.submitResponse(
                            res.fold(onSuccess = { "OK" }, onFailure = { "ERROR:${it.message}" })
                        )
                        return
                    }
                    else -> Unit
                }

                // 2. Writing a Shortcut deep link directly to NFC tag from grid menu
                val writeTarget = pendingNfcWriteShortcut.value
                if (writeTarget != null) {
                    val res = NfcHelper.writeShortcutUriToTag(tag, writeTarget.id)
                    pendingNfcWriteShortcut.value = null
                    statusMessage.value = res.fold(
                        onSuccess = {
                            if (isRu) "Записано на NFC-метку: «${writeTarget.name}»"
                            else "Written to NFC tag: '${writeTarget.name}'"
                        },
                        onFailure = { err ->
                            if (isRu) "Ошибка записи NFC: ${err.message}"
                            else "NFC write failed: ${err.message}"
                        }
                    )
                    return
                }

                // 3. Normal tag discovery -> parse payload & run deep-link / matching automation rules
                val parsed = NfcHelper.parseTag(tag, intent)
                lastScannedNfcTag.value = parsed

                val payloadUriLine = parsed.payloadText.lines()
                    .firstOrNull { it.trim().startsWith("flowshortcuts://run/") }
                    ?.trim()

                if (payloadUriLine != null) {
                    val shortcutId = payloadUriLine.removePrefix("flowshortcuts://run/").trim()
                    if (shortcutId.isNotEmpty()) {
                        app.shortcutRunner.runShortcutAsync(
                            shortcutId = shortcutId,
                            triggerSource = "NFC Tag (${parsed.tagId})",
                            extraVariables = mapOf(
                                "NfcTagId" to parsed.tagId,
                                "NfcPayload" to parsed.payloadText
                            )
                        )
                    }
                } else {
                    statusMessage.value = "NFC: ${parsed.tagId}"
                }

                if (parsed.tagId.isNotEmpty()) {
                    app.automationCoordinator.handleNfcTag(parsed.tagId)
                }
            }
        }
    }

    private fun enableNfcForegroundDispatch() {
        val adapter = nfcAdapter ?: return
        val pi = PendingIntent.getActivity(
            this,
            0,
            Intent(this, javaClass).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_MUTABLE
        )
        runCatching { adapter.enableForegroundDispatch(this, pi, null, null) }
    }

    private fun disableNfcForegroundDispatch() {
        runCatching { nfcAdapter?.disableForegroundDispatch(this) }
    }

    private fun requestAllRuntimePermissions() {
        val list = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.CALL_PHONE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            list.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            list.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        listOf(
            "org.amnezia.awg.permission.CONTROL_TUNNELS",
            "com.wireguard.android.permission.CONTROL_TUNNELS"
        ).forEach { perm ->
            if (runCatching { packageManager.getPermissionInfo(perm, 0) }.isSuccess) {
                list.add(perm)
            }
        }
        permissionLauncher.launch(list.toTypedArray())
    }

    private fun exportShortcutsJson() {
        val jsonText = app.repository.exportBundleJson()
        val exportFile = File(cacheDir, "flowshortcuts_backup.json")
        exportFile.writeText(jsonText)
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", exportFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(shareIntent, "Export Shortcuts JSON"))
    }
}
