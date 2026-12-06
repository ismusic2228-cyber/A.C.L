package com.flowshortcuts.app.domain.model

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
enum class ActionCategory {
    SCRIPTING,
    DEVICE,
    APPS,
    TEXT_FILES,
    WEB_DATA
}

@Serializable
enum class ConditionOperator {
    EQUALS,
    NOT_EQUALS,
    CONTAINS,
    NOT_CONTAINS,
    GREATER_THAN,
    LESS_THAN,
    IS_EMPTY,
    IS_NOT_EMPTY
}

@Serializable
enum class ActionType(val category: ActionCategory) {
    // Scripting & Control Flow
    COMMENT(ActionCategory.SCRIPTING),
    WAIT(ActionCategory.SCRIPTING),
    SET_VARIABLE(ActionCategory.SCRIPTING),
    ASK_INPUT(ActionCategory.SCRIPTING),
    CHOOSE_FROM_MENU(ActionCategory.SCRIPTING),
    IF_CONDITION(ActionCategory.SCRIPTING),
    REPEAT_COUNT(ActionCategory.SCRIPTING),
    FOR_EACH(ActionCategory.SCRIPTING),
    CALCULATE(ActionCategory.SCRIPTING),
    RUN_SHORTCUT(ActionCategory.SCRIPTING),
    STOP_SHORTCUT(ActionCategory.SCRIPTING),

    // Device & System
    SET_BRIGHTNESS(ActionCategory.DEVICE),
    TOGGLE_FLASHLIGHT(ActionCategory.DEVICE),
    SET_VOLUME(ActionCategory.DEVICE),
    SET_DND(ActionCategory.DEVICE),
    OPEN_SETTINGS_PANEL(ActionCategory.DEVICE),
    VIBRATE(ActionCategory.DEVICE),
    GET_BATTERY_STATUS(ActionCategory.DEVICE),
    GET_LOCATION(ActionCategory.DEVICE),
    ACCESSIBILITY_ACTION(ActionCategory.DEVICE),
    CONTROL_VPN(ActionCategory.DEVICE),
    CLICK_UI_TEXT(ActionCategory.DEVICE),
    CONNECT_BLUETOOTH(ActionCategory.DEVICE),
    SET_RINGER_MODE(ActionCategory.DEVICE),
    MEDIA_CONTROL(ActionCategory.DEVICE),
    READ_NFC_TAG(ActionCategory.DEVICE),
    WRITE_NFC_TAG(ActionCategory.DEVICE),

    // Apps & Notifications
    OPEN_APP(ActionCategory.APPS),
    OPEN_URL(ActionCategory.APPS),
    CALL_NUMBER(ActionCategory.APPS),
    SEND_APP_INTENT(ActionCategory.APPS),
    SHOW_NOTIFICATION(ActionCategory.APPS),
    SHOW_ALERT(ActionCategory.APPS),
    SET_ALARM(ActionCategory.APPS),
    START_TIMER(ActionCategory.APPS),
    SPEAK_TEXT(ActionCategory.APPS),

    // Text, Clipboard & Files
    TEXT_BLOCK(ActionCategory.TEXT_FILES),
    REPLACE_TEXT(ActionCategory.TEXT_FILES),
    SPLIT_TEXT(ActionCategory.TEXT_FILES),
    GET_CLIPBOARD(ActionCategory.TEXT_FILES),
    SET_CLIPBOARD(ActionCategory.TEXT_FILES),
    SAVE_FILE(ActionCategory.TEXT_FILES),
    READ_FILE(ActionCategory.TEXT_FILES),
    SHARE_TEXT(ActionCategory.TEXT_FILES),

    // Web & JSON
    HTTP_REQUEST(ActionCategory.WEB_DATA),
    GET_JSON_VALUE(ActionCategory.WEB_DATA),
    URL_ENCODE(ActionCategory.WEB_DATA),
    PARSE_URL(ActionCategory.WEB_DATA);

    val hasChildren: Boolean
        get() = this == IF_CONDITION || this == REPEAT_COUNT || this == FOR_EACH

    val hasElseBranch: Boolean
        get() = this == IF_CONDITION
}

@Serializable
data class ActionStep(
    val id: String = UUID.randomUUID().toString(),
    val type: ActionType,
    val parameters: Map<String, String> = emptyMap(),
    val outputVariableName: String? = null,
    val children: List<ActionStep> = emptyList(),
    val elseChildren: List<ActionStep> = emptyList()
)

@Serializable
data class Shortcut(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val iconName: String = "bolt",
    val colorHex: Long = 0xFF3B5BDB,
    val category: String = "General",
    val steps: List<ActionStep> = emptyList(),
    val showInWidget: Boolean = false,
    val showInShareSheet: Boolean = true,
    val isQuickTileTarget: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val runCount: Int = 0
)

@Serializable
data class ShortcutBundle(
    val version: Int = 1,
    val shortcuts: List<Shortcut> = emptyList(),
    val automations: List<AutomationRule> = emptyList()
)

@Serializable
sealed class RevertOperation {
    @Serializable
    @kotlinx.serialization.SerialName("revert_vpn")
    data class VpnDisconnect(
        val mode: String,
        val packageName: String,
        val tunnelName: String = "",
        val broadcastAction: String = "",
        val tileKeywords: String = "",
        val buttonText: String = ""
    ) : RevertOperation()

    @Serializable
    @kotlinx.serialization.SerialName("revert_dnd")
    data class RestoreDnd(val previousFilter: Int) : RevertOperation()

    @Serializable
    @kotlinx.serialization.SerialName("revert_flashlight")
    data class RestoreFlashlight(val previousOn: Boolean) : RevertOperation()

    @Serializable
    @kotlinx.serialization.SerialName("revert_brightness")
    data class RestoreBrightness(val previousMode: Int, val previousValue: Int) : RevertOperation()

    @Serializable
    @kotlinx.serialization.SerialName("revert_volume")
    data class RestoreVolume(val streamType: Int, val previousLevel: Int) : RevertOperation()

    @Serializable
    @kotlinx.serialization.SerialName("revert_ringer")
    data class RestoreRingerMode(val previousMode: Int) : RevertOperation()

    @Serializable
    @kotlinx.serialization.SerialName("revert_media")
    data object PauseMedia : RevertOperation()

    @Serializable
    @kotlinx.serialization.SerialName("revert_bluetooth")
    data class DisconnectBluetooth(
        val deviceName: String = "",
        val deviceAddress: String = "",
        val disconnectDevice: Boolean = true,
        val disableBluetooth: Boolean = false
    ) : RevertOperation()
}
