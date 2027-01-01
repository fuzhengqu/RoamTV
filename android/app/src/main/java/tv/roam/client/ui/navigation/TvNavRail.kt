package tv.roam.client.ui.navigation

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import tv.roam.client.R
import tv.roam.client.ui.components.TvRailItem
import tv.roam.client.ui.theme.TvColors

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TvNavRail(
    current: TvRoute,
    onSelect: (TvRoute) -> Unit,
    onMore: () -> Unit,
    maxHeight: Dp,
    modifier: Modifier = Modifier,
) {
    val primaryScroll = rememberScrollState()
    val destinationRequesters = remember {
        TvDestination.entries.associateWith { FocusRequester() }
    }
    val moreRequester = remember { FocusRequester() }
    val currentRequester = if (current.key == TvRoute.More.key || current.key in secondaryKeys) {
        moreRequester
    } else {
        val destination = TvDestination.entries.firstOrNull { it.route.key == current.key }
        destinationRequesters.getValue(destination ?: TvDestination.Home)
    }

    val railShape = RoundedCornerShape(20.dp)
    // Recreate the restorer group when the destination changes, so moving left
    // from content always lands on the section that is open instead of the
    // geometrically nearest rail row.
    key(current.key) {
        Column(
            modifier = modifier
                .width(212.dp)
                .fillMaxHeight()
                .clip(railShape)
                .background(TvColors.Surface.copy(alpha = 0.78f))
                .border(1.dp, TvColors.Border.copy(alpha = 0.8f), railShape)
                .padding(horizontal = 10.dp, vertical = 10.dp)
                .focusRestorer { currentRequester },
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_brand_mark),
                    contentDescription = null,
                    modifier = Modifier.size(32.dp),
                )
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    color = TvColors.Text,
                    modifier = Modifier.weight(1f),
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .height(1.dp)
                    .background(TvColors.Border.copy(alpha = 0.6f)),
            )

            Spacer(Modifier.height(4.dp))

            // A television box can report a shorter content area than a 1080p
            // panel. Give the primary items the exact remaining height so the
            // weighted column cannot collapse to zero, then scroll when 1.3x text
            // or a short panel makes them taller than the viewport.
            val primaryHeight = (maxHeight - 96.dp).coerceAtLeast(52.dp)
            Column(
                modifier = Modifier
                    .height(primaryHeight)
                    .verticalScroll(primaryScroll),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // Keep room at the top edge so the first row's 2dp inset focus ring
                // and rounded corners are never clipped.
                Spacer(Modifier.height(6.dp))
                TvDestination.entries.forEach { destination ->
                    TvRailItem(
                        label = stringResource(destination.labelRes),
                        iconRes = destinationIcon(destination),
                        selected = current.key == destination.route.key,
                        onClick = { onSelect(destination.route) },
                        modifier = Modifier.focusRequester(
                            destinationRequesters.getValue(destination)
                        ),
                    )
                }
                TvRailItem(
                    label = stringResource(R.string.tv_nav_more),
                    iconRes = R.drawable.ic_more_vert_24dp,
                    selected = current.key == TvRoute.More.key || current.key in secondaryKeys,
                    onClick = onMore,
                    modifier = Modifier.focusRequester(moreRequester),
                )
            }
        }
    }
}

private val secondaryKeys: Set<String> = TvSecondaryDestination.entries
    .map { it.route.key }
    .toSet()

private fun destinationIcon(destination: TvDestination): Int = when (destination) {
    TvDestination.Home -> R.drawable.ic_play_24dp
    TvDestination.Subscriptions -> R.drawable.ic_subscriptions_24dp
    TvDestination.Routing -> R.drawable.ic_routing_24dp
    TvDestination.PerApp -> R.drawable.ic_per_apps_24dp
    TvDestination.Assets -> R.drawable.ic_file_24dp
    TvDestination.Settings -> R.drawable.ic_settings_24dp
}
