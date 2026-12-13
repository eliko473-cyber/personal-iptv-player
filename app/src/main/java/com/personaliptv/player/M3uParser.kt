package com.personaliptv.player

data class Channel(
    val name: String,
    val streamUrl: String,
    val group: String = "Other",
    val logoUrl: String? = null,
    val id: String? = null,
)

object M3uParser {
    private val attributePattern = Regex("([\\w-]+)=\"([^\"]*)\"")

    fun parse(playlist: String): List<Channel> {
        val channels = mutableListOf<Channel>()
        var metadata: String? = null

        for (rawLine in playlist.lineSequence()) {
            val line = rawLine.trim().removePrefix("\uFEFF")
            when {
                line.isEmpty() -> Unit
                line.startsWith("#EXTINF", ignoreCase = true) -> metadata = line
                line.startsWith("#") -> Unit
                metadata != null -> {
                    val info = metadata!!
                    val attributes = attributePattern.findAll(info)
                        .associate { it.groupValues[1].lowercase() to it.groupValues[2] }
                    val title = info.substringAfter(',', "").trim()
                        .ifBlank { attributes["tvg-name"].orEmpty().trim() }
                    if (title.isNotEmpty() && isHttpUrl(line)) {
                        channels += Channel(
                            name = title,
                            streamUrl = line,
                            group = attributes["group-title"]?.takeIf(String::isNotBlank) ?: "Other",
                            logoUrl = attributes["tvg-logo"]?.takeIf(String::isNotBlank),
                            id = attributes["tvg-id"]?.takeIf(String::isNotBlank),
                        )
                    }
                    metadata = null
                }
                else -> metadata = null
            }
        }

        return channels
    }

    private fun isHttpUrl(value: String): Boolean =
        value.startsWith("http://", ignoreCase = true) ||
            value.startsWith("https://", ignoreCase = true)
}
