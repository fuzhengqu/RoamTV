package tv.roam.client.ui.components

import androidx.compose.ui.unit.dp
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TvFrameDefaultsTest {

    @Test
    fun `screen frame uses a fixed edge inset instead of percentage overscan`() {
        assertEquals(16.dp, TvFrameDefaults.Inset)
        // The rail must stay close to the screen edge on a 1080p TV
        // (960dp wide at 320 dpi); a 5% overscan frame would be 48dp.
        assertTrue(TvFrameDefaults.Inset.value <= 24f)
    }
}
