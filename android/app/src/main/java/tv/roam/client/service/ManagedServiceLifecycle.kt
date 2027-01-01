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
 * Coordinates [CoreVpnService] and [CoreProxyOnlyService] start/stop transitions off the
 * main thread while preserving foreground-first entry, idempotent duplicate/Always-On
 * starts, setup rollback, and once-only teardown invariants.
 */
internal class ManagedServiceLifecycle(
    private val modeLabel: String,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val teardownTimeoutMs: Long = SETUP_TEARDOWN_TIMEOUT_MS,
    private val ensureForeground: () -> Unit,
    private val isActiveRunning: () -> Boolean,
    private val runSetupAttempt: () -> Boolean,
    private val teardownResources: () -> Unit,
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

    fun onStartCommand(systemRestart: Boolean = false): Int {
        ensureForeground()
        logInfo("StartCore-$modeLabel: mode=$modeLabel phase=start operation=command received systemRestart=$systemRestart")

        synchronized(stateLock) {
            if (isStopping) {
                logWarn("StartCore-$modeLabel: mode=$modeLabel phase=start operation=ignore start while stopping")
                return Service.START_NOT_STICKY
            }

            if (setupJob?.isActive == true) {
                logInfo("StartCore-$modeLabel: mode=$modeLabel phase=start operation=setup already in progress")
                return Service.START_STICKY
            }

            if (isActiveRunning()) {
                logInfo("StartCore-$modeLabel: mode=$modeLabel phase=start operation=already running idempotent no-op")
                return Service.START_STICKY
            }

            setupJob = serviceScope.launch {
                executeSetup()
            }
        }

        return Service.START_STICKY
    }

    fun requestStop() {
        val setupToJoin: Job?
        val shouldTeardown: Boolean
        synchronized(stateLock) {
            // Mark stopping first so a late start command is rejected and the setup
            // coroutine sees the cancellation as soon as its blocking work returns.
            shouldTeardown = !isStopping
            isStopping = true
            setupToJoin = setupJob
            setupJob?.cancel()
        }
        // Stop the started state before releasing resources (required by VpnService so
        // the system unbinds only after teardown). Bound services such as an active
        // VpnService are not destroyed by stopSelf alone, so teardown cannot wait for
        // onDestroy: join any in-flight setup, then release resources off the main thread.
        stopSelf()
        if (shouldTeardown) {
            serviceScope.launch {
                setupToJoin?.join()
                teardownOnce()
            }
        }
    }

    fun onDestroy() {
        synchronized(stateLock) {
            isStopping = true
        }
        // Bound the teardown join so an in-flight setup finishes or cancels before
        // VPN/core resources are closed, preventing leaked TUN FDs or traffic leaks
        // without blocking the main thread indefinitely.
        runBlocking {
            withTimeoutOrNull(teardownTimeoutMs) {
                serviceJob.cancelAndJoin()
            }
        }
        teardownOnce()
    }

    private fun CoroutineScope.executeSetup() {
        try {
            if (!isActive || isStopping) return
            val started = runSetupAttempt()
            if (!started) {
                logError("StartCore-$modeLabel: mode=$modeLabel phase=setup operation=setup failed", null)
                stopOnSetupFailure()
            } else if (!isActive || isStopping) {
                logInfo("StartCore-$modeLabel: mode=$modeLabel phase=setup operation=cancelled after setup")
                stopOnSetupFailure()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logError("StartCore-$modeLabel: mode=$modeLabel phase=setup operation=setup threw", e)
            stopOnSetupFailure()
        }
    }

    private fun stopOnSetupFailure() {
        synchronized(stateLock) {
            if (isStopping) return
            isStopping = true
        }
        teardownOnce()
        stopSelf()
    }

    private fun teardownOnce() {
        if (hasTornDown.compareAndSet(false, true)) {
            teardownResources()
        }
    }

    companion object {
        internal const val SETUP_TEARDOWN_TIMEOUT_MS = 5_000L
    }
}
