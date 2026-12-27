package com.tuneflow.music

import android.app.Application
import com.tuneflow.music.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first

class TuneFlowApp : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        appScope.launch {
            val initResult = container.ytDlpService.ensureInitialized()
            if (initResult.isSuccess) {
                val channel = runCatching { container.settingsStore.updateChannel.first() }.getOrDefault("STABLE")
                container.ytDlpService.autoUpdateIfBundled(channel)
            }
        }
    }
}
