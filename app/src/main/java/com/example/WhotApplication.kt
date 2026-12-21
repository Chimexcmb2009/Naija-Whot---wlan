package com.example

import android.app.Application
import com.example.audio.WhotSoundEngine
import com.example.data.SettingsDataStore
import com.example.data.WhotDatabase
import com.example.data.WhotRepository
import com.example.network.LocalNetworkManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class WhotApplication : Application() {
    lateinit var repository: WhotRepository
        private set
    lateinit var settingsDataStore: SettingsDataStore
        private set
    lateinit var soundEngine: WhotSoundEngine
        private set
    lateinit var networkManager: LocalNetworkManager
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        val db = WhotDatabase.getInstance(this)
        repository = WhotRepository(db.profileDao())
        settingsDataStore = SettingsDataStore(this)
        soundEngine = WhotSoundEngine(this)
        networkManager = LocalNetworkManager(this)
        appScope.launch {
            repository.ensureSeeded()
        }
    }
}
