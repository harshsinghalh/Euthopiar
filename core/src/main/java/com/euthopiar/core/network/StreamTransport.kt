package com.euthopiar.core.network

object StreamTransport {
    private fun canonicalHeaderName(name: String): String {
        return when (name.lowercase()) {
            "user-agent" -> "User-Agent"
            "referer" -> "Referer"
            "origin" -> "Origin"
            "cookie" -> "Cookie"
            "authorization" -> "Authorization"
            "accept" -> "Accept"
            "range" -> "Range"
            "content-type" -> "Content-Type"
            else -> name.trim()
        }
    }

    fun sanitizeHttpStreamUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true) && !trimmed.startsWith("https://", ignoreCase = true)) {
            return trimmed
        }
        val schemeEnd = trimmed.indexOf("://")
        if (schemeEnd < 0) return trimmed
        val pathStart = trimmed.indexOf('/', schemeEnd + 3).let { idx ->
            if (idx >= 0) idx else trimmed.indexOf('?', schemeEnd + 3)
        }
        if (pathStart < 0) return trimmed.replace(" ", "%20")
        val prefix = trimmed.substring(0, pathStart)
        val suffix = trimmed.substring(pathStart)
            .replace(" ", "%20")
            .replace("[", "%5B")
            .replace("]", "%5D")
            .replace("\t", "%09")
            .replace("\r", "")
            .replace("\n", "")
        return prefix + suffix
    }

    fun extractUrlAndInlineHeaders(
        rawUrl: String,
        existingHeaders: Map<String, String> = emptyMap()
    ): Pair<String, Map<String, String>> {
        val rawCleanUrl = if (rawUrl.contains('|')) rawUrl.substringBefore('|').trim() else rawUrl.trim()
        val cleanUrl = sanitizeHttpStreamUrl(rawCleanUrl)
        val inlineHeadersString = if (rawUrl.contains('|')) rawUrl.substringAfter('|').trim() else ""

        val normalized = LinkedHashMap<String, Pair<String, String>>()
        for ((k, v) in existingHeaders) {
            val trimmedKey = k.trim()
            if (trimmedKey.isNotBlank() && v.isNotBlank()) {
                val canonicalKey = canonicalHeaderName(trimmedKey)
                normalized[canonicalKey.lowercase()] = canonicalKey to v.trim()
            }
        }

        if (inlineHeadersString.isNotEmpty()) {
            inlineHeadersString.split('&').forEach { param ->
                val idx = param.indexOf('=')
                if (idx > 0) {
                    val rawK = param.substring(0, idx).trim()
                    val rawV = param.substring(idx + 1).trim()
                    val k = try { java.net.URLDecoder.decode(rawK, "UTF-8") } catch (_: Exception) { rawK }
                    val v = try { java.net.URLDecoder.decode(rawV, "UTF-8") } catch (_: Exception) { rawV }
                    if (k.isNotBlank() && v.isNotBlank()) {
                        val canonicalKey = canonicalHeaderName(k)
                        normalized[canonicalKey.lowercase()] = canonicalKey to v
                    }
                }
            }
        }

        val resultHeaders = normalized.values.associate { it.first to it.second }
        return Pair(cleanUrl, resultHeaders)
    }
}
