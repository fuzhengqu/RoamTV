package tv.roam.client.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.IconButtonDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.OutlinedButtonDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import tv.roam.client.enums.EConfigType
import tv.roam.client.ui.theme.TvColors

@Composable
fun TvRailItem(
    label: String,
    @DrawableRes iconRes: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(12.dp)),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
        border = ClickableSurfaceDefaults.border(
            border = if (selected) {
                Border(
                    border = BorderStroke(1.dp, TvColors.Teal.copy(alpha = 0.35f)),
                    shape = RoundedCornerShape(12.dp),
                )
            } else {
                Border.None
            },
            focusedBorder = Border(
                border = BorderStroke(2.dp, TvColors.Teal),
                inset = 2.dp,
                shape = RoundedCornerShape(12.dp),
            ),
        ),
        glow = ClickableSurfaceDefaults.glow(Glow.None, Glow.None, Glow.None),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) TvColors.Teal.copy(alpha = 0.14f) else Color.Transparent,
            contentColor = if (selected) TvColors.Teal else TvColors.TextMuted,
            focusedContainerColor = TvColors.SurfaceFocused,
            focusedContentColor = TvColors.Text,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun TvPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    centerContent: Boolean = false,
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(52.dp),
        enabled = enabled,
        scale = ButtonDefaults.scale(focusedScale = 1f),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
        colors = ButtonDefaults.colors(
            containerColor = TvColors.Teal,
            contentColor = TvColors.Deep,
            focusedContainerColor = TvColors.Teal,
            focusedContentColor = TvColors.Deep,
            pressedContainerColor = TvColors.TealDim,
            pressedContentColor = TvColors.Text,
            disabledContainerColor = TvColors.SurfaceVariant,
            disabledContentColor = TvColors.TextMuted,
        ),
        border = ButtonDefaults.border(
            border = Border(BorderStroke(2.dp, Color.Transparent), inset = 0.dp, shape = RoundedCornerShape(50)),
            focusedBorder = Border(BorderStroke(2.dp, TvColors.Text), inset = 2.dp, shape = RoundedCornerShape(50)),
            pressedBorder = Border(BorderStroke(2.dp, Color.Transparent), inset = 0.dp, shape = RoundedCornerShape(50)),
            disabledBorder = Border(BorderStroke(2.dp, Color.Transparent), inset = 0.dp, shape = RoundedCornerShape(50)),
        ),
        glow = ButtonDefaults.glow(Glow.None, Glow.None, Glow.None),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .then(if (centerContent) Modifier.fillMaxWidth() else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = text, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun TvSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    centerContent: Boolean = false,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(52.dp),
        enabled = enabled,
        scale = OutlinedButtonDefaults.scale(focusedScale = 1f),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
        colors = OutlinedButtonDefaults.colors(
            containerColor = TvColors.SurfaceVariant.copy(alpha = 0.55f),
            contentColor = TvColors.Text,
            focusedContainerColor = TvColors.Teal,
            focusedContentColor = TvColors.Deep,
            pressedContainerColor = TvColors.SurfaceFocused,
            pressedContentColor = TvColors.Text,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = TvColors.TextMuted,
        ),
        border = OutlinedButtonDefaults.border(
            border = Border(BorderStroke(1.dp, TvColors.Border), inset = 0.dp, shape = RoundedCornerShape(50)),
            focusedBorder = Border(BorderStroke(2.dp, TvColors.Text), inset = 2.dp, shape = RoundedCornerShape(50)),
            pressedBorder = Border(BorderStroke(1.dp, TvColors.TealDim), inset = 0.dp, shape = RoundedCornerShape(50)),
            disabledBorder = Border(BorderStroke(1.dp, TvColors.SurfaceVariant), inset = 0.dp, shape = RoundedCornerShape(50)),
        ),
        glow = OutlinedButtonDefaults.glow(Glow.None, Glow.None, Glow.None),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .then(if (centerContent) Modifier.fillMaxWidth() else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = text, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Compact secondary action used by the Home detail pane's two-column grid. */
@Composable
fun TvCompactButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    centerContent: Boolean = false,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(42.dp),
        enabled = enabled,
        scale = OutlinedButtonDefaults.scale(focusedScale = 1f),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
        colors = OutlinedButtonDefaults.colors(
            containerColor = TvColors.SurfaceVariant.copy(alpha = 0.55f),
            contentColor = TvColors.Text,
            focusedContainerColor = TvColors.Teal,
            focusedContentColor = TvColors.Deep,
            pressedContainerColor = TvColors.SurfaceFocused,
            pressedContentColor = TvColors.Text,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = TvColors.TextMuted,
        ),
        border = OutlinedButtonDefaults.border(
            border = Border(BorderStroke(1.dp, TvColors.Border), inset = 0.dp, shape = RoundedCornerShape(50)),
            focusedBorder = Border(BorderStroke(2.dp, TvColors.Text), inset = 2.dp, shape = RoundedCornerShape(50)),
            pressedBorder = Border(BorderStroke(1.dp, TvColors.TealDim), inset = 0.dp, shape = RoundedCornerShape(50)),
            disabledBorder = Border(BorderStroke(1.dp, TvColors.SurfaceVariant), inset = 0.dp, shape = RoundedCornerShape(50)),
        ),
        glow = OutlinedButtonDefaults.glow(Glow.None, Glow.None, Glow.None),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .then(if (centerContent) Modifier.fillMaxWidth() else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun TvIconAction(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(
        onClick = onClick,
        modifier = modifier,
        colors = IconButtonDefaults.colors(
            containerColor = TvColors.SurfaceVariant.copy(alpha = 0.45f),
            contentColor = TvColors.Text,
            focusedContainerColor = TvColors.Teal,
            focusedContentColor = TvColors.Deep,
            pressedContainerColor = TvColors.SurfaceFocused,
            pressedContentColor = TvColors.Text,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = TvColors.TextMuted,
        ),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
        )
    }
}

@Composable
fun TvSettingsRow(
    label: String,
    value: String,
    @DrawableRes iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    valueColor: Color = TvColors.TextMuted,
) {
    val shape = RoundedCornerShape(14.dp)
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp),
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, TvColors.Border.copy(alpha = 0.7f)),
                shape = shape,
            ),
            focusedBorder = Border(
                border = BorderStroke(2.dp, TvColors.Teal),
                inset = 2.dp,
                shape = shape,
            ),
        ),
        glow = ClickableSurfaceDefaults.glow(Glow.None, Glow.None, Glow.None),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = TvColors.Surface,
            contentColor = TvColors.Text,
            focusedContainerColor = TvColors.SurfaceFocused,
            focusedContentColor = TvColors.Text,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = TvColors.Teal,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = TvColors.Text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = TvColors.TextMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (value.isNotEmpty()) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelLarge,
                    color = valueColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun TvProtocolBadge(
    configType: EConfigType,
    modifier: Modifier = Modifier,
) {
    val (label, tint) = when (configType) {
        EConfigType.VLESS -> "VLESS" to TvColors.Teal
        EConfigType.VMESS -> "VMESS" to TvColors.Teal
        EConfigType.TROJAN -> "TROJAN" to TvColors.Amber
        EConfigType.SHADOWSOCKS -> "SS" to TvColors.Amber
        EConfigType.HYSTERIA2, EConfigType.HYSTERIA -> "HY2" to Color(0xFFB794F4)
        EConfigType.MASQUE -> "MASQUE" to Color(0xFF7DD3FC)
        EConfigType.WIREGUARD -> "WG" to TvColors.Success
        EConfigType.POLICYGROUP -> "GROUP" to TvColors.Success
        EConfigType.PROXYCHAIN -> "CHAIN" to Color(0xFF7DD3FC)
        EConfigType.CUSTOM, EConfigType.CUSTOM_OUTBOUND -> "JSON" to TvColors.TextMuted
        EConfigType.SOCKS -> "SOCKS" to TvColors.TextMuted
        EConfigType.HTTP -> "HTTP" to TvColors.TextMuted
        else -> configType.name to TvColors.TextMuted
    }
    val shape = RoundedCornerShape(7.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(tint.copy(alpha = 0.16f))
            .border(1.dp, tint.copy(alpha = 0.42f), shape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
        )
    }
}

@Composable
fun TvTrafficBar(
    fraction: Float,
    warning: Boolean,
    expired: Boolean,
    modifier: Modifier = Modifier,
) {
    val fillColor = when {
        expired -> TvColors.Error
        warning -> TvColors.Amber
        else -> TvColors.Teal
    }
    val clamped = fraction.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(TvColors.SurfaceVariant),
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(fillColor),
            )
        }
    }
}

@Composable
fun TvActionRow(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
fun TvStatusDot(color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(10.dp)
            .background(color = color, shape = CircleShape)
    )
}

@Composable
fun TvChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(40.dp),
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(50)),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
        border = ClickableSurfaceDefaults.border(
            border = if (selected) {
                Border.None
            } else {
                Border(BorderStroke(1.dp, TvColors.Border), shape = RoundedCornerShape(50))
            },
            focusedBorder = Border(
                border = BorderStroke(2.dp, if (selected) TvColors.Text else TvColors.Teal),
                inset = 2.dp,
                shape = RoundedCornerShape(50),
            ),
        ),
        glow = ClickableSurfaceDefaults.glow(Glow.None, Glow.None, Glow.None),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) TvColors.Teal else TvColors.SurfaceVariant.copy(alpha = 0.7f),
            contentColor = if (selected) TvColors.Deep else TvColors.Text,
            focusedContainerColor = if (selected) TvColors.Teal else TvColors.SurfaceFocused,
            focusedContentColor = if (selected) TvColors.Deep else TvColors.Text,
        ),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
