package tv.roam.client.fmt

import tv.roam.client.AppConfig
import tv.roam.client.dto.V2rayNShareItem
import tv.roam.client.dto.entities.ProfileItem
import tv.roam.client.extension.isNotNullEmpty
import tv.roam.client.util.Base64Util
import tv.roam.client.util.JsonUtil
import tv.roam.client.util.LogUtil
import java.util.UUID

object V2rayNFmt : FmtBase() {
    fun parse(list: List<String>, subId: String): List<ProfileItem> {
        val idMap = mutableMapOf<String, V2rayNShareItem>()
        list.mapNotNull(::parseShareItem).forEach { item ->
            val key = item.IndexId?.takeIf { it.isNotEmpty() } ?: UUID.randomUUID().toString()
            idMap.putIfAbsent(key, item)
        }

        return idMap.values.mapNotNull { item ->
            item.toProfileItem()?.apply {
                subscriptionId = subId
                val proto = item.ProtoExtraObj
                policyGroupSubscriptionId = if (proto?.SubChildItems == "self") {
                    subId
                } else {
                    null
                }
                proto?.ChildItems?.takeIf { it.isNotNullEmpty() }?.let { ids ->
                    val remarks = ids.split(",")
                        .mapNotNull { idMap[it]?.Remarks }
                        .filter { it.isNotNullEmpty() }

                    if (remarks.isNotEmpty()) {
                        when (item.ConfigType) {
                            101 -> policyGroupFilter = remarks.joinToString("|", "^(", ")$") { Regex.escape(it) }
                            102 -> proxyChainProfileList = remarks
                        }
                    }
                }
            }
        }
    }

    private fun parseShareItem(str: String): V2rayNShareItem? = try {
        JsonUtil.fromJson(Base64Util.decode(str.substringAfterLast('/')), V2rayNShareItem::class.java)
    } catch (e: Exception) {
        LogUtil.e(AppConfig.TAG, "Failed to parse V2rayN share item", e)
        null
    }
}