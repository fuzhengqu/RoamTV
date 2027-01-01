package tv.roam.client.ui

import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import tv.roam.client.AngApplication
import tv.roam.client.R
import tv.roam.client.core.LauncherManager
import tv.roam.client.extension.toast
import tv.roam.client.feature.about.AboutViewModel
import tv.roam.client.feature.backup.BackupViewModel
import tv.roam.client.feature.checkupdate.CheckUpdateViewModel
import tv.roam.client.feature.logcat.LogcatViewModel
import tv.roam.client.feature.main.MainAction
import tv.roam.client.feature.main.MainRepository
import tv.roam.client.feature.main.MainViewModel
import tv.roam.client.feature.pairing.PairingViewModel
import tv.roam.client.feature.perappproxy.PerAppProxyViewModel
import tv.roam.client.feature.routing.RoutingEditorViewModel
import tv.roam.client.feature.routing.RoutingListViewModel
import tv.roam.client.feature.server.PolicyGroupEditorViewModel
import tv.roam.client.feature.server.ProxyChainEditorViewModel
import tv.roam.client.feature.server.ServerEditorViewModel
import tv.roam.client.feature.subscription.SubscriptionEditorViewModel
import tv.roam.client.feature.subscription.SubscriptionListViewModel
import tv.roam.client.feature.settings.SettingsViewModel
import tv.roam.client.feature.userasset.UserAssetEditorViewModel
import tv.roam.client.feature.userasset.UserAssetViewModel
import tv.roam.client.handler.AppLocaleManager
import tv.roam.client.handler.SettingsManager
import tv.roam.client.ui.theme.RoamTvTheme

/**
 * The only Activity in RoamTV.
 *
 * All screens are Compose destinations inside this Activity. Keeping a single
 * entry point removes the phone-era Activity-per-screen launch stack, makes
 * remote-control back handling predictable, and lets notification/launcher/
 * deep-link intents resolve to the same place.
 */
class MainActivity : AppCompatActivity() {

    private val mainViewModel: MainViewModel by viewModels {
        MainViewModel.Factory(application, MainRepository(application as AngApplication))
    }

    private val settingsViewModel: SettingsViewModel by viewModels()
    private val pairingViewModel: PairingViewModel by viewModels()
    private val serverEditorViewModel: ServerEditorViewModel by viewModels()
    private val policyGroupEditorViewModel: PolicyGroupEditorViewModel by viewModels()
    private val proxyChainEditorViewModel: ProxyChainEditorViewModel by viewModels()
    private val subscriptionListViewModel: SubscriptionListViewModel by viewModels()
    private val subscriptionEditorViewModel: SubscriptionEditorViewModel by viewModels()
    private val routingListViewModel: RoutingListViewModel by viewModels()
    private val routingEditorViewModel: RoutingEditorViewModel by viewModels()
    private val perAppProxyViewModel: PerAppProxyViewModel by viewModels()
    private val userAssetViewModel: UserAssetViewModel by viewModels()
    private val userAssetEditorViewModel: UserAssetEditorViewModel by viewModels()
    private val backupViewModel: BackupViewModel by viewModels()
    private val logcatViewModel: LogcatViewModel by viewModels()
    private val aboutViewModel: AboutViewModel by viewModels()
    private val checkUpdateViewModel: CheckUpdateViewModel by viewModels()

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) startServiceNow()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        // Complete the one-time AppCompat locale handoff after the activity
        // context exists, matching the legacy locale migration contract.
        AppLocaleManager.onActivityCreated(this)
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        mainViewModel.onAction(MainAction.Initialize)
        handleIntent(intent)

        setContent {
            val dynamicColor by settingsViewModel.dynamicColor.collectAsStateWithLifecycle()
            RoamTvTheme(dynamicColor = dynamicColor) {
                TvApp(
                    mainViewModel = mainViewModel,
                    settingsViewModel = settingsViewModel,
                    pairingViewModel = pairingViewModel,
                    serverEditorViewModel = serverEditorViewModel,
                    policyGroupEditorViewModel = policyGroupEditorViewModel,
                    proxyChainEditorViewModel = proxyChainEditorViewModel,
                    subscriptionListViewModel = subscriptionListViewModel,
                    subscriptionEditorViewModel = subscriptionEditorViewModel,
                    routingListViewModel = routingListViewModel,
                    routingEditorViewModel = routingEditorViewModel,
                    perAppProxyViewModel = perAppProxyViewModel,
                    userAssetViewModel = userAssetViewModel,
                    userAssetEditorViewModel = userAssetEditorViewModel,
                    backupViewModel = backupViewModel,
                    logcatViewModel = logcatViewModel,
                    aboutViewModel = aboutViewModel,
                    checkUpdateViewModel = checkUpdateViewModel,
                    onStartService = ::requestServiceStart,
                    onStopService = ::stopService,
                    onRestartService = ::restartService,
                    onApplySettings = ::applySettings,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    /**
     * One Activity receives text shares and roamtv:// links. External payloads
     * are routed to an explicit confirmation prompt rather than imported
     * silently; the intent is cleared so a configuration is not prompted twice
     * after a configuration change.
     */
    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val text = when (intent.action) {
            Intent.ACTION_SEND -> {
                if (intent.type == "text/plain") intent.getStringExtra(Intent.EXTRA_TEXT) else null
            }

            Intent.ACTION_VIEW -> {
                val data = intent.data
                val host = data?.host.orEmpty()
                if (data?.scheme == "roamtv" &&
                    (host.isEmpty() || host == "install-config" || host == "install-sub")
                ) {
                    data.getQueryParameter("url") ?: data.getQueryParameter("config")
                } else {
                    null
                }
            }

            else -> null
        }
        intent.removeExtra(Intent.EXTRA_TEXT)
        intent.data = null
        if (text.isNullOrBlank() || text.length > MAX_EXTERNAL_IMPORT_LENGTH) return
        mainViewModel.onAction(MainAction.RequestExternalImport(text))
    }

    private companion object {
        const val MAX_EXTERNAL_IMPORT_LENGTH = 1_000_000
    }

    /**
     * Starts the configured service. VPN mode needs the system consent screen;
     * proxy-only and root mode start directly, preserving the existing mode
     * branches from the phone UI.
     */
    private fun requestServiceStart() {
        val selectedGuid = mainViewModel.uiState.value.selectedGuid
        if (selectedGuid.isNullOrEmpty()) {
            toast(R.string.title_file_chooser)
            return
        }
        if (!SettingsManager.isVpnMode()) {
            startServiceNow()
            return
        }
        val prepareIntent = VpnService.prepare(this)
        if (prepareIntent == null) {
            startServiceNow()
        } else {
            vpnPermissionLauncher.launch(prepareIntent)
        }
    }

    private fun startServiceNow() {
        LauncherManager.startService(this)
    }

    private fun stopService() {
        LauncherManager.stopService(this)
    }

    private fun restartService() {
        LauncherManager.restartServiceOrStart(this, ::requestServiceStart)
    }

    /**
     * Applies settings to a running connection. A stopped service stays
     * stopped; the persisted values are used on the next connection.
     */
    private fun applySettings() {
        LauncherManager.restartService(this)
    }
}
