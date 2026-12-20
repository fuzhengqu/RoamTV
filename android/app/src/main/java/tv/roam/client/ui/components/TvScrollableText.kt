package tv.roam.client.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import tv.roam.client.ui.theme.TvColors

/**
 * A long read-only text block that stays scrollable with a D-pad. Each line is
 * a focus target so focus traversal scrolls the list, and Back closes the
 * containing dialog.
 */
@Composable
fun TvScrollableText(
    lines: List<String>,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodySmall,
    color: Color = TvColors.TextMuted,
    autoFocus: Boolean = true,
) {
    val first = remember { FocusRequester() }
    val listState = rememberLazyListState()
    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 420.dp),
        contentPadding = PaddingValues(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        itemsIndexed(lines) { index, line ->
            var focused by remember { mutableStateOf(false) }
            val shape = RoundedCornerShape(8.dp)
            Text(
                text = line.ifEmpty { " " },
                style = style,
                color = color,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (index == 0) Modifier.focusRequester(first) else Modifier)
                    .onFocusChanged { focused = it.isFocused }
                    .focusable()
                    .background(
                        color = if (focused) TvColors.SurfaceFocused else Color.Transparent,
                        shape = shape,
                    )
                    .border(
                        width = 2.dp,
                        color = if (focused) TvColors.Teal else Color.Transparent,
                        shape = shape,
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
    if (autoFocus) {
        LaunchedEffect(Unit) { first.requestFocus() }
    }
}
