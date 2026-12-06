package com.flowshortcuts.app

import android.app.Application
import android.content.Intent
import com.flowshortcuts.app.data.ShortcutRepository
import com.flowshortcuts.app.engine.ExecutionUiBridge
import com.flowshortcuts.app.engine.ShortcutRunner
import com.flowshortcuts.app.system.AutomationCoordinator
import com.flowshortcuts.app.system.OtaUpdateManager
import com.flowshortcuts.app.ui.ShortcutTrampolineActivity

class FlowShortcutsApp : Application() {

    lateinit var repository: ShortcutRepository
        private set

    lateinit var shortcutRunner: ShortcutRunner
        private set

    lateinit var automationCoordinator: AutomationCoordinator
        private set

    lateinit var otaUpdateManager: OtaUpdateManager
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        repository = ShortcutRepository(this)
        shortcutRunner = ShortcutRunner(this, repository)
        automationCoordinator = AutomationCoordinator(this, repository, shortcutRunner)
        otaUpdateManager = OtaUpdateManager(this)

        ExecutionUiBridge.registerPromptLauncher {
            val intent = Intent(this, ShortcutTrampolineActivity::class.java).apply {
                action = ShortcutTrampolineActivity.ACTION_SHOW_PROMPT
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            startActivity(intent)
        }

        automationCoordinator.syncAllTriggers()
    }

    companion object {
        @Volatile
        lateinit var instance: FlowShortcutsApp
            private set
    }
}
