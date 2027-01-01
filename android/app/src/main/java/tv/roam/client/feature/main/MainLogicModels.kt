package tv.roam.client.feature.main

import androidx.annotation.StringRes
import androidx.compose.runtime.saveable.listSaver
import tv.roam.client.R
import tv.roam.client.dto.entities.SubscriptionUsageInfo
import tv.roam.client.util.LogUtil

/** Pending payload received from an external VIEW/SEND intent awaiting explicit user approval. */
data class ExternalImportRequest(
    val payload: String,
    val previewSummary: String,
)

/**
 * Builds a concise, secret-redacted preview for an external import confirmation dialog.
 * Never exposes embedded credentials, query tokens, or raw long secrets.
 */
fun buildExternalImportPreview(payload: String): String {
    val lines = payload.lines().map { it.trim() }.filter { it.isNotEmpty() }
    if (lines.isEmpty()) return ""
    val first = lines.first()
    val lead = when {
        first.startsWith("{") || first.startsWith("[") -> "JSON configuration"
        first.startsWith("[Interface]", ignoreCase = true) -> "WireGuard configuration"
        first.contains("://") -> {
            val scheme = first.substringBefore("://").lowercase()
            if (scheme == "http" || scheme == "https") {
                LogUtil.redactUrl(first)
            } else {
                val redacted = LogUtil.redactUrl(first)
                if (redacted.startsWith("<")) "$scheme://..." else redacted
            }
        }
        else -> first.take(48).let { if (first.length > 48) "$it..." else it }
    }
    val clipped = if (lead.length > 72) "${lead.take(69)}..." else lead
    return if (lines.size > 1) "$clipped (+${lines.size - 1})" else clipped
}

/** Pure logic extracted from the archived phone UI so TV screens and tests can share it. */
data class ServerDeleteTarget(
    val guid: String,
    val profileName: String,
) {
    companion object {
        val Saver = listSaver<ServerDeleteTarget?, String>(
            save = { target -> target?.let { listOf(it.guid, it.profileName) }.orEmpty() },
            restore = { ServerDeleteTarget(it[0], it[1]) },
        )
    }
}

enum class MainMoreMenuAction(@StringRes val labelRes: Int) {
    RestartService(R.string.title_service_restart),
    DeleteAll(R.string.title_del_all_config),
    DeleteDuplicate(R.string.title_del_duplicate_config),
    DeleteInvalid(R.string.title_del_invalid_config),
    ExportAll(R.string.title_export_all),
    LocateSelected(R.string.title_locate_selected_config),
    SortByTestResults(R.string.title_sort_by_test_results),
    TestAll(R.string.title_ping_all_server),
    TestAllRealPing(R.string.title_real_ping_all_server),
    UpdateSubscriptions(R.string.title_sub_update)
}

internal enum class ServerMenuAction(
    @StringRes val labelRes: Int,
    val isShareAction: Boolean,
    val supportsComplexProfiles: Boolean,
) {
    ShareQRCode(R.string.share_method_qrcode, isShareAction = true, supportsComplexProfiles = false),
    ShareClipboard(R.string.share_method_clipboard, isShareAction = true, supportsComplexProfiles = false),
    ShareFullContent(R.string.share_method_full_content, isShareAction = true, supportsComplexProfiles = true),
    Edit(R.string.action_edit, isShareAction = false, supportsComplexProfiles = true),
    Delete(R.string.action_delete, isShareAction = false, supportsComplexProfiles = true),
}

internal fun serverMenuActions(
    isComplexProfile: Boolean,
    includeManagementActions: Boolean,
): List<ServerMenuAction> = ServerMenuAction.entries.filter { action ->
    (includeManagementActions || action.isShareAction) && (!isComplexProfile || action.supportsComplexProfiles)
}

private const val MILLIS_PER_SECOND = 1000L

/** Locale-neutral values the subscription information box renders. */
internal data class SubscriptionInfoUiModel(
    val title: String?,
    val usedBytes: Long,
    val totalBytes: Long,
    val trafficFraction: Float?,
    val expireMillis: Long?,
    val expired: Boolean,
    val supportUrl: String?,
    val webPageUrl: String?,
) {
    val trafficLow: Boolean get() = trafficFraction != null && trafficFraction >= TRAFFIC_WARNING_FRACTION

    companion object {
        const val TRAFFIC_WARNING_FRACTION = 0.9f
    }
}

internal fun buildSubscriptionInfoUiModel(
    info: SubscriptionUsageInfo,
    nowMillis: Long,
): SubscriptionInfoUiModel {
    val unlimited = info.total <= 0L
    val expireMillis = info.expire.takeIf { it > 0L }?.let { it * MILLIS_PER_SECOND }
    return SubscriptionInfoUiModel(
        title = info.title,
        usedBytes = info.used,
        totalBytes = if (unlimited) 0L else info.total,
        trafficFraction = if (unlimited) null else (info.used.toDouble() / info.total).toFloat().coerceIn(0f, 1f),
        expireMillis = expireMillis,
        expired = expireMillis != null && expireMillis <= nowMillis,
        supportUrl = info.supportUrl,
        webPageUrl = info.webPageUrl,
    )
}
