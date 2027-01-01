package ui.updater

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import io.LocalFileInteractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import model.Action
import repository.LocalAppActionStore
import repository.LocalAppRecordRepository
import repository.update.Update
import repository.update.UpdateRepository
import ui.common.ErrorNotifier
import ui.common.LocalAlertDialogController
import ui.common.LocalToastController
import ui.common.show
import ui.model.LocalAppContext
import ui.string.*
import ui.style.LocalThemeIsDarkMode
import util.Log

/**
 * Checks for app updates on launch and on [Action.CheckForUpdates], and shows [UpdaterDialog] when one is found.
 */
@Composable
fun AppUpdater() {
    val appRecordRepository = LocalAppRecordRepository.current
    val appActionStore = LocalAppActionStore.current
    val toastController = LocalToastController.current
    val alertDialogController = LocalAlertDialogController.current
    val fileInteractor = LocalFileInteractor.current
    val context = LocalAppContext.current
    val errorNotifier = remember(alertDialogController, context, fileInteractor) {
        ErrorNotifier(alertDialogController, context, fileInteractor, onFatalError = {})
    }
    val repository = remember { UpdateRepository() }
    val scope = rememberCoroutineScope()
    var update by remember { mutableStateOf<Update?>(null) }
    var isChecking by remember { mutableStateOf(false) }

    suspend fun fetchAndShow(isAuto: Boolean) {
        withContext(Dispatchers.IO) { repository.fetchUpdate() }
            .onSuccess {
                if (it == null) {
                    if (!isAuto) toastController.show(stringStatic(Strings.CheckForUpdatesAlreadyUpdated))
                    return
                }
                Log.d("Application update found: ${it.version}")
                if (isAuto && it.version.toString() in appRecordRepository.value.ignoredUpdateVersions) {
                    Log.d("Application update ignored: ${it.version}")
                    return
                }
                update = it
            }
            .onFailure {
                if (!isAuto) toastController.show(stringStatic(Strings.CheckForUpdatesFailure))
            }
    }

    fun checkUpdates(isAuto: Boolean) {
        if (isChecking || Update.currentAssetSuffix == null) return
        isChecking = true
        scope.launch {
            try {
                fetchAndShow(isAuto)
            } finally {
                isChecking = false
            }
        }
    }

    LaunchedEffect(Unit) {
        checkUpdates(isAuto = true)
    }
    LaunchedEffect(appActionStore) {
        appActionStore.actions.filter { it == Action.CheckForUpdates }.collect {
            checkUpdates(isAuto = false)
        }
    }

    update?.let {
        UpdaterDialog(
            isDarkMode = LocalThemeIsDarkMode.current,
            update = it,
            appRecordRepository = appRecordRepository,
            onError = errorNotifier::notify,
            finish = { update = null },
        )
    }
}
