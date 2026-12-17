package blbl.cat3399.core.api

import blbl.cat3399.core.model.HistoryEntry
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HistorySearchTest {
    @Test
    fun keepsPlaybackIdentityAndSearchPage() {
        val data = JSONObject("""{"has_more":true,"list":[{"title":"技能解析","duration":600,"progress":143,
            "history":{"business":"archive","bvid":"BV1bbUNzBEBQ","cid":44466309579,"oid":117788790230071}}]}""")
        val page = BiliApi.parseHistorySearch(data, 2)
        val card = (page.items.single() as HistoryEntry.Video).card
        assertEquals("技能解析", card.title)
        assertEquals(44466309579L, card.cid)
        assertEquals(143L, card.progressSec)
        assertEquals(3, page.cursor?.searchPage)
        assertNull(BiliApi.parseHistorySearch(data.put("has_more", false), 3).cursor)
    }

    @Test
    fun stopsAtEmptyPageEvenIfServerIndicatesMore() {
        val page = BiliApi.parseHistorySearch(JSONObject("""{"has_more":true,"list":[]}"""), 1)
        assertEquals(0, page.items.size)
        assertNull(page.cursor)
    }
}
