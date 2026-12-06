package tv.roam.client.handler

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import tv.roam.client.AppConfig
import tv.roam.client.dto.entities.ProfileItem
import tv.roam.client.enums.EConfigType

class CertificateFingerprintManagerTest {
    private fun profile(
        server: String? = "example.com",
        serverPort: String? = "443",
        sni: String? = null,
    ) = ProfileItem(
        configType = EConfigType.VLESS,
        server = server,
        serverPort = serverPort,
        sni = sni,
        security = AppConfig.TLS,
    )

    private fun build(profile: ProfileItem, resolved: String = "203.0.113.10") =
        CertificateFingerprintManager.buildRequest(profile) { resolved }

    @Test
    fun domainWithoutSniUsesTheProfileHostAsServerName() {
        val request = build(profile())!!
        assertEquals("203.0.113.10", request.address)
        assertEquals(443, request.port)
        assertEquals("example.com", request.serverName)
    }

    @Test
    fun trimsExplicitSni() {
        assertEquals("front.example.com", build(profile(sni = "  front.example.com  "))!!.serverName)
    }

    @Test
    fun ipServerWithoutSniHasNoServerName() {
        assertNull(build(profile(server = "203.0.113.10", sni = "  "))!!.serverName)
    }

    @Test
    fun blankPortUsesDefaultPort() {
        assertEquals(443, build(profile(serverPort = "  "))!!.port)
    }

    @Test
    fun trimsValidPort() {
        assertEquals(8443, build(profile(serverPort = " 8443 "))!!.port)
    }

    @Test
    fun rejectsInvalidExplicitPorts() {
        assertNull(build(profile(serverPort = "70000")))
        assertNull(build(profile(serverPort = "not-a-port")))
    }
}
