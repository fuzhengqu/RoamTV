package tv.roam.client.dto

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tv.roam.client.enums.BalancerStrategyType
import tv.roam.client.enums.EConfigType
import tv.roam.client.util.JsonUtil

class V2rayNShareItemTest {

    private fun parse(json: String) =
        requireNotNull(JsonUtil.fromJson(json, V2rayNShareItem::class.java)?.toProfileItem())

    @Test
    fun muxExtraUsesRenamedXrayPoolFields() {
        val profile = parse(
            """{"ConfigType":5,"ConfigVersion":4,"Remarks":"vless","Address":"example.com",""" +
                """"Port":443,"Password":"uuid","MuxExtraObj":{"Xray":{"Enabled":true,""" +
                """"MaxInnerConns":16,"XudpMaxInnerConns":32,"XudpProxyUDP443":"allow",""" +
                """"MaxReuseTimes":64,"XudpMaxReuseTimes":128}}}"""
        )

        assertTrue(profile.muxEnabled == true)
        assertEquals(16, profile.muxMaxInnerConns)
        assertEquals(32, profile.muxXudpMaxInnerConns)
        assertEquals("allow", profile.muxXudpProxyUDP443)
        assertEquals(64, profile.muxMaxReuseTimes)
        assertEquals(128, profile.muxXudpMaxReuseTimes)
    }

    @Test
    fun policyGroupImportStoresNumericStrategyValue() {
        val profile = parse(
            """{"ConfigType":101,"ConfigVersion":4,"Remarks":"group",""" +
                """"ProtoExtraObj":{"MultipleLoad":3}}"""
        )

        assertEquals(EConfigType.POLICYGROUP, profile.configType)
        assertEquals(BalancerStrategyType.ROUND_ROBIN.policyGroupTypeValue, profile.policyGroupType)
    }

    @Test
    fun ordinaryProfileKeepsLegacyStrategyNameForDuplicateIdentity() {
        val profile = parse(
            """{"ConfigType":5,"ConfigVersion":4,"Remarks":"vless","Address":"example.com",""" +
                """"Port":443,"Password":"uuid","ProtoExtraObj":{"MultipleLoad":4}}"""
        )

        assertEquals(BalancerStrategyType.LEAST_LOAD.policyGroupType, profile.policyGroupType)
    }
}
