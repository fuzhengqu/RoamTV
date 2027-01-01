package tv.roam.client.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import tv.roam.client.R
import tv.roam.client.extension.toast
import tv.roam.client.feature.pairing.PairingStatus
import tv.roam.client.feature.pairing.PairingUiState
import tv.roam.client.feature.pairing.PairingViewModel
import tv.roam.client.ui.theme.TvColors

/**
 * Shared Android 17+ (`ACCESS_LOCAL_NETWORK`) permission gate for opening a
 * phone-pairing session from any TV screen or dialog.
 */
@Composable
fun rememberPairingStarter(
    pairingViewModel: PairingViewModel,
    onReadyToShow: () -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            pairingViewModel.start()
            onReadyToShow()
        } else {
            context.toast(R.string.tv_pairing_permission_denied)
        }
    }
    return {
        if (Build.VERSION.SDK_INT >= 37 &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_LOCAL_NETWORK,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            launcher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
        } else {
            pairingViewModel.start()
            onReadyToShow()
        }
    }
}

@Composable
fun PairingDialog(
    state: PairingUiState,
    onCancel: () -> Unit,
) {
    val cancelFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { cancelFocus.requestFocus() }

    TvDialog(onDismissRequest = onCancel) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(R.string.tv_pairing_title),
                style = MaterialTheme.typography.headlineSmall,
                color = TvColors.Text,
            )
            when (state.status) {
                PairingStatus.Starting -> {
                    Text(
                        text = stringResource(R.string.tv_pairing_waiting),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TvColors.TextMuted,
                    )
                }

                PairingStatus.Error -> {
                    Text(
                        text = state.errorRes?.let { stringResource(it) }
                            ?: stringResource(R.string.tv_pairing_error),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TvColors.Error,
                    )
                }

                PairingStatus.Ready -> {
                    state.qrCode?.let { bitmap ->
                        Box(
                            modifier = Modifier
                                .background(Color.White, RoundedCornerShape(12.dp))
                                .padding(10.dp),
                        ) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = null,
                                modifier = Modifier.size(180.dp),
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.tv_pairing_scan),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TvColors.TextMuted,
                    )
                    if (state.importedCount > 0) {
                        Text(
                            text = stringResource(
                                R.string.tv_pairing_imported,
                                state.importedCount,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TvColors.Success,
                        )
                    }
                    Text(
                        text = stringResource(
                            R.string.tv_pairing_address,
                            state.address.orEmpty(),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = TvColors.TextMuted,
                    )
                    Text(
                        text = stringResource(
                            R.string.tv_pairing_expires,
                            state.secondsLeft,
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = TvColors.Amber,
                    )
                }

                PairingStatus.Idle -> Unit
            }
            TvPrimaryButton(
                text = if (state.importedCount > 0) {
                    stringResource(R.string.tv_pairing_finish)
                } else {
                    stringResource(R.string.action_cancel)
                },
                onClick = onCancel,
                modifier = Modifier.focusRequester(cancelFocus),
            )
        }
    }
}
