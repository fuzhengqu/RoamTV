package tv.roam.client.ui.components

/**
 * Pure focus-target resolution helpers shared by TV list screens and JVM tests.
 */
object TvFocusHelpers {

    /**
     * Resolves the stable domain ID that should receive focus after a list mutation
     * (deletion, refresh, filter, or sort).
     *
     * - If [lastFocusedId] still exists in [currentIds], keep it focused.
     * - If [lastFocusedId] disappeared and existed in [previousIds], move once to
     *   its neighbouring item at the same index (or the preceding item when the last
     *   row was deleted).
     * - Otherwise fall back to [fallbackId] (if present in [currentIds]) or the first item.
     */
    fun resolveNeighbourFocusId(
        previousIds: List<String>,
        currentIds: List<String>,
        lastFocusedId: String?,
        fallbackId: String? = null,
    ): String? {
        if (currentIds.isEmpty()) return null
        if (lastFocusedId != null && lastFocusedId in currentIds) {
            return lastFocusedId
        }
        if (lastFocusedId != null) {
            val oldIndex = previousIds.indexOf(lastFocusedId)
            if (oldIndex >= 0) {
                val targetIndex = oldIndex.coerceAtMost(currentIds.lastIndex)
                return currentIds[targetIndex]
            }
        }
        if (fallbackId != null && fallbackId in currentIds) {
            return fallbackId
        }
        return currentIds.first()
    }

    /**
     * Returns true when pressing D-pad Down inside a text field should leave the
     * field and move focus to the dialog action row. Single-line inputs always move
     * down; multiline inputs move down only when the caret is already on the last line.
     */
    fun shouldLeaveFieldOnDown(
        text: String,
        selectionEnd: Int,
        multiline: Boolean,
    ): Boolean {
        if (!multiline) return true
        val clampedEnd = selectionEnd.coerceIn(0, text.length)
        return !text.substring(clampedEnd).contains('\n')
    }
}
