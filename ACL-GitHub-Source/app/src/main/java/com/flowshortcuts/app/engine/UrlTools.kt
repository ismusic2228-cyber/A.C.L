package com.flowshortcuts.app.engine

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object UrlTools {

    private val urlRegex = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)

    private val trackingParams = setOf(
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content",
        "utm_id", "fbclid", "gclid", "yclid", "ysclid", "igshid", "si",
        "mc_cid", "mc_eid", "ref_src", "_openstat"
    )

    fun normalizeForOpen(rawInput: String): String {
        val url = rawInput.trim()
        if (url.isEmpty()) return ""
        val hasScheme = url.contains("://") ||
            url.startsWith("mailto:", ignoreCase = true) ||
            url.startsWith("tel:", ignoreCase = true) ||
            url.startsWith("sms:", ignoreCase = true) ||
            url.startsWith("geo:", ignoreCase = true)
        return if (hasScheme) url else "https://$url"
    }

    fun execute(
        mode: String,
        input: String,
        paramName: String = "",
        paramValue: String = ""
    ): String {
        return when (mode) {
            "EXTRACT_FIRST" -> extractAll(input).firstOrNull().orEmpty()
            "EXTRACT_ALL" -> extractAll(input).joinToString("\n")
            "GET_HOST" -> parseFirstUri(input)?.host.orEmpty()
            "GET_PATH" -> parseFirstUri(input)?.rawPath.orEmpty()
            "GET_QUERY_PARAM" -> getQueryParam(input, paramName)
            "STRIP_TRACKING" -> stripTracking(input)
            "URL_DECODE" -> runCatching {
                URLDecoder.decode(input, StandardCharsets.UTF_8.name())
            }.getOrDefault(input)
            "SET_QUERY_PARAM" -> setQueryParam(input, paramName, paramValue)
            else -> normalizeForOpen(input)
        }
    }

    fun extractAll(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        return urlRegex.findAll(text)
            .map { trimTrailingPunctuation(it.value) }
            .filter { it.isNotEmpty() }
            .distinct()
            .toList()
    }

    private fun trimTrailingPunctuation(raw: String): String {
        var s = raw.trim()
        while (s.isNotEmpty()) {
            val last = s.last()
            val shouldDrop = last in charArrayOf('.', ',', ';', '!', '?') ||
                (last == ')' && s.count { it == ')' } > s.count { it == '(' }) ||
                (last == ']' && s.count { it == ']' } > s.count { it == '[' })
            if (shouldDrop) s = s.dropLast(1) else break
        }
        return s
    }

    private fun parseFirstUri(input: String): URI? {
        val candidate = extractAll(input).firstOrNull() ?: normalizeForOpen(input)
        if (candidate.isEmpty()) return null
        return runCatching { URI(candidate) }.getOrNull()
    }

    private fun parseQueryPairs(rawQuery: String?): MutableList<Pair<String, String?>> {
        if (rawQuery.isNullOrBlank()) return mutableListOf()
        return rawQuery.split("&")
            .filter { it.isNotEmpty() }
            .map { pair ->
                val eq = pair.indexOf('=')
                if (eq >= 0) {
                    val k = decodePart(pair.substring(0, eq))
                    val v = decodePart(pair.substring(eq + 1))
                    k to v
                } else {
                    decodePart(pair) to null
                }
            }
            .toMutableList()
    }

    private fun encodeQueryPairs(pairs: List<Pair<String, String?>>): String? {
        if (pairs.isEmpty()) return null
        val enc = StandardCharsets.UTF_8.name()
        return pairs.joinToString("&") { (k, v) ->
            val ek = URLEncoder.encode(k, enc)
            if (v == null) ek else "$ek=${URLEncoder.encode(v, enc)}"
        }
    }

    private fun decodePart(part: String): String =
        runCatching { URLDecoder.decode(part, StandardCharsets.UTF_8.name()) }.getOrDefault(part)

    private fun getQueryParam(input: String, paramName: String): String {
        val target = paramName.trim()
        if (target.isEmpty()) return ""
        val uri = parseFirstUri(input) ?: return ""
        return parseQueryPairs(uri.rawQuery)
            .firstOrNull { (k, _) -> k == target }
            ?.second
            .orEmpty()
    }

    private fun stripTracking(input: String): String {
        val targetUrl = extractAll(input).firstOrNull() ?: input.trim()
        if (targetUrl.isEmpty()) return ""
        val uri = runCatching { URI(normalizeForOpen(targetUrl)) }.getOrNull() ?: return targetUrl
        val kept = parseQueryPairs(uri.rawQuery)
            .filterNot { (k, _) -> k.lowercase() in trackingParams }
        return rebuildUri(uri, encodeQueryPairs(kept))
    }

    private fun setQueryParam(input: String, paramName: String, paramValue: String): String {
        val target = paramName.trim()
        val baseUrl = extractAll(input).firstOrNull() ?: input.trim()
        if (baseUrl.isEmpty() || target.isEmpty()) return baseUrl
        val uri = runCatching { URI(normalizeForOpen(baseUrl)) }.getOrNull() ?: return baseUrl
        val pairs = parseQueryPairs(uri.rawQuery)
        val idx = pairs.indexOfFirst { (k, _) -> k == target }
        if (idx >= 0) {
            pairs[idx] = target to paramValue
        } else {
            pairs.add(target to paramValue)
        }
        return rebuildUri(uri, encodeQueryPairs(pairs))
    }

    private fun rebuildUri(uri: URI, rawQuery: String?): String {
        val sb = StringBuilder()
        if (!uri.scheme.isNullOrEmpty()) sb.append(uri.scheme).append("://")
        if (!uri.rawAuthority.isNullOrEmpty()) sb.append(uri.rawAuthority)
        if (!uri.rawPath.isNullOrEmpty()) sb.append(uri.rawPath)
        if (!rawQuery.isNullOrEmpty()) sb.append('?').append(rawQuery)
        if (!uri.rawFragment.isNullOrEmpty()) sb.append('#').append(uri.rawFragment)
        return sb.toString()
    }
}
