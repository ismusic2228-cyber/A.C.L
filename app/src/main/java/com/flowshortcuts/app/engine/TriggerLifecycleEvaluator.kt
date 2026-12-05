package com.flowshortcuts.app.engine

import com.flowshortcuts.app.domain.model.AutomationRule
import com.flowshortcuts.app.domain.model.RingerModeType
import com.flowshortcuts.app.domain.model.ScreenEventType
import com.flowshortcuts.app.domain.model.TriggerConfig
import com.flowshortcuts.app.domain.model.VolumeStream

/**
 * Pure state-transition evaluator used to determine when an active [AutomationRule]'s
 * trigger condition has ceased to hold and should therefore stop/revert.
 */
object TriggerLifecycleEvaluator {

    fun isContinuousStateTrigger(trigger: TriggerConfig): Boolean = when (trigger) {
        is TriggerConfig.AppOpened,
        is TriggerConfig.WifiState,
        is TriggerConfig.BluetoothDevice,
        is TriggerConfig.ChargerState,
        is TriggerConfig.BatteryLevel,
        is TriggerConfig.VolumeLevel,
        is TriggerConfig.RingerMode,
        is TriggerConfig.DndState,
        is TriggerConfig.HeadsetState,
        is TriggerConfig.ScreenState,
        is TriggerConfig.AirplaneMode,
        is TriggerConfig.PowerSaverState,
        is TriggerConfig.MobileDataState,
        is TriggerConfig.Geofence -> true

        is TriggerConfig.TimeOfDay,
        is TriggerConfig.NfcTag,
        is TriggerConfig.ShakeGesture,
        is TriggerConfig.DeviceBoot -> false
    }

    fun shouldDeactivateOnForegroundChange(
        trigger: TriggerConfig,
        foregroundPkg: String,
        visibleAppPackages: Set<String>
    ): Boolean {
        val appTrigger = trigger as? TriggerConfig.AppOpened ?: return false
        return appTrigger.packageName != foregroundPkg && appTrigger.packageName !in visibleAppPackages
    }

    fun shouldDeactivateOnBattery(trigger: TriggerConfig, levelPct: Int): Boolean {
        val battery = trigger as? TriggerConfig.BatteryLevel ?: return false
        return !ExtraConditionEvaluator.matchesBatteryTrigger(
            levelPct = levelPct,
            threshold = battery.threshold,
            maxThreshold = battery.maxThreshold,
            comparison = battery.comparison
        )
    }

    fun shouldDeactivateOnCharger(trigger: TriggerConfig, connected: Boolean): Boolean {
        val charger = trigger as? TriggerConfig.ChargerState ?: return false
        return charger.connected != connected
    }

    fun shouldDeactivateOnWifi(trigger: TriggerConfig, connected: Boolean, ssid: String): Boolean {
        val wifi = trigger as? TriggerConfig.WifiState ?: return false
        if (wifi.connected != connected) return true
        if (!wifi.connected || wifi.ssidFilter.isBlank()) return false
        return !ssid.contains(wifi.ssidFilter, ignoreCase = true)
    }

    fun shouldDeactivateOnBluetooth(
        trigger: TriggerConfig,
        deviceName: String,
        deviceAddress: String,
        connected: Boolean
    ): Boolean {
        val bt = trigger as? TriggerConfig.BluetoothDevice ?: return false
        if (bt.connected == connected) return false
        val nameMatches = bt.deviceNameFilter.isBlank() ||
            deviceName.contains(bt.deviceNameFilter, ignoreCase = true)
        val addrMatches = bt.deviceAddressFilter.isBlank() ||
            deviceAddress.equals(bt.deviceAddressFilter, ignoreCase = true)
        return nameMatches && addrMatches
    }

    fun shouldDeactivateOnVolume(
        trigger: TriggerConfig,
        stream: VolumeStream,
        percent: Int
    ): Boolean {
        val vol = trigger as? TriggerConfig.VolumeLevel ?: return false
        if (vol.stream != stream) return false
        val low = minOf(vol.minPercent, vol.maxPercent)
        val high = maxOf(vol.minPercent, vol.maxPercent)
        return percent !in low..high
    }

    fun shouldDeactivateOnRingerMode(trigger: TriggerConfig, mode: RingerModeType): Boolean {
        val ringer = trigger as? TriggerConfig.RingerMode ?: return false
        return ringer.mode != mode
    }

    fun shouldDeactivateOnDnd(trigger: TriggerConfig, enabled: Boolean): Boolean {
        val dnd = trigger as? TriggerConfig.DndState ?: return false
        return dnd.enabled != enabled
    }

    fun shouldDeactivateOnHeadset(trigger: TriggerConfig, connected: Boolean): Boolean {
        val headset = trigger as? TriggerConfig.HeadsetState ?: return false
        return headset.connected != connected
    }

    fun shouldDeactivateOnScreenEvent(trigger: TriggerConfig, event: ScreenEventType): Boolean {
        val screen = trigger as? TriggerConfig.ScreenState ?: return false
        return when (screen.event) {
            ScreenEventType.SCREEN_ON,
            ScreenEventType.USER_UNLOCKED -> event == ScreenEventType.SCREEN_OFF
            ScreenEventType.SCREEN_OFF -> event == ScreenEventType.SCREEN_ON || event == ScreenEventType.USER_UNLOCKED
        }
    }

    fun shouldDeactivateOnAirplaneMode(trigger: TriggerConfig, enabled: Boolean): Boolean {
        val airplane = trigger as? TriggerConfig.AirplaneMode ?: return false
        return airplane.enabled != enabled
    }

    fun shouldDeactivateOnPowerSaver(trigger: TriggerConfig, enabled: Boolean): Boolean {
        val saver = trigger as? TriggerConfig.PowerSaverState ?: return false
        return saver.enabled != enabled
    }

    fun shouldDeactivateOnMobileData(trigger: TriggerConfig, connected: Boolean): Boolean {
        val mobile = trigger as? TriggerConfig.MobileDataState ?: return false
        return mobile.connected != connected
    }

    fun shouldDeactivateOnGeofence(rule: AutomationRule, eventRuleId: String, entering: Boolean): Boolean {
        if (rule.id != eventRuleId) return false
        val geo = rule.trigger as? TriggerConfig.Geofence ?: return false
        return geo.onEnter != entering
    }
}
