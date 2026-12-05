package com.flowshortcuts.app.engine

import com.flowshortcuts.app.domain.catalog.VariableCatalog
import com.flowshortcuts.app.domain.model.AutomationRule
import com.flowshortcuts.app.domain.model.BatteryComparison
import com.flowshortcuts.app.domain.model.ExtraCondition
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

class ExtraConditionEvaluatorTest {

    private val baseSnapshot = SystemSnapshot(
        batteryPct = 55,
        isCharging = true,
        currentHour = 23,
        currentMinute = 15,
        wifiConnected = true,
        wifiSsid = "Home_5G",
        dndEnabled = false,
        mediaVolumePct = 56,
        ringVolumePct = 80,
        alarmVolumePct = 100,
        notificationVolumePct = 40
    )

    @Test
    fun `matchesAll evaluates compound volume, wifi, battery and overnight time window`() {
        val conditions = listOf(
            ExtraCondition.BatteryRange(40, 80),
            ExtraCondition.ChargingState(true),
            ExtraCondition.TimeWindow(22, 0, 7, 0),
            ExtraCondition.WifiRequired(connected = true, ssidFilter = "home"),
            ExtraCondition.DndRequired(false),
            ExtraCondition.VolumeRange(VolumeStream.MEDIA, 50, 60)
        )
        assertTrue(ExtraConditionEvaluator.matchesAll(conditions, baseSnapshot))

        val wrongVolume = baseSnapshot.copy(mediaVolumePct = 65)
        assertFalse(ExtraConditionEvaluator.matchesAll(conditions, wrongVolume))
    }

    @Test
    fun `matchesBatteryTrigger handles range comparison`() {
        assertTrue(ExtraConditionEvaluator.matchesBatteryTrigger(55, 50, 60, BatteryComparison.IN_RANGE))
        assertFalse(ExtraConditionEvaluator.matchesBatteryTrigger(45, 50, 60, BatteryComparison.IN_RANGE))
    }

    @Test
    fun `new trigger types serialize and deserialize cleanly`() {
        val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
        val rules = listOf(
            AutomationRule(
                id = "r1",
                name = "Vol 50-60",
                shortcutId = "s1",
                trigger = TriggerConfig.VolumeLevel(VolumeStream.MEDIA, 50, 60),
                extraConditions = listOf(ExtraCondition.WifiRequired(true, "Home_5G"))
            ),
            AutomationRule(
                id = "r2",
                name = "Screen Unlock",
                shortcutId = "s2",
                trigger = TriggerConfig.ScreenState(ScreenEventType.USER_UNLOCKED)
            ),
            AutomationRule(
                id = "r3",
                name = "Ringer Silent",
                shortcutId = "s3",
                trigger = TriggerConfig.RingerMode(RingerModeType.SILENT)
            ),
            AutomationRule(
                id = "r4",
                name = "Boot",
                shortcutId = "s4",
                trigger = TriggerConfig.DeviceBoot
            )
        )
        val encoded = json.encodeToString(rules)
        val decoded = json.decodeFromString<List<AutomationRule>>(encoded)
        assertEquals(rules, decoded)
    }

    @Test
    fun `matchesRuleConditions rejects when any exception matches including foreground app`() {
        val extras = listOf(ExtraCondition.ChargingState(true))
        val exceptions = listOf(
            ExtraCondition.WifiRequired(connected = true, ssidFilter = "Office"),
            ExtraCondition.ForegroundApp("com.example.bank", "Bank")
        )

        val okSnapshot = baseSnapshot.copy(foregroundApp = "com.google.android.youtube")
        assertTrue(ExtraConditionEvaluator.matchesRuleConditions(extras, exceptions, okSnapshot))

        val bankOpenSnapshot = baseSnapshot.copy(foregroundApp = "com.example.bank")
        assertFalse(ExtraConditionEvaluator.matchesRuleConditions(extras, exceptions, bankOpenSnapshot))

        val officeWifiSnapshot = baseSnapshot.copy(wifiSsid = "Office_WiFi", foregroundApp = "com.google.android.youtube")
        assertFalse(ExtraConditionEvaluator.matchesRuleConditions(extras, exceptions, officeWifiSnapshot))
    }

    @Test
    fun `variable catalog explains built in and custom tokens in plain language`() {
        val ruHint = VariableCatalog.explainTokensIn("Заряд {{BatteryLevel}}% | {{PreviousOutput}} | {{myVar}}", isRu = true)
        assertTrue(ruHint.orEmpty().contains("Заряд батареи (%)"))
        assertTrue(ruHint.orEmpty().contains("Результат прошлого шага"))
        assertTrue(ruHint.orEmpty().contains("пользовательская переменная"))

        val enHint = VariableCatalog.explainTokensIn("{{Clipboard}}", isRu = false)
        assertTrue(enHint.orEmpty().contains("Clipboard"))
    }
}
