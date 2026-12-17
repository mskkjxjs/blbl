package blbl.cat3399.feature.player

import blbl.cat3399.core.api.BiliApiSource
import blbl.cat3399.core.api.video.VideoChapter
import blbl.cat3399.core.api.video.VideoPlayerInfoRequest
import blbl.cat3399.core.api.video.web.WebVideoMapper
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerChaptersTest {
    private fun chapters(json: String) = WebVideoMapper(BiliApiSource.WEB).parsePlayerInfo(
        JSONObject(json),
        VideoPlayerInfoRequest("BV1bbUNzBEBQ", 44466309579L),
    ).chapters

    @Test
    fun sampleVideoUsesMillisecondsAndSelectsChapterAtBoundary() {
        val items = chapters(
            """{"view_points":[
                {"type":2,"from":0,"to":143,"content":"前言"},
                {"type":2,"from":143,"to":764,"content":"技能解析","imgUrl":"http://i0.hdslb.com/bfs/vchapter/44466309579_143.jpg"},
                {"type":2,"from":764,"to":997,"content":"装备搭配"},
                {"type":2,"from":997,"to":1228,"content":"队伍搭配"},
                {"type":2,"from":1228,"to":1357,"content":"命之座"},
                {"type":2,"from":1357,"to":1397,"content":"总结"}
            ]}""",
        )
        assertEquals(listOf(0L, 143000L, 764000L, 997000L, 1228000L, 1357000L), items.map { it.startMs })
        assertEquals("技能解析", items[1].title)
        assertEquals("02:23 - 12:44", chapterRange(items[1], null))
        assertEquals("http://i0.hdslb.com/bfs/vchapter/44466309579_143.jpg", items[1].imageUrl)
        assertEquals("12:44", formatHms(items[2].startMs))
        assertEquals(0, chapterIndexAt(items, 0))
        assertEquals(1, chapterIndexAt(items, 763999))
        assertEquals(2, chapterIndexAt(items, 764000))
        assertEquals(5, chapterIndexAt(items, 1397000))
    }

    @Test
    fun ignoresMissingMalformedAndDuplicatePointsAndSortsByTime() {
        assertEquals(emptyList<VideoChapter>(), chapters("{}"))
        val items = chapters(
            """{"view_points":[null,{},{"from":-1,"content":"bad"},{"from":9,"content":null},
                {"from":3601,"content":" end "},{"from":0,"content":"start"},
                {"from":0,"content":"duplicate"},{"from":3,"content":" "}] }""",
        )
        assertEquals(listOf(VideoChapter(0, "start"), VideoChapter(3601000, "end")), items)
        assertEquals("1:00:01", formatHms(items.last().startMs))
        assertEquals("00:00 - 1:00:01", chapterRange(items.first(), items.last().startMs))
        assertEquals("1:00:01", chapterRange(items.last(), null))
    }
}
