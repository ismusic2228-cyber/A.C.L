package com.flowshortcuts.app.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
enum class BatteryComparison {
    BELOW_OR_EQUAL,
    ABOVE_OR_EQUAL,
    IN_RANGE
}

@Serializable
enum class VolumeStream {
    MEDIA,
    RING,
    ALARM,
    NOTIFICATION
}

@Serializable
enum class RingerModeType {
    NORMAL,
    VIBRATE,
    SILENT
}

@Serializable
enum class ScreenEventType {
    SCREEN_ON,
    SCREEN_OFF,
    USER_UNLOCKED
}

@Serializable
sealed class TriggerConfig {
    @Serializable
    @SerialName("time_of_day")
    data class TimeOfDay(
        val hour: Int,
        val minute: Int,
        val daysOfWeek: List<Int> = listOf(1, 2, 3, 4, 5, 6, 7)
    ) : TriggerConfig()

    @Serializable
    @SerialName("battery_level")
    data class BatteryLevel(
        val threshold: Int = 20,
        val comparison: BatteryComparison = BatteryComparison.BELOW_OR_EQUAL,
        val maxThreshold: Int = 100
    ) : TriggerConfig()

    @Serializable
    @SerialName("charger_state")
    data class ChargerState(
        val connected: Boolean = true
    ) : TriggerConfig()

    @Serializable
    @SerialName("wifi_state")
    data class WifiState(
        val connected: Boolean = true,
        val ssidFilter: String = ""
    ) : TriggerConfig()

    @Serializable
    @SerialName("bluetooth_device")
    data class BluetoothDevice(
        val deviceNameFilter: String = "",
        val connected: Boolean = true,
        val deviceAddressFilter: String = ""
    ) : TriggerConfig()

    @Serializable
    @SerialName("app_opened")
    data class AppOpened(
        val packageName: String,
        val appLabel: String = ""
    ) : TriggerConfig()

    @Serializable
    @SerialName("nfc_tag")
    data class NfcTag(
        val tagId: String,
        val tagLabel: String = ""
    ) : TriggerConfig()

    @Serializable
    @SerialName("geofence")
    data class Geofence(
        val latitude: Double,
        val longitude: Double,
        val radiusMeters: Float = 150f,
        val onEnter: Boolean = true,
        val label: String = ""
    ) : TriggerConfig()

    @Serializable
    @SerialName("volume_level")
    data class VolumeLevel(
        val stream: VolumeStream = VolumeStream.MEDIA,
        val minPercent: Int = 50,
        val maxPercent: Int = 60
    ) : TriggerConfig()

    @Serializable
    @SerialName("ringer_mode")
    data class RingerMode(
        val mode: RingerModeType = RingerModeType.SILENT
    ) : TriggerConfig()

    @Serializable
    @SerialName("dnd_state")
    data class DndState(
        val enabled: Boolean = true
    ) : TriggerConfig()

    @Serializable
    @SerialName("headset_state")
    data class HeadsetState(
        val connected: Boolean = true
    ) : TriggerConfig()

    @Serializable
    @SerialName("screen_state")
    data class ScreenState(
        val event: ScreenEventType = ScreenEventType.USER_UNLOCKED
    ) : TriggerConfig()

    @Serializable
    @SerialName("airplane_mode")
    data class AirplaneMode(
        val enabled: Boolean = true
    ) : TriggerConfig()

    @Serializable
    @SerialName("power_saver")
    data class PowerSaverState(
        val enabled: Boolean = true
    ) : TriggerConfig()

    @Serializable
    @SerialName("mobile_data")
    data class MobileDataState(
        val connected: Boolean = true
    ) : TriggerConfig()

    @Serializable
    @SerialName("shake_gesture")
    data class ShakeGesture(
        val sensitivity: Int = 15
    ) : TriggerConfig()

    @Serializable
    @SerialName("device_boot")
    data object DeviceBoot : TriggerConfig()
}

@Serializable
sealed class ExtraCondition {
    @Serializable
    @SerialName("cond_battery_range")
    data class BatteryRange(
        val minPct: Int = 0,
        val maxPct: Int = 100
    ) : ExtraCondition()

    @Serializable
    @SerialName("cond_charging")
    data class ChargingState(
        val isCharging: Boolean = true
    ) : ExtraCondition()

    @Serializable
    @SerialName("cond_time_window")
    data class TimeWindow(
        val startHour: Int = 9,
        val startMinute: Int = 0,
        val endHour: Int = 22,
        val endMinute: Int = 0
    ) : ExtraCondition()

    @Serializable
    @SerialName("cond_wifi")
    data class WifiRequired(
        val connected: Boolean = true,
        val ssidFilter: String = ""
    ) : ExtraCondition()

    @Serializable
    @SerialName("cond_dnd")
    data class DndRequired(
        val enabled: Boolean = true
    ) : ExtraCondition()

    @Serializable
    @SerialName("cond_volume_range")
    data class VolumeRange(
        val stream: VolumeStream = VolumeStream.MEDIA,
        val minPct: Int = 50,
        val maxPct: Int = 60
    ) : ExtraCondition()

    @Serializable
    @SerialName("cond_foreground_app")
    data class ForegroundApp(
        val packageName: String,
        val appLabel: String = ""
    ) : ExtraCondition()
}

@Serializable
data class AutomationRule(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val shortcutId: String,
    val enabled: Boolean = true,
    val askBeforeRunning: Boolean = false,
    val revertWhenInactive: Boolean = true,
    val trigger: TriggerConfig,
    val extraConditions: List<ExtraCondition> = emptyList(),
    val exceptConditions: List<ExtraCondition> = emptyList(),
    val lastTriggeredAt: Long? = null
)

@Serializable
enum class ExecutionStatus {
    SUCCESS,
    FAILED,
    CANCELLED
}

@Serializable
data class StepLogEntry(
    val stepId: String,
    val actionType: ActionType,
    val summary: String,
    val outputPreview: String? = null,
    val isError: Boolean = false,
    val durationMs: Long = 0L
)

@Serializable
data class ExecutionLog(
    val id: String = UUID.randomUUID().toString(),
    val shortcutId: String,
    val shortcutName: String,
    val triggerSource: String,
    val timestamp: Long = System.currentTimeMillis(),
    val durationMs: Long = 0L,
    val status: ExecutionStatus = ExecutionStatus.SUCCESS,
    val finalOutput: String? = null,
    val errorMessage: String? = null,
    val stepLogs: List<StepLogEntry> = emptyList()
)
