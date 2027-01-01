package tv.roam.client.service

import android.app.Service
import kotlinx.coroutines.Dispatchers
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class ManagedServiceLifecycleTest {

    @Test
    fun stopTearsDownWithoutWaitingForOnDestroy() {
        // A bound VpnService is not destroyed by stopSelf while the system binding remains;
        // teardown must therefore run from requestStop itself.
        val events = Collections.synchronizedList(mutableListOf<String>())
        val setupDone = CountDownLatch(1)
        val teardownCalled = CountDownLatch(1)

        val lifecycle = lifecycle(
            runSetupAttempt = {
                setupDone.countDown()
                true
            },
            teardownResources = {
                events.add("teardown")
                teardownCalled.countDown()
            },
            stopSelf = { events.add("stopSelf") },
        )

        assertEquals(Service.START_STICKY, lifecycle.onStartCommand())
        assertTrue(setupDone.await(5, TimeUnit.SECONDS))
        Thread.sleep(100)

        lifecycle.requestStop()

        assertTrue(teardownCalled.await(5, TimeUnit.SECONDS))
        assertEquals(listOf("stopSelf", "teardown"), events)
    }

    @Test
    fun repeatedStopAndDestroyTearDownOnceAndRejectLateStarts() {
        val events = Collections.synchronizedList(mutableListOf<String>())
        val setupCalls = AtomicInteger(0)

        val lifecycle = lifecycle(
            runSetupAttempt = {
                setupCalls.incrementAndGet()
                true
            },
            teardownResources = { events.add("teardown") },
            stopSelf = { events.add("stopSelf") },
        )

        assertEquals(Service.START_STICKY, lifecycle.onStartCommand())
        waitUntil { setupCalls.get() == 1 }
        Thread.sleep(100)

        lifecycle.requestStop()
        lifecycle.requestStop()
        lifecycle.onDestroy()
        lifecycle.requestStop()
        lifecycle.onDestroy()
        waitUntil { events.count { it == "teardown" } == 1 }
        Thread.sleep(100)

        assertEquals(1, events.count { it == "teardown" })
        assertEquals(1, setupCalls.get())
        assertEquals(Service.START_NOT_STICKY, lifecycle.onStartCommand())
    }

    @Test
    fun stopWhileSetupIsInFlightTearsDownOnlyAfterSetupExits() {
        val setupEntered = CountDownLatch(1)
        val releaseSetup = CountDownLatch(1)
        val teardownCalled = CountDownLatch(1)
        val setupFinished = AtomicBoolean(false)
        val events = Collections.synchronizedList(mutableListOf<String>())

        val lifecycle = lifecycle(
            runSetupAttempt = {
                events.add("setupStart")
                setupEntered.countDown()
                assertTrue(releaseSetup.await(5, TimeUnit.SECONDS))
                setupFinished.set(true)
                events.add("setupExit")
                true
            },
            teardownResources = {
                events.add("teardown")
                teardownCalled.countDown()
            },
            stopSelf = { events.add("stopSelf") },
        )

        assertEquals(Service.START_STICKY, lifecycle.onStartCommand())
        assertTrue(setupEntered.await(5, TimeUnit.SECONDS))

        lifecycle.requestStop()
        Thread.sleep(100)
        assertFalse(teardownCalled.await(50, TimeUnit.MILLISECONDS))
        assertFalse(setupFinished.get())
        assertTrue(events.contains("stopSelf"))

        releaseSetup.countDown()
        assertTrue(teardownCalled.await(5, TimeUnit.SECONDS))

        val teardownIndex = events.indexOf("teardown")
        val setupExitIndex = events.indexOf("setupExit")
        assertTrue(setupExitIndex in 0 until teardownIndex, "events=$events")
    }

    private fun lifecycle(
        runSetupAttempt: () -> Boolean,
        teardownResources: () -> Unit,
        stopSelf: () -> Unit,
    ) = ManagedServiceLifecycle(
        modeLabel = "VPN",
        ioDispatcher = Dispatchers.IO,
        ensureForeground = {},
        isActiveRunning = { false },
        runSetupAttempt = runSetupAttempt,
        teardownResources = teardownResources,
        stopSelf = stopSelf,
        logInfo = {},
        logWarn = {},
        logError = { _, _ -> },
    )

    private fun waitUntil(predicate: () -> Boolean) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (!predicate()) {
            if (System.nanoTime() > deadline) error("condition not met in time")
            Thread.sleep(10)
        }
    }
}
