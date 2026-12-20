package tv.roam.client.feature.checkupdate

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

class ReleaseNotesFormatterTest {

    @Test
    fun `preview skips markdown headings and keeps content order`() {
        val lines = listOf(
            "# RoamTV v1.20",
            "",
            "## 中文",
            "### 主要更新",
            "- **路由与 DNS 修复**：",
            "  - Root 模式关闭局域网共享时…",
            "  - 全局 DNS/LAN 策略…",
            "- **订阅与分组刷新**：…",
        )

        assertEquals(
            "- **路由与 DNS 修复**：\n- Root 模式关闭局域网共享时…\n- 全局 DNS/LAN 策略…",
            releaseNotesPreview(lines),
        )
    }

    @Test
    fun `preview falls back to headings when no content lines exist`() {
        val lines = listOf("# Only heading", "## Another heading")

        assertEquals("# Only heading\n## Another heading", releaseNotesPreview(lines))
    }

    @Test
    fun `preview respects max lines and empty input`() {
        assertEquals("one\ntwo", releaseNotesPreview(listOf("one", "two", "three"), maxLines = 2))
        assertEquals("", releaseNotesPreview(emptyList()))
        assertEquals("", releaseNotesPreview(listOf("one"), maxLines = 0))
    }

    @Test
    fun `hash without a heading separator is kept`() {
        assertEquals("#123 is an issue", releaseNotesPreview(listOf("#123 is an issue")))
    }

    private val bilingualNotes = """
        # RoamTV v1.20 / v2rayNG 2.4.6–2.4.7 同步与稳定性更新

        ## 中文

        ### 主要更新

        - **路由与 DNS 修复**：
          - Root 模式关闭局域网共享时，热点 DNS（含 IPv6 回退）仍正确转发；
        - **订阅与分组刷新**：订阅更新完成后刷新当前分组并刷新缓存。

        ## English

        ### Highlights

        - **Routing and DNS fixes**:
          - Root-mode hotspot DNS (with IPv6 fallback) now works when LAN sharing is disabled.
        - **Subscription and group refresh**: group tabs refresh after subscription updates.
    """.trimIndent()

    @Test
    fun `Chinese locale shows only the Chinese section`() {
        val lines = localizedReleaseNotes(bilingualNotes, "zh-CN")

        assertEquals(
            listOf(
                "### 主要更新",
                "- **路由与 DNS 修复**：",
                "  - Root 模式关闭局域网共享时，热点 DNS（含 IPv6 回退）仍正确转发；",
                "- **订阅与分组刷新**：订阅更新完成后刷新当前分组并刷新缓存。",
            ),
            lines,
        )
        assertFalse(lines.any { it.contains("Highlights") || it.contains("Routing") })
    }

    @Test
    fun `Traditional Chinese locale also uses the Chinese section`() {
        val lines = localizedReleaseNotes(bilingualNotes, "zh-TW")

        assertEquals("### 主要更新", lines.first())
        assertFalse(lines.any { it.contains("Highlights") })
    }

    @Test
    fun `English and other locales show only the English section`() {
        val expected = listOf(
            "### Highlights",
            "- **Routing and DNS fixes**:",
            "  - Root-mode hotspot DNS (with IPv6 fallback) now works when LAN sharing is disabled.",
            "- **Subscription and group refresh**: group tabs refresh after subscription updates.",
        )

        assertEquals(expected, localizedReleaseNotes(bilingualNotes, "en-US"))
        assertEquals(expected, localizedReleaseNotes(bilingualNotes, "ar"))
        assertFalse(expected.any { it.contains("主要更新") || it.contains("路由与 DNS") })
    }

    @Test
    fun `preview of localized notes skips headings`() {
        assertEquals(
            listOf(
                "- **Routing and DNS fixes**:",
                "- Root-mode hotspot DNS (with IPv6 fallback) now works when LAN sharing is disabled.",
                "- **Subscription and group refresh**: group tabs refresh after subscription updates.",
            ).joinToString("\n"),
            releaseNotesPreview(localizedReleaseNotes(bilingualNotes, "en-US")),
        )
    }

    @Test
    fun `missing requested section falls back to the other available language`() {
        val englishOnly = "## English\n\n### Highlights\n- English item"
        assertEquals(
            listOf("### Highlights", "- English item"),
            localizedReleaseNotes(englishOnly, "zh-CN"),
        )

        val chineseOnly = "## 中文\n\n### 主要更新\n- 中文条目"
        assertEquals(
            listOf("### 主要更新", "- 中文条目"),
            localizedReleaseNotes(chineseOnly, "en-US"),
        )
    }

    @Test
    fun `empty language sections produce no notes`() {
        assertEquals(emptyList<String>(), localizedReleaseNotes("## 中文\n\n## English\n", "zh-CN"))
        assertEquals(emptyList<String>(), localizedReleaseNotes("", "en-US"))
    }

    @Test
    fun `notes without language sections are returned unchanged`() {
        val body = "# RoamTV v1.0\n\n- fix A\n- fix B\n"
        val expected = listOf("# RoamTV v1.0", "- fix A", "- fix B")

        assertEquals(expected, localizedReleaseNotes(body, "en-US"))
        assertEquals(expected, localizedReleaseNotes(body, "zh-CN"))
    }
}
