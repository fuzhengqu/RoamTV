package tv.roam.client.feature.server

import androidx.compose.runtime.saveable.SaverScope
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tv.roam.client.enums.EConfigType
import tv.roam.client.enums.NetworkType

class ServerUiStateSaverTest {

    @Test
    fun `saver preserves hidden fields and unfinished numeric inputs`() {
        val state = ServerUiState(
            configType = EConfigType.VLESS,
            network = NetworkType.TCP.type,
            streamSecurity = "",
            publicKeyReality = "reality-key",
            xhttpExtra = "   ",
            browserDialerMode = "chrome",
            mtu = "",
            kcpMtu = "007",
            kcpTti = "012",
        )

        val saved = with(ServerUiState.Saver) {
            SaverScope { it is String }.save(state)
        }
        val restored = ServerUiState.Saver.restore(requireNotNull(saved))!!

        assertEquals("", restored.mtu)
        assertEquals("007", restored.kcpMtu)
        assertEquals("012", restored.kcpTti)
        assertEquals("   ", restored.xhttpExtra)
        assertEquals("chrome", restored.browserDialerMode)
        assertEquals("reality-key", restored.publicKeyReality)
    }
}
