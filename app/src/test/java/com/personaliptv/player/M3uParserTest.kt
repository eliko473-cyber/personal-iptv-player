package com.personaliptv.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class M3uParserTest {
    @Test
    fun parsesChannelMetadataAndUrl() {
        val channels = M3uParser.parse(
            """
                #EXTM3U
                #EXTINF:-1 tvg-id="news.one" tvg-logo="https://logos.invalid/logo.png" group-title="News",World News
                https://streams.invalid/live.m3u8
            """.trimIndent(),
        )

        assertEquals(
            listOf(
                Channel(
                    name = "World News",
                    streamUrl = "https://streams.invalid/live.m3u8",
                    group = "News",
                    logoUrl = "https://logos.invalid/logo.png",
                    id = "news.one",
                ),
            ),
            channels,
        )
    }

    @Test
    fun skipsUnsupportedEntriesAndUsesFallbackGroup() {
        val channels = M3uParser.parse(
            """
                #EXTM3U
                #EXTINF:-1,Radio
                https://streams.invalid/radio
                #EXTINF:-1 group-title=" ",Unsupported
                file:///private/video.mp4
                #EXTINF:-1,No URL
            """.trimIndent(),
        )

        assertEquals(1, channels.size)
        assertEquals("Other", channels.single().group)
        assertNull(channels.single().logoUrl)
    }

    @Test
    fun preservesCommasInChannelTitles() {
        val channels = M3uParser.parse(
            """
                #EXTM3U
                #EXTINF:-1,News, World
                http://streams.invalid/live
            """.trimIndent(),
        )

        assertEquals("News, World", channels.single().name)
    }

    @Test
    fun usesTvgNameWhenExtinfHasNoDisplayTitle() {
        val channels = M3uParser.parse(
            """
                #EXTM3U
                #EXTINF:-1 tvg-name="Fallback Name" group-title="Documentary"
                https://streams.invalid/documentary
            """.trimIndent(),
        )

        assertEquals("Fallback Name", channels.single().name)
        assertEquals("Documentary", channels.single().group)
    }
}
