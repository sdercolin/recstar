import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import const.APP_NAME
import io.Paths
import io.ensurePath
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import model.AppPreference
import model.AppRecord
import repository.AppRecordRepository
import ui.model.DesktopContext
import ui.model.ScreenOrientation
import util.Log
import util.toJavaFile

fun main() {
    if (System.getProperty("os.name").startsWith("Windows")) {
        System.setProperty("skiko.rendering.laf.global", "false")
        System.setProperty("swing.defaultlaf", "com.sun.java.swing.plaf.windows.WindowsLookAndFeel")
        javax.swing.SwingUtilities.invokeAndWait {
            runCatching {
                val ui = javax.swing.UIManager.getSystemLookAndFeelClassName()
                javax.swing.UIManager.setLookAndFeel(ui)
                val desktop = java.awt.Toolkit.getDefaultToolkit()
                val menu = desktop.getDesktopProperty("win.menu.font") as? java.awt.Font
                    ?: java.awt.Font("Segoe UI", java.awt.Font.PLAIN, 12)
                val font = javax.swing.plaf.FontUIResource(menu.deriveFont(java.awt.Font.PLAIN))
                for (item in listOf("MenuBar", "Menu", "MenuItem", "CheckBoxMenuItem", "RadioButtonMenuItem")) {
                    javax.swing.UIManager.put("$item.font", font)
                }
                javax.swing.UIManager.put("Button.showMnemonics", desktop.getDesktopProperty("win.menu.keyboardCuesOn") == true)
                val color = desktop.getDesktopProperty("win.menu.backgroundColor")
                if (color is java.awt.Color) javax.swing.UIManager.put("MenuBar.background", color)
            }.onFailure { it.printStackTrace() }
        }
    }
    org.jetbrains.skiko.Library.load()
    startRecStar()
}

private fun startRecStar() =
    application {
        remember {
            ensurePath(Paths.appRoot)
            Log.initialize()
        }

        val coroutineScope = rememberCoroutineScope()
        val context = remember { DesktopContext(coroutineScope) }
        val dependencies = remember(context) { AppDependencies(context) }
        ensureContentRoot(dependencies)
        val windowState = rememberResizableWindowState(dependencies.appRecordRepository.stateFlow)

        val appPreference by dependencies.appPreferenceRepository.flow.collectAsState()
        val orientation by derivedStateOf {
            when (appPreference.orientation) {
                AppPreference.ScreenOrientation.Portrait -> ScreenOrientation.Portrait
                AppPreference.ScreenOrientation.Landscape -> ScreenOrientation.Landscape
                AppPreference.ScreenOrientation.Auto -> windowState.size.let { size ->
                    if (size.width < size.height) {
                        ScreenOrientation.Portrait
                    } else {
                        ScreenOrientation.Landscape
                    }
                }
            }
        }
        ProvideAppDependencies(dependencies) {
            Window(
                title = APP_NAME,
                icon = painterResource("icon.ico"),
                state = windowState,
                onPreviewKeyEvent = { dependencies.keyEventStore.dispatch(it) },
                onCloseRequest = ::exitApplication,
            ) {
                LaunchObserveWindowSize(windowState, dependencies.appRecordRepository)
                MainView(orientation)
                Menu()
            }
        }
    }

@Composable
private fun LaunchObserveWindowSize(
    windowState: WindowState,
    appRecordRepository: AppRecordRepository,
) {
    LaunchedEffect(windowState) {
        snapshotFlow { windowState.size }
            .onEach(appRecordRepository::saveWindowSize)
            .launchIn(this)
    }
}

@Composable
private fun rememberResizableWindowState(appRecord: StateFlow<AppRecord>): WindowState {
    val windowSize = remember { appRecord.value.windowSizeDp }
    return rememberWindowState(width = windowSize.first.dp, height = windowSize.second.dp)
}

private fun AppRecordRepository.saveWindowSize(dpSize: DpSize) {
    val size = dpSize.width.value to dpSize.height.value
    update { copy(windowSizeDp = size) }
}

@Composable
private fun ensureContentRoot(dependencies: AppDependencies) =
    remember {
        val file = dependencies.appPreferenceRepository.value.customContentRootPath?.toJavaFile()
        Paths.customContentRootLocation = file
        ensurePath(Paths.contentRoot)
        if (file != null) {
            dependencies.reclistRepository.init()
            dependencies.guideAudioRepository.init()
            dependencies.sessionRepository.init()
        }
    }
