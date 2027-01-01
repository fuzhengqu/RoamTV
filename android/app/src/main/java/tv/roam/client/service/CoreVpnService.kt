package tv.roam.client.service

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Network
import android.net.ProxyInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import tv.roam.client.AppConfig
import tv.roam.client.AppConfig.LOOPBACK
import tv.roam.client.BuildConfig
import tv.roam.client.contracts.ServiceControl
import tv.roam.client.contracts.Tun2SocksControl
import tv.roam.client.core.CoreServiceManager
import tv.roam.client.handler.AppLocaleManager
import tv.roam.client.handler.MmkvManager
import tv.roam.client.handler.NotificationManager
import tv.roam.client.handler.SettingsManager
import tv.roam.client.root.RootLanSharing
import tv.roam.client.util.LogUtil
import tv.roam.client.util.Utils
import java.lang.ref.SoftReference

@SuppressLint("VpnServicePolicy")
class CoreVpnService : VpnService(), ServiceControl {
    private val resourceLock = Any()
    private var mInterface: ParcelFileDescriptor? = null

    @Volatile
    private var isRunning = false
    private var tun2SocksService: Tun2SocksControl? = null

    private val lifecycle = ManagedServiceLifecycle(
        modeLabel = "VPN",
        ensureForeground = { NotificationManager.ensureForeground() },
        isActiveRunning = {
            CoreServiceManager.isRunning() && synchronized(resourceLock) { mInterface != null }
        },
        runSetupAttempt = { setupAndStartVpn() },
        teardownResources = { teardownVpnResources() },
        stopSelf = { stopSelf() },
    )

    override fun onCreate() {
        super.onCreate()
        LogUtil.i(AppConfig.TAG, "StartCore-VPN: Service created")
        CoreServiceManager.serviceControl = SoftReference(this)
    }

    override fun onRevoke() {
        LogUtil.w(AppConfig.TAG, "StartCore-VPN: Permission revoked")
        lifecycle.requestStop()
    }

    override fun onDestroy() {
        LogUtil.i(AppConfig.TAG, "StartCore-VPN: Service destroyed")
        lifecycle.onDestroy()
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val isSystemVpnStart = intent == null || intent.action == SERVICE_INTERFACE
        return lifecycle.onStartCommand(systemRestart = isSystemVpnStart)
    }

    override fun getService(): Service {
        return this
    }

    override fun startService() {
        // Setup runs asynchronously via ManagedServiceLifecycle.
    }

    override fun stopService() {
        lifecycle.requestStop()
    }

    override fun vpnProtect(socket: Int): Boolean {
        return protect(socket)
    }

    override fun setUnderlyingNetworks(networks: Array<Network>?): Boolean {
        return super<VpnService>.setUnderlyingNetworks(networks)
    }

    override fun attachBaseContext(newBase: Context?) {
        val context = newBase?.let(AppLocaleManager::localizedContext)
        super.attachBaseContext(context)
    }

    /**
     * Runs on the service-owned IO scope: verifies VPN consent, establishes TUN,
     * starts tun2socks (when HEV is enabled), launches the Xray core, and starts
     * optional root LAN sharing. Any failure rolls back all acquired resources.
     */
    private fun setupAndStartVpn(): Boolean {
        val prepare = prepare(this)
        if (prepare != null) {
            LogUtil.e(AppConfig.TAG, "StartCore-VPN: Permission not granted")
            return false
        }

        val vpnFd = configureVpnService()
        if (vpnFd == null) {
            LogUtil.e(AppConfig.TAG, "StartCore-VPN: Configuration failed")
            return false
        }

        if (!runTun2socks(vpnFd)) {
            LogUtil.e(AppConfig.TAG, "StartCore-VPN: Failed to start tun2socks")
            teardownVpnResources()
            return false
        }

        if (!CoreServiceManager.startCoreLoop(vpnFd)) {
            LogUtil.e(AppConfig.TAG, "StartCore-VPN: Failed to start core loop")
            teardownVpnResources()
            return false
        }

        // Start LAN sharing if enabled in settings
        RootLanSharing.startClientSharing(this)
        return true
    }

    /**
     * Configures the VPN service and establishes the TUN descriptor.
     * @return Established [ParcelFileDescriptor], or null on failure.
     */
    private fun configureVpnService(): ParcelFileDescriptor? {
        val builder = Builder()

        // Configure network settings (addresses, routing and DNS)
        configureNetworkSettings(builder)

        // Configure app-specific settings (session name and per-app proxy)
        configurePerAppProxy(builder)

        // Close any previous interface before replacing it
        val previous = synchronized(resourceLock) {
            val old = mInterface
            mInterface = null
            old
        }
        if (previous != null) {
            runCatching { previous.close() }
                .onFailure { LogUtil.w(AppConfig.TAG, "Failed to close old interface", it) }
        }

        // Configure platform-specific features
        configurePlatformFeatures(builder)

        return try {
            val established = builder.establish() ?: return null
            synchronized(resourceLock) {
                mInterface = established
                isRunning = true
            }
            established
        } catch (e: Exception) {
            LogUtil.e(AppConfig.TAG, "Failed to establish VPN interface", e)
            null
        }
    }

    /**
     * Configures the basic network settings for the VPN.
     * This includes IP addresses, routing rules, and DNS servers.
     *
     * @param builder The VPN Builder to configure
     */
    private fun configureNetworkSettings(builder: Builder) {
        val vpnConfig = SettingsManager.getCurrentVpnInterfaceAddressConfig()
        val bypassLan = SettingsManager.routingRulesetsBypassLan()

        // Configure IPv4 settings
        builder.setMtu(SettingsManager.getVpnMtu())
        builder.addAddress(vpnConfig.ipv4Client, 30)

        // Configure routing rules
        if (bypassLan) {
            AppConfig.ROUTED_IP_LIST.forEach {
                val addr = it.split('/')
                builder.addRoute(addr[0], addr[1].toInt())
            }
        } else {
            builder.addRoute("0.0.0.0", 0)
        }

        // Configure IPv6 if enabled
        if (MmkvManager.decodeSettingsBool(AppConfig.PREF_IPV6_ENABLED) == true) {
            builder.addAddress(vpnConfig.ipv6Client, 126)
            if (bypassLan) {
                builder.addRoute("2000::", 3) // Currently only 1/8 of total IPv6 is in use
                builder.addRoute("fc00::", 18) // Xray-core default FakeIPv6 Pool
            } else {
                builder.addRoute("::", 0)
            }
        }

        // Configure DNS servers
        //if (MmkvManager.decodeSettingsBool(AppConfig.PREF_LOCAL_DNS_ENABLED) == true) {
        //  builder.addDnsServer(PRIVATE_VLAN4_ROUTER)
        //} else {
        SettingsManager.getVpnDnsServers().forEach {
            if (Utils.isPureIpAddress(it)) {
                builder.addDnsServer(it)
            }
        }

        //builder.setSession(V2RayServiceManager.getRunningServerName())
    }

    /**
     * Configures platform-specific VPN features for different Android versions.
     *
     * @param builder The VPN Builder to configure
     */
    private fun configurePlatformFeatures(builder: Builder) {
        // Android Q (API 29) and above: Configure metering and HTTP proxy
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setMetered(false)
            if (MmkvManager.decodeSettingsBool(AppConfig.PREF_APPEND_HTTP_PROXY)) {
                builder.setHttpProxy(ProxyInfo.buildDirectProxy(LOOPBACK, SettingsManager.getHttpPort()))
            }
        }
    }

    /**
     * Configures per-app proxy rules for the VPN builder.
     *
     * - If per-app proxy is not enabled, disallow the VPN service's own package.
     * - If no apps are selected, disallow the VPN service's own package.
     * - If bypass mode is enabled, disallow all selected apps (including self).
     * - If proxy mode is enabled, only allow the selected apps (excluding self).
     *
     * @param builder The VPN Builder to configure.
     */
    private fun configurePerAppProxy(builder: Builder) {
        val selfPackageName = BuildConfig.APPLICATION_ID

        // If per-app proxy is not enabled, disallow the VPN service's own package and return
        if (MmkvManager.decodeSettingsBool(AppConfig.PREF_PER_APP_PROXY) == false) {
            builder.addDisallowedApplication(selfPackageName)
            return
        }

        // If no apps are selected, disallow the VPN service's own package and return
        val apps = MmkvManager.decodeSettingsStringSet(AppConfig.PREF_PER_APP_PROXY_SET)
        if (apps.isNullOrEmpty()) {
            builder.addDisallowedApplication(selfPackageName)
            return
        }

        val bypassApps = MmkvManager.decodeSettingsBool(AppConfig.PREF_BYPASS_APPS)
        // Handle the VPN service's own package according to the mode
        if (bypassApps) apps.add(selfPackageName) else apps.remove(selfPackageName)

        apps.forEach {
            try {
                if (bypassApps) {
                    // In bypass mode, disallow the selected apps
                    builder.addDisallowedApplication(it)
                } else {
                    // In proxy mode, only allow the selected apps
                    builder.addAllowedApplication(it)
                }
            } catch (e: PackageManager.NameNotFoundException) {
                LogUtil.e(AppConfig.TAG, "StartCore-VPN: Failed to configure app", e)
            }
        }
    }

    /**
     * Runs the tun2socks process when HEV TUN mode is active.
     */
    private fun runTun2socks(vpnInterface: ParcelFileDescriptor): Boolean {
        val service: Tun2SocksControl? = if (SettingsManager.isUsingHevTun()) {
            TProxyService(
                context = applicationContext,
                vpnInterface = vpnInterface,
                isRunningProvider = { isRunning },
                restartCallback = { runTun2socks(vpnInterface) }
            )
        } else {
            null
        }
        synchronized(resourceLock) {
            tun2SocksService = service
        }
        return service?.startTun2Socks() ?: true
    }

    private fun teardownVpnResources() {
        val tunService: Tun2SocksControl?
        val vpnFd: ParcelFileDescriptor?
        synchronized(resourceLock) {
            isRunning = false
            tunService = tun2SocksService
            tun2SocksService = null
            vpnFd = mInterface
            mInterface = null
        }

        tunService?.stopTun2Socks()
        RootLanSharing.stopClientSharing(this)
        CoreServiceManager.stopCoreLoop()

        if (vpnFd != null) {
            try {
                vpnFd.close()
                LogUtil.i(AppConfig.TAG, "StartCore-VPN: VPN interface closed")
            } catch (e: Exception) {
                LogUtil.e(AppConfig.TAG, "StartCore-VPN: Failed to close interface", e)
            }
        }
        NotificationManager.cancelNotification()
    }
}
