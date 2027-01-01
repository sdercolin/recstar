package repository.update

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runInterruptible
import util.Log
import util.appVersion
import util.parseJson
import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/**
 * Repository for application update.
 */
class UpdateRepository {
    private val client = HttpClient.newBuilder()
        .connectTimeout(Duration.ofMillis(TIMEOUT_MS))
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build()

    fun fetchUpdate(): Result<Update?> =
        runCatching {
            val request = HttpRequest.newBuilder(URI("$GITHUB_API_ROOT/releases"))
                .header("Accept", "application/vnd.github.v3+json")
                .timeout(Duration.ofMillis(TIMEOUT_MS))
                .build()
            val response = client.send(request, HttpResponse.BodyHandlers.ofString())
            checkStatus(response)
            val currentVersion = requireNotNull(Version.from(appVersion)) { "Invalid app version $appVersion" }
            val suffix = Update.currentAssetSuffix ?: return@runCatching null
            Update.from(response.body().parseJson<List<Release>>(), currentVersion, suffix)
        }.onFailure { if (it !is CancellationException) Log.e(it) }

    suspend fun downloadUpdate(
        file: File,
        url: String,
        onProgress: (Float) -> Unit,
    ): Result<Unit> =
        runCatching {
            // Blocking send and read calls of java.net.http respond to thread interruption, which makes them cancellable.
            runInterruptible {
                val request = HttpRequest.newBuilder(URI(url)).build()
                val response = client.send(request, HttpResponse.BodyHandlers.ofInputStream())
                response.body().use { input ->
                    checkStatus(response)
                    val contentLength = response.headers().firstValueAsLong("Content-Length").orElse(-1)
                    if (file.exists()) {
                        if (file.length() == contentLength) {
                            onProgress(1f)
                            return@runInterruptible
                        }
                        Log.d("Deleting outdated update file: ${file.absolutePath}")
                        file.delete()
                    }
                    file.outputStream().use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        var written = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            written += read
                            if (contentLength > 0) onProgress(written.toFloat() / contentLength)
                        }
                    }
                }
            }
        }

    private fun checkStatus(response: HttpResponse<*>) {
        check(response.statusCode() in 200..299) { "Unexpected status ${response.statusCode()}" }
    }

    private companion object {
        const val GITHUB_API_ROOT = "https://api.github.com/repos/sdercolin/recstar"
        const val TIMEOUT_MS = 5000L
    }
}
