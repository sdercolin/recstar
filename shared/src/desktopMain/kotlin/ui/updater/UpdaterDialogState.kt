package ui.updater

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import io.Paths
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import repository.AppRecordRepository
import repository.update.Update
import repository.update.UpdateRepository
import ui.string.*
import java.awt.Desktop
import java.io.File

class UpdaterDialogState(
    val update: Update,
    private val scope: CoroutineScope,
    private val appRecordRepository: AppRecordRepository,
    private val onError: (Throwable) -> Unit,
    private val finish: () -> Unit,
) {
    private val repository = UpdateRepository()
    private var downloadJob: Job? = null

    var downloadDirectory: File by mutableStateOf(
        appRecordRepository.value.updateDownloadDirectory?.let(::File) ?: defaultDownloadDirectory,
    )
        private set

    private val downloadFile: File get() = File(downloadDirectory, update.fileName)

    var isDownloading: Boolean by mutableStateOf(false)
        private set

    var progress: Float by mutableStateOf(0f)
        private set

    val isDownloadPositionValid: Boolean get() = downloadDirectory.isDirectory

    var isShowingChoosingDownloadPositionDialog: Boolean by mutableStateOf(false)
        private set

    @Composable
    fun getDiffSummary(
        textColor: Color,
        linkColor: Color,
    ): Pair<AnnotatedString, String> {
        val tag = "link"
        val text = buildAnnotatedString {
            for (summary in update.diff) {
                if (length > 0) append("\n\n")
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = textColor)) {
                    append(summary.version.toString())
                }
                withStyle(SpanStyle(color = textColor)) {
                    append(" (${summary.date})  ")
                }
                pushStringAnnotation(tag = tag, annotation = summary.pageUrl)
                withStyle(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)) {
                    append(string(Strings.UpdaterDialogSummaryDetailsLink))
                }
                pop()
            }
        }
        return text to tag
    }

    fun cancel() {
        scope.launch {
            downloadJob?.takeIf { it.isActive }?.let {
                it.cancelAndJoin()
                downloadFile.delete()
            }
            finish()
        }
    }

    fun cancelIgnored() {
        appRecordRepository.update { copy(ignoredUpdateVersions = ignoredUpdateVersions + update.version.toString()) }
        cancel()
    }

    fun startDownload() {
        if (downloadJob != null) return
        isDownloading = true
        downloadJob = scope.launch(Dispatchers.IO) {
            repository.downloadUpdate(downloadFile, update.assetUrl, onProgress = { progress = it })
                .onFailure {
                    downloadFile.delete()
                    if (it !is CancellationException) {
                        isDownloading = false
                        downloadJob = null
                        progress = 0f
                        onError(it)
                    }
                    return@launch
                }
            runCatching { Desktop.getDesktop().open(downloadDirectory) }.onFailure(onError)
            finish()
        }
    }

    fun openChooseDownloadPositionDialog() {
        isShowingChoosingDownloadPositionDialog = true
    }

    fun handleChoosingDownloadPositionDialogResult(
        parent: String?,
        name: String?,
    ) {
        isShowingChoosingDownloadPositionDialog = false
        if (parent == null || name == null) return
        // The AWT dialog used on Linux can only pick files, so fall back to the picked file's folder.
        val file = File(parent, name).let { if (it.isDirectory) it else it.parentFile }
        if (file != null && file.isDirectory) {
            downloadDirectory = file
            appRecordRepository.update { copy(updateDownloadDirectory = file.absolutePath) }
        }
    }

    private companion object {
        val defaultDownloadDirectory: File
            get() = Paths.home.resolve("Downloads").takeIf { it.isDirectory } ?: Paths.home
    }
}
