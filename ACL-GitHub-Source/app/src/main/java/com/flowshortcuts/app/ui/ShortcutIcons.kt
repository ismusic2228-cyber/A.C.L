package com.flowshortcuts.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.Nightlight
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import com.flowshortcuts.app.domain.model.ActionType

object ShortcutIcons {

    val comLabIcon: ImageVector by lazy {
        val flaskPath = PathParser().parsePathString(
            "M9,7.5 L15,7.5 A0.8,0.8 0 0 1 15,9.1 L14,9.1 L14,11.6 L18.4,18.8 A1.6,1.6 0 0 1 17.0,21.2 L7.0,21.2 A1.6,1.6 0 0 1 5.6,18.8 L10,11.6 L10,9.1 L9,9.1 A0.8,0.8 0 0 1 9,7.5 Z M11.2,9.2 L12.8,9.2 L12.8,11.8 L14.9,15.2 L9.1,15.2 L11.2,11.8 Z M10.5,17.8 m-0.8,0 a0.8,0.8 0 1 0 1.6,0 a0.8,0.8 0 1 0 -1.6,0 M13.8,18.6 m-0.65,0 a0.65,0.65 0 1 0 1.3,0 a0.65,0.65 0 1 0 -1.3,0"
        ).toNodes()

        val androidHeadBubblePath = PathParser().parsePathString(
            "M9.1,6.3 A2.9,2.8 0 0 1 14.9,6.3 Z M10.2,4.3 L9.3,2.9 A0.35,0.35 0 0 1 9.9,2.5 L10.8,3.9 Z M13.8,4.3 L14.7,2.9 A0.35,0.35 0 0 0 14.1,2.5 L13.2,3.9 Z M10.8,5.15 m-0.42,0 a0.42,0.42 0 1 0 0.84,0 a0.42,0.42 0 1 0 -0.84,0 M13.2,5.15 m-0.42,0 a0.42,0.42 0 1 0 0.84,0 a0.42,0.42 0 1 0 -0.84,0"
        ).toNodes()

        val sideBubblesPath = PathParser().parsePathString(
            "M7.5,4.9 m-0.75,0 a0.75,0.75 0 1 0 1.5,0 a0.75,0.75 0 1 0 -1.5,0 M16.7,3.8 m-0.9,0 a0.9,0.9 0 1 0 1.8,0 a0.9,0.9 0 1 0 -1.8,0"
        ).toNodes()

        ImageVector.Builder(
            name = "ComLabFlask",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            addPath(
                pathData = flaskPath,
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd
            )
            addPath(
                pathData = androidHeadBubblePath,
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd
            )
            addPath(
                pathData = sideBubblesPath,
                fill = SolidColor(Color.Black)
            )
        }.build()
    }

    val telegramIcon: ImageVector by lazy {
        val planePath = PathParser().parsePathString(
            "M20.665,3.717 L2.935,10.554 C1.725,11.04 1.732,11.715 2.713,12.016 L7.265,13.436 L17.797,6.791 C18.295,6.488 18.75,6.651 18.376,6.983 L9.843,14.684 L9.529,19.377 C9.989,19.377 10.192,19.166 10.45,18.917 L12.661,16.767 L17.26,20.164 C18.108,20.631 18.717,20.391 18.928,19.379 L21.947,5.151 C22.256,3.912 21.474,3.351 20.665,3.717 Z"
        ).toNodes()

        ImageVector.Builder(
            name = "TelegramPlane",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            addPath(
                pathData = planePath,
                fill = SolidColor(Color.Black)
            )
        }.build()
    }

    val selectableIcons: List<Pair<String, ImageVector>> = listOf(
        "bolt" to comLabIcon,
        "wb_sunny" to Icons.Rounded.WbSunny,
        "nightlight" to Icons.Rounded.Nightlight,
        "flashlight_on" to Icons.Rounded.FlashlightOn,
        "edit_note" to Icons.Rounded.EditNote,
        "location_on" to Icons.Rounded.LocationOn,
        "translate" to Icons.Rounded.Translate,
        "http" to Icons.Rounded.Http,
        "terminal" to Icons.Rounded.Terminal,
        "alarm" to Icons.Rounded.Alarm,
        "wifi" to Icons.Rounded.Wifi,
        "bluetooth" to Icons.Rounded.Bluetooth,
        "music_note" to Icons.Rounded.MusicNote,
        "notifications" to Icons.Rounded.Notifications,
        "folder" to Icons.Rounded.Folder,
        "star" to Icons.Rounded.Star,
        "favorite" to Icons.Rounded.Favorite,
        "auto_awesome" to Icons.Rounded.AutoAwesome,
        "vpn_key" to Icons.Rounded.VpnKey,
        "call" to Icons.Rounded.Call
    )

    fun byName(name: String): ImageVector =
        selectableIcons.firstOrNull { it.first == name }?.second ?: comLabIcon

    fun forAction(type: ActionType): ImageVector = when (type) {
        ActionType.COMMENT -> Icons.Rounded.EditNote
        ActionType.WAIT -> Icons.Rounded.Schedule
        ActionType.SET_VARIABLE -> Icons.Rounded.Code
        ActionType.ASK_INPUT -> Icons.Rounded.TextFields
        ActionType.CHOOSE_FROM_MENU -> Icons.Rounded.AutoAwesome
        ActionType.IF_CONDITION -> Icons.Rounded.Code
        ActionType.REPEAT_COUNT, ActionType.FOR_EACH -> Icons.Rounded.Repeat
        ActionType.CALCULATE -> Icons.Rounded.Calculate
        ActionType.RUN_SHORTCUT -> Icons.Rounded.PlayArrow
        ActionType.STOP_SHORTCUT -> Icons.Rounded.Stop
        ActionType.SET_BRIGHTNESS -> Icons.Rounded.Brightness6
        ActionType.TOGGLE_FLASHLIGHT -> Icons.Rounded.FlashlightOn
        ActionType.SET_VOLUME -> Icons.AutoMirrored.Rounded.VolumeUp
        ActionType.SET_DND -> Icons.Rounded.DoNotDisturbOn
        ActionType.OPEN_SETTINGS_PANEL -> Icons.Rounded.Settings
        ActionType.VIBRATE -> Icons.Rounded.Vibration
        ActionType.GET_BATTERY_STATUS -> Icons.Rounded.BatteryChargingFull
        ActionType.GET_LOCATION -> Icons.Rounded.LocationOn
        ActionType.ACCESSIBILITY_ACTION -> Icons.Rounded.Settings
        ActionType.CONTROL_VPN -> Icons.Rounded.VpnKey
        ActionType.CLICK_UI_TEXT -> Icons.Rounded.TouchApp
        ActionType.CONNECT_BLUETOOTH -> Icons.Rounded.Bluetooth
        ActionType.SET_RINGER_MODE -> Icons.AutoMirrored.Rounded.VolumeUp
        ActionType.MEDIA_CONTROL -> Icons.Rounded.MusicNote
        ActionType.READ_NFC_TAG, ActionType.WRITE_NFC_TAG -> Icons.Rounded.Nfc
        ActionType.OPEN_APP -> Icons.Rounded.Apps
        ActionType.OPEN_URL -> Icons.Rounded.Link
        ActionType.CALL_NUMBER -> Icons.Rounded.Call
        ActionType.SEND_APP_INTENT -> Icons.AutoMirrored.Rounded.OpenInNew
        ActionType.SHOW_NOTIFICATION -> Icons.Rounded.Notifications
        ActionType.SHOW_ALERT -> Icons.Rounded.Notifications
        ActionType.SET_ALARM -> Icons.Rounded.Alarm
        ActionType.START_TIMER -> Icons.Rounded.Timer
        ActionType.SPEAK_TEXT -> Icons.AutoMirrored.Rounded.VolumeUp
        ActionType.TEXT_BLOCK, ActionType.REPLACE_TEXT, ActionType.SPLIT_TEXT -> Icons.Rounded.TextFields
        ActionType.GET_CLIPBOARD -> Icons.Rounded.ContentPaste
        ActionType.SET_CLIPBOARD -> Icons.Rounded.ContentCopy
        ActionType.SAVE_FILE, ActionType.READ_FILE -> Icons.Rounded.Folder
        ActionType.SHARE_TEXT -> Icons.Rounded.Share
        ActionType.HTTP_REQUEST -> Icons.Rounded.Http
        ActionType.GET_JSON_VALUE -> Icons.Rounded.Code
        ActionType.URL_ENCODE, ActionType.PARSE_URL -> Icons.Rounded.Link
    }

    val nfcIcon: ImageVector = Icons.Rounded.Nfc
}
