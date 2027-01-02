package com.paperpig.maimaidata.shared.tts

/**
 * 曲名 TTS 朗读纯规则：文本校验、缓存键原文、SSML 构造/转义、重试策略。
 */
object TtsRules {
    const val DEFAULT_OUTPUT_FORMAT = "audio-24khz-48kbitrate-mono-mp3"
    const val MAX_ATTEMPTS = 3
    const val ATTEMPT_TIMEOUT_MS = 10_000L
    val RETRY_DELAYS_MS = longArrayOf(300L, 700L)

    fun resolveReadingText(reading: String): String? {
        return reading.takeIf { it.isNotBlank() }
    }

    fun buildCacheKeyMaterial(voiceName: String, content: String): String {
        return "$voiceName\n$content"
    }

    fun escapeSsmlContent(input: String): String {
        val out = StringBuilder(input.length)
        for (ch in input) {
            val code = ch.code
            val isControl = code <= 8 || code in 11..12 || code in 14..31
            when {
                isControl -> out.append(' ')
                ch == '<' -> out.append("&lt;")
                ch == '>' -> out.append("&gt;")
                ch == '&' -> out.append("&amp;")
                ch == '"' -> out.append("&quot;")
                ch == '\'' -> out.append("&apos;")
                else -> out.append(ch)
            }
        }
        val escaped = out.toString()
        require(escaped.isNotBlank()) { "TTS content contains only blank/control characters" }
        return escaped
    }

    fun buildAudioConfigPayload(outputFormat: String = DEFAULT_OUTPUT_FORMAT): String {
        return "{\"context\":{\"synthesis\":{\"audio\":{\"metadataoptions\":" +
            "{\"sentenceBoundaryEnabled\":\"false\",\"wordBoundaryEnabled\":\"true\"}," +
            "\"outputFormat\":\"$outputFormat\"}}}}\n"
    }

    fun buildSsml(locale: String, voiceName: String, escapedContent: String): String {
        return "<speak version='1.0' xmlns='http://www.w3.org/2001/10/synthesis' xml:lang='$locale'>" +
            "<voice name='$voiceName'><prosody pitch='+0Hz' rate='+0%' volume='+0%'>" +
            "$escapedContent</prosody></voice></speak>"
    }

    fun shouldForceClockSync(httpStatusCode: Int): Boolean {
        return httpStatusCode == 403
    }

    fun retryDelayMs(attempt: Int): Long {
        return RETRY_DELAYS_MS[(attempt - 1).coerceIn(0, RETRY_DELAYS_MS.lastIndex)]
    }
}
