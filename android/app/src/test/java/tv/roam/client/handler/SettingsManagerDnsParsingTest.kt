package tv.roam.client.handler

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tv.roam.client.util.Utils

class SettingsManagerDnsParsingTest {
    private val isValidAddress: (String) -> Boolean =
        { Utils.isPureIpAddress(it) || Utils.isCoreDNSAddress(it) }

    @Test
    fun trimsWhitespaceAroundCommaSeparatedServers() {
        assertEquals(
            listOf("1.1.1.1", "8.8.8.8"),
            SettingsManager.parseDnsServers("1.1.1.1, 8.8.8.8", isValidAddress),
        )
    }

    @Test
    fun keepsOriginalOrderAndSkipsEmptyEntries() {
        assertEquals(
            listOf("8.8.8.8", "1.1.1.1"),
            SettingsManager.parseDnsServers(" 8.8.8.8 , ,1.1.1.1,", isValidAddress),
        )
    }

    @Test
    fun rejectsEntriesThatDoNotPassTheValidator() {
        assertEquals(
            listOf("1.1.1.1"),
            SettingsManager.parseDnsServers("1.1.1.1, dns.example.com, 999.1.1.1", isValidAddress),
        )
    }

    @Test
    fun acceptsCoreDnsAddressesAfterTrimming() {
        assertEquals(
            listOf("https://dns.google/dns-query", "tcp://1.1.1.1"),
            SettingsManager.parseDnsServers(
                " https://dns.google/dns-query , tcp://1.1.1.1 ",
                isValidAddress,
            ),
        )
    }

    @Test
    fun blankInputGivesEmptyList() {
        assertEquals(emptyList<String>(), SettingsManager.parseDnsServers("   ", isValidAddress))
    }
}
