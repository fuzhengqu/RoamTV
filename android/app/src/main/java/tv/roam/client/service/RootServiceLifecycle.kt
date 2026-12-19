package tv.roam.client.service

import android.app.Service
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import tv.roam.client.AppConfig
import tv.roam.client.util.LogUtil
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Coordinates [CoreRootService] start/stop transitions and keeps core startup and root
 * routing setup off the main thread while preserving foreground-first and teardown invariants.
 */
internal class RootServiceLifecycle(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val teardownTimeoutMs: Long = SETUP_TEARDOWN_TIMEOUT_MS,
    private val ensureForeground: () -> Unit,
    private val isCoreRunning: () -> Boolean,
    private val startCoreLoop: () -> Boolean,
    private val startRootProxy: () -> Boolean,
    private val stopRootProxy: () -> Unit,
    private val stopCoreLoop: () -> Unit,
    private val stopSelf: () -> Unit,
    private val logInfo: (String) -> Unit = { LogUtil.i(AppConfig.TAG, it) },
    private val logWarn: (String) -> Unit = { LogUtil.w(AppConfig.TAG, it) },
    private val logError: (String, Throwable?) -> Unit = { message, error ->
        if (error != null) LogUtil.e(AppConfig.TAG, message, error) else LogUtil.e(AppConfig.TAG, message)
    },
) {
    private val stateLock = Any()
    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(serviceJob + ioDispatcher)
    private val hasTornDown = AtomicBoolean(false)

    @Volatile
    private var isStopping = false
    private var setupJob: Job? = null

    fun onStartCommand(): Int {
        ensureForeground()
        logInfo("StartCore-Root: mode=root phase=start operation=command received")

        synchronized(stateLock) {
            if (isStopping) {
                logWarn("StartCore-Root: mode=root phase=start operation=ignore start while stopping")
                return Service.START_NOT_STICKY
            }

            if (setupJob?.isActive == true) {
                logInfo("StartCore-Root: mode=root phase=start operation=setup already in progress")
                return Service.START_STICKY
            }

            if (isCoreRunning()) {
                logInfo("StartCore-Root: mode=root phase=start operation=core already running")
                return Service.START_STICKY
            }

            setupJob = serviceScope.launch {
                runSetup()
            }
        }

        return Service.START_STICKY
    }

    fun requestStop() {
        synchronized(stateLock) {
            isStopping = true
            setupJob?.cancel()
        }
        stopSelf()
    }

    fun onDestroy() {
        synchronized(stateLock) {
            isStopping = true
        }
        // Wait for any in-flight async setup to finish before tearing down. The rules are
        // installed off the main thread and can take seconds (the setup script waits for the
        // tun to appear); if a stop arrives during that window, teardown would run first and
        // the setup would then re-install the rules + tun pointing at a now-dead core,
        // blackholing all traffic until the next start/stop cycle clears it. Bound the wait
        // to avoid an ANR if su or setup hangs during traffic-leak-safe teardown.
        runBlocking {
            withTimeoutOrNull(teardownTimeoutMs) {
                serviceJob.cancelAndJoin()
            }
        }
        if (hasTornDown.compareAndSet(false, true)) {
            // Remove routing rules BEFORE stopping the core so traffic is never redirected
            // to a dead listener. Synchronous on purpose — leaving rules behind breaks the net.
            stopRootProxy()
            stopCoreLoop()
        }
    }

    private fun CoroutineScope.runSetup() {
        try {
            if (!isActive || isStopping) {
                return
            }

            if (!startCoreLoop()) {
                logError("StartCore-Root: mode=root phase=setup operation=startCoreLoop failed", null)
                stopOnSetupFailure()
                return
            }

            if (!isActive || isStopping) {
                logInfo("StartCore-Root: mode=root phase=setup operation=cancelled before root routing")
                return
            }

            if (!startRootProxy()) {
                logError("StartCore-Root: mode=root phase=setup operation=startRootProxy failed", null)
                stopOnSetupFailure()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logError("StartCore-Root: mode=root phase=setup operation=runSetup failed", e)
            stopOnSetupFailure()
        }
    }

    private fun stopOnSetupFailure() {
        synchronized(stateLock) {
            if (isStopping) {
                return
            }
            isStopping = true
        }
        stopSelf()
    }

    companion object {
        internal const val SETUP_TEARDOWN_TIMEOUT_MS = 10_000L
    }
}
