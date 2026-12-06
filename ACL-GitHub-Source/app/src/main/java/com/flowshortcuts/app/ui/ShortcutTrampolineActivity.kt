package com.flowshortcuts.app.ui

import android.app.PendingIntent
import android.content.Intent
import android.nfc.NfcAdapter
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.flowshortcuts.app.FlowShortcutsApp
import com.flowshortcuts.app.domain.model.ExecutionStatus
import com.flowshortcuts.app.engine.ExecutionUiBridge
import com.flowshortcuts.app.engine.InteractivePrompt
import com.flowshortcuts.app.system.NfcHelper
import com.flowshortcuts.app.ui.components.InteractivePromptOverlay
import com.flowshortcuts.app.ui.theme.FlowShortcutsTheme

class ShortcutTrampolineActivity : ComponentActivity() {

    private val app by lazy { FlowShortcutsApp.instance }
    private var nfcAdapter: NfcAdapter? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        nfcAdapter = NfcAdapter.getDefaultAdapter(this)
        dispatchFromIntent(intent)

        setContent {
            val prompt by ExecutionUiBridge.activePrompt.collectAsState()
            val runningId by app.shortcutRunner.runningShortcutId.collectAsState()
            val strings = UiStrings(app.repository.isRussianActive())

            FlowShortcutsTheme {
                InteractivePromptOverlay(
                    strings = strings,
                    onDismissed = {
                        if (app.shortcutRunner.runningShortcutId.value == null) {
                            finish()
                        }
                    }
                )
            }

            LaunchedEffect(prompt, runningId) {
                if (intent?.action == ACTION_SHOW_PROMPT && prompt == null && runningId == null) {
                    finish()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (handleNfcTagIntent(intent)) return
        dispatchFromIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        ExecutionUiBridge.isUiForeground = true
        enableNfcForegroundDispatch()
    }

    override fun onPause() {
        ExecutionUiBridge.isUiForeground = false
        disableNfcForegroundDispatch()
        super.onPause()
    }

    private fun handleNfcTagIntent(intent: Intent?): Boolean {
        val tag = NfcHelper.extractTagFromIntent(intent) ?: return false
        return when (val current = ExecutionUiBridge.activePrompt.value) {
            is InteractivePrompt.NfcScan -> {
                val result = NfcHelper.parseTag(tag, intent)
                ExecutionUiBridge.submitNfcScanResult(result)
                true
            }
            is InteractivePrompt.NfcWrite -> {
                val res = NfcHelper.writeTextOrUriToTag(tag, current.content, current.asUri)
                ExecutionUiBridge.submitResponse(
                    res.fold(onSuccess = { "OK" }, onFailure = { "ERROR:${it.message}" })
                )
                true
            }
            else -> false
        }
    }

    private fun enableNfcForegroundDispatch() {
        val adapter = nfcAdapter ?: return
        val pi = PendingIntent.getActivity(
            this,
            0,
            Intent(this, javaClass).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_MUTABLE
        )
        runCatching { adapter.enableForegroundDispatch(this, pi, null, null) }
    }

    private fun disableNfcForegroundDispatch() {
        runCatching { nfcAdapter?.disableForegroundDispatch(this) }
    }

    private fun dispatchFromIntent(intent: Intent?) {
        if (intent?.action != ACTION_RUN_SHORTCUT) return
        val shortcutId = intent.getStringExtra(EXTRA_SHORTCUT_ID)
        val source = intent.getStringExtra(EXTRA_TRIGGER_SOURCE) ?: "External"
        if (shortcutId.isNullOrBlank()) {
            finish()
            return
        }

        app.shortcutRunner.runShortcutAsync(shortcutId, source) { log ->
            runOnUiThread {
                val msg = if (log.status == ExecutionStatus.SUCCESS) {
                    "${log.shortcutName} (${log.durationMs} ms)"
                } else {
                    "${log.shortcutName}: ${log.errorMessage}"
                }
                Toast.makeText(applicationContext, msg, Toast.LENGTH_SHORT).show()
                if (ExecutionUiBridge.activePrompt.value == null) {
                    finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_RUN_SHORTCUT = "com.flowshortcuts.app.ACTION_RUN_SHORTCUT"
        const val ACTION_SHOW_PROMPT = "com.flowshortcuts.app.ACTION_SHOW_PROMPT"
        const val EXTRA_SHORTCUT_ID = "extra_shortcut_id"
        const val EXTRA_TRIGGER_SOURCE = "extra_trigger_source"
    }
}
