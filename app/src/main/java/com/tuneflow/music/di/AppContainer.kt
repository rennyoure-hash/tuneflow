package com.tuneflow.music.di

import android.content.Context
import com.tuneflow.music.data.local.AppDatabase
import com.tuneflow.music.data.local.SettingsStore
import com.tuneflow.music.data.repository.DownloadManager
import com.tuneflow.music.data.repository.MusicRepository
import com.tuneflow.music.data.ytdlp.YtDlpService
import com.tuneflow.music.player.PlayerController

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: AppDatabase by lazy { AppDatabase.create(appContext) }
    val settingsStore: SettingsStore by lazy { SettingsStore(appContext) }
    val ytDlpService: YtDlpService by lazy { YtDlpService(appContext) }

    val downloadManager: DownloadManager by lazy {
        DownloadManager(
            context = appContext,
            dao = database.musicDao(),
            ytDlpService = ytDlpService
        )
    }

    val musicRepository: MusicRepository by lazy {
        MusicRepository(
            dao = database.musicDao(),
            ytDlpService = ytDlpService,
            settingsStore = settingsStore
        )
    }

    val playerController: PlayerController by lazy {
        PlayerController(
            context = appContext,
            repository = musicRepository
        )
    }
}
