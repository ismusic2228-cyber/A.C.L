package com.flowshortcuts.app.system

import android.content.Intent
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.os.Build
import java.nio.charset.Charset

data class NfcTagScanResult(
    val tagId: String,
    val payloadText: String,
    val techList: List<String> = emptyList()
)

object NfcHelper {

    fun extractTagFromIntent(intent: Intent?): Tag? {
        intent ?: return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG)
        }
    }

    fun parseTag(tag: Tag, intent: Intent? = null): NfcTagScanResult {
        val hexId = tag.id?.joinToString("") { "%02X".format(it) }.orEmpty()
        val techs = tag.techList?.map { it.substringAfterLast('.') }.orEmpty()

        val messages = mutableListOf<NdefMessage>()
        if (intent != null) {
            val rawMsgs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES, NdefMessage::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES)
            }
            rawMsgs?.forEach { msg ->
                (msg as? NdefMessage)?.let { messages.add(it) }
            }
        }

        if (messages.isEmpty()) {
            runCatching {
                val ndef = Ndef.get(tag)
                ndef?.cachedNdefMessage?.let { messages.add(it) }
            }
        }

        val decodedRecords = messages.flatMap { it.records.toList() }
            .mapNotNull { decodeRecord(it) }
            .filter { it.isNotBlank() }

        return NfcTagScanResult(
            tagId = hexId,
            payloadText = decodedRecords.joinToString("\n"),
            techList = techs
        )
    }

    private fun decodeRecord(record: NdefRecord): String? {
        val uri = runCatching { record.toUri() }.getOrNull()
        if (uri != null && record.tnf != NdefRecord.TNF_EMPTY) {
            // Avoid returning raw fallback for text records
            val isTextRecord = record.tnf == NdefRecord.TNF_WELL_KNOWN &&
                record.type.contentEquals(NdefRecord.RTD_TEXT)
            if (!isTextRecord) {
                return uri.toString()
            }
        }

        if (record.tnf == NdefRecord.TNF_WELL_KNOWN && record.type.contentEquals(NdefRecord.RTD_TEXT)) {
            val payload = record.payload
            if (payload.isEmpty()) return null
            val statusByte = payload[0].toInt()
            val encoding = if ((statusByte and 0x80) == 0) Charsets.UTF_8 else Charset.forName("UTF-16")
            val langLen = statusByte and 0x3F
            if (1 + langLen > payload.size) return null
            return String(payload, 1 + langLen, payload.size - 1 - langLen, encoding)
        }

        if (record.payload.isNotEmpty() && record.tnf != NdefRecord.TNF_EMPTY) {
            return String(record.payload, Charsets.UTF_8)
        }
        return null
    }

    fun writeShortcutUriToTag(tag: Tag, shortcutId: String): Result<String> {
        val uri = "flowshortcuts://run/$shortcutId"
        return writeTextOrUriToTag(tag, uri, asUri = true)
    }

    fun writeTextOrUriToTag(tag: Tag, content: String, asUri: Boolean): Result<String> = runCatching {
        val trimmed = content.trim()
        require(trimmed.isNotEmpty()) { "NFC content is empty" }
        val record = if (asUri) {
            NdefRecord.createUri(trimmed)
        } else {
            NdefRecord.createTextRecord(null, trimmed)
        }
        val message = NdefMessage(arrayOf(record))
        writeNdefMessage(tag, message)
        trimmed
    }

    private fun writeNdefMessage(tag: Tag, message: NdefMessage) {
        val ndef = Ndef.get(tag)
        if (ndef != null) {
            ndef.connect()
            try {
                check(ndef.isWritable) { "NFC tag is read-only" }
                val size = message.toByteArray().size
                check(ndef.maxSize >= size) { "Data ($size bytes) exceeds tag capacity (${ndef.maxSize} bytes)" }
                ndef.writeNdefMessage(message)
            } finally {
                runCatching { ndef.close() }
            }
            return
        }

        val formatable = NdefFormatable.get(tag)
        if (formatable != null) {
            formatable.connect()
            try {
                formatable.format(message)
            } finally {
                runCatching { formatable.close() }
            }
            return
        }

        error("Tag does not support NDEF")
    }
}
