package tv.roam.client.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import tv.roam.client.AppConfig
import tv.roam.client.contracts.ServiceControl
import tv.roam.client.core.CoreServiceManager
import tv.roam.client.handler.AppLocaleManager
import tv.roam.client.handler.NotificationManager
import tv.roam.client.root.RootProxyManager
import tv.roam.client.util.LogUtil
import java.lang.ref.SoftReference

/**
 * Foreground service for the root (system-wide) run modes. Unlike [CoreVpnService] it
 * does not use Android VpnService — traffic is routed by iptables instead
 * (see [RootProxyManager]).
 *
 * The foreground notification is posted on the main thread first, then the in-process core
 * and root routing rules are started sequentially off the main thread. On teardown the rules
 * are removed before the core stops.
 */
class CoreRootService : Service(), ServiceControl {

    private val lifecycle = RootServiceLifecycle(
        ensureForeground = { NotificationManager.ensureForeground() },
        isCoreRunning = { CoreServiceManager.isRunning() },
        startCoreLoop = { CoreServiceManager.startCoreLoop(null) },
        startRootProxy = { RootProxyManager.start(this) },
        stopRootProxy = { RootProxyManager.stop(this) },
        stopCoreLoop = { CoreServiceManager.stopCoreLoop() },
        stopSelf = { stopSelf() },
    )

    override fun onCreate() {
        super.onCreate()
        LogUtil.i(AppConfig.TAG, "StartCore-Root: Service created")
        CoreServiceManager.serviceControl = SoftReference(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return lifecycle.onStartCommand()
    }

    override fun onDestroy() {
        super.onDestroy()
        lifecycle.onDestroy()
    }

    override fun getService(): Service = this

    override fun startService() {
        // do nothing
    }

    override fun stopService() {
        lifecycle.requestStop()
    }

    override fun vpnProtect(socket: Int): Boolean = true

    override fun onBind(intent: Intent?): IBinder? = null

    override fun attachBaseContext(newBase: Context?) {
        val context = newBase?.let(AppLocaleManager::localizedContext)
        super.attachBaseContext(context)
    }
}
