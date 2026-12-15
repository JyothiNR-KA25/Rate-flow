package com.rateflow.desktop

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.rateflow.app.App
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

fun main() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val runtime = DesktopRuntime.create(scope)
    application {
    Window(
        onCloseRequest = {
            runtime.close()
            scope.cancel()
            exitApplication()
        },
        title = "RateFlow",
    ) {
        window.minimumSize = java.awt.Dimension(680, 520)
        App(runtime.component.store)
    }
}
}