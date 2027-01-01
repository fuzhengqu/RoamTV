package tv.roam.client.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import tv.roam.client.AppConfig
import tv.roam.client.R
import tv.roam.client.core.CoreNativeManager
import tv.roam.client.dto.RealPingEvent
import tv.roam.client.dto.SubscriptionUpdateMessage
import tv.roam.client.dto.entities.SubscriptionCache
import tv.roam.client.enums.NotificationChannelType
import tv.roam.client.extension.serializable
import tv.roam.client.handler.AngConfigManager
import tv.roam.client.handler.AppLocaleManager
import tv.roam.client.handler.MmkvManager
import tv.roam.client.helper.MessageHelper
import tv.roam.client.helper.NotificationHelper
import tv.roam.client.util.LogUtil
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger

class SubscriptionUpdateService : Service() {

    override fun attachBaseContext(newBase: Context?) {
        super.attachBaseContext(newBase?.let(AppLocaleManager::localizedContext))
    }

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)

    private val runningTasks = AtomicInteger(0)

    // manage active batch workers so each batch is independent and cancellable
    private val activeWorkers = Collections.synchronizedList(mutableListOf<RealPingWorkerService>())

    private val updateSemaphore = Semaphore(2)

    override fun onCreate() {
        super.onCreate()
        CoreNativeManager.initCoreEnv(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        LogUtil.i(AppConfig.TAG, "SubscriptionUpdateService is being destroyed")
        cancelAllWorkers()
        serviceJob.cancel()
        NotificationHelper.stopForeground(this)
        NotificationHelper.cancel(NotificationChannelType.SUBSCRIPTION_UPDATE, this)
        super.onDestroy()
    }

    private fun cancelAllWorkers() {
        val snapshot = synchronized(activeWorkers) {
            ArrayList(activeWorkers).also { activeWorkers.clear() }
        }
        snapshot.forEach { it.cancel() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        NotificationHelper.startForeground(
            this,
            NotificationChannelType.SUBSCRIPTION_UPDATE,
            getString(R.string.title_pref_auto_update_subscription),
            getString(R.string.app_name)
        )
        val message = intent?.serializable<SubscriptionUpdateMessage>("content")
        if (message == null) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        when (message.key) {
            AppConfig.MSG_SUB_UPDATE_START -> handleUpdateStart(message)
            AppConfig.MSG_SUB_UPDATE_CANCEL -> {
                cancelAllWorkers()
                serviceJob.cancelChildren()
                runningTasks.set(0)
                MessageHelper.sendMsg2UI(this, AppConfig.MSG_SUB_UPDATE_FINISH, "")
                NotificationHelper.stopForeground(this)
                stopSelf()
            }

            else -> {
                NotificationHelper.stopForeground(this)
                stopSelf(startId)
            }
        }
        return START_NOT_STICKY
    }

    private fun handleUpdateStart(message: SubscriptionUpdateMessage) {
        LogUtil.i(AppConfig.TAG, "SubscriptionUpdateService starting update task for ${message.subIds.size} subscriptions")

        runningTasks.incrementAndGet()
        serviceScope.launch {
            updateSemaphore.withPermit {
                try {
                    message.subIds.forEach { subId ->
                        updateSingle(subId, message.forcedUpdate)
                    }
                } catch (e: Exception) {
                    LogUtil.e(AppConfig.TAG, "SubscriptionUpdateService update failed", e)
                } finally {
                    if (runningTasks.decrementAndGet() == 0 && activeWorkers.isEmpty()) {
                        MessageHelper.sendMsg2UI(this@SubscriptionUpdateService, AppConfig.MSG_SUB_UPDATE_FINISH, "")
                        NotificationHelper.stopForeground(this@SubscriptionUpdateService)
                        stopSelf()
                    }
                }
            }
        }
    }

    private suspend fun updateSingle(subId: String, forcedUpdate: Boolean) {
        val subItem = MmkvManager.decodeSubscription(subId) ?: return
        if (!subItem.enabled || subItem.url.isEmpty()) {
            return
        }

        val sub = SubscriptionCache(subId, subItem)

        LogUtil.i(AppConfig.TAG, "SubscriptionUpdateService: Updating ${subItem.remarks}")
        showNotification(
            context = this,
            titleResId = R.string.title_pref_auto_update_subscription,
            content = getString(R.string.subscription_update_updating, subItem.remarks)
        )

        if (forcedUpdate || MmkvManager.decodeSettingsBool(AppConfig.PREF_UPDATE_SUBSCRIPTION, false)) {
            AngConfigManager.updateConfigViaSub(sub)
        }

        if (MmkvManager.decodeSettingsBool(AppConfig.PREF_AUTO_TEST_AFTER_UPDATE_SUBSCRIPTION, false)) {
            testSubscriptionServers(sub)

            if (MmkvManager.decodeSettingsBool(AppConfig.PREF_AUTO_REMOVE_INVALID_AFTER_TEST, false)) {
                LogUtil.i(AppConfig.TAG, "SubscriptionUpdateService: removing invalid servers for ${subItem.remarks}")
                showNotification(
                    context = this,
                    titleResId = R.string.title_del_invalid_config,
                    content = subItem.remarks
                )
                AngConfigManager.removeInvalidServer(subId)
            }
            if (MmkvManager.decodeSettingsBool(AppConfig.PREF_AUTO_SORT_AFTER_TEST, false)) {
                LogUtil.i(AppConfig.TAG, "SubscriptionUpdateService: sorting servers for ${subItem.remarks}")
                showNotification(
                    context = this,
                    titleResId = R.string.title_sort_by_test_results,
                    content = subItem.remarks
                )
                AngConfigManager.sortByTestResultsForSub(subId)
            }
        }

        LogUtil.i(AppConfig.TAG, "SubscriptionUpdateService: Finished ${subItem.remarks}")
    }

    private suspend fun testSubscriptionServers(sub: SubscriptionCache) {
        val subId = sub.guid
        LogUtil.i(AppConfig.TAG, "SubscriptionUpdateService: starting test phase for ${sub.subscription.remarks}")
        showNotification(
            context = this,
            titleResId = R.string.title_real_ping_all_server,
            content = sub.subscription.remarks
        )

        val guids = MmkvManager.decodeServerList(subId)
        if (guids.isNotEmpty()) {
            val deferred = CompletableDeferred<Unit>()
            lateinit var worker: RealPingWorkerService
            worker = RealPingWorkerService(
                context = this,
                guids = guids,
                onEvent = { event ->
                    handleWorkerEvent(event, sub.subscription.remarks) {
                        activeWorkers.remove(worker)
                        deferred.complete(Unit)
                    }
                }
            )
            activeWorkers.add(worker)
            worker.start()
            deferred.await()
            LogUtil.i(AppConfig.TAG, "SubscriptionUpdateService: test phase finished for ${sub.subscription.remarks}")
        }
    }

    private fun handleWorkerEvent(event: RealPingEvent, remarks: String, onWorkerDone: () -> Unit) {
        when (event) {
            is RealPingEvent.Progress -> {
                val notificationText = getString(
                    R.string.subscription_update_progress,
                    event.text,
                    remarks
                )
                showNotification(
                    context = this,
                    titleResId = R.string.title_real_ping_all_server,
                    content = notificationText
                )
                LogUtil.i(AppConfig.TAG, "SubscriptionUpdateService: ${event.text} in $remarks")
            }

            is RealPingEvent.Result -> {
                MmkvManager.encodeServerTestDelayMillis(event.guid, event.delayMillis)
            }

            is RealPingEvent.Finish -> {
                onWorkerDone()
            }
        }
    }

    private fun showNotification(context: Context, titleResId: Int, content: String) {
        NotificationHelper.notify(
            NotificationChannelType.SUBSCRIPTION_UPDATE,
            context,
            context.getString(titleResId),
            content
        )
    }
}
