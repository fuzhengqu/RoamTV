package tv.roam.client.feature.backup

import android.app.Application
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.viewModelScope
import com.tencent.mmkv.MMKV
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tv.roam.client.AppConfig
import tv.roam.client.R
import tv.roam.client.dto.entities.WebDavConfig
import tv.roam.client.handler.MmkvManager
import tv.roam.client.handler.SettingsChangeManager
import tv.roam.client.handler.SettingsManager
import tv.roam.client.handler.WebDavManager
import tv.roam.client.mvvm.BaseViewModel
import tv.roam.client.util.LogUtil
import tv.roam.client.util.ZipUtil

internal data class BackupUiState(
    val webDavConfig: WebDavConfig? = null,
    val isBusy: Boolean = false,
    @StringRes val messageRes: Int? = null,
    val message: String? = null,
    val shareFilePath: String? = null,
    val restored: Boolean = false,
)

internal sealed interface BackupAction {
    data object Load : BackupAction
    data class SaveWebDav(val config: WebDavConfig) : BackupAction
    data class BackupLocal(val targetUri: Uri) : BackupAction
    data object BackupWebDav : BackupAction
    data object Share : BackupAction
    data class RestoreLocal(val sourceUri: Uri) : BackupAction
    data object RestoreWebDav : BackupAction
    data object CleanupProfiles : BackupAction
    data object ConsumeMessage : BackupAction
    data object ConsumeShare : BackupAction
    data object ConsumeRestore : BackupAction
}

class BackupViewModel(application: Application) : BaseViewModel(application) {

    private val _uiState = MutableStateFlow(BackupUiState())
    internal val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) { cleanupSharedBackups() }
        onAction(BackupAction.Load)
    }

    override fun onCleared() {
        cleanupSharedBackups()
        super.onCleared()
    }

    internal fun onAction(action: BackupAction) {
        when (action) {
            BackupAction.Load -> load()
            is BackupAction.SaveWebDav -> saveWebDav(action.config)
            is BackupAction.BackupLocal -> backupLocal(action.targetUri)
            BackupAction.BackupWebDav -> backupWebDav()
            BackupAction.Share -> share()
            is BackupAction.RestoreLocal -> restoreLocal(action.sourceUri)
            BackupAction.RestoreWebDav -> restoreWebDav()
            BackupAction.CleanupProfiles -> cleanupProfiles()
            BackupAction.ConsumeMessage -> _uiState.value =
                _uiState.value.copy(messageRes = null, message = null)
            BackupAction.ConsumeShare -> _uiState.value = _uiState.value.copy(shareFilePath = null)
            BackupAction.ConsumeRestore -> _uiState.value = _uiState.value.copy(restored = false)
        }
    }

    private fun load() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.value = _uiState.value.copy(
                webDavConfig = MmkvManager.decodeWebDavConfig(),
            )
        }
    }

    private fun saveWebDav(config: WebDavConfig) {
        viewModelScope.launch {
            try {
                val saved = withContext(Dispatchers.IO) { MmkvManager.encodeWebDavConfig(config) }
                if (saved) {
                    _uiState.value = _uiState.value.copy(
                        webDavConfig = config,
                        messageRes = R.string.toast_success,
                    )
                } else {
                    LogUtil.e(AppConfig.TAG, "WebDAV configuration write rejected")
                    _uiState.value = _uiState.value.copy(messageRes = R.string.toast_failure)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LogUtil.e(AppConfig.TAG, "Failed to save WebDAV configuration", e)
                _uiState.value = _uiState.value.copy(messageRes = R.string.toast_failure)
            }
        }
    }

    private fun backupLocal(targetUri: Uri) {
        if (_uiState.value.isBusy) return
        _uiState.value = _uiState.value.copy(isBusy = true)
        viewModelScope.launch(Dispatchers.IO) {
            var zipFile: File? = null
            try {
                val result = backupConfigurationToCache()
                if (!result.first) {
                    _uiState.value = _uiState.value.copy(
                        isBusy = false,
                        messageRes = R.string.toast_failure,
                    )
                    return@launch
                }
                zipFile = File(result.second)
                val output = app.contentResolver.openOutputStream(targetUri)
                    ?: throw IllegalStateException("No output stream")
                output.use { target ->
                    zipFile.inputStream().use { input -> input.copyTo(target) }
                }
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    messageRes = R.string.toast_success,
                )
            } catch (e: Exception) {
                LogUtil.e(AppConfig.TAG, "Failed to export backup", e)
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    messageRes = R.string.toast_failure,
                )
            } finally {
                zipFile?.delete()
            }
        }
    }

    private fun backupWebDav() {
        val config = _uiState.value.webDavConfig
        if (config == null || config.baseUrl.isEmpty()) {
            _uiState.value = _uiState.value.copy(messageRes = R.string.title_webdav_config_setting_unknown)
            return
        }
        if (_uiState.value.isBusy) return
        _uiState.value = _uiState.value.copy(isBusy = true)
        viewModelScope.launch(Dispatchers.IO) {
            var tempFile: File? = null
            try {
                val result = backupConfigurationToCache()
                if (!result.first) {
                    _uiState.value = _uiState.value.copy(
                        isBusy = false,
                        messageRes = R.string.toast_failure,
                    )
                    return@launch
                }
                tempFile = File(result.second)
                WebDavManager.init(config)
                val ok = WebDavManager.uploadFile(tempFile, AppConfig.WEBDAV_BACKUP_FILE_NAME)
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    messageRes = if (ok) R.string.toast_success else R.string.toast_failure,
                )
            } catch (e: Exception) {
                LogUtil.e(AppConfig.TAG, "WebDAV backup error", e)
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    messageRes = R.string.toast_failure,
                )
            } finally {
                tempFile?.delete()
            }
        }
    }

    private fun share() {
        if (_uiState.value.isBusy) return
        _uiState.value = _uiState.value.copy(isBusy = true)
        viewModelScope.launch(Dispatchers.IO) {
            cleanupSharedBackups()
            val result = backupConfigurationToCache(File(app.cacheDir, SHARE_BACKUP_DIR))
            _uiState.value = _uiState.value.copy(
                isBusy = false,
                shareFilePath = if (result.first) result.second else null,
                messageRes = if (result.first) null else R.string.toast_failure,
            )
        }
    }

    private fun restoreLocal(sourceUri: Uri) {
        if (_uiState.value.isBusy) return
        _uiState.value = _uiState.value.copy(isBusy = true)
        viewModelScope.launch(Dispatchers.IO) {
            val temp = File(app.cacheDir, "restore_upload_${System.currentTimeMillis()}.zip")
            try {
                val input = app.contentResolver.openInputStream(sourceUri)
                    ?: throw IllegalStateException("No input stream")
                input.use { source ->
                    temp.outputStream().use { target -> source.copyTo(target) }
                }
                finishRestore(temp)
            } catch (e: Exception) {
                LogUtil.e(AppConfig.TAG, "Error during file restore", e)
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    messageRes = R.string.toast_failure,
                )
            } finally {
                temp.delete()
            }
        }
    }

    private fun restoreWebDav() {
        val config = _uiState.value.webDavConfig
        if (config == null || config.baseUrl.isEmpty()) {
            _uiState.value = _uiState.value.copy(messageRes = R.string.title_webdav_config_setting_unknown)
            return
        }
        if (_uiState.value.isBusy) return
        _uiState.value = _uiState.value.copy(isBusy = true)
        viewModelScope.launch(Dispatchers.IO) {
            var target: File? = null
            try {
                target = File(app.cacheDir, "download_${System.currentTimeMillis()}.zip")
                WebDavManager.init(config)
                val ok = WebDavManager.downloadFile(AppConfig.WEBDAV_BACKUP_FILE_NAME, target)
                if (!ok) {
                    _uiState.value = _uiState.value.copy(
                        isBusy = false,
                        messageRes = R.string.toast_failure,
                    )
                    return@launch
                }
                finishRestore(target)
            } catch (e: Exception) {
                LogUtil.e(AppConfig.TAG, "WebDAV download error", e)
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    messageRes = R.string.toast_failure,
                )
            } finally {
                target?.delete()
            }
        }
    }

    private suspend fun finishRestore(zipFile: File) {
        val success = performRestore(zipFile)
        if (success) {
            SettingsManager.initApp(app)
        }
        _uiState.value = _uiState.value.copy(
            isBusy = false,
            messageRes = if (success) R.string.toast_success else R.string.toast_failure,
            restored = success,
        )
    }

    private fun cleanupProfiles() {
        if (_uiState.value.isBusy) return
        _uiState.value = _uiState.value.copy(isBusy = true)
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val removed = MmkvManager.removeOrphanedServerProfiles()
                _uiState.value = if (removed == null) {
                    _uiState.value.copy(
                        isBusy = false,
                        messageRes = R.string.toast_profile_storage_cleanup_skipped,
                    )
                } else {
                    _uiState.value.copy(
                        isBusy = false,
                        message = getString(R.string.toast_profile_storage_cleanup, removed),
                    )
                }
            } catch (e: Exception) {
                LogUtil.e(AppConfig.TAG, "Failed to clean up profile storage", e)
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    messageRes = R.string.toast_failure,
                )
            }
        }
    }

    private fun backupConfigurationToCache(targetDir: File = app.cacheDir): Pair<Boolean, String> {
        if (!targetDir.exists()) targetDir.mkdirs()
        val appName = getString(R.string.app_name)
        val dateFormatted = SimpleDateFormat(
            "yyyy-MM-dd-HH-mm-ss",
            Locale.getDefault()
        ).format(System.currentTimeMillis())
        val folderName = "${appName}_$dateFormatted"
        val backupDir = File(targetDir, folderName)
        val outputZipFilePath = File(targetDir, "$folderName.zip").absolutePath

        val count = MMKV.backupAllToDirectory(backupDir.absolutePath)
        if (count <= 0) {
            backupDir.deleteRecursively()
            return Pair(false, "")
        }

        return if (ZipUtil.zipFromFolder(backupDir.absolutePath, outputZipFilePath)) {
            backupDir.deleteRecursively()
            Pair(true, outputZipFilePath)
        } else {
            backupDir.deleteRecursively()
            Pair(false, "")
        }
    }

    private fun cleanupSharedBackups() {
        runCatching {
            val shareDir = File(app.cacheDir, SHARE_BACKUP_DIR)
            if (shareDir.exists()) {
                shareDir.deleteRecursively()
            }
            val appNamePrefix = "${getString(R.string.app_name)}_"
            app.cacheDir.listFiles()?.forEach { file ->
                if (file.isFile && file.name.startsWith(appNamePrefix) && file.name.endsWith(".zip")) {
                    file.delete()
                }
            }
        }
    }

    private companion object {
        const val SHARE_BACKUP_DIR = "share"
    }

    private suspend fun performRestore(zipFile: File): Boolean {
        val backupDir = File(app.cacheDir, "restore_${System.nanoTime()}")
        try {
            if (!ZipUtil.unzipToFolder(zipFile, backupDir.absolutePath)) {
                return false
            }
            if (MMKV.restoreAllFromDirectory(backupDir.absolutePath) <= 0) {
                return false
            }
            _uiState.value = _uiState.value.copy(
                webDavConfig = MmkvManager.decodeWebDavConfig(),
            )
            SettingsChangeManager.makeSetupGroupTab()
            SettingsChangeManager.makeRestartService()
            return true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LogUtil.e(AppConfig.TAG, "Failed to restore backup", e)
            return false
        } finally {
            backupDir.deleteRecursively()
        }
    }
}
