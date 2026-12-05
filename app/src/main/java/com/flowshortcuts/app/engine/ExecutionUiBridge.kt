package com.flowshortcuts.app.engine

import com.flowshortcuts.app.system.NfcTagScanResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed class InteractivePrompt {
    abstract val requestId: String

    data class TextInput(
        override val requestId: String,
        val prompt: String,
        val defaultValue: String
    ) : InteractivePrompt()

    data class MenuChoice(
        override val requestId: String,
        val prompt: String,
        val options: List<String>
    ) : InteractivePrompt()

    data class AlertMessage(
        override val requestId: String,
        val title: String,
        val message: String
    ) : InteractivePrompt()

    data class NfcScan(
        override val requestId: String,
        val prompt: String
    ) : InteractivePrompt()

    data class NfcWrite(
        override val requestId: String,
        val prompt: String,
        val content: String,
        val asUri: Boolean
    ) : InteractivePrompt()
}

/**
 * Bridges background/service shortcut execution with foreground Compose dialogs & NFC sessions.
 */
object ExecutionUiBridge {

    private val _activePrompt = MutableStateFlow<InteractivePrompt?>(null)
    val activePrompt: StateFlow<InteractivePrompt?> = _activePrompt.asStateFlow()

    @Volatile
    var isUiForeground: Boolean = false

    private var pendingDeferred: CompletableDeferred<String?>? = null
    private var pendingNfcScanDeferred: CompletableDeferred<NfcTagScanResult?>? = null
    private var launchPromptActivityCallback: (() -> Unit)? = null

    fun registerPromptLauncher(launcher: () -> Unit) {
        launchPromptActivityCallback = launcher
    }

    suspend fun requestTextInput(
        requestId: String,
        prompt: String,
        defaultValue: String
    ): String? {
        val deferred = CompletableDeferred<String?>()
        pendingDeferred = deferred
        _activePrompt.value = InteractivePrompt.TextInput(requestId, prompt, defaultValue)
        if (!isUiForeground) {
            launchPromptActivityCallback?.invoke()
        }
        return deferred.await()
    }

    suspend fun requestMenuChoice(
        requestId: String,
        prompt: String,
        options: List<String>
    ): String? {
        val deferred = CompletableDeferred<String?>()
        pendingDeferred = deferred
        _activePrompt.value = InteractivePrompt.MenuChoice(requestId, prompt, options)
        if (!isUiForeground) {
            launchPromptActivityCallback?.invoke()
        }
        return deferred.await()
    }

    suspend fun showAlert(
        requestId: String,
        title: String,
        message: String
    ) {
        val deferred = CompletableDeferred<String?>()
        pendingDeferred = deferred
        _activePrompt.value = InteractivePrompt.AlertMessage(requestId, title, message)
        if (!isUiForeground) {
            launchPromptActivityCallback?.invoke()
        }
        deferred.await()
    }

    suspend fun requestNfcScan(
        requestId: String,
        prompt: String
    ): NfcTagScanResult? {
        val deferred = CompletableDeferred<NfcTagScanResult?>()
        pendingNfcScanDeferred = deferred
        _activePrompt.value = InteractivePrompt.NfcScan(requestId, prompt)
        if (!isUiForeground) {
            launchPromptActivityCallback?.invoke()
        }
        return deferred.await()
    }

    suspend fun requestNfcWrite(
        requestId: String,
        prompt: String,
        content: String,
        asUri: Boolean
    ): String? {
        val deferred = CompletableDeferred<String?>()
        pendingDeferred = deferred
        _activePrompt.value = InteractivePrompt.NfcWrite(requestId, prompt, content, asUri)
        if (!isUiForeground) {
            launchPromptActivityCallback?.invoke()
        }
        return deferred.await()
    }

    fun submitResponse(value: String?) {
        val deferred = pendingDeferred
        pendingDeferred = null
        val scanDeferred = pendingNfcScanDeferred
        pendingNfcScanDeferred = null
        _activePrompt.value = null
        deferred?.complete(value)
        scanDeferred?.complete(null)
    }

    fun submitNfcScanResult(result: NfcTagScanResult) {
        val scanDeferred = pendingNfcScanDeferred
        pendingNfcScanDeferred = null
        _activePrompt.value = null
        scanDeferred?.complete(result)
    }
}
