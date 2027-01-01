package tv.roam.client.util

import tv.roam.client.AppConfig
import tv.roam.client.AppConfig.LOOPBACK
import tv.roam.client.BuildConfig
import tv.roam.client.dto.UrlContentRequest
import okhttp3.Credentials
import okhttp3.Headers
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.IDN
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MalformedURLException
import java.net.Proxy
import java.net.URI
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

object HttpUtil {

    private const val MAX_REDIRECTS = 5
    private const val MAX_TEXT_RESPONSE_BYTES = 16 * 1024 * 1024
    private const val MAX_DOWNLOAD_FILE_BYTES = 256L * 1024 * 1024
    private const val STREAM_BUFFER_SIZE = 8192

    private val sharedClient: OkHttpClient = OkHttpClient()

    internal fun baseOkHttpClient(): OkHttpClient = sharedClient

    /**
     * Converts the domain part of a URL string to its IDN (Punycode, ASCII Compatible Encoding) format.
     *
     * For example, a URL like "https://例子.中国/path" will be converted to "https://xn--fsqu00a.xn--fiqs8s/path".
     *
     * @param str The URL string to convert (can contain non-ASCII characters in the domain).
     * @return The URL string with the domain part converted to ASCII-compatible (Punycode) format.
     */
    fun toIdnUrl(str: String): String {
        val url = URL(str)
        val host = url.host
        val asciiHost = IDN.toASCII(url.host, IDN.ALLOW_UNASSIGNED)
        if (host != asciiHost) {
            return str.replace(host, asciiHost)
        } else {
            return str
        }
    }

    /**
     * Converts a Unicode domain name to its IDN (Punycode, ASCII Compatible Encoding) format.
     * If the input is an IP address or already an ASCII domain, returns the original string.
     *
     * @param domain The domain string to convert (can include non-ASCII internationalized characters).
     * @return The domain in ASCII-compatible (Punycode) format, or the original string if input is an IP or already ASCII.
     */
    fun toIdnDomain(domain: String): String {
        // Return as is if it's a pure IP address (IPv4 or IPv6)
        if (Utils.isPureIpAddress(domain)) {
            return domain
        }

        // Return as is if already ASCII (English domain or already punycode)
        if (domain.all { it.code < 128 }) {
            return domain
        }

        // Otherwise, convert to ASCII using IDN
        return IDN.toASCII(domain, IDN.ALLOW_UNASSIGNED)
    }

    /**
     * Resolves a hostname to an IP address, returns original input if it's already an IP
     *
     * @param host The hostname or IP address to resolve
     * @param ipv6Preferred Whether to prefer IPv6 addresses, defaults to false
     * @return The resolved IP address or the original input (if it's already an IP or resolution fails)
     */
    fun resolveHostToIP(host: String, ipv6Preferred: Boolean = false): List<String>? {
        try {
            // If it's already an IP address, return it as a list
            if (Utils.isPureIpAddress(host)) {
                return null
            }

            // Get all IP addresses
            val addresses = InetAddress.getAllByName(host)
            if (addresses.isEmpty()) {
                return null
            }

            // Sort addresses based on preference
            val sortedAddresses = if (ipv6Preferred) {
                addresses.sortedWith(compareByDescending { it is Inet6Address })
            } else {
                addresses.sortedWith(compareBy { it is Inet6Address })
            }

            return sortedAddresses.mapNotNull { it.hostAddress }
        } catch (e: Exception) {
            LogUtil.e(AppConfig.TAG, "Failed to resolve host to IP", e)
            return null
        }
    }


    /**
     * Retrieves the content of a URL as a string.
     *
     * @param request The URL request parameters.
     * @return The content of the URL as a string, or null on failure.
     */
    fun getUrlContent(request: UrlContentRequest): String? {
        val initialUrl = request.url?.toHttpUrlOrNull() ?: return null
        return try {
            executeWithSafeRedirects(
                request = request,
                initialUrl = initialUrl,
                includeUserAgent = false,
                includeOriginAuthAndHeaders = false,
            ) { response ->
                if (!response.isSuccessful) {
                    LogUtil.w(AppConfig.TAG, "Failed to get URL content, code=${response.code}")
                    null
                } else {
                    response.body?.byteStream()?.use { stream ->
                        readBoundedText(stream, MAX_TEXT_RESPONSE_BYTES)
                    }
                }
            }
        } catch (e: Exception) {
            LogUtil.e(AppConfig.TAG, "Failed to get URL content", e)
            null
        }
    }

    /**
     * Retrieves the content of a URL as a string with a custom User-Agent header.
     *
     * @param request The URL request parameters.
     * @param onResponseHeaders Receives the headers of the successful response that produced the returned content.
     * @return The content of the URL as a string.
     * @throws IOException If an I/O error occurs.
     */
    @Throws(IOException::class)
    fun getUrlContentWithUserAgent(
        request: UrlContentRequest,
        onResponseHeaders: ((Headers) -> Unit)? = null
    ): String {
        val initialUrl = requireNotNull(request.url).toHttpUrl()
        return executeWithSafeRedirects(
            request = request,
            initialUrl = initialUrl,
            includeUserAgent = true,
            includeOriginAuthAndHeaders = true,
        ) { response ->
            if (!response.isSuccessful) {
                throw IOException("Request failed with status code ${response.code}")
            }
            onResponseHeaders?.invoke(response.headers)
            response.body?.byteStream()?.use { stream ->
                readBoundedText(stream, MAX_TEXT_RESPONSE_BYTES)
            } ?: ""
        }
    }

    private fun <T> executeWithSafeRedirects(
        request: UrlContentRequest,
        initialUrl: okhttp3.HttpUrl,
        includeUserAgent: Boolean,
        includeOriginAuthAndHeaders: Boolean,
        onFinalResponse: (okhttp3.Response) -> T,
    ): T {
        val client = buildOkHttpClient(
            timeout = request.timeout,
            httpPort = request.httpPort,
            proxyUsername = request.proxyUsername,
            proxyPassword = request.proxyPassword,
            followRedirects = false,
        )
        val headersMap = if (includeOriginAuthAndHeaders) {
            JsonUtil.parseHeadersToMap(request.requestHeaders)
        } else {
            emptyMap()
        }
        val finalUserAgent = if (request.userAgent.isNullOrBlank()) {
            "RoamTV/${BuildConfig.VERSION_NAME}"
        } else {
            request.userAgent
        }

        var currentRawUrl = initialUrl.toString()
        var currentUrl = initialUrl
        var redirects = 0

        while (redirects <= MAX_REDIRECTS) {
            val requestBuilder = Request.Builder()
                .url(currentUrl)
                .get()
                .header("Connection", "close")
            if (includeUserAgent) {
                requestBuilder.header("User-agent", finalUserAgent)
            }

            if (includeOriginAuthAndHeaders) {
                val sameOrigin = currentUrl.scheme == initialUrl.scheme &&
                    currentUrl.host == initialUrl.host &&
                    currentUrl.port == initialUrl.port
                if (sameOrigin) {
                    applyEmbeddedBasicAuthHeader(currentRawUrl, requestBuilder)
                    for ((key, value) in headersMap) {
                        LogUtil.d(AppConfig.TAG, "Adding custom header: $key")
                        try {
                            requestBuilder.header(key, value)
                        } catch (_: IllegalArgumentException) {
                        }
                    }
                }
            }

            if (request.httpPort != 0 && !request.proxyUsername.isNullOrBlank() && !request.proxyPassword.isNullOrBlank()) {
                requestBuilder.header("Proxy-Authorization", Credentials.basic(request.proxyUsername, request.proxyPassword))
            }

            client.newCall(requestBuilder.build()).execute().use { response ->
                if (response.isRedirect) {
                    if (redirects == MAX_REDIRECTS) {
                        throw IOException("Too many redirects")
                    }
                    val location = response.header("Location")
                    if (location.isNullOrEmpty()) {
                        throw IOException("Redirect location not found")
                    }
                    val nextRaw = resolveLocation(currentRawUrl, location)
                    val nextUrl = nextRaw?.toHttpUrlOrNull()
                        ?: throw IOException("Failed to resolve redirect location")
                    if (currentUrl.isHttps && !nextUrl.isHttps) {
                        throw IOException("HTTPS to HTTP redirect is not allowed")
                    }
                    currentRawUrl = nextRaw
                    currentUrl = nextUrl
                    redirects++
                } else {
                    return onFinalResponse(response)
                }
            }
        }
        throw IOException("Too many redirects")
    }

    internal fun readBoundedText(input: InputStream, maxBytes: Int): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(STREAM_BUFFER_SIZE)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) {
                throw IOException("Response body exceeds $maxBytes bytes limit")
            }
            output.write(buffer, 0, read)
        }
        return output.toString(StandardCharsets.UTF_8.name())
    }

    internal fun copyBoundedToFile(input: InputStream, targetFile: File, maxBytes: Long) {
        val parent = targetFile.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val tempFile = File(parent, "${targetFile.name}.${System.nanoTime()}.tmp")
        var succeeded = false
        try {
            tempFile.outputStream().use { output ->
                val buffer = ByteArray(STREAM_BUFFER_SIZE)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > maxBytes) {
                        throw IOException("Download exceeds $maxBytes bytes limit")
                    }
                    output.write(buffer, 0, read)
                }
                output.flush()
            }
            if (!tempFile.renameTo(targetFile)) {
                tempFile.inputStream().use { src ->
                    targetFile.outputStream().use { dst ->
                        src.copyTo(dst)
                    }
                }
                tempFile.delete()
            }
            succeeded = true
        } finally {
            if (!succeeded) {
                tempFile.delete()
            }
        }
    }

    private fun applyEmbeddedBasicAuthHeader(rawUrl: String, requestBuilder: Request.Builder) {
        val parsed = runCatching { URL(rawUrl) }.getOrNull() ?: return
        parsed.userInfo?.let { userInfo ->
            val colon = userInfo.indexOf(':')
            val user = runCatching {
                Utils.decodeURIComponent(if (colon >= 0) userInfo.substring(0, colon) else userInfo)
            }.getOrDefault(if (colon >= 0) userInfo.substring(0, colon) else userInfo)
            val pass = runCatching {
                Utils.decodeURIComponent(if (colon >= 0) userInfo.substring(colon + 1) else "")
            }.getOrDefault(if (colon >= 0) userInfo.substring(colon + 1) else "")
            requestBuilder.header("Authorization", Credentials.basic(user, pass))
        }
    }

    private fun buildOkHttpClient(
        timeout: Int,
        httpPort: Int,
        proxyUsername: String?,
        proxyPassword: String?,
        followRedirects: Boolean
    ): OkHttpClient {
        val builder = sharedClient.newBuilder()
            .connectTimeout(timeout.toLong(), TimeUnit.MILLISECONDS)
            .readTimeout(timeout.toLong(), TimeUnit.MILLISECONDS)
            .followRedirects(followRedirects)
            .followSslRedirects(followRedirects)

        if (httpPort != 0) {
            builder.proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress(LOOPBACK, httpPort)))
            if (!proxyUsername.isNullOrBlank() && !proxyPassword.isNullOrBlank()) {
                builder.proxyAuthenticator { _, response ->
                    if (response.request.header("Proxy-Authorization") != null) {
                        null
                    } else {
                        response.request.newBuilder()
                            .header("Proxy-Authorization", Credentials.basic(proxyUsername, proxyPassword))
                            .build()
                    }
                }
            }
        }

        return builder.build()
    }

    private fun resolveLocation(baseUrl: String, raw: String): String? {
        return try {
            val locUri = URI(raw)
            val baseUri = URI(baseUrl)
            val resolved = if (locUri.isAbsolute) locUri else baseUri.resolve(locUri)
            resolved.toURL().toString()
        } catch (_: Exception) {
            try {
                URL(raw).toString()
            } catch (_: MalformedURLException) {
                try {
                    URL(URL(baseUrl), raw).toString()
                } catch (_: MalformedURLException) {
                    null
                }
            }
        }
    }

    enum class DownloadResult { Success, NotFound, Failure }

    fun downloadToFile(
        request: UrlContentRequest,
        targetFile: File
    ): DownloadResult {
        val rawUrl = request.url ?: return DownloadResult.Failure
        val initialUrl = rawUrl.toHttpUrlOrNull() ?: return DownloadResult.Failure
        val safeLogUrl = LogUtil.redactUrl(rawUrl)

        return try {
            executeWithSafeRedirects(
                request = request,
                initialUrl = initialUrl,
                includeUserAgent = false,
                includeOriginAuthAndHeaders = false,
            ) { response ->
                if (!response.isSuccessful) {
                    LogUtil.w(AppConfig.TAG, "Failed to download file, code=${response.code}, url=$safeLogUrl")
                    if (response.code == 404) DownloadResult.NotFound else DownloadResult.Failure
                } else {
                    val body = response.body ?: return@executeWithSafeRedirects DownloadResult.Failure
                    body.byteStream().use { input ->
                        copyBoundedToFile(input, targetFile, MAX_DOWNLOAD_FILE_BYTES)
                    }
                    DownloadResult.Success
                }
            }
        } catch (e: Exception) {
            LogUtil.e(AppConfig.TAG, "Failed to download file: $safeLogUrl", e)
            DownloadResult.Failure
        }
    }
}
