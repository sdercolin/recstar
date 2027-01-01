package ui.updater

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Button
import androidx.compose.material.LinearProgressIndicator
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.rememberDialogState
import repository.AppRecordRepository
import repository.update.Update
import ui.common.OpenFileDialog
import ui.common.OpenFileDialogRequest
import ui.string.*
import ui.style.AppTheme
import util.Log
import util.appVersion
import java.awt.Desktop
import java.net.URI

@Composable
private fun rememberUpdaterDialogState(
    update: Update,
    appRecordRepository: AppRecordRepository,
    onError: (Throwable) -> Unit,
    finish: () -> Unit,
): UpdaterDialogState {
    val scope = rememberCoroutineScope()
    return remember(update) {
        UpdaterDialogState(update, scope, appRecordRepository, onError, finish)
    }
}

@Composable
fun UpdaterDialog(
    isDarkMode: Boolean,
    update: Update,
    appRecordRepository: AppRecordRepository,
    onError: (Throwable) -> Unit,
    finish: () -> Unit,
    state: UpdaterDialogState = rememberUpdaterDialogState(update, appRecordRepository, onError, finish),
) {
    DialogWindow(
        title = string(Strings.UpdaterDialogTitle),
        icon = painterResource("icon.ico"),
        onCloseRequest = { state.cancel() },
        state = rememberDialogState(width = 800.dp, height = 400.dp),
        resizable = false,
    ) {
        AppTheme(isDarkMode) {
            Content(state)
        }
    }
}

@Composable
private fun Content(state: UpdaterDialogState) {
    Surface(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier.fillMaxSize().padding(horizontal = 45.dp, vertical = 30.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                DownloadPositionRow(state)
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = string(Strings.UpdaterDialogCurrentVersionLabel, appVersion),
                    style = MaterialTheme.typography.body2,
                )
                Text(
                    text = string(
                        Strings.UpdaterDialogLatestVersionLabel,
                        state.update.version.toString(),
                        state.update.date,
                    ),
                    style = MaterialTheme.typography.body2,
                )
                Spacer(modifier = Modifier.height(10.dp))
                SummaryBox(state)
                Spacer(modifier = Modifier.height(20.dp))
                LinearProgressIndicator(
                    progress = state.progress,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(20.dp))
                ButtonBar(state)
            }
        }
    }
    if (state.isShowingChoosingDownloadPositionDialog) {
        OpenFileDialog(
            OpenFileDialogRequest(
                title = string(Strings.UpdaterDialogChooseDownloadPositionDialogTitle),
                initialDirectory = state.downloadDirectory.absolutePath,
                directoryMode = true,
                onCloseRequest = state::handleChoosingDownloadPositionDialogResult,
            ),
        )
    }
}

@Composable
private fun ColumnScope.SummaryBox(state: UpdaterDialogState) {
    val scrollState = rememberScrollState()
    Box(
        modifier = Modifier.weight(1f)
            .fillMaxWidth()
            .background(MaterialTheme.colors.background)
            .padding(15.dp),
    ) {
        val (text, tag) = state.getDiffSummary(
            textColor = MaterialTheme.colors.onBackground,
            linkColor = MaterialTheme.colors.primary,
        )
        Box(modifier = Modifier.fillMaxSize().verticalScroll(scrollState)) {
            ClickableText(
                text = text,
                style = MaterialTheme.typography.caption,
                onClick = { offset ->
                    text.getStringAnnotations(tag = tag, start = offset, end = offset).firstOrNull()?.let {
                        runCatching { Desktop.getDesktop().browse(URI(it.item)) }.onFailure(Log::e)
                    }
                },
            )
        }
        VerticalScrollbar(
            adapter = rememberScrollbarAdapter(scrollState),
            modifier = Modifier.align(Alignment.CenterEnd),
        )
    }
}

@Composable
private fun DownloadPositionRow(state: UpdaterDialogState) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = string(Strings.UpdaterDialogDownloadPositionLabel),
            style = MaterialTheme.typography.body2,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        Spacer(Modifier.width(5.dp))
        Text(
            modifier = Modifier.weight(1f),
            text = state.downloadDirectory.absolutePath,
            style = MaterialTheme.typography.caption,
            color = if (state.isDownloadPositionValid) {
                MaterialTheme.colors.onSurface
            } else {
                MaterialTheme.colors.error
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(20.dp))
        TextButton(
            onClick = { state.openChooseDownloadPositionDialog() },
            enabled = state.isDownloading.not(),
        ) {
            Text(string(Strings.UpdaterDialogChangeDownloadPositionButton))
        }
    }
}

@Composable
private fun ButtonBar(state: UpdaterDialogState) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(onClick = { state.cancelIgnored() }) {
            Text(string(Strings.UpdaterDialogIgnoreButton))
        }
        Spacer(Modifier.weight(1f))
        TextButton(onClick = { state.cancel() }) {
            Text(string(Strings.CommonCancel))
        }
        Spacer(Modifier.width(25.dp))
        Button(
            enabled = state.isDownloading.not() && state.isDownloadPositionValid,
            onClick = { state.startDownload() },
        ) {
            Text(string(Strings.UpdaterDialogStartDownloadButton))
        }
    }
}
