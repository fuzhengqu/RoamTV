package tv.roam.client.handler

import tv.roam.client.AppConfig
import tv.roam.client.dto.entities.WebDavConfig
import tv.roam.client.util.HttpUtil
import tv.roam.client.util.LogUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.util.concurrent.TimeUnit

object WebDavManager {
    private const val MAX_BACKUP_DOWNLOAD_BYTES = 256L * 1024 * 1024

    private var cfg: WebDavConfig? = null
    private var client: OkHttpClient? = null

    /**
     * Initialize the WebDAV manager with a configuration and build an OkHttp client.
     *
     * @param config WebDavConfig containing baseUrl, credentials, remoteBasePath and timeoutSeconds.
     */
    fun init(config: WebDavConfig) {
        cfg = config
        client = HttpUtil.baseOkHttpClient().newBuilder()
            .connectTimeout(config.timeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(config.timeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(config.timeoutSeconds, TimeUnit.SECONDS)
            .callTimeout(config.timeoutSeconds, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    /**
     * Upload a local file to a remote file name under the configured remoteBasePath.
     * The provided `remoteFileName` should be a file name (e.g. "backup_ng.zip").
     * The method will attempt to create parent directories via MKCOL before PUT.
     *
     * @param localFile File to upload.
     * @param remoteFileName Remote file name relative to configured remoteBasePath.
     * @return true if upload succeeded (HTTP 2xx), false otherwise.
     */
    suspend fun uploadFile(localFile: File, remoteFileName: String): Boolean = withContext(Dispatchers.IO) {
        val remote = buildRemoteUrl(remoteFileName)
        val safeRemote = LogUtil.redactUrl(remote)
        try {
            val cl = client ?: return@withContext false
            if (remote.toHttpUrlOrNull() == null) {
                LogUtil.e(AppConfig.TAG, "WebDAV upload rejected invalid URL: $safeRemote")
                return@withContext false
            }

            // Ensure only relative remoteBasePath subdirectories under baseUrl exist
            ensureRemoteDirs()

            // Determine content type based on file extension
            val mediaType = when (localFile.extension.lowercase()) {
                "zip" -> "application/zip"
                "json" -> "application/json"
                "txt" -> "text/plain"
                else -> "application/octet-stream"
            }.toMediaTypeOrNull()

            val body = localFile.asRequestBody(mediaType)
            val req = applyAuth(Request.Builder().url(remote).put(body)).build()
            cl.newCall(req).execute().use { resp ->
                val success = resp.isSuccessful
                if (success) {
                    LogUtil.i(AppConfig.TAG, "WebDAV upload success: $safeRemote")
                } else {
                    LogUtil.e(AppConfig.TAG, "WebDAV upload failed: $safeRemote (HTTP ${resp.code})")
                }
                return@withContext success
            }
        } catch (e: Exception) {
            LogUtil.e(AppConfig.TAG, "WebDAV upload exception: $safeRemote", e)
            return@withContext false
        }
    }

    /**
     * Download a remote file (relative to configured remoteBasePath) into a local file.
     *
     * @param remoteFileName Remote file name relative to configured remoteBasePath.
     * @param destFile Local destination file to write to.
     * @return true if download and write succeeded, false otherwise.
     */
    suspend fun downloadFile(remoteFileName: String, destFile: File): Boolean = withContext(Dispatchers.IO) {
        val remote = buildRemoteUrl(remoteFileName)
        val safeRemote = LogUtil.redactUrl(remote)
        try {
            val cl = client ?: return@withContext false
            if (remote.toHttpUrlOrNull() == null) {
                LogUtil.e(AppConfig.TAG, "WebDAV download rejected invalid URL: $safeRemote")
                return@withContext false
            }
            val req = applyAuth(Request.Builder().url(remote).get()).build()
            cl.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    LogUtil.e(AppConfig.TAG, "WebDAV download failed: $safeRemote (HTTP ${resp.code})")
                    return@withContext false
                }

                resp.body.byteStream().use { input ->
                    HttpUtil.copyBoundedToFile(input, destFile, MAX_BACKUP_DOWNLOAD_BYTES)
                }

                LogUtil.i(AppConfig.TAG, "WebDAV download success: $safeRemote")
                return@withContext true
            }
        } catch (e: Exception) {
            LogUtil.e(AppConfig.TAG, "WebDAV download exception: $safeRemote", e)
            return@withContext false
        }
    }

    /**
     * Build a full remote URL by combining the configured base URL, the configured
     * remote base path and a file name provided by the caller.
     *
     * Example: baseUrl="https://example.com/remote.php/dav", remoteBasePath="backups",
     * remoteFileName="backup_ng.zip" => "https://example.com/remote.php/dav/backups/backup_ng.zip"
     *
     * @param remoteFileName A file name relative to the configured remoteBasePath (no leading slash required).
     * @return Full URL string used for HTTP operations.
     */
    private fun buildRemoteUrl(remoteFileName: String): String {
        val base = cfg?.baseUrl?.trimEnd('/') ?: ""
        // Use configured remoteBasePath when not empty; otherwise fallback to AppConfig.WEBDAV_BACKUP_DIR
        val basePathConfigured = cfg?.remoteBasePath?.trim('/')?.takeIf { it.isNotEmpty() }
        val basePath = basePathConfigured ?: AppConfig.WEBDAV_BACKUP_DIR
        val rel = remoteFileName.trimStart('/')
        return if (basePath.isEmpty()) "$base/$rel" else "$base/$basePath/$rel"
    }

    /**
     * Computes incremental MKCOL URLs only for relative segments under [baseUrl],
     * never sending MKCOL against root server paths such as `/dav` or `/remote.php`.
     */
    internal fun buildRelativeDirUrls(baseUrl: String, remoteBasePath: String?): List<String> {
        val normalizedBase = baseUrl.trim().trimEnd('/')
        val baseHttpUrl = normalizedBase.toHttpUrlOrNull() ?: return emptyList()
        val effectiveBasePath = remoteBasePath?.trim('/')?.takeIf { it.isNotEmpty() }
            ?: AppConfig.WEBDAV_BACKUP_DIR
        val segments = effectiveBasePath.split('/').filter { it.isNotBlank() && it != "." && it != ".." }
        if (segments.isEmpty()) return emptyList()

        val result = ArrayList<String>(segments.size)
        val builder = baseHttpUrl.newBuilder()
        for (segment in segments) {
            builder.addPathSegment(segment)
            result.add(builder.build().toString())
        }
        return result
    }

    /**
     * Apply HTTP Basic authentication headers to the given request builder when
     * username is configured in `cfg`.
     *
     * @param builder OkHttp Request.Builder to modify.
     * @return The same builder instance with Authorization header applied if credentials exist.
     */
    private fun applyAuth(builder: Request.Builder): Request.Builder {
        val username = cfg?.username
        val password = cfg?.password
        if (!username.isNullOrEmpty()) {
            builder.header("Authorization", Credentials.basic(username, password ?: ""))
        }
        return builder
    }

    /**
     * Ensure that each relative directory segment under baseUrl exists on the
     * WebDAV server. This issues MKCOL requests in a best-effort manner and
     * ignores errors for segments that already exist.
     */
    private fun ensureRemoteDirs() {
        try {
            val cl = client ?: return
            val config = cfg ?: return
            val dirUrls = buildRelativeDirUrls(config.baseUrl, config.remoteBasePath)
            for (mkUrl in dirUrls) {
                try {
                    val req = applyAuth(Request.Builder().url(mkUrl).method("MKCOL", null)).build()
                    cl.newCall(req).execute().use { resp ->
                        // 201 Created or 405 Method Not Allowed (already exists) are acceptable
                        if (resp.code != 201 && resp.code != 405 && resp.code != 409) {
                            LogUtil.w(AppConfig.TAG, "WebDAV MKCOL ${LogUtil.redactUrl(mkUrl)} returned ${resp.code}")
                        }
                    }
                } catch (_: Exception) {
                    // best-effort, continue
                }
            }
        } catch (e: Exception) {
            LogUtil.e(AppConfig.TAG, "WebDAV ensureRemoteDirs error", e)
        }
    }
}