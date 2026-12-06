package com.flowshortcuts.app.system

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.flowshortcuts.app.R
import com.flowshortcuts.app.data.ShortcutRepository
import com.flowshortcuts.app.domain.model.AutomationRule
import com.flowshortcuts.app.domain.model.ExtraCondition
import com.flowshortcuts.app.domain.model.RevertOperation
import com.flowshortcuts.app.domain.model.RingerModeType
import com.flowshortcuts.app.domain.model.ScreenEventType
import com.flowshortcuts.app.domain.model.TriggerConfig
import com.flowshortcuts.app.domain.model.VolumeStream
import com.flowshortcuts.app.engine.ExtraConditionEvaluator
import com.flowshortcuts.app.engine.ShortcutRunner
import com.flowshortcuts.app.engine.SystemSnapshot
import com.flowshortcuts.app.engine.TriggerLifecycleEvaluator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.roundToInt

class AutomationCoordinator(
    private val context: Context,
    private val repository: ShortcutRepository,
    private val runner: ShortcutRunner
) {
    private data class ActiveRuleSession(
        val rule: AutomationRule,
        @Volatile var runningJob: Job? = null,
        val revertOps: CopyOnWriteArrayList<RevertOperation> = CopyOnWriteArrayList()
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lastFireTimestamps = ConcurrentHashMap<String, Long>()
    private val activeVolumeRangeRules = ConcurrentHashMap.newKeySet<String>()
    private val activeSessions = ConcurrentHashMap<String, ActiveRuleSession>()
    private var lastBatteryBucket: Int = -1
    private var lastForegroundPkg: String = ""

    @Volatile
    private var suppressAppTriggersUntilMs: Long = 0L

    fun suppressAppTriggers(durationMs: Long) {
        suppressAppTriggersUntilMs = System.currentTimeMillis() + durationMs
    }

    fun syncAllTriggers() {
        val allRules = repository.automations.value
        val enabledById = allRules.filter { it.enabled }.associateBy { it.id }

        for ((ruleId, session) in activeSessions.entries.toList()) {
            val latest = enabledById[ruleId]
            if (latest == null) {
                if (session.rule.revertWhenInactive) {
                    deactivateSession(session, "Rule disabled or deleted")
                } else {
                    activeSessions.remove(ruleId)
                }
            } else if (!latest.revertWhenInactive) {
                activeSessions.remove(ruleId)
            }
        }

        val rules = allRules.filter { it.enabled }

        val needsForegroundService = rules.any {
            it.trigger is TriggerConfig.BatteryLevel ||
                it.trigger is TriggerConfig.ChargerState ||
                it.trigger is TriggerConfig.WifiState ||
                it.trigger is TriggerConfig.BluetoothDevice ||
                it.trigger is TriggerConfig.VolumeLevel ||
                it.trigger is TriggerConfig.RingerMode ||
                it.trigger is TriggerConfig.DndState ||
                it.trigger is TriggerConfig.HeadsetState ||
                it.trigger is TriggerConfig.ScreenState ||
                it.trigger is TriggerConfig.AirplaneMode ||
                it.trigger is TriggerConfig.PowerSaverState ||
                it.trigger is TriggerConfig.MobileDataState ||
                it.trigger is TriggerConfig.ShakeGesture ||
                it.extraConditions.isNotEmpty() ||
                it.exceptConditions.isNotEmpty()
        }

        if (needsForegroundService) {
            AutomationForegroundService.start(context)
        } else {
            AutomationForegroundService.stop(context)
        }

        syncTimeAlarms(rules)
        syncGeofences(rules)
    }

    private fun syncTimeAlarms(enabledRules: List<AutomationRule>) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        for (rule in repository.automations.value) {
            if (rule.trigger is TriggerConfig.TimeOfDay) {
                am.cancel(timeTriggerPendingIntent(rule.id))
            }
        }

        for (rule in enabledRules) {
            val trigger = rule.trigger as? TriggerConfig.TimeOfDay ?: continue
            scheduleNextTimeTrigger(rule.id, trigger)
        }
    }

    fun scheduleNextTimeTrigger(ruleId: String, trigger: TriggerConfig.TimeOfDay) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val nextCal = computeNextAlarmTime(trigger) ?: return
        val pi = timeTriggerPendingIntent(ruleId)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextCal.timeInMillis, pi)
        } else {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextCal.timeInMillis, pi)
        }
    }

    private fun computeNextAlarmTime(trigger: TriggerConfig.TimeOfDay): Calendar? {
        if (trigger.daysOfWeek.isEmpty()) return null
        val now = Calendar.getInstance()
        for (offsetDays in 0..7) {
            val candidate = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, offsetDays)
                set(Calendar.HOUR_OF_DAY, trigger.hour.coerceIn(0, 23))
                set(Calendar.MINUTE, trigger.minute.coerceIn(0, 59))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val isoDay = ((candidate.get(Calendar.DAY_OF_WEEK) + 5) % 7) + 1
            if (isoDay in trigger.daysOfWeek && candidate.after(now)) {
                return candidate
            }
        }
        return null
    }

    private fun timeTriggerPendingIntent(ruleId: String): PendingIntent {
        val intent = Intent(context, SystemTriggerReceiver::class.java).apply {
            action = SystemTriggerReceiver.ACTION_TIME_TRIGGER
            putExtra(SystemTriggerReceiver.EXTRA_RULE_ID, ruleId)
        }
        return PendingIntent.getBroadcast(
            context,
            ruleId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    @SuppressLint("MissingPermission")
    private fun syncGeofences(enabledRules: List<AutomationRule>) {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (!hasFine) return

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

        for (rule in repository.automations.value) {
            if (rule.trigger is TriggerConfig.Geofence) {
                runCatching { lm.removeProximityAlert(geofencePendingIntent(rule.id)) }
            }
        }

        for (rule in enabledRules) {
            val geo = rule.trigger as? TriggerConfig.Geofence ?: continue
            runCatching {
                lm.addProximityAlert(
                    geo.latitude,
                    geo.longitude,
                    geo.radiusMeters.coerceIn(50f, 5000f),
                    -1L,
                    geofencePendingIntent(rule.id)
                )
            }
        }
    }

    private fun geofencePendingIntent(ruleId: String): PendingIntent {
        val intent = Intent(context, GeofenceReceiver::class.java).apply {
            action = GeofenceReceiver.ACTION_GEOFENCE_EVENT
            putExtra(SystemTriggerReceiver.EXTRA_RULE_ID, ruleId)
        }
        return PendingIntent.getBroadcast(
            context,
            ("geo_$ruleId").hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private inline fun deactivateMatchingSessions(
        reason: String,
        predicate: (AutomationRule) -> Boolean
    ) {
        for (session in activeSessions.values.toList()) {
            if (session.rule.revertWhenInactive && predicate(session.rule)) {
                deactivateSession(session, reason)
            }
        }
    }

    private fun deactivateSession(session: ActiveRuleSession, reason: String) {
        val removed = activeSessions.remove(session.rule.id) ?: return
        lastFireTimestamps.remove(removed.rule.id)
        activeVolumeRangeRules.remove(removed.rule.id)
        removed.runningJob?.cancel()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(("confirm_${removed.rule.id}").hashCode())

        val ops = removed.revertOps.toList()
        if (ops.isNotEmpty()) {
            val shortcut = repository.getShortcutById(removed.rule.shortcutId)
            runner.revertOperationsAsync(
                shortcutId = removed.rule.shortcutId,
                shortcutName = shortcut?.name ?: removed.rule.name,
                operations = ops,
                reason = reason
            )
        }
    }

    private fun reevaluateActiveExtraConditions() {
        val hasChecks = activeSessions.values.any {
            it.rule.revertWhenInactive &&
                (it.rule.extraConditions.isNotEmpty() || it.rule.exceptConditions.isNotEmpty())
        }
        if (!hasChecks) return
        val snapshot = captureSystemSnapshot()
        for (session in activeSessions.values.toList()) {
            if (!session.rule.revertWhenInactive) continue
            val extras = session.rule.extraConditions
            val excepts = session.rule.exceptConditions
            if (extras.isEmpty() && excepts.isEmpty()) continue
            if (!ExtraConditionEvaluator.matchesRuleConditions(extras, excepts, snapshot)) {
                val reason = if (excepts.any { ExtraConditionEvaluator.matches(it, snapshot) }) {
                    "Exception matched"
                } else {
                    "Extra condition ended"
                }
                deactivateSession(session, reason)
            }
        }
    }

    private fun scheduleExtraTimeWindowChecks(rule: AutomationRule) {
        val extraWindows = rule.extraConditions.filterIsInstance<ExtraCondition.TimeWindow>()
        val exceptWindows = rule.exceptConditions.filterIsInstance<ExtraCondition.TimeWindow>()
        if (extraWindows.isEmpty() && exceptWindows.isEmpty()) return

        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val now = Calendar.getInstance()

        fun scheduleRecheckAt(hour: Int, minute: Int, keySuffix: String) {
            val target = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
                set(Calendar.MINUTE, minute.coerceIn(0, 59))
                set(Calendar.SECOND, 5)
                set(Calendar.MILLISECOND, 0)
                if (!after(now)) add(Calendar.DAY_OF_YEAR, 1)
            }
            val pi = PendingIntent.getBroadcast(
                context,
                ("recheck_${rule.id}_$keySuffix").hashCode(),
                Intent(context, SystemTriggerReceiver::class.java).apply {
                    action = SystemTriggerReceiver.ACTION_RECHECK_CONDITIONS
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target.timeInMillis, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target.timeInMillis, pi)
            }
        }

        for (win in extraWindows) {
            scheduleRecheckAt(win.endHour, win.endMinute, "extra_end_${win.endHour}_${win.endMinute}")
        }
        for (win in exceptWindows) {
            scheduleRecheckAt(win.startHour, win.startMinute, "exc_start_${win.startHour}_${win.startMinute}")
            scheduleRecheckAt(win.endHour, win.endMinute, "exc_end_${win.endHour}_${win.endMinute}")
        }
    }

    fun handlePeriodicConditionRecheck() {
        reevaluateActiveExtraConditions()
    }

    fun handleTimeTrigger(ruleId: String) {
        val rule = repository.automations.value.firstOrNull { it.id == ruleId && it.enabled } ?: return
        val trigger = rule.trigger as? TriggerConfig.TimeOfDay ?: return
        dispatchAutomation(rule, "Time (${trigger.hour}:${trigger.minute})", "")
        scheduleNextTimeTrigger(rule.id, trigger)
    }

    fun handleBatteryChanged(levelPct: Int) {
        if (levelPct == lastBatteryBucket) return
        lastBatteryBucket = levelPct
        deactivateMatchingSessions("Battery out of range ($levelPct%)") {
            TriggerLifecycleEvaluator.shouldDeactivateOnBattery(it.trigger, levelPct)
        }
        for (rule in repository.automations.value) {
            if (!rule.enabled) continue
            val t = rule.trigger as? TriggerConfig.BatteryLevel ?: continue
            if (ExtraConditionEvaluator.matchesBatteryTrigger(levelPct, t.threshold, t.maxThreshold, t.comparison)) {
                dispatchAutomation(rule, "Battery ($levelPct%)", levelPct.toString(), cooldownMs = 15 * 60_000L)
            }
        }
        reevaluateActiveExtraConditions()
    }

    fun handlePowerConnected(connected: Boolean) {
        deactivateMatchingSessions(if (connected) "Charger Connected" else "Charger Disconnected") {
            TriggerLifecycleEvaluator.shouldDeactivateOnCharger(it.trigger, connected)
        }
        for (rule in repository.automations.value) {
            if (!rule.enabled) continue
            val t = rule.trigger as? TriggerConfig.ChargerState ?: continue
            if (t.connected == connected) {
                dispatchAutomation(
                    rule,
                    if (connected) "Charger Connected" else "Charger Disconnected",
                    connected.toString()
                )
            }
        }
        reevaluateActiveExtraConditions()
    }

    fun handleWifiChanged(connected: Boolean, ssid: String = "") {
        val resolvedSsid = ssid.ifBlank { if (connected) SystemIntegrationHelper.getCurrentWifiSsid(context) else "" }
        deactivateMatchingSessions(if (connected) "Wi-Fi Changed ($resolvedSsid)" else "Wi-Fi Disconnected") {
            TriggerLifecycleEvaluator.shouldDeactivateOnWifi(it.trigger, connected, resolvedSsid)
        }
        for (rule in repository.automations.value) {
            if (!rule.enabled) continue
            val t = rule.trigger as? TriggerConfig.WifiState ?: continue
            if (t.connected == connected) {
                val ssidMatches = t.ssidFilter.isBlank() ||
                    resolvedSsid.contains(t.ssidFilter, ignoreCase = true)
                if (ssidMatches) {
                    dispatchAutomation(
                        rule,
                        if (connected) "Wi-Fi Connected ($resolvedSsid)" else "Wi-Fi Disconnected",
                        resolvedSsid,
                        cooldownMs = 15_000L
                    )
                }
            }
        }
        reevaluateActiveExtraConditions()
    }

    fun handleBluetoothChanged(deviceName: String, deviceAddress: String, connected: Boolean) {
        deactivateMatchingSessions(
            if (connected) "Bluetooth Connected ($deviceName)" else "Bluetooth Disconnected ($deviceName)"
        ) {
            TriggerLifecycleEvaluator.shouldDeactivateOnBluetooth(it.trigger, deviceName, deviceAddress, connected)
        }
        for (rule in repository.automations.value) {
            if (!rule.enabled) continue
            val t = rule.trigger as? TriggerConfig.BluetoothDevice ?: continue
            if (t.connected == connected) {
                val nameMatches = t.deviceNameFilter.isBlank() ||
                    deviceName.contains(t.deviceNameFilter, ignoreCase = true)
                val addrMatches = t.deviceAddressFilter.isBlank() ||
                    deviceAddress.equals(t.deviceAddressFilter, ignoreCase = true)
                if (nameMatches && addrMatches) {
                    dispatchAutomation(rule, "Bluetooth ($deviceName)", deviceName, cooldownMs = 10_000L)
                }
            }
        }
    }

    fun handleVolumeChanged(stream: VolumeStream, percent: Int) {
        deactivateMatchingSessions("Volume ${stream.name} out of range ($percent%)") {
            TriggerLifecycleEvaluator.shouldDeactivateOnVolume(it.trigger, stream, percent)
        }
        for (rule in repository.automations.value) {
            if (!rule.enabled) continue
            val t = rule.trigger as? TriggerConfig.VolumeLevel ?: continue
            if (t.stream != stream) continue
            val low = minOf(t.minPercent, t.maxPercent)
            val high = maxOf(t.minPercent, t.maxPercent)
            val inRange = percent in low..high
            if (inRange) {
                val isNewEntry = activeVolumeRangeRules.add(rule.id)
                if (isNewEntry) {
                    dispatchAutomation(rule, "Volume ${stream.name} ($percent%)", percent.toString(), cooldownMs = 3_000L)
                }
            } else {
                activeVolumeRangeRules.remove(rule.id)
            }
        }
        reevaluateActiveExtraConditions()
    }

    fun handleRingerModeChanged(mode: RingerModeType) {
        deactivateMatchingSessions("Ringer Mode (${mode.name})") {
            TriggerLifecycleEvaluator.shouldDeactivateOnRingerMode(it.trigger, mode)
        }
        for (rule in repository.automations.value) {
            if (!rule.enabled) continue
            val t = rule.trigger as? TriggerConfig.RingerMode ?: continue
            if (t.mode == mode) {
                dispatchAutomation(rule, "Ringer Mode (${mode.name})", mode.name, cooldownMs = 3_000L)
            }
        }
    }

    fun handleDndChanged(enabled: Boolean) {
        deactivateMatchingSessions(if (enabled) "DND Enabled" else "DND Disabled") {
            TriggerLifecycleEvaluator.shouldDeactivateOnDnd(it.trigger, enabled)
        }
        for (rule in repository.automations.value) {
            if (!rule.enabled) continue
            val t = rule.trigger as? TriggerConfig.DndState ?: continue
            if (t.enabled == enabled) {
                dispatchAutomation(rule, if (enabled) "DND Enabled" else "DND Disabled", enabled.toString(), cooldownMs = 3_000L)
            }
        }
        reevaluateActiveExtraConditions()
    }

    fun handleHeadsetChanged(connected: Boolean) {
        deactivateMatchingSessions(if (connected) "Headset Connected" else "Headset Disconnected") {
            TriggerLifecycleEvaluator.shouldDeactivateOnHeadset(it.trigger, connected)
        }
        for (rule in repository.automations.value) {
            if (!rule.enabled) continue
            val t = rule.trigger as? TriggerConfig.HeadsetState ?: continue
            if (t.connected == connected) {
                dispatchAutomation(rule, if (connected) "Headset Connected" else "Headset Disconnected", connected.toString(), cooldownMs = 5_000L)
            }
        }
    }

    fun handleScreenEvent(event: ScreenEventType) {
        deactivateMatchingSessions("Screen (${event.name})") {
            TriggerLifecycleEvaluator.shouldDeactivateOnScreenEvent(it.trigger, event)
        }
        for (rule in repository.automations.value) {
            if (!rule.enabled) continue
            val t = rule.trigger as? TriggerConfig.ScreenState ?: continue
            if (t.event == event) {
                dispatchAutomation(rule, "Screen (${event.name})", event.name, cooldownMs = 3_000L)
            }
        }
    }

    fun handleAirplaneModeChanged(enabled: Boolean) {
        deactivateMatchingSessions(if (enabled) "Airplane Mode On" else "Airplane Mode Off") {
            TriggerLifecycleEvaluator.shouldDeactivateOnAirplaneMode(it.trigger, enabled)
        }
        for (rule in repository.automations.value) {
            if (!rule.enabled) continue
            val t = rule.trigger as? TriggerConfig.AirplaneMode ?: continue
            if (t.enabled == enabled) {
                dispatchAutomation(rule, if (enabled) "Airplane Mode On" else "Airplane Mode Off", enabled.toString(), cooldownMs = 5_000L)
            }
        }
    }

    fun handlePowerSaverChanged(enabled: Boolean) {
        deactivateMatchingSessions(if (enabled) "Battery Saver On" else "Battery Saver Off") {
            TriggerLifecycleEvaluator.shouldDeactivateOnPowerSaver(it.trigger, enabled)
        }
        for (rule in repository.automations.value) {
            if (!rule.enabled) continue
            val t = rule.trigger as? TriggerConfig.PowerSaverState ?: continue
            if (t.enabled == enabled) {
                dispatchAutomation(rule, if (enabled) "Battery Saver On" else "Battery Saver Off", enabled.toString(), cooldownMs = 5_000L)
            }
        }
    }

    fun handleMobileDataChanged(connected: Boolean) {
        deactivateMatchingSessions(if (connected) "Mobile Data On" else "Mobile Data Off") {
            TriggerLifecycleEvaluator.shouldDeactivateOnMobileData(it.trigger, connected)
        }
        for (rule in repository.automations.value) {
            if (!rule.enabled) continue
            val t = rule.trigger as? TriggerConfig.MobileDataState ?: continue
            if (t.connected == connected) {
                dispatchAutomation(rule, if (connected) "Mobile Data On" else "Mobile Data Off", connected.toString(), cooldownMs = 15_000L)
            }
        }
    }

    fun handleShakeDetected() {
        for (rule in repository.automations.value) {
            if (!rule.enabled) continue
            if (rule.trigger is TriggerConfig.ShakeGesture) {
                dispatchAutomation(rule, "Device Shaken", "shake", cooldownMs = 3_000L)
            }
        }
    }

    fun handleDeviceBoot() {
        for (rule in repository.automations.value) {
            if (!rule.enabled) continue
            if (rule.trigger is TriggerConfig.DeviceBoot) {
                dispatchAutomation(rule, "Device Booted", "boot", cooldownMs = 60_000L)
            }
        }
    }

    fun handleAppOpened(packageName: String) {
        handleForegroundStateChanged(packageName, setOf(packageName))
    }

    fun handleForegroundStateChanged(packageName: String, visibleAppPackages: Set<String>) {
        if (System.currentTimeMillis() < suppressAppTriggersUntilMs) return

        for (session in activeSessions.values.toList()) {
            val rule = session.rule
            if (!rule.revertWhenInactive) continue
            val appTrigger = rule.trigger as? TriggerConfig.AppOpened ?: continue
            val isRunningPromptInOwnApp = packageName == context.packageName && session.runningJob?.isActive == true
            if (!isRunningPromptInOwnApp &&
                TriggerLifecycleEvaluator.shouldDeactivateOnForegroundChange(appTrigger, packageName, visibleAppPackages)
            ) {
                val appLabel = appTrigger.appLabel.ifEmpty { appTrigger.packageName }
                deactivateSession(session, "App Closed ($appLabel)")
            }
        }

        if (packageName == context.packageName) {
            lastForegroundPkg = packageName
            reevaluateActiveExtraConditions()
            return
        }
        if (packageName == lastForegroundPkg) return
        lastForegroundPkg = packageName
        reevaluateActiveExtraConditions()

        for (rule in repository.automations.value) {
            if (!rule.enabled) continue
            val t = rule.trigger as? TriggerConfig.AppOpened ?: continue
            if (t.packageName == packageName) {
                dispatchAutomation(
                    rule,
                    "App Opened (${t.appLabel.ifEmpty { packageName }})",
                    packageName,
                    cooldownMs = 30_000L
                )
            }
        }
    }

    fun handleNfcTag(tagId: String) {
        for (rule in repository.automations.value) {
            if (!rule.enabled) continue
            val t = rule.trigger as? TriggerConfig.NfcTag ?: continue
            if (t.tagId.equals(tagId, ignoreCase = true) || t.tagId.isBlank()) {
                dispatchAutomation(rule, "NFC Tag ($tagId)", tagId, cooldownMs = 3_000L)
            }
        }
    }

    fun handleGeofenceEvent(ruleId: String, entering: Boolean) {
        deactivateMatchingSessions(if (entering) "Entered Zone" else "Exited Zone") {
            TriggerLifecycleEvaluator.shouldDeactivateOnGeofence(it, ruleId, entering)
        }
        val rule = repository.automations.value.firstOrNull { it.id == ruleId && it.enabled } ?: return
        val geo = rule.trigger as? TriggerConfig.Geofence ?: return
        if (geo.onEnter == entering) {
            dispatchAutomation(
                rule,
                if (entering) "Entered ${geo.label.ifEmpty { "Zone" }}" else "Exited ${geo.label.ifEmpty { "Zone" }}",
                "${geo.latitude},${geo.longitude}",
                cooldownMs = 60_000L
            )
        }
    }

    fun confirmAndRunRule(ruleId: String) {
        val rule = repository.automations.value.firstOrNull { it.id == ruleId } ?: return
        runRuleNow(rule, "Automation Confirmed", "")
    }

    private fun dispatchAutomation(
        rule: AutomationRule,
        source: String,
        triggerData: String,
        cooldownMs: Long = 5_000L
    ) {
        if (rule.extraConditions.isNotEmpty() || rule.exceptConditions.isNotEmpty()) {
            val snapshot = captureSystemSnapshot()
            if (!ExtraConditionEvaluator.matchesRuleConditions(rule.extraConditions, rule.exceptConditions, snapshot)) {
                return
            }
        }

        // Prevent redundant re-firing while a continuous-state rule is already active
        if (rule.revertWhenInactive &&
            TriggerLifecycleEvaluator.isContinuousStateTrigger(rule.trigger) &&
            activeSessions.containsKey(rule.id)
        ) {
            return
        }

        val now = System.currentTimeMillis()
        val prev = lastFireTimestamps[rule.id] ?: 0L
        if (now - prev < cooldownMs) return
        lastFireTimestamps[rule.id] = now

        if (rule.askBeforeRunning) {
            postConfirmationNotification(rule, source)
        } else {
            runRuleNow(rule, source, triggerData)
        }
    }

    private fun captureSystemSnapshot(): SystemSnapshot {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) (level * 100) / scale else 100
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val cal = Calendar.getInstance()
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val wifiConnected = cm?.getNetworkCapabilities(cm.activeNetwork)
            ?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val wifiSsid = if (wifiConnected) SystemIntegrationHelper.getCurrentWifiSsid(context) else ""

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val dndEnabled = nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL

        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        fun pctFor(streamType: Int): Int {
            val max = audio.getStreamMaxVolume(streamType).coerceAtLeast(1)
            val cur = audio.getStreamVolume(streamType)
            return ((cur.toFloat() / max) * 100f).roundToInt().coerceIn(0, 100)
        }

        return SystemSnapshot(
            batteryPct = batteryPct,
            isCharging = isCharging,
            currentHour = cal.get(Calendar.HOUR_OF_DAY),
            currentMinute = cal.get(Calendar.MINUTE),
            wifiConnected = wifiConnected,
            wifiSsid = wifiSsid,
            dndEnabled = dndEnabled,
            mediaVolumePct = pctFor(AudioManager.STREAM_MUSIC),
            ringVolumePct = pctFor(AudioManager.STREAM_RING),
            alarmVolumePct = pctFor(AudioManager.STREAM_ALARM),
            notificationVolumePct = pctFor(AudioManager.STREAM_NOTIFICATION),
            foregroundApp = AppMonitorAccessibilityService.currentForegroundPackage
        )
    }

    private fun runRuleNow(rule: AutomationRule, source: String, triggerData: String) {
        scope.launch {
            repository.markAutomationTriggered(rule.id)
        }

        val trackLifecycle = rule.revertWhenInactive &&
            (TriggerLifecycleEvaluator.isContinuousStateTrigger(rule.trigger) ||
                rule.extraConditions.isNotEmpty() ||
                rule.exceptConditions.isNotEmpty())

        val session = if (trackLifecycle) {
            val created = ActiveRuleSession(rule = rule)
            activeSessions[rule.id] = created
            if (rule.extraConditions.isNotEmpty() || rule.exceptConditions.isNotEmpty()) {
                scheduleExtraTimeWindowChecks(rule)
            }
            created
        } else {
            null
        }

        val job = runner.runShortcutAsync(
            shortcutId = rule.shortcutId,
            triggerSource = source,
            extraVariables = mapOf("TriggerData" to triggerData),
            onRevertRecorded = session?.let { activeSession ->
                { op -> activeSession.revertOps.add(op) }
            }
        )
        session?.runningJob = job
    }

    private fun postConfirmationNotification(rule: AutomationRule, source: String) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "automation_confirm"
        if (nm.getNotificationChannel(channelId) == null) {
            nm.createNotificationChannel(
                NotificationChannel(
                    channelId,
                    context.getString(R.string.channel_automation_confirm),
                    NotificationManager.IMPORTANCE_HIGH
                )
            )
        }

        val confirmIntent = Intent(context, SystemTriggerReceiver::class.java).apply {
            action = SystemTriggerReceiver.ACTION_CONFIRM_AUTOMATION
            putExtra(SystemTriggerReceiver.EXTRA_RULE_ID, rule.id)
        }
        val confirmPi = PendingIntent.getBroadcast(
            context,
            ("confirm_${rule.id}").hashCode(),
            confirmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_shortcut_bolt)
            .setContentTitle(context.getString(R.string.confirm_automation_title, rule.name))
            .setContentText(source)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .addAction(
                R.drawable.ic_shortcut_bolt,
                context.getString(R.string.confirm_automation_action),
                confirmPi
            )
            .build()

        nm.notify(("confirm_${rule.id}").hashCode(), notification)
    }
}
