package blbl.cat3399.core.prefs

import blbl.cat3399.core.net.BorrowAccountStore
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class AppConfigBackupTest {
    private val fixture = BorrowAccountStore.State(
        sessData = "test-only-placeholder",
        name = "fixture-user",
        enabled = true,
        autoRefreshEnabled = true,
    )

    private fun export(mode: AppConfigBackup.ExportMode, state: BorrowAccountStore.State) =
        AppConfigBackup.buildJson(mode, JSONObject(), JSONObject(), JSONObject(), JSONObject(), 1L, state)

    @Test fun ordinaryBackupContainsOnlyStreamPreferences() {
        val json = export(AppConfigBackup.ExportMode.CONFIG_ONLY, fixture)
        assertFalse(json.contains(fixture.sessData))
        assertFalse(json.contains(fixture.name))
        val parsed = AppConfigBackup.parse(json)
        assertNull(parsed.streamAccount)
        assertEquals(true, parsed.streamSettings?.getBoolean("enabled"))
        assertEquals(true, parsed.streamSettings?.getBoolean("autoRefreshEnabled"))
    }

    @Test fun explicitLoginBackupRoundTripsTheStreamAccount() {
        val json = export(AppConfigBackup.ExportMode.CONFIG_WITH_CREDENTIALS, fixture)
        assertEquals(fixture, AppConfigBackup.parse(json).streamAccount)
    }

    @Test fun backupWithoutStreamAccountLeavesItUntouched() {
        val json = export(AppConfigBackup.ExportMode.CONFIG_WITH_CREDENTIALS, BorrowAccountStore.State())
        val parsed = AppConfigBackup.parse(json)
        assertNull(parsed.streamAccount)
        assertNull(parsed.streamSettings)
    }
}
