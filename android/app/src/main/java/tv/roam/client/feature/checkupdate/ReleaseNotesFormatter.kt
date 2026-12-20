package tv.roam.client.feature.checkupdate

import java.util.Locale

private val markdownHeading = Regex("^#{1,6}\\s+")
private val levelTwoHeading = Regex("^##\\s+(.+?)\\s*$")

private enum class NotesLanguage { CHINESE, ENGLISH }

private data class NotesSection(
    val language: NotesLanguage,
    val lines: List<String>,
)

/**
 * Builds the collapsed release-notes preview. Markdown heading lines carry no
 * useful summary, so they are skipped; when the body contains only headings the
 * first lines are kept as a fallback.
 */
internal fun releaseNotesPreview(lines: List<String>, maxLines: Int = 3): String {
    if (maxLines <= 0) return ""
    val trimmed = lines.asSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toList()
    val content = trimmed.filterNot { markdownHeading.containsMatchIn(it) }
    return (content.ifEmpty { trimmed })
        .take(maxLines)
        .joinToString("\n")
}

private fun requestedNotesLanguage(languageTag: String): NotesLanguage =
    if (Locale.forLanguageTag(languageTag).language.equals("zh", ignoreCase = true)) {
        NotesLanguage.CHINESE
    } else {
        NotesLanguage.ENGLISH
    }

private fun notesLanguageForHeading(heading: String): NotesLanguage? =
    when (heading.trim().trimEnd('#').trim().lowercase(Locale.ROOT)) {
        "中文", "简体中文", "繁體中文", "繁体中文", "chinese" -> NotesLanguage.CHINESE
        "english", "英文" -> NotesLanguage.ENGLISH
        else -> null
    }

private fun parseLanguageSections(body: String): List<NotesSection> {
    val sections = mutableListOf<NotesSection>()
    var currentLanguage: NotesLanguage? = null
    var currentLines = mutableListOf<String>()

    fun flush() {
        val language = currentLanguage ?: return
        sections += NotesSection(language, currentLines.filter { it.isNotBlank() })
        currentLines = mutableListOf()
    }

    body.lines().forEach { line ->
        val heading = levelTwoHeading.matchEntire(line.trim())
        if (heading != null) {
            flush()
            currentLanguage = notesLanguageForHeading(heading.groupValues[1])
            return@forEach
        }
        if (currentLanguage != null) {
            currentLines += line
        }
    }
    flush()
    return sections
}

/**
 * Returns the release-notes lines for the requested app language. GitHub
 * releases may carry bilingual bodies split by `## 中文` and `## English`
 * sections; Chinese locales select only the Chinese section and all other
 * locales select only the English section. Bodies without language sections
 * are returned unchanged.
 */
internal fun localizedReleaseNotes(body: String, languageTag: String): List<String> {
    val sections = parseLanguageSections(body)
    if (sections.isEmpty()) {
        return body.lines().filter { it.isNotBlank() }
    }
    val preferred = requestedNotesLanguage(languageTag)
    return sections.firstOrNull { it.language == preferred && it.lines.isNotEmpty() }?.lines
        ?: sections.firstOrNull { it.lines.isNotEmpty() }?.lines
        ?: emptyList()
}
