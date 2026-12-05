package com.flowshortcuts.app.system

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.Location
import android.location.LocationManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.CancellationSignal
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.AlarmClock
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.view.KeyEvent
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.flowshortcuts.app.FlowShortcutsApp
import com.flowshortcuts.app.R
import com.flowshortcuts.app.domain.model.ActionStep
import com.flowshortcuts.app.domain.model.ActionType
import com.flowshortcuts.app.domain.model.RevertOperation
import com.flowshortcuts.app.engine.ActionExecutor
import com.flowshortcuts.app.engine.ActionResult
import com.flowshortcuts.app.engine.ExecutionContext
import com.flowshortcuts.app.engine.ExecutionUiBridge
import com.flowshortcuts.app.ui.MainActivity
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume
import kotlin.math.roundToInt

class AndroidActionExecutor(private val context: Context) : ActionExecutor {

    private val notificationIdCounter = AtomicInteger(1000)

    @Volatile
    private var isTorchOn: Boolean = false

    private val cameraManager: CameraManager? by lazy {
        context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    }

    init {
        runCatching {
            cameraManager?.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    isTorchOn = enabled
                }
            }, null)
        }
        ensureAlertNotificationChannel()
    }

    fun buildDynamicSystemVariables(): Map<String, String> {
        val now = Date()
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(now)
        val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
        val (batteryPct, isCharging) = readBatteryInfo()
        return mapOf(
            "CurrentDate" to dateStr,
            "CurrentTime" to timeStr,
            "BatteryLevel" to batteryPct.toString(),
            "IsCharging" to isCharging.toString(),
            "DeviceName" to "${Build.MANUFACTURER} ${Build.MODEL}"
        )
    }

    override suspend fun execute(step: ActionStep, context: ExecutionContext): ActionResult {
        return when (step.type) {
            ActionType.ASK_INPUT -> executeAskInput(step, context)
            ActionType.CHOOSE_FROM_MENU -> executeChooseFromMenu(step, context)
            ActionType.SHOW_ALERT -> executeShowAlert(step, context)
            ActionType.SET_BRIGHTNESS -> executeSetBrightness(step, context)
            ActionType.TOGGLE_FLASHLIGHT -> executeFlashlight(step, context)
            ActionType.SET_VOLUME -> executeSetVolume(step, context)
            ActionType.SET_DND -> executeSetDnd(step, context)
            ActionType.OPEN_SETTINGS_PANEL -> executeOpenSettingsPanel(step)
            ActionType.VIBRATE -> executeVibrate(step, context)
            ActionType.GET_BATTERY_STATUS -> executeGetBatteryStatus(context)
            ActionType.GET_LOCATION -> executeGetLocation(context)
            ActionType.ACCESSIBILITY_ACTION -> executeAccessibilityAction(step)
            ActionType.CONTROL_VPN -> executeControlVpn(step, context)
            ActionType.CLICK_UI_TEXT -> executeClickUiText(step, context)
            ActionType.CONNECT_BLUETOOTH -> executeConnectBluetooth(step, context)
            ActionType.SET_RINGER_MODE -> executeSetRingerMode(step, context)
            ActionType.MEDIA_CONTROL -> executeMediaControl(step, context)
            ActionType.READ_NFC_TAG -> executeReadNfcTag(step, context)
            ActionType.WRITE_NFC_TAG -> executeWriteNfcTag(step, context)
            ActionType.OPEN_APP -> executeOpenApp(step, context)
            ActionType.OPEN_URL -> executeOpenUrl(step, context)
            ActionType.CALL_NUMBER -> executeCallNumber(step, context)
            ActionType.SEND_APP_INTENT -> executeSendAppIntent(step, context)
            ActionType.SHOW_NOTIFICATION -> executeShowNotification(step, context)
            ActionType.SET_ALARM -> executeSetAlarm(step, context)
            ActionType.START_TIMER -> executeStartTimer(step, context)
            ActionType.SPEAK_TEXT -> executeSpeakText(step, context)
            ActionType.GET_CLIPBOARD -> executeGetClipboard()
            ActionType.SET_CLIPBOARD -> executeSetClipboard(step, context)
            ActionType.SAVE_FILE -> executeSaveFile(step, context)
            ActionType.READ_FILE -> executeReadFile(step, context)
            ActionType.SHARE_TEXT -> executeShareText(step, context)
            ActionType.HTTP_REQUEST -> executeHttpRequest(step, context)
            else -> ActionResult(summary = "Unsupported action: ${step.type}")
        }
    }

    private suspend fun executeAskInput(step: ActionStep, execCtx: ExecutionContext): ActionResult {
        val prompt = execCtx.resolve(step.parameters["prompt"] ?: "Enter input")
        val defaultVal = execCtx.resolve(step.parameters["defaultValue"].orEmpty())
        val answer = ExecutionUiBridge.requestTextInput(step.id, prompt, defaultVal)
            ?: throw IllegalStateException("Input cancelled by user")
        return ActionResult(output = answer, summary = "Input: ${answer.take(60)}")
    }

    private suspend fun executeChooseFromMenu(step: ActionStep, execCtx: ExecutionContext): ActionResult {
        val prompt = execCtx.resolve(step.parameters["prompt"] ?: "Choose")
        val rawOptions = execCtx.resolve(step.parameters["options"].orEmpty())
        val options = rawOptions.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (options.isEmpty()) throw IllegalArgumentException("Menu options are empty")
        val chosen = ExecutionUiBridge.requestMenuChoice(step.id, prompt, options)
            ?: throw IllegalStateException("Menu cancelled by user")
        return ActionResult(output = chosen, summary = "Selected: $chosen")
    }

    private suspend fun executeShowAlert(step: ActionStep, execCtx: ExecutionContext): ActionResult {
        val title = execCtx.resolve(step.parameters["title"] ?: "Result")
        val message = execCtx.resolve(step.parameters["message"].orEmpty())
        ExecutionUiBridge.showAlert(step.id, title, message)
        return ActionResult(output = message, summary = "Alert shown")
    }

    private fun executeSetBrightness(step: ActionStep, execCtx: ExecutionContext): ActionResult {
        if (!Settings.System.canWrite(context)) {
            throw SecurityException("Missing WRITE_SETTINGS permission. Grant 'Modify system settings' in Permissions.")
        }
        val prevMode = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE)
        }.getOrDefault(Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
        val prevValue = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        }.getOrDefault(128)
        val pct = execCtx.resolve(step.parameters["level"] ?: "50")
            .toIntOrNull()?.coerceIn(0, 100) ?: 50
        val value255 = ((pct / 100f) * 255f).roundToInt().coerceIn(1, 255)
        Settings.System.putInt(
            context.contentResolver,
            Settings.System.SCREEN_BRIGHTNESS_MODE,
            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
        )
        Settings.System.putInt(
            context.contentResolver,
            Settings.System.SCREEN_BRIGHTNESS,
            value255
        )
        execCtx.recordRevert(RevertOperation.RestoreBrightness(prevMode, prevValue))
        return ActionResult(output = pct.toString(), summary = "Brightness set to $pct%")
    }

    private fun executeFlashlight(step: ActionStep, execCtx: ExecutionContext): ActionResult {
        val mgr = cameraManager ?: throw IllegalStateException("CameraManager unavailable")
        val cameraId = mgr.cameraIdList.firstOrNull { id ->
            mgr.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: throw IllegalStateException("No flashlight available on device")

        val prevTorchOn = isTorchOn
        val mode = step.parameters["mode"] ?: "TOGGLE"
        val targetState = when (mode) {
            "ON" -> true
            "OFF" -> false
            else -> !prevTorchOn
        }
        mgr.setTorchMode(cameraId, targetState)
        isTorchOn = targetState
        if (targetState != prevTorchOn) {
            execCtx.recordRevert(RevertOperation.RestoreFlashlight(prevTorchOn))
        }
        val stateLabel = if (targetState) "ON" else "OFF"
        return ActionResult(output = stateLabel, summary = "Flashlight $stateLabel")
    }

    private fun executeSetVolume(step: ActionStep, execCtx: ExecutionContext): ActionResult {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val streamType = when (step.parameters["stream"] ?: "MEDIA") {
            "RING" -> AudioManager.STREAM_RING
            "ALARM" -> AudioManager.STREAM_ALARM
            "NOTIFICATION" -> AudioManager.STREAM_NOTIFICATION
            else -> AudioManager.STREAM_MUSIC
        }
        val prevLevel = audio.getStreamVolume(streamType)
        val pct = execCtx.resolve(step.parameters["level"] ?: "50")
            .toIntOrNull()?.coerceIn(0, 100) ?: 50
        val maxVol = audio.getStreamMaxVolume(streamType)
        val targetVol = ((pct / 100f) * maxVol).roundToInt().coerceIn(0, maxVol)
        audio.setStreamVolume(streamType, targetVol, 0)
        if (targetVol != prevLevel) {
            execCtx.recordRevert(RevertOperation.RestoreVolume(streamType, prevLevel))
        }
        return ActionResult(output = pct.toString(), summary = "Volume ${step.parameters["stream"]} -> $pct%")
    }

    private fun executeSetDnd(step: ActionStep, execCtx: ExecutionContext): ActionResult {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.isNotificationPolicyAccessGranted) {
            throw SecurityException("Missing Do Not Disturb access. Grant it in Permissions.")
        }
        val mode = step.parameters["mode"] ?: "TOGGLE"
        val prevFilter = nm.currentInterruptionFilter
        val currentlyOn = prevFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        val enable = when (mode) {
            "ON" -> true
            "OFF" -> false
            else -> !currentlyOn
        }
        nm.setInterruptionFilter(
            if (enable) NotificationManager.INTERRUPTION_FILTER_PRIORITY
            else NotificationManager.INTERRUPTION_FILTER_ALL
        )
        if (enable != currentlyOn) {
            execCtx.recordRevert(RevertOperation.RestoreDnd(prevFilter))
        }
        val state = if (enable) "ON" else "OFF"
        return ActionResult(output = state, summary = "DND $state")
    }

    private fun executeOpenSettingsPanel(step: ActionStep): ActionResult {
        val panel = step.parameters["panel"] ?: "WIFI"
        val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            when (panel) {
                "INTERNET" -> Settings.Panel.ACTION_INTERNET_CONNECTIVITY
                "VOLUME" -> Settings.Panel.ACTION_VOLUME
                "NFC" -> Settings.Panel.ACTION_NFC
                "BLUETOOTH" -> Settings.ACTION_BLUETOOTH_SETTINGS
                else -> Settings.Panel.ACTION_WIFI
            }
        } else {
            when (panel) {
                "BLUETOOTH" -> Settings.ACTION_BLUETOOTH_SETTINGS
                "NFC" -> Settings.ACTION_NFC_SETTINGS
                "VOLUME" -> Settings.ACTION_SOUND_SETTINGS
                else -> Settings.ACTION_WIFI_SETTINGS
            }
        }
        val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return ActionResult(summary = "Opened $panel settings")
    }

    private fun executeVibrate(step: ActionStep, execCtx: ExecutionContext): ActionResult {
        val ms = execCtx.resolve(step.parameters["durationMs"] ?: "250")
            .toLongOrNull()?.coerceIn(20L, 5000L) ?: 250L
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        return ActionResult(summary = "Vibrated ${ms}ms")
    }

    private fun readBatteryInfo(): Pair<Int, Boolean> {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        }
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return pct to isCharging
    }

    private fun executeGetBatteryStatus(execCtx: ExecutionContext): ActionResult {
        val (pct, charging) = readBatteryInfo()
        execCtx.variables["BatteryLevel"] = pct.toString()
        execCtx.variables["IsCharging"] = charging.toString()
        return ActionResult(output = pct.toString(), summary = "Battery $pct% (charging=$charging)")
    }

    @SuppressLint("MissingPermission")
    private suspend fun executeGetLocation(execCtx: ExecutionContext): ActionResult {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) {
            throw SecurityException("Location permission not granted")
        }

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            .filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }

        var location: Location? = providers.firstNotNullOfOrNull { provider ->
            runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
        }

        if (location == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && providers.isNotEmpty()) {
            location = withTimeoutOrNull(5000L) {
                suspendCancellableCoroutine { cont ->
                    val signal = CancellationSignal()
                    cont.invokeOnCancellation { signal.cancel() }
                    lm.getCurrentLocation(
                        providers.first(),
                        signal,
                        context.mainExecutor
                    ) { loc ->
                        if (cont.isActive) cont.resume(loc)
                    }
                }
            }
        }

        val resolved = location ?: throw IllegalStateException("Unable to obtain device location")
        val lat = String.format(Locale.US, "%.6f", resolved.latitude)
        val lon = String.format(Locale.US, "%.6f", resolved.longitude)
        execCtx.variables["LocationLat"] = lat
        execCtx.variables["LocationLon"] = lon
        val mapsLink = "https://maps.google.com/?q=$lat,$lon"
        return ActionResult(output = mapsLink, summary = "Location: $lat, $lon")
    }

    private fun startActivitySafely(intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val starter: Context = AppMonitorAccessibilityService.instance ?: context
        starter.startActivity(intent)
    }

    private fun executeAccessibilityAction(step: ActionStep): ActionResult {
        val service = AppMonitorAccessibilityService.instance
            ?: throw IllegalStateException("Accessibility Service is not enabled. Enable it in Permissions.")
        val actionKey = step.parameters["action"] ?: "SCREENSHOT"
        val success = service.performSystemAction(actionKey)
        if (!success) throw IllegalStateException("System action '$actionKey' failed or unsupported on this Android version")
        return ActionResult(summary = "Performed $actionKey")
    }

    private fun isAnyVpnActive(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        @Suppress("DEPRECATION")
        return cm.allNetworks.any { network ->
            cm.getNetworkCapabilities(network)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        }
    }

    private fun sendWireGuardTunnelBroadcast(targetPkg: String, tunnel: String, turnUp: Boolean): Boolean {
        val resolvedPkg = targetPkg.ifEmpty { "com.wireguard.android" }
        val isAmnezia = resolvedPkg.contains("amnezia", ignoreCase = true)
        val requiredPerm = if (isAmnezia) {
            "org.amnezia.awg.permission.CONTROL_TUNNELS"
        } else {
            "com.wireguard.android.permission.CONTROL_TUNNELS"
        }
        val permDeclared = runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPermissionInfo(requiredPerm, 0)
        }.isSuccess
        if (permDeclared && context.checkSelfPermission(requiredPerm) != PackageManager.PERMISSION_GRANTED) {
            if (turnUp) {
                throw SecurityException("Missing $requiredPerm permission. Grant tunnel control in Permissions.")
            }
            return false
        }
        val actionName = if (isAmnezia) {
            if (turnUp) "org.amnezia.awg.action.SET_TUNNEL_UP" else "org.amnezia.awg.action.SET_TUNNEL_DOWN"
        } else {
            if (turnUp) "com.wireguard.android.action.SET_TUNNEL_UP" else "com.wireguard.android.action.SET_TUNNEL_DOWN"
        }
        val intent = Intent(actionName).apply {
            setPackage(resolvedPkg)
            addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
            if (tunnel.isNotEmpty()) putExtra("tunnel", tunnel)
        }
        context.sendBroadcast(intent)
        return true
    }

    private fun deriveOffBroadcastAction(actionName: String): String? {
        val swapped = when {
            actionName.contains("START", ignoreCase = false) -> actionName.replace("START", "STOP")
            actionName.contains("ENABLE", ignoreCase = false) -> actionName.replace("ENABLE", "DISABLE")
            actionName.contains("_ON", ignoreCase = false) -> actionName.replace("_ON", "_OFF")
            else -> null
        }
        return swapped?.takeIf { it != actionName }
    }

    private suspend fun executeControlVpn(step: ActionStep, execCtx: ExecutionContext): ActionResult {
        val mode = step.parameters["mode"] ?: "QUICK_TILE_TOGGLE"
        val pkg = execCtx.resolve(step.parameters["packageName"].orEmpty()).trim()

        if (mode != "VPN_SETTINGS" && isAnyVpnActive()) {
            return ActionResult(output = "ACTIVE", summary = "VPN already active (skipped)")
        }

        if (mode == "VPN_SETTINGS") {
            val intent = Intent(Settings.ACTION_VPN_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return ActionResult(summary = "Opened Android VPN settings")
        }

        if (mode == "WIREGUARD_TUNNEL") {
            val tunnel = execCtx.resolve(step.parameters["tunnelName"].orEmpty()).trim()
            val targetPkg = pkg.ifEmpty { "com.wireguard.android" }
            sendWireGuardTunnelBroadcast(targetPkg, tunnel, turnUp = true)
            repeat(13) {
                delay(200)
                if (isAnyVpnActive()) {
                    execCtx.recordRevert(
                        RevertOperation.VpnDisconnect(
                            mode = "WIREGUARD_TUNNEL",
                            packageName = targetPkg,
                            tunnelName = tunnel
                        )
                    )
                    return ActionResult(
                        output = "ACTIVE",
                        summary = "Background VPN connected ($targetPkg: $tunnel)"
                    )
                }
            }
            throw IllegalStateException(
                "VPN did not connect ($targetPkg: $tunnel). Enable 'Allow remote control apps' in VPN Settings -> Advanced and verify tunnel name."
            )
        }

        if (mode == "SILENT_BROADCAST") {
            val actionName = execCtx.resolve(step.parameters["broadcastAction"].orEmpty()).trim()
            if (actionName.isEmpty()) throw IllegalArgumentException("Broadcast action is empty")
            val intent = Intent(actionName).apply {
                if (pkg.isNotEmpty()) setPackage(pkg)
            }
            context.sendBroadcast(intent)
            deriveOffBroadcastAction(actionName)?.let { offAction ->
                execCtx.recordRevert(
                    RevertOperation.VpnDisconnect(
                        mode = "SILENT_BROADCAST",
                        packageName = pkg,
                        broadcastAction = offAction
                    )
                )
            }
            return ActionResult(summary = "Sent background broadcast: $actionName")
        }

        if (mode == "QUICK_TILE_TOGGLE") {
            val service = AppMonitorAccessibilityService.instance
                ?: throw IllegalStateException("Enable Accessibility Service to toggle VPN via Quick Settings tile")
            runCatching {
                FlowShortcutsApp.instance.automationCoordinator.suppressAppTriggers(5_000L)
            }
            val rawTiles = execCtx.resolve(
                step.parameters["tileKeywords"].orEmpty()
                    .ifBlank { "VPN,WireGuard,Amnezia,v2rayNG,Outline,AdGuard,Happ" }
            )
            val keywords = rawTiles.split(",").map { it.trim() }.filter { it.isNotEmpty() }

            service.performSystemAction("QUICK_SETTINGS")
            delay(500)
            var outcome = service.findAndTapQuickTile(keywords, onlyIfInactive = true)
            if (outcome == TileTapOutcome.NOT_FOUND) {
                delay(350)
                outcome = service.findAndTapQuickTile(keywords, onlyIfInactive = true)
            }
            delay(200)
            service.performSystemAction("BACK")

            return when (outcome) {
                TileTapOutcome.CLICKED -> {
                    execCtx.recordRevert(
                        RevertOperation.VpnDisconnect(
                            mode = "QUICK_TILE_TOGGLE",
                            packageName = pkg,
                            tileKeywords = rawTiles
                        )
                    )
                    ActionResult(summary = "Toggled VPN tile in Quick Settings (no app opened)")
                }
                TileTapOutcome.ALREADY_ON -> ActionResult(summary = "VPN tile already active")
                TileTapOutcome.NOT_FOUND -> throw IllegalStateException("VPN Quick Settings tile not found for: $rawTiles")
            }
        }

        if (pkg.isEmpty()) {
            startActivitySafely(Intent(Settings.ACTION_VPN_SETTINGS))
            return ActionResult(summary = "Opened Android VPN settings")
        }

        // AUTO_TAP_APP: Launch VPN app -> wait for window -> tap Connect via Accessibility -> optionally return
        val previousPkg = execCtx.variables["TriggerData"]?.takeIf { it.contains(".") }
            ?: AppMonitorAccessibilityService.currentForegroundPackage
        val returnBack = (step.parameters["returnBack"] ?: "true").equals("true", ignoreCase = true)

        runCatching {
            FlowShortcutsApp.instance.automationCoordinator.suppressAppTriggers(12_000L)
        }

        val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
            ?: throw IllegalStateException("VPN app not found: $pkg")
        startActivitySafely(launchIntent)

        val service = AppMonitorAccessibilityService.instance
        if (service == null) {
            return ActionResult(summary = "Opened $pkg (enable Accessibility for auto-connect)")
        }

        // Wait up to 4.5s for the VPN app window to appear
        var windowReady = false
        repeat(18) {
            delay(250)
            if (AppMonitorAccessibilityService.currentForegroundPackage == pkg) {
                windowReady = true
                return@repeat
            }
        }
        if (windowReady) {
            delay(450)
        }

        val rawKeywords = execCtx.resolve(
            step.parameters["buttonText"].orEmpty().ifBlank { "Подключить,Connect,Start,Включить,On" }
        )
        val keywords = rawKeywords.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val clicked = service.clickButtonByKeywords(
            keywords = keywords,
            targetPackage = pkg,
            allowToggleFallback = true
        )

        if (clicked) {
            execCtx.recordRevert(
                RevertOperation.VpnDisconnect(
                    mode = "AUTO_TAP_APP",
                    packageName = pkg,
                    buttonText = rawKeywords
                )
            )
        }

        if (returnBack && previousPkg.isNotEmpty() && previousPkg != context.packageName && previousPkg != pkg) {
            delay(850)
            context.packageManager.getLaunchIntentForPackage(previousPkg)?.let { backIntent ->
                startActivitySafely(backIntent)
            }
        }

        return ActionResult(
            summary = if (clicked) "VPN connected via $pkg" else "Opened $pkg (button not found automatically)"
        )
    }

    private suspend fun executeClickUiText(step: ActionStep, execCtx: ExecutionContext): ActionResult {
        val service = AppMonitorAccessibilityService.instance
            ?: throw IllegalStateException("Accessibility Service is not enabled. Enable it in Permissions.")
        val waitMs = execCtx.resolve(step.parameters["waitMs"] ?: "1200").toLongOrNull()?.coerceIn(0L, 15000L) ?: 1200L
        if (waitMs > 0) delay(waitMs)
        val raw = execCtx.resolve(step.parameters["keywords"].orEmpty())
        val keywords = raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val clicked = service.clickButtonByKeywords(keywords = keywords, allowToggleFallback = false)
        if (!clicked) throw IllegalStateException("UI button not found for: $raw")
        return ActionResult(summary = "Tapped '$raw'")
    }

    private suspend fun invokeBluetoothA2dp(device: BluetoothDevice, connect: Boolean): Boolean {
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return false
        val adapter = bm.adapter ?: return false
        val methodName = if (connect) "connect" else "disconnect"
        val deferred = CompletableDeferred<Boolean>()
        val listener = object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                val ok = runCatching {
                    val method = proxy.javaClass.getMethod(methodName, BluetoothDevice::class.java)
                    method.invoke(proxy, device) as? Boolean ?: false
                }.getOrDefault(false)
                adapter.closeProfileProxy(profile, proxy)
                deferred.complete(ok)
            }

            override fun onServiceDisconnected(profile: Int) {
                if (!deferred.isCompleted) deferred.complete(false)
            }
        }
        return if (adapter.getProfileProxy(context, listener, BluetoothProfile.A2DP)) {
            withTimeoutOrNull(2500L) { deferred.await() } ?: false
        } else {
            false
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun executeConnectBluetooth(step: ActionStep, execCtx: ExecutionContext): ActionResult {
        val deviceName = execCtx.resolve(step.parameters["deviceName"].orEmpty()).trim()
        val deviceAddress = execCtx.resolve(step.parameters["deviceAddress"].orEmpty()).trim()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            throw SecurityException("Missing BLUETOOTH_CONNECT permission")
        }

        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = bm?.adapter ?: throw IllegalStateException("Bluetooth adapter unavailable")
        val targetDevice: BluetoothDevice? = adapter.bondedDevices.firstOrNull { dev ->
            (deviceAddress.isNotEmpty() && dev.address.equals(deviceAddress, ignoreCase = true)) ||
                (deviceName.isNotEmpty() && dev.name.orEmpty().contains(deviceName, ignoreCase = true))
        }

        val connectedDirect = targetDevice != null && invokeBluetoothA2dp(targetDevice, connect = true)

        if (connectedDirect) {
            execCtx.recordRevert(
                RevertOperation.DisconnectBluetooth(
                    deviceName = targetDevice?.name ?: deviceName,
                    deviceAddress = targetDevice?.address ?: deviceAddress
                )
            )
            return ActionResult(summary = "Connected Bluetooth A2DP: ${targetDevice?.name ?: deviceName}")
        }

        // Fallback: open Bluetooth Settings and tap device name via Accessibility
        startActivitySafely(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        val service = AppMonitorAccessibilityService.instance
        if (service != null && deviceName.isNotEmpty()) {
            delay(1200)
            val tapped = service.clickButtonByKeywords(listOf(deviceName), allowToggleFallback = false)
            return ActionResult(
                summary = if (tapped) "Connecting to '$deviceName' via Settings" else "Opened Bluetooth settings for '$deviceName'"
            )
        }
        return ActionResult(summary = "Opened Bluetooth settings")
    }

    private fun executeSetRingerMode(step: ActionStep, execCtx: ExecutionContext): ActionResult {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val prevMode = audio.ringerMode
        val mode = step.parameters["mode"] ?: "SILENT"
        val ringerMode = when (mode) {
            "NORMAL" -> AudioManager.RINGER_MODE_NORMAL
            "VIBRATE" -> AudioManager.RINGER_MODE_VIBRATE
            else -> AudioManager.RINGER_MODE_SILENT
        }
        if (ringerMode == AudioManager.RINGER_MODE_SILENT) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (!nm.isNotificationPolicyAccessGranted) {
                throw SecurityException("Missing Do Not Disturb access for Silent mode")
            }
        }
        audio.ringerMode = ringerMode
        if (ringerMode != prevMode) {
            execCtx.recordRevert(RevertOperation.RestoreRingerMode(prevMode))
        }
        return ActionResult(output = mode, summary = "Ringer mode set to $mode")
    }

    private fun executeMediaControl(step: ActionStep, execCtx: ExecutionContext): ActionResult {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val wasPlaying = audio.isMusicActive
        val cmd = step.parameters["command"] ?: "PLAY_PAUSE"
        val keyCode = when (cmd) {
            "NEXT" -> KeyEvent.KEYCODE_MEDIA_NEXT
            "PREVIOUS" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            "STOP" -> KeyEvent.KEYCODE_MEDIA_STOP
            else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        }
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        if (cmd == "PLAY_PAUSE" && !wasPlaying) {
            execCtx.recordRevert(RevertOperation.PauseMedia)
        }
        return ActionResult(summary = "Media command: $cmd")
    }

    private suspend fun executeReadNfcTag(step: ActionStep, execCtx: ExecutionContext): ActionResult {
        val prompt = execCtx.resolve(
            step.parameters["prompt"].orEmpty().ifBlank { "Hold NFC tag near your phone" }
        )
        val result = ExecutionUiBridge.requestNfcScan(step.id, prompt)
            ?: throw IllegalStateException("NFC scan cancelled")
        execCtx.variables["NfcTagId"] = result.tagId
        execCtx.variables["NfcPayload"] = result.payloadText
        val out = result.payloadText.ifBlank { result.tagId }
        return ActionResult(
            output = out,
            summary = "Scanned NFC ${result.tagId}"
        )
    }

    private suspend fun executeWriteNfcTag(step: ActionStep, execCtx: ExecutionContext): ActionResult {
        val content = execCtx.resolve(step.parameters["content"].orEmpty()).trim()
        if (content.isEmpty()) throw IllegalArgumentException("NFC content to write is empty")
        val asUri = (step.parameters["asUri"] ?: "false").equals("true", ignoreCase = true)
        val status = ExecutionUiBridge.requestNfcWrite(
            requestId = step.id,
            prompt = "Hold a writable NFC tag near the back of your phone",
            content = content,
            asUri = asUri
        ) ?: throw IllegalStateException("NFC write cancelled")
        if (status.startsWith("ERROR:")) {
            throw IllegalStateException(status.removePrefix("ERROR:"))
        }
        return ActionResult(output = content, summary = "Wrote NFC tag")
    }

    private fun executeCallNumber(step: ActionStep, execCtx: ExecutionContext): ActionResult {
        val rawNumber = execCtx.resolve(step.parameters["phoneNumber"].orEmpty()).trim()
        val cleaned = rawNumber.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        if (cleaned.isEmpty()) throw IllegalArgumentException("Phone number is empty")

        val mode = step.parameters["mode"] ?: "DIRECT"
        val hasCallPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) ==
            PackageManager.PERMISSION_GRANTED
        val action = if (mode == "DIRECT" && hasCallPermission) {
            Intent.ACTION_CALL
        } else {
            Intent.ACTION_DIAL
        }
        val intent = Intent(action, Uri.parse("tel:$cleaned"))
        startActivitySafely(intent)
        return ActionResult(
            output = cleaned,
            summary = if (action == Intent.ACTION_CALL) "Calling $cleaned" else "Dialing $cleaned"
        )
    }

    private fun executeSendAppIntent(step: ActionStep, execCtx: ExecutionContext): ActionResult {
        val pkg = execCtx.resolve(step.parameters["packageName"].orEmpty()).trim()
        val action = execCtx.resolve(step.parameters["action"].orEmpty()).trim().ifEmpty { Intent.ACTION_VIEW }
        val dataUri = execCtx.resolve(step.parameters["dataUri"].orEmpty()).trim()
        val intent = Intent(action).apply {
            if (dataUri.isNotEmpty()) data = Uri.parse(dataUri)
            if (pkg.isNotEmpty()) setPackage(pkg)
        }
        startActivitySafely(intent)
        return ActionResult(summary = "Sent intent $action${if (pkg.isNotEmpty()) " -> $pkg" else ""}")
    }

    private fun executeOpenApp(step: ActionStep, execCtx: ExecutionContext): ActionResult {
        val pkg = execCtx.resolve(step.parameters["packageName"].orEmpty()).trim()
        if (pkg.isEmpty()) throw IllegalArgumentException("No app package selected")
        val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
            ?: throw IllegalStateException("Cannot launch app: $pkg")
        startActivitySafely(launchIntent)
        return ActionResult(summary = "Launched $pkg")
    }

    private fun executeOpenUrl(step: ActionStep, execCtx: ExecutionContext): ActionResult {
        var url = execCtx.resolve(step.parameters["url"].orEmpty()).trim()
        if (url.isEmpty()) throw IllegalArgumentException("URL is empty")
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            url = "https://$url"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return ActionResult(summary = "Opened $url")
    }

    private fun ensureAlertNotificationChannel() {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel("shortcut_alerts") == null) {
            val channel = NotificationChannel(
                "shortcut_alerts",
                context.getString(R.string.channel_shortcut_alerts),
                NotificationManager.IMPORTANCE_HIGH
            )
            nm.createNotificationChannel(channel)
        }
    }

    private fun executeShowNotification(step: ActionStep, execCtx: ExecutionContext): ActionResult {
        ensureAlertNotificationChannel()
        val title = execCtx.resolve(step.parameters["title"] ?: "A.C.L")
        val body = execCtx.resolve(step.parameters["body"].orEmpty())

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, "shortcut_alerts")
            .setSmallIcon(R.drawable.ic_shortcut_bolt)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(notificationIdCounter.incrementAndGet(), notification)
        return ActionResult(summary = "Notified: $title")
    }

    private fun executeSetAlarm(step: ActionStep, execCtx: ExecutionContext): ActionResult {
        val hour = execCtx.resolve(step.parameters["hour"] ?: "8").toIntOrNull()?.coerceIn(0, 23) ?: 8
        val minute = execCtx.resolve(step.parameters["minute"] ?: "0").toIntOrNull()?.coerceIn(0, 59) ?: 0
        val label = execCtx.resolve(step.parameters["label"] ?: "Shortcut Alarm")

        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return ActionResult(summary = String.format(Locale.US, "Alarm set %02d:%02d", hour, minute))
    }

    private fun executeStartTimer(step: ActionStep, execCtx: ExecutionContext): ActionResult {
        val seconds = execCtx.resolve(step.parameters["seconds"] ?: "300").toIntOrNull()?.coerceAtLeast(1) ?: 300
        val label = execCtx.resolve(step.parameters["label"] ?: "Timer")
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return ActionResult(summary = "Timer started (${seconds}s)")
    }

    private suspend fun executeSpeakText(step: ActionStep, execCtx: ExecutionContext): ActionResult {
        val text = execCtx.resolve(step.parameters["text"].orEmpty())
        if (text.isBlank()) return ActionResult(summary = "Nothing to speak")

        val ready = CompletableDeferred<Boolean>()
        var tts: TextToSpeech? = null
        withContext(Dispatchers.Main) {
            tts = TextToSpeech(context) { status ->
                ready.complete(status == TextToSpeech.SUCCESS)
            }
        }
        val initialized = withTimeoutOrNull(4000L) { ready.await() } ?: false
        if (initialized) {
            withContext(Dispatchers.Main) {
                tts?.language = Locale.getDefault()
                tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
            }
        } else {
            tts?.shutdown()
            throw IllegalStateException("Text-to-Speech initialization failed")
        }
        return ActionResult(summary = "Spoken (${text.length} chars)")
    }

    private suspend fun executeGetClipboard(): ActionResult = withContext(Dispatchers.Main) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip
        val text = if (clip != null && clip.itemCount > 0) {
            clip.getItemAt(0).coerceToText(context)?.toString().orEmpty()
        } else {
            ""
        }
        ActionResult(output = text, summary = "Read clipboard (${text.length} chars)")
    }

    private suspend fun executeSetClipboard(step: ActionStep, execCtx: ExecutionContext): ActionResult {
        val text = execCtx.resolve(step.parameters["text"].orEmpty())
        withContext(Dispatchers.Main) {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("FlowShortcuts", text))
        }
        return ActionResult(output = text, summary = "Copied to clipboard")
    }

    private fun safeShortcutFile(rawName: String): File {
        val dir = File(context.filesDir, "shortcut_files").apply { mkdirs() }
        val cleanName = File(rawName.trim().ifEmpty { "note.txt" }).name
        return File(dir, cleanName)
    }

    private suspend fun executeSaveFile(step: ActionStep, execCtx: ExecutionContext): ActionResult =
        withContext(Dispatchers.IO) {
            val filename = execCtx.resolve(step.parameters["filename"] ?: "notes.txt")
            val content = execCtx.resolve(step.parameters["content"].orEmpty())
            val append = (step.parameters["append"] ?: "true").equals("true", ignoreCase = true)
            val target = safeShortcutFile(filename)
            if (append) {
                target.appendText(content)
            } else {
                target.writeText(content)
            }
            ActionResult(output = target.absolutePath, summary = "Saved ${target.name}")
        }

    private suspend fun executeReadFile(step: ActionStep, execCtx: ExecutionContext): ActionResult =
        withContext(Dispatchers.IO) {
            val filename = execCtx.resolve(step.parameters["filename"] ?: "notes.txt")
            val target = safeShortcutFile(filename)
            if (!target.exists()) throw IllegalStateException("File not found: ${target.name}")
            val text = target.readText()
            ActionResult(output = text, summary = "Read ${target.name} (${text.length} chars)")
        }

    private fun executeShareText(step: ActionStep, execCtx: ExecutionContext): ActionResult {
        val text = execCtx.resolve(step.parameters["text"].orEmpty())
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(sendIntent, null).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        return ActionResult(summary = "Shared text")
    }

    private suspend fun executeHttpRequest(step: ActionStep, execCtx: ExecutionContext): ActionResult =
        withContext(Dispatchers.IO) {
            val method = (step.parameters["method"] ?: "GET").uppercase(Locale.US)
            val urlString = execCtx.resolve(step.parameters["url"].orEmpty()).trim()
            if (urlString.isEmpty()) throw IllegalArgumentException("HTTP URL is empty")
            val headersRaw = execCtx.resolve(step.parameters["headers"].orEmpty())
            val body = execCtx.resolve(step.parameters["body"].orEmpty())

            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 15000
                readTimeout = 20000
                doInput = true
                headersRaw.lines().forEach { line ->
                    val colon = line.indexOf(':')
                    if (colon > 0) {
                        val key = line.substring(0, colon).trim()
                        val value = line.substring(colon + 1).trim()
                        if (key.isNotEmpty()) setRequestProperty(key, value)
                    }
                }
                if (method in listOf("POST", "PUT", "PATCH") && body.isNotEmpty()) {
                    doOutput = true
                    if (getRequestProperty("Content-Type") == null) {
                        setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    }
                    outputStream.use { os ->
                        os.write(body.toByteArray(Charsets.UTF_8))
                    }
                }
            }

            try {
                val code = conn.responseCode
                execCtx.variables["HttpStatus"] = code.toString()
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val responseText = stream?.use {
                    BufferedReader(InputStreamReader(it, Charsets.UTF_8)).readText()
                }.orEmpty()
                if (code !in 200..299) {
                    throw IllegalStateException("HTTP $code: ${responseText.take(200)}")
                }
                ActionResult(output = responseText, summary = "HTTP $method $code (${responseText.length} bytes)")
            } finally {
                conn.disconnect()
            }
        }

    @SuppressLint("MissingPermission")
    override suspend fun revert(operation: RevertOperation): String? {
        return when (operation) {
        is RevertOperation.VpnDisconnect -> revertVpnDisconnect(operation)
        is RevertOperation.RestoreDnd -> {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (!nm.isNotificationPolicyAccessGranted) null else {
                nm.setInterruptionFilter(operation.previousFilter)
                "Restored DND filter (${operation.previousFilter})"
            }
        }
        is RevertOperation.RestoreFlashlight -> {
            val mgr = cameraManager ?: return null
            val cameraId = mgr.cameraIdList.firstOrNull { id ->
                mgr.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return null
            mgr.setTorchMode(cameraId, operation.previousOn)
            isTorchOn = operation.previousOn
            "Flashlight restored to ${if (operation.previousOn) "ON" else "OFF"}"
        }
        is RevertOperation.RestoreBrightness -> {
            if (!Settings.System.canWrite(context)) null else {
                Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, operation.previousMode)
                Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, operation.previousValue.coerceIn(1, 255))
                "Restored screen brightness"
            }
        }
        is RevertOperation.RestoreVolume -> {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val maxVol = audio.getStreamMaxVolume(operation.streamType)
            audio.setStreamVolume(operation.streamType, operation.previousLevel.coerceIn(0, maxVol), 0)
            "Restored volume level"
        }
        is RevertOperation.RestoreRingerMode -> {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (operation.previousMode == AudioManager.RINGER_MODE_SILENT) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (!nm.isNotificationPolicyAccessGranted) return null
            }
            audio.ringerMode = operation.previousMode
            "Restored ringer mode"
        }
        is RevertOperation.PauseMedia -> {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (!audio.isMusicActive) null else {
                audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE))
                audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE))
                "Paused media playback"
            }
        }
        is RevertOperation.DisconnectBluetooth -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
            ) {
                return null
            }
            val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter = bm?.adapter ?: return null
            val targetDevice = adapter.bondedDevices.firstOrNull { dev ->
                (operation.deviceAddress.isNotEmpty() && dev.address.equals(operation.deviceAddress, ignoreCase = true)) ||
                    (operation.deviceName.isNotEmpty() && dev.name.orEmpty().contains(operation.deviceName, ignoreCase = true))
            } ?: return null
            val ok = invokeBluetoothA2dp(targetDevice, connect = false)
            if (ok) "Disconnected Bluetooth A2DP: ${targetDevice.name}" else null
        }
        }
    }

    private suspend fun revertVpnDisconnect(op: RevertOperation.VpnDisconnect): String? {
        if (!isAnyVpnActive()) return "VPN already off"
        return when (op.mode) {
            "WIREGUARD_TUNNEL" -> {
                val sent = sendWireGuardTunnelBroadcast(op.packageName, op.tunnelName, turnUp = false)
                if (!sent) return null
                repeat(12) {
                    delay(200)
                    if (!isAnyVpnActive()) {
                        return "Background VPN disconnected (${op.packageName}: ${op.tunnelName})"
                    }
                }
                "Sent VPN disconnect signal (${op.tunnelName})"
            }
            "SILENT_BROADCAST" -> {
                if (op.broadcastAction.isBlank()) return null
                val intent = Intent(op.broadcastAction).apply {
                    if (op.packageName.isNotEmpty()) setPackage(op.packageName)
                }
                context.sendBroadcast(intent)
                "Sent background VPN off broadcast: ${op.broadcastAction}"
            }
            "QUICK_TILE_TOGGLE" -> {
                val service = AppMonitorAccessibilityService.instance ?: return null
                runCatching { FlowShortcutsApp.instance.automationCoordinator.suppressAppTriggers(5_000L) }
                val keywords = op.tileKeywords.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                service.performSystemAction("QUICK_SETTINGS")
                delay(500)
                val outcome = service.findAndTapQuickTile(keywords, onlyIfInactive = false, onlyIfActive = true)
                delay(200)
                service.performSystemAction("BACK")
                if (outcome == TileTapOutcome.CLICKED) "Turned off VPN via Quick Settings tile" else null
            }
            "AUTO_TAP_APP" -> {
                val service = AppMonitorAccessibilityService.instance ?: return null
                if (op.packageName.isBlank()) return null
                val launchIntent = context.packageManager.getLaunchIntentForPackage(op.packageName) ?: return null
                runCatching { FlowShortcutsApp.instance.automationCoordinator.suppressAppTriggers(10_000L) }
                val returnPkg = AppMonitorAccessibilityService.currentForegroundPackage
                startActivitySafely(launchIntent)
                var windowReady = false
                repeat(16) {
                    delay(250)
                    if (AppMonitorAccessibilityService.currentForegroundPackage == op.packageName) {
                        windowReady = true
                        return@repeat
                    }
                }
                if (windowReady) delay(400)
                val offKeywords = listOf("Отключить", "Disconnect", "Выключить", "Stop", "Off")
                val clicked = service.clickButtonByKeywords(offKeywords, targetPackage = op.packageName, allowToggleFallback = true)
                delay(500)
                if (returnPkg.isNotEmpty() && returnPkg != context.packageName && returnPkg != op.packageName) {
                    context.packageManager.getLaunchIntentForPackage(returnPkg)?.let { startActivitySafely(it) }
                } else {
                    service.performSystemAction("HOME")
                }
                if (clicked) "VPN disconnected via ${op.packageName}" else null
            }
            else -> null
        }
    }
}
