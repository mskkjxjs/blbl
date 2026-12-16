package blbl.cat3399.core.update

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApkUpdaterReleaseTest {
    @Test fun numericBetaOrderAndPromotion() {
        val versions = listOf("0.2.6", "0.2.7-beta.1", "0.2.7-beta.2", "0.2.7-beta.10", "0.2.7", "0.2.8-beta.1")
        for ((i, current) in versions.withIndex()) {
            for ((j, remote) in versions.withIndex()) {
                assertEquals(j > i, ApkUpdater.isRemoteNewer(remote, current))
            }
        }
        assertFalse(ApkUpdater.isRemoteNewer("0.2.7-beta.999", "0.2.6"))
        assertFalse(ApkUpdater.isRemoteNewer("0.2.7-debug", "0.2.6"))
    }

    @Test fun bothChannelsUseReleaseSignedAssets() {
        assertEquals(
            "https://github.com/mskkjxjs/blbl/releases/download/v0.2.7-beta.1/blbl-android-0.2.7-beta.1-release.apk",
            ApkUpdater.apkUrlFor(" v0.2.7-beta.1 "),
        )
    }

    @Test fun fallbackFeedUsesTagsAndRespectsChannel() {
        val feed = """
            <feed xmlns="http://www.w3.org/2005/Atom">
                <entry><id>tag:github.com,2008:Repository/1/v0.2.6</id><content>正式版</content></entry>
                <entry><id>tag:github.com,2008:Repository/1/v0.2.7-beta.2</id></entry>
                <entry><id>tag:github.com,2008:Repository/1/v0.2.7-beta.10</id></entry>
                <entry><id>tag:github.com,2008:Repository/1/ijk-kernel</id></entry>
            </feed>
        """.trimIndent()
        assertEquals("正式版", ApkUpdater.feedCandidates(feed, false).single().changelog)
        assertEquals("0.2.7-beta.10", ApkUpdater.feedCandidates(feed, true).first().versionName)
    }

    @Test fun skipsDraftsAndMissingOrIncompatibleAssets() {
        fun release(v: String, beta: Boolean = false, url: String = ApkUpdater.apkUrlFor(v)) =
            JSONObject().put("tag_name", "v$v").put("prerelease", beta).put("body", "notes")
                .put("assets", JSONArray().put(JSONObject().put("browser_download_url", url)
                    .put("state", "uploaded").put("size", 123)))
        val raw = JSONArray()
            .put(release("0.2.7-beta.1", true))
            .put(release("0.2.6"))
            .put(release("0.2.8").put("draft", true))
            .put(release("0.2.9", url = "debug.apk"))
            .put(release("0.3.0-beta.1"))
            .put(release("0.3.1").put("assets", JSONArray()))
        assertEquals(listOf("0.2.6"), ApkUpdater.releaseCandidates(raw, false).map { it.versionName })
        val both = ApkUpdater.releaseCandidates(raw, true)
        assertEquals(listOf("0.2.7-beta.1", "0.2.6"), both.map { it.versionName })
        assertTrue(both.all { it.changelog == "notes" })
    }
}
