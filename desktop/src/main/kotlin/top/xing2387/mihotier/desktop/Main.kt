package top.xing2387.mihotier.desktop

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import top.xing2387.mihotier.core.config.EasyTierRepository
import top.xing2387.mihotier.core.engine.CoreEngineBridge
import top.xing2387.mihotier.desktop.config.DesktopEnvironment
import top.xing2387.mihotier.desktop.engine.DesktopCoreEngineController
import top.xing2387.mihotier.desktop.engine.DesktopEasyTierEngine
import top.xing2387.mihotier.desktop.ui.DesktopApp
import top.xing2387.mihotier.desktop.ui.theme.DesktopAppTheme
import java.awt.SystemTray

fun main() = application {
    DesktopEnvironment.init()
    DesktopCoreEngineController()
    DesktopEasyTierEngine()

    val windowState = rememberWindowState(
        width = 1060.dp,
        height = 720.dp,
        position = WindowPosition(Alignment.Center)
    )

    var isVisible by remember { mutableStateOf(true) }
    val isTraySupported = remember { SystemTray.isSupported() }
    val trayIcon = rememberVectorPainter(Icons.Default.Shield)

    if (isTraySupported) {
        Tray(
            icon = trayIcon,
            tooltip = "MihoTier",
            onAction = { isVisible = !isVisible },
            menu = {
                Item("显示窗口", onClick = { isVisible = true })
                Item("隐藏窗口", onClick = { isVisible = false })
                Separator()
                Item("退出", onClick = {
                    CoreEngineBridge.stop()
                    EasyTierRepository.stopNetwork()
                    exitApplication()
                })
            }
        )
    }

    Window(
        onCloseRequest = {
            CoreEngineBridge.stop()
            EasyTierRepository.stopNetwork()
            exitApplication()
        },
        state = windowState,
        title = "MihoTier - Mihomo + EasyTier Desktop",
        visible = isVisible
    ) {
        DesktopAppTheme {
            DesktopApp()
        }
    }
}
