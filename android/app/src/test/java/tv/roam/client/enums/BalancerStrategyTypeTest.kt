package tv.roam.client.enums

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class BalancerStrategyTypeTest {

    @Test
    fun `normalizes legacy stored Xray strategy names`() {
        assertEquals("1", BalancerStrategyType.normalizeStoredValue("leastLoad"))
        assertEquals("2", BalancerStrategyType.normalizeStoredValue("random"))
        assertEquals("3", BalancerStrategyType.normalizeStoredValue("roundRobin"))
        assertEquals("", BalancerStrategyType.normalizeStoredValue("leastPing"))
    }

    @Test
    fun `keeps numeric values and unknown values unchanged`() {
        assertEquals("3", BalancerStrategyType.normalizeStoredValue("3"))
        assertEquals("4", BalancerStrategyType.normalizeStoredValue("4"))
        assertEquals("custom", BalancerStrategyType.normalizeStoredValue("custom"))
        assertNull(BalancerStrategyType.normalizeStoredValue(null))
    }

    @Test
    fun `numeric round robin resolves to round robin`() {
        assertEquals(
            BalancerStrategyType.ROUND_ROBIN,
            BalancerStrategyType.from(BalancerStrategyType.ROUND_ROBIN.policyGroupTypeValue),
        )
    }
}
