package com.flowshortcuts.app.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.flowshortcuts.app.FlowShortcutsApp

class SystemTriggerReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = FlowShortcutsApp.instance
        val coordinator = app.automationCoordinator

        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> {
                coordinator.syncAllTriggers()
                coordinator.handleDeviceBoot()
            }
            Intent.ACTION_POWER_CONNECTED -> {
                coordinator.handlePowerConnected(true)
            }
            Intent.ACTION_POWER_DISCONNECTED -> {
                coordinator.handlePowerConnected(false)
            }
            Intent.ACTION_BATTERY_LOW -> {
                coordinator.handleBatteryChanged(15)
            }
            ACTION_TIME_TRIGGER -> {
                val ruleId = intent.getStringExtra(EXTRA_RULE_ID) ?: return
                coordinator.handleTimeTrigger(ruleId)
            }
            ACTION_CONFIRM_AUTOMATION -> {
                val ruleId = intent.getStringExtra(EXTRA_RULE_ID) ?: return
                coordinator.confirmAndRunRule(ruleId)
            }
            ACTION_RECHECK_CONDITIONS -> {
                coordinator.handlePeriodicConditionRecheck()
            }
        }
    }

    companion object {
        const val ACTION_TIME_TRIGGER = "com.flowshortcuts.app.ACTION_TIME_TRIGGER"
        const val ACTION_CONFIRM_AUTOMATION = "com.flowshortcuts.app.ACTION_CONFIRM_AUTOMATION"
        const val ACTION_RECHECK_CONDITIONS = "com.flowshortcuts.app.ACTION_RECHECK_CONDITIONS"
        const val EXTRA_RULE_ID = "extra_rule_id"
    }
}
