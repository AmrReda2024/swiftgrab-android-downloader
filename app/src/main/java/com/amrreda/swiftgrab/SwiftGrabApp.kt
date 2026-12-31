package com.amrreda.swiftgrab

import android.app.Application
import com.amrreda.swiftgrab.data.local.SwiftGrabDatabase
import com.amrreda.swiftgrab.data.preferences.SettingsRepository
import com.amrreda.swiftgrab.data.repository.DownloadRepository
import com.amrreda.swiftgrab.engine.DownloadCoordinator
import com.amrreda.swiftgrab.service.DownloadForegroundService

class SwiftGrabApp : Application() {

    lateinit var database: SwiftGrabDatabase
        private set
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var repository: DownloadRepository
        private set
    lateinit var coordinator: DownloadCoordinator
        private set

    override fun onCreate() {
        super.onCreate()
        DownloadForegroundService.createChannels(this)
        database = SwiftGrabDatabase.getInstance(this)
        settingsRepository = SettingsRepository(this)
        repository = DownloadRepository(this, database.downloadDao())
        coordinator = DownloadCoordinator(this, repository, settingsRepository)
    }
}
