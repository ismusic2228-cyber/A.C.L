package com.flowshortcuts.app.engine

import com.flowshortcuts.app.domain.model.AutomationRule
import com.flowshortcuts.app.domain.model.BatteryComparison
import com.flowshortcuts.app.domain.model.RevertOperation
import com.flowshortcuts.app.domain.model.RingerModeType
import com.flowshortcuts.app.domain.model.ScreenEventType
import com.flowshortcuts.app.domain.model.TriggerConfig
import com.flowshortcuts.app.domain.model.VolumeStream
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TriggerLifecycleEvaluatorTest {

    @Test
    fun `revertWhenInactive defaults to true for new and legacy serialized rules`() {
        val fresh = AutomationRule(
            id = "r1",
            name = "YouTube VPN",
            shortcutId = "s1",
            trigger = TriggerConfig.AppOpened("com.google.android.youtube", "YouTube")
        )
        assertTrue(fresh.revertWhenInactive)

        val legacyJson = """
            {
              "id": "r_legacy",
              "name": "Legacy",
              "shortcutId": "s1",
              "trigger": {
                "type": "app_opened",
                "packageName": "com.google.android.youtube",
                "appLabel": "YouTube"
              }
            }
        """.trimIndent()
        val json = Json { ignoreUnknownKeys = true }
        val decoded = json.decodeFromString<AutomationRule>(legacyJson)
        assertTrue(decoded.revertWhenInactive)
    }

    @Test
    fun `app opened deactivates only when target app leaves visible windows`() {
        val yt = TriggerConfig.AppOpened("com.google.android.youtube", "YouTube")

        assertFalse(
            TriggerLifecycleEvaluator.shouldDeactivateOnForegroundChange(
                yt,
                foregroundPkg = "com.google.android.youtube",
                visibleAppPackages = setOf("com.google.android.youtube")
            )
        )
        // Split-screen or PiP overlay while YouTube remains visible should NOT deactivate
        assertFalse(
            TriggerLifecycleEvaluator.shouldDeactivateOnForegroundChange(
                yt,
                foregroundPkg = "com.android.chrome",
                visibleAppPackages = setOf("com.android.chrome", "com.google.android.youtube")
            )
        )
        // Returning Home or switching away completely deactivates the rule
        assertTrue(
            TriggerLifecycleEvaluator.shouldDeactivateOnForegroundChange(
                yt,
                foregroundPkg = "com.nothing.launcher",
                visibleAppPackages = setOf("com.nothing.launcher")
            )
        )
    }

    @Test
    fun `all state triggers deactivate when condition becomes inactive`() {
        assertTrue(TriggerLifecycleEvaluator.shouldDeactivateOnBattery(TriggerConfig.BatteryLevel(20, BatteryComparison.BELOW_OR_EQUAL), 25))
        assertFalse(TriggerLifecycleEvaluator.shouldDeactivateOnBattery(TriggerConfig.BatteryLevel(20, BatteryComparison.BELOW_OR_EQUAL), 18))

        assertTrue(TriggerLifecycleEvaluator.shouldDeactivateOnCharger(TriggerConfig.ChargerState(true), false))
        assertFalse(TriggerLifecycleEvaluator.shouldDeactivateOnCharger(TriggerConfig.ChargerState(true), true))

        val wifiHome = TriggerConfig.WifiState(connected = true, ssidFilter = "Home")
        assertFalse(TriggerLifecycleEvaluator.shouldDeactivateOnWifi(wifiHome, true, "Home_5G"))
        assertTrue(TriggerLifecycleEvaluator.shouldDeactivateOnWifi(wifiHome, true, "Office"))
        assertTrue(TriggerLifecycleEvaluator.shouldDeactivateOnWifi(wifiHome, false, ""))

        val bt = TriggerConfig.BluetoothDevice(deviceNameFilter = "JBL", connected = true)
        assertTrue(TriggerLifecycleEvaluator.shouldDeactivateOnBluetooth(bt, "JBL Flip", "AA:BB", connected = false))
        assertFalse(TriggerLifecycleEvaluator.shouldDeactivateOnBluetooth(bt, "AirPods", "CC:DD", connected = false))

        val vol = TriggerConfig.VolumeLevel(VolumeStream.MEDIA, 50, 60)
        assertFalse(TriggerLifecycleEvaluator.shouldDeactivateOnVolume(vol, VolumeStream.MEDIA, 55))
        assertTrue(TriggerLifecycleEvaluator.shouldDeactivateOnVolume(vol, VolumeStream.MEDIA, 65))

        assertTrue(TriggerLifecycleEvaluator.shouldDeactivateOnRingerMode(TriggerConfig.RingerMode(RingerModeType.SILENT), RingerModeType.NORMAL))
        assertTrue(TriggerLifecycleEvaluator.shouldDeactivateOnDnd(TriggerConfig.DndState(true), false))
        assertTrue(TriggerLifecycleEvaluator.shouldDeactivateOnHeadset(TriggerConfig.HeadsetState(true), false))
        assertTrue(TriggerLifecycleEvaluator.shouldDeactivateOnScreenEvent(TriggerConfig.ScreenState(ScreenEventType.USER_UNLOCKED), ScreenEventType.SCREEN_OFF))
        assertTrue(TriggerLifecycleEvaluator.shouldDeactivateOnAirplaneMode(TriggerConfig.AirplaneMode(true), false))
        assertTrue(TriggerLifecycleEvaluator.shouldDeactivateOnPowerSaver(TriggerConfig.PowerSaverState(true), false))
        assertTrue(TriggerLifecycleEvaluator.shouldDeactivateOnMobileData(TriggerConfig.MobileDataState(true), false))

        val geoRule = AutomationRule(
            id = "geo1",
            name = "Home",
            shortcutId = "s1",
            trigger = TriggerConfig.Geofence(55.7, 37.6, onEnter = true)
        )
        assertTrue(TriggerLifecycleEvaluator.shouldDeactivateOnGeofence(geoRule, "geo1", entering = false))
        assertFalse(TriggerLifecycleEvaluator.shouldDeactivateOnGeofence(geoRule, "geo1", entering = true))
    }

    @Test
    fun `one shot triggers are not auto deactivated as continuous states`() {
        assertFalse(TriggerLifecycleEvaluator.isContinuousStateTrigger(TriggerConfig.TimeOfDay(8, 0)))
        assertFalse(TriggerLifecycleEvaluator.isContinuousStateTrigger(TriggerConfig.NfcTag("tag1")))
        assertFalse(TriggerLifecycleEvaluator.isContinuousStateTrigger(TriggerConfig.ShakeGesture()))
        assertFalse(TriggerLifecycleEvaluator.isContinuousStateTrigger(TriggerConfig.DeviceBoot))

        val json = Json { encodeDefaults = true }
        val op: RevertOperation = RevertOperation.VpnDisconnect("WIREGUARD_TUNNEL", "org.amnezia.awg", "Asanov_AWG_KZ")
        val decoded = json.decodeFromString<RevertOperation>(json.encodeToString(op))
        assertEquals(op, decoded)
    }
}
