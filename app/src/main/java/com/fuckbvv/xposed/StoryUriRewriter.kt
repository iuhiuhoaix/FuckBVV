package com.fuckbvv.xposed

import java.net.URI

/**
 * Pure Kotlin helper for detecting and rewriting vertical-mode (story) URIs
 * into standard video URIs without touching unrelated routes (such as history).
 */
object StoryUriRewriter {
    private val STRIP_QUERY_KEYS = setOf(
        "story_mode",
        "story_param",
        "is_story",
        "story_from",
        "need_playback_result"
    )

    fun isStoryUri(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        val trimmed = raw.trim()
        val lower = trimmed.lowercase()
        if (lower.startsWith("bilibili://story")) {
            val nextIdx = "bilibili://story".length
            if (nextIdx == lower.length) return true
            val nextChar = lower[nextIdx]
            return nextChar == '/' || nextChar == '?' || nextChar == '#'
        }
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return runCatching {
                val uri = URI(trimmed)
                val host = uri.host?.lowercase().orEmpty()
                val path = uri.path?.lowercase().orEmpty()
                (host == "www.bilibili.com" || host == "m.bilibili.com" || host == "bilibili.com") &&
                    (path == "/story" || path.startsWith("/story/"))
            }.getOrDefault(false)
        }
        return false
    }

    /**
     * Rewrites a vertical story URI into a standard video URI.
     * Returns null if the URI is not a story URI or cannot be safely rewritten.
     */
    fun rewrite(raw: String?, fallbackAid: String? = null): String? {
        if (!isStoryUri(raw)) return null
        val trimmed = raw!!.trim()

        val queryStart = trimmed.indexOf('?')
        val fragStart = trimmed.indexOf('#')
        val baseEnd = listOf(queryStart, fragStart).filter { it >= 0 }.minOrNull() ?: trimmed.length
        val base = trimmed.substring(0, baseEnd)
        val rawQuery = if (queryStart >= 0) {
            val qEnd = if (fragStart > queryStart) fragStart else trimmed.length
            trimmed.substring(queryStart + 1, qEnd)
        } else {
            ""
        }

        var videoId = extractPathId(base)

        val keptParams = mutableListOf<String>()
        var queryAid: String? = null
        var queryBvid: String? = null
        if (rawQuery.isNotEmpty()) {
            for (pair in rawQuery.split('&')) {
                if (pair.isEmpty()) continue
                val eq = pair.indexOf('=')
                val key = if (eq >= 0) pair.substring(0, eq) else pair
                val value = if (eq >= 0) pair.substring(eq + 1) else ""
                val lowerKey = key.lowercase()
                if (lowerKey == "aid" && value.isNotBlank()) {
                    queryAid = value
                } else if (lowerKey == "bvid" && value.isNotBlank()) {
                    queryBvid = value
                }
                if (lowerKey !in STRIP_QUERY_KEYS) {
                    keptParams.add(pair)
                }
            }
        }

        if (videoId.isNullOrBlank()) {
            videoId = queryAid ?: queryBvid ?: fallbackAid?.takeIf { it.isNotBlank() }
        }
        if (videoId.isNullOrBlank()) return null

        val sb = StringBuilder("bilibili://video/").append(videoId)
        if (keptParams.isNotEmpty()) {
            sb.append('?').append(keptParams.joinToString("&"))
        }
        return sb.toString()
    }

    private fun extractPathId(base: String): String? {
        val lower = base.lowercase()
        val marker = "/story/"
        val idx = lower.indexOf(marker)
        if (idx >= 0) {
            val after = base.substring(idx + marker.length).trim('/')
            val firstSegment = after.substringBefore('/')
            if (firstSegment.isNotBlank()) return firstSegment
        }
        val schemePrefix = "bilibili://story/"
        if (lower.startsWith(schemePrefix)) {
            val after = base.substring(schemePrefix.length).trim('/')
            val firstSegment = after.substringBefore('/')
            if (firstSegment.isNotBlank()) return firstSegment
        }
        return null
    }
}
