package com.flowshortcuts.app.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.location.LocationManager
import com.flowshortcuts.app.FlowShortcutsApp

class GeofenceReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_GEOFENCE_EVENT) return
        val ruleId = intent.getStringExtra(SystemTriggerReceiver.EXTRA_RULE_ID) ?: return
        val entering = intent.getBooleanExtra(LocationManager.KEY_PROXIMITY_ENTERING, true)
        FlowShortcutsApp.instance.automationCoordinator.handleGeofenceEvent(ruleId, entering)
    }

    companion object {
        const val ACTION_GEOFENCE_EVENT = "com.flowshortcuts.app.ACTION_GEOFENCE_EVENT"
    }
}
