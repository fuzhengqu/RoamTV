package tv.roam.client.handler

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SettingsManagerRealPingTimeoutTest {

    @Test
    fun `missing or invalid values use the core default`() {
        assertEquals(0L, SettingsManager.parseRealPingTimeout(null))
        assertEquals(0L, SettingsManager.parseRealPingTimeout(""))
        assertEquals(0L, SettingsManager.parseRealPingTimeout("abc"))
        assertEquals(0L, SettingsManager.parseRealPingTimeout("99999999999999999999"))
    }

    @Test
    fun `negative values clamp to the core default`() {
        assertEquals(0L, SettingsManager.parseRealPingTimeout("-1"))
        assertEquals(0L, SettingsManager.parseRealPingTimeout("-12"))
    }

    @Test
    fun `configured timeout is preserved for core clamping`() {
        assertEquals(0L, SettingsManager.parseRealPingTimeout("0"))
        assertEquals(1L, SettingsManager.parseRealPingTimeout("1"))
        assertEquals(12L, SettingsManager.parseRealPingTimeout("12"))
        assertEquals(60L, SettingsManager.parseRealPingTimeout("60"))
        assertEquals(120L, SettingsManager.parseRealPingTimeout("120"))
    }
}
