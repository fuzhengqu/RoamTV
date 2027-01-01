package tv.roam.client.fmt

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tv.roam.client.enums.EConfigType
import java.util.Base64 as JavaBase64

class V2rayNFmtTest {
    /** Builds a line in the format v2rayN exports: base64url JSON without padding. */
    private fun shareLine(json: String): String =
        "v2rayn://item/" + JavaBase64.getUrlEncoder().withoutPadding().encodeToString(json.toByteArray())

    private fun node(type: Int, remarks: String, indexId: String? = null, extra: String = ""): String {
        val id = indexId?.let { "\"IndexId\":\"$it\"," }.orEmpty()
        return shareLine(
            """{$id"ConfigType":$type,"ConfigVersion":4,"Remarks":"$remarks",""" +
                """"Address":"example.com","Port":443,"Password":"secret"$extra}"""
        )
    }

    @Test
    fun unsupportedConfigTypeSkipsOnlyThatEntry() {
        val profiles = V2rayNFmt.parse(
            listOf(
                node(7, "hy2"),
                node(8, "tuic"),
                node(11, "anytls"),
                node(13, "custom"),
                node(6, "trojan"),
            ),
            "sub",
        )

        assertEquals(listOf("hy2", "trojan"), profiles.map { it.remarks })
        assertEquals(listOf(EConfigType.HYSTERIA2, EConfigType.TROJAN), profiles.map { it.configType })
    }

    @Test
    fun entriesWithoutIndexIdAreAllKept() {
        val profiles = V2rayNFmt.parse(
            listOf(node(5, "vless"), node(6, "trojan"), node(7, "hy2")),
            "sub",
        )

        assertEquals(listOf("vless", "trojan", "hy2"), profiles.map { it.remarks })
    }

    @Test
    fun duplicateIndexIdKeepsFirstEntry() {
        val profiles = V2rayNFmt.parse(
            listOf(node(5, "first", "same"), node(6, "second", "same")),
            "sub",
        )

        assertEquals(listOf("first"), profiles.map { it.remarks })
    }

    @Test
    fun importedProfilesReceiveTheDestinationSubscription() {
        val profiles = V2rayNFmt.parse(
            listOf(node(5, "A", "a"), node(6, "B", "b")),
            "sub-id",
        )

        assertEquals(listOf("sub-id", "sub-id"), profiles.map { it.subscriptionId })
    }

    @Test
    fun selfSubscriptionGroupIsKeptWithoutListedMembers() {
        val profiles = V2rayNFmt.parse(
            listOf(node(101, "group", "g", ""","ProtoExtraObj":{"SubChildItems":"self"}""")),
            "sub-id",
        )

        val group = profiles.single()
        assertEquals(EConfigType.POLICYGROUP, group.configType)
        assertEquals("sub-id", group.subscriptionId)
        assertEquals("sub-id", group.policyGroupSubscriptionId)
        assertTrue(group.policyGroupFilter.isNullOrEmpty())
    }

    @Test
    fun policyGroupMemberFilterUsesChildRemarks() {
        val profiles = V2rayNFmt.parse(
            listOf(
                node(5, "A", "a"),
                node(6, "B", "b"),
                node(101, "group", "g", ""","ProtoExtraObj":{"ChildItems":"a,b","MultipleLoad":3}"""),
            ),
            "sub-id",
        )

        val group = profiles.single { it.configType == EConfigType.POLICYGROUP }
        val filter = Regex(group.policyGroupFilter!!)
        assertTrue(filter.containsMatchIn("A"))
        assertTrue(filter.containsMatchIn("B"))
        assertTrue(!filter.containsMatchIn("C"))
        assertEquals("3", group.policyGroupType)
    }
}
