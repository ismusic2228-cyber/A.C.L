package com.flowshortcuts.app.system

import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.flowshortcuts.app.FlowShortcutsApp
import com.flowshortcuts.app.R
import com.flowshortcuts.app.domain.model.ActionType
import com.flowshortcuts.app.ui.ShortcutTrampolineActivity

class ShortcutTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val app = FlowShortcutsApp.instance
        val shortcut = app.repository.getQuickTileShortcut() ?: return

        val needsActivity = shortcut.steps.any {
            it.type == ActionType.ASK_INPUT ||
                it.type == ActionType.CHOOSE_FROM_MENU ||
                it.type == ActionType.SHOW_ALERT ||
                it.type == ActionType.SHARE_TEXT ||
                it.type == ActionType.OPEN_SETTINGS_PANEL ||
                it.type == ActionType.READ_NFC_TAG ||
                it.type == ActionType.WRITE_NFC_TAG
        }

        if (needsActivity) {
            val intent = Intent(this, ShortcutTrampolineActivity::class.java).apply {
                action = ShortcutTrampolineActivity.ACTION_RUN_SHORTCUT
                putExtra(ShortcutTrampolineActivity.EXTRA_SHORTCUT_ID, shortcut.id)
                putExtra(ShortcutTrampolineActivity.EXTRA_TRIGGER_SOURCE, "Quick Tile")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startActivityAndCollapse(
                    android.app.PendingIntent.getActivity(
                        this,
                        shortcut.id.hashCode(),
                        intent,
                        android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        } else {
            app.shortcutRunner.runShortcutAsync(shortcut.id, "Quick Tile")
        }
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val shortcut = FlowShortcutsApp.instance.repository.getQuickTileShortcut()
        tile.label = shortcut?.name ?: getString(R.string.quick_tile_label)
        tile.state = if (shortcut != null) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}
