package com.personaliptv.player

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class XmltvProgram(
    val title: String,
    val startMillis: Long,
    val stopMillis: Long,
)

data class XmltvGuide(
    val current: XmltvProgram?,
    val next: XmltvProgram?,
)

object XmltvParser {
    private val timestampPattern = Regex("^(\\d{14})(?:\\s*([+-])(\\d{2})(\\d{2}))?$")
    private val channelIdSuffixPattern = Regex("(hd|sd)(?=\\.il$)")
    private val channelIdVariantPattern = Regex("@[^.]*$")

    fun normalizeChannelId(value: String): String =
        value.trim().lowercase(Locale.ROOT)
            .replace(channelIdVariantPattern, "")
            .replace(channelIdSuffixPattern, "")

    fun parse(input: InputStream): Map<String, List<XmltvProgram>> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
        parser.setInput(input, null)
        val formatter = SimpleDateFormat("yyyyMMddHHmmss", Locale.US).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val schedule = mutableMapOf<String, MutableList<XmltvProgram>>()
        var rootFound = false
        var channelId: String? = null
        var startMillis: Long? = null
        var stopMillis: Long? = null
        var title = StringBuilder()
        var hasTitle = false
        var readingTitle = false

        while (parser.eventType != XmlPullParser.END_DOCUMENT) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> {
                    if (!rootFound) {
                        require(parser.name == "tv") { "Not an XMLTV guide." }
                        rootFound = true
                    }
                    when (parser.name) {
                        "programme" -> {
                            channelId = parser.getAttributeValue(null, "channel")
                                ?.let(::normalizeChannelId)
                                ?.takeIf(String::isNotBlank)
                            startMillis = parseTimestamp(parser.getAttributeValue(null, "start"), formatter)
                            stopMillis = parseTimestamp(parser.getAttributeValue(null, "stop"), formatter)
                            title = StringBuilder()
                            hasTitle = false
                            readingTitle = false
                        }
                        "title" -> if (channelId != null && !hasTitle) readingTitle = true
                    }
                }
                XmlPullParser.TEXT, XmlPullParser.CDSECT -> {
                    if (readingTitle) title.append(parser.text)
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "title" -> {
                            if (readingTitle) hasTitle = true
                            readingTitle = false
                        }
                        "programme" -> {
                            val id = channelId
                            val start = startMillis
                            val stop = stopMillis
                            val name = title.toString().trim()
                            if (id != null && start != null && stop != null && stop > start && name.isNotEmpty()) {
                                schedule.getOrPut(id) { mutableListOf() }
                                    .add(XmltvProgram(name, start, stop))
                            }
                            channelId = null
                        }
                    }
                }
            }
            parser.next()
        }

        require(rootFound) { "Not an XMLTV guide." }
        return schedule.mapValues { (_, programs) -> programs.sortedBy(XmltvProgram::startMillis) }
    }

    fun findGuide(
        schedule: Map<String, List<XmltvProgram>>,
        channelId: String,
        nowMillis: Long = System.currentTimeMillis(),
    ): XmltvGuide {
        val programs = schedule[normalizeChannelId(channelId)].orEmpty()
        return XmltvGuide(
            current = programs.firstOrNull { it.startMillis <= nowMillis && it.stopMillis > nowMillis },
            next = programs.firstOrNull { it.startMillis > nowMillis },
        )
    }

    internal fun parseTimestamp(value: String?): Long? {
        val formatter = SimpleDateFormat("yyyyMMddHHmmss", Locale.US).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return parseTimestamp(value, formatter)
    }

    private fun parseTimestamp(value: String?, formatter: SimpleDateFormat): Long? {
        val match = value?.trim()?.let(timestampPattern::matchEntire) ?: return null
        val wallTime = runCatching { formatter.parse(match.groupValues[1])?.time }.getOrNull() ?: return null
        val sign = match.groupValues[2].takeIf(String::isNotEmpty)?.let { if (it == "+") 1 else -1 } ?: return wallTime
        val offsetMinutes = match.groupValues[3].toIntOrNull()?.times(60)
            ?.plus(match.groupValues[4].toIntOrNull() ?: return null) ?: return null
        return wallTime - sign * offsetMinutes * 60_000L
    }
}
