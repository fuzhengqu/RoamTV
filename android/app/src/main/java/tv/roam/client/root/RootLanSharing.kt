package tv.roam.client.root

import android.content.Context
import tv.roam.client.AppConfig
import tv.roam.client.handler.MmkvManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull


object RootLanSharing {

    private const val STOP_JOIN_TIMEOUT_MS = 5_000L

    private val lock = Any()
    private val sharingScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var lanSharingStarted = false
    private var lanShareJob: Job? = null

    /**
     * Optional root feature: share the proxy with tethered LAN/USB clients while the
     * device itself stays on the VpnService. Runs a dedicated client hev-socks5-tunnel
     * off the main thread so the su calls don't block service startup.
     * The cheap, usually-false preference is checked first so the common path
     * short-circuits before touching root state.
     */
    fun startClientSharing(context: Context): Boolean {
        if (MmkvManager.decodeSettingsBool(AppConfig.PREF_ROOT_LAN_SHARING) && RootManager.cachedRoot()) {
            synchronized(lock) {
                if (lanShareJob?.isActive == true) return false
                lanSharingStarted = true
                lanShareJob = sharingScope.launch { RootProxyManager.startClientSharing(context) }
            }
        }

        return true
    }

    /**
     * Remove LAN/tethering sharing rules + helper before stopping the core. Wait for the
     * async setup to finish first (bounded to [STOP_JOIN_TIMEOUT_MS] for traffic-leak-safe
     * teardown without risking an unbounded main-thread wait), otherwise a stop during setup
     * tears down before the rules are installed and they leak (orphan FORWARD/policy-routing
     * rules + client tun).
     */
    fun stopClientSharing(context: Context) {
        val pendingJob: Job?
        synchronized(lock) {
            if (!lanSharingStarted) return
            lanSharingStarted = false
            pendingJob = lanShareJob
            lanShareJob = null
        }

        if (pendingJob != null) {
            runBlocking {
                withTimeoutOrNull(STOP_JOIN_TIMEOUT_MS) {
                    pendingJob.cancelAndJoin()
                }
            }
        }
        RootProxyManager.stop(context)
    }
}
