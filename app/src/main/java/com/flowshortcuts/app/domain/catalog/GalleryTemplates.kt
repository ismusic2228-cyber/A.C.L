package com.flowshortcuts.app.domain.catalog

import com.flowshortcuts.app.domain.model.ActionStep
import com.flowshortcuts.app.domain.model.ActionType
import com.flowshortcuts.app.domain.model.Shortcut

data class GalleryTemplate(
    val id: String,
    val titleEn: String,
    val titleRu: String,
    val descriptionEn: String,
    val descriptionRu: String,
    val iconName: String,
    val colorHex: Long,
    val category: String,
    val builder: (isRussian: Boolean) -> Shortcut
)

object GalleryTemplates {

    val templates: List<GalleryTemplate> = listOf(
        GalleryTemplate(
            id = "tpl_morning_briefing",
            titleEn = "Morning Briefing",
            titleRu = "Утренний брифинг",
            descriptionEn = "Fetches live weather via HTTP, checks battery, and speaks/notifies your summary",
            descriptionRu = "Получает погоду по HTTP, проверяет заряд и озвучивает сводку",
            iconName = "wb_sunny",
            colorHex = 0xFFF59E0B,
            category = "Productivity",
            builder = { isRu ->
                Shortcut(
                    name = if (isRu) "Утренний брифинг" else "Morning Briefing",
                    iconName = "wb_sunny",
                    colorHex = 0xFFF59E0B,
                    category = if (isRu) "Утро" else "Morning",
                    showInWidget = true,
                    steps = listOf(
                        ActionStep(
                            type = ActionType.HTTP_REQUEST,
                            parameters = mapOf(
                                "method" to "GET",
                                "url" to "https://api.open-meteo.com/v1/forecast?latitude=55.75&longitude=37.61&current_weather=true",
                                "headers" to "",
                                "body" to ""
                            ),
                            outputVariableName = "weather"
                        ),
                        ActionStep(
                            type = ActionType.TEXT_BLOCK,
                            parameters = mapOf(
                                "text" to if (isRu) {
                                    "Доброе утро! Температура на улице: {{weather.current_weather.temperature}}°C. Заряд батареи: {{BatteryLevel}}%."
                                } else {
                                    "Good morning! Current temperature is {{weather.current_weather.temperature}}°C. Battery is at {{BatteryLevel}}%."
                                }
                            )
                        ),
                        ActionStep(
                            type = ActionType.SHOW_NOTIFICATION,
                            parameters = mapOf(
                                "title" to if (isRu) "Утренний брифинг" else "Morning Briefing",
                                "body" to "{{PreviousOutput}}"
                            )
                        ),
                        ActionStep(
                            type = ActionType.SPEAK_TEXT,
                            parameters = mapOf("text" to "{{PreviousOutput}}")
                        )
                    )
                )
            }
        ),
        GalleryTemplate(
            id = "tpl_cinema_mode",
            titleEn = "Cinema / Sleep Mode",
            titleRu = "Режим кино / сна",
            descriptionEn = "Dims brightness to 15%, mutes media volume, and turns on Do Not Disturb",
            descriptionRu = "Снижает яркость до 15%, убирает звук и включает «Не беспокоить»",
            iconName = "nightlight",
            colorHex = 0xFF6366F1,
            category = "Device",
            builder = { isRu ->
                Shortcut(
                    name = if (isRu) "Режим кино" else "Cinema Mode",
                    iconName = "nightlight",
                    colorHex = 0xFF6366F1,
                    category = if (isRu) "Устройство" else "Device",
                    showInWidget = true,
                    steps = listOf(
                        ActionStep(
                            type = ActionType.SET_BRIGHTNESS,
                            parameters = mapOf("level" to "15")
                        ),
                        ActionStep(
                            type = ActionType.SET_VOLUME,
                            parameters = mapOf("stream" to "MEDIA", "level" to "0")
                        ),
                        ActionStep(
                            type = ActionType.SET_DND,
                            parameters = mapOf("mode" to "ON")
                        ),
                        ActionStep(
                            type = ActionType.VIBRATE,
                            parameters = mapOf("durationMs" to "120")
                        )
                    )
                )
            }
        ),
        GalleryTemplate(
            id = "tpl_quick_note",
            titleEn = "Quick Note to File",
            titleRu = "Быстрая заметка в файл",
            descriptionEn = "Prompts for text, timestamps it, and appends it to quick_notes.txt",
            descriptionRu = "Запрашивает текст, добавляет время и сохраняет в quick_notes.txt",
            iconName = "edit_note",
            colorHex = 0xFF10B981,
            category = "Notes",
            builder = { isRu ->
                Shortcut(
                    name = if (isRu) "Быстрая заметка" else "Quick Note",
                    iconName = "edit_note",
                    colorHex = 0xFF10B981,
                    category = if (isRu) "Заметки" else "Notes",
                    showInWidget = true,
                    steps = listOf(
                        ActionStep(
                            type = ActionType.ASK_INPUT,
                            parameters = mapOf(
                                "prompt" to if (isRu) "Что записать?" else "What would you like to note?",
                                "defaultValue" to ""
                            ),
                            outputVariableName = "noteText"
                        ),
                        ActionStep(
                            type = ActionType.IF_CONDITION,
                            parameters = mapOf(
                                "left" to "{{noteText}}",
                                "operator" to "IS_NOT_EMPTY",
                                "right" to ""
                            ),
                            children = listOf(
                                ActionStep(
                                    type = ActionType.SAVE_FILE,
                                    parameters = mapOf(
                                        "filename" to "quick_notes.txt",
                                        "content" to "[{{CurrentDate}} {{CurrentTime}}] {{noteText}}\n",
                                        "append" to "true"
                                    )
                                ),
                                ActionStep(
                                    type = ActionType.SHOW_NOTIFICATION,
                                    parameters = mapOf(
                                        "title" to if (isRu) "Заметка сохранена" else "Note Saved",
                                        "body" to "{{noteText}}"
                                    )
                                )
                            )
                        )
                    )
                )
            }
        ),
        GalleryTemplate(
            id = "tpl_share_location",
            titleEn = "Share My Location",
            titleRu = "Отправить геолокацию",
            descriptionEn = "Reads GPS coordinates and opens Share Sheet with a Google Maps link",
            descriptionRu = "Определяет GPS-координаты и открывает меню «Поделиться»",
            iconName = "location_on",
            colorHex = 0xFFEC4899,
            category = "Location",
            builder = { isRu ->
                Shortcut(
                    name = if (isRu) "Моя геолокация" else "Share Location",
                    iconName = "location_on",
                    colorHex = 0xFFEC4899,
                    category = if (isRu) "Геолокация" else "Location",
                    steps = listOf(
                        ActionStep(type = ActionType.GET_LOCATION),
                        ActionStep(
                            type = ActionType.SHARE_TEXT,
                            parameters = mapOf("text" to "{{PreviousOutput}}")
                        )
                    )
                )
            }
        ),
        GalleryTemplate(
            id = "tpl_clipboard_translate",
            titleEn = "Translate Clipboard / Share",
            titleRu = "Перевести текст",
            descriptionEn = "Uses shared text or clipboard, URL-encodes it, and opens Google Translate",
            descriptionRu = "Берёт переданный текст или буфер обмена и открывает переводчик",
            iconName = "translate",
            colorHex = 0xFF3B82F6,
            category = "Utilities",
            builder = { isRu ->
                Shortcut(
                    name = if (isRu) "Перевести текст" else "Translate Text",
                    iconName = "translate",
                    colorHex = 0xFF3B82F6,
                    category = if (isRu) "Утилиты" else "Utilities",
                    showInShareSheet = true,
                    steps = listOf(
                        ActionStep(
                            type = ActionType.IF_CONDITION,
                            parameters = mapOf(
                                "left" to "{{ShareInput}}",
                                "operator" to "IS_NOT_EMPTY",
                                "right" to ""
                            ),
                            children = listOf(
                                ActionStep(
                                    type = ActionType.SET_VARIABLE,
                                    parameters = mapOf("name" to "sourceText", "value" to "{{ShareInput}}")
                                )
                            ),
                            elseChildren = listOf(
                                ActionStep(
                                    type = ActionType.GET_CLIPBOARD,
                                    outputVariableName = "sourceText"
                                )
                            )
                        ),
                        ActionStep(
                            type = ActionType.URL_ENCODE,
                            parameters = mapOf("text" to "{{sourceText}}")
                        ),
                        ActionStep(
                            type = ActionType.OPEN_URL,
                            parameters = mapOf(
                                "url" to "https://translate.google.com/?sl=auto&tl=${if (isRu) "ru" else "en"}&text={{PreviousOutput}}"
                            )
                        )
                    )
                )
            }
        ),
        GalleryTemplate(
            id = "tpl_flashlight_toggle",
            titleEn = "Flashlight Toggle",
            titleRu = "Фонарик (переключатель)",
            descriptionEn = "One-tap flashlight toggle ideal for the Quick Settings tile or widget",
            descriptionRu = "Быстрое включение/выключение фонарика для плитки или виджета",
            iconName = "flashlight_on",
            colorHex = 0xFFF97316,
            category = "Device",
            builder = { isRu ->
                Shortcut(
                    name = if (isRu) "Фонарик" else "Flashlight",
                    iconName = "flashlight_on",
                    colorHex = 0xFFF97316,
                    category = if (isRu) "Устройство" else "Device",
                    showInWidget = true,
                    isQuickTileTarget = true,
                    steps = listOf(
                        ActionStep(
                            type = ActionType.TOGGLE_FLASHLIGHT,
                            parameters = mapOf("mode" to "TOGGLE")
                        ),
                        ActionStep(
                            type = ActionType.VIBRATE,
                            parameters = mapOf("durationMs" to "60")
                        )
                    )
                )
            }
        )
    )
}
