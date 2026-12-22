package com.example

import android.app.Application
import com.example.audio.NigerianVoiceEngine
import com.example.audio.WhotSoundEngine
import com.example.data.SettingsDataStore
import com.example.data.WhotDatabase
import com.example.data.WhotRepository
import com.example.network.ConnectivityMonitor
import com.example.network.LocalNetworkManager
import com.example.online.OnlineMultiplayerRepository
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
    lateinit var voiceEngine: NigerianVoiceEngine
        private set
    lateinit var connectivityMonitor: ConnectivityMonitor
        private set
    lateinit var networkManager: LocalNetworkManager
        private set
    lateinit var onlineRepository: OnlineMultiplayerRepository
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        val db = WhotDatabase.getInstance(this)
        repository = WhotRepository(db.profileDao())
        settingsDataStore = SettingsDataStore(this)
        soundEngine = WhotSoundEngine(this)
        voiceEngine = NigerianVoiceEngine(this)
        connectivityMonitor = ConnectivityMonitor(this)
        networkManager = LocalNetworkManager(this)
        onlineRepository = OnlineMultiplayerRepository(this)
        appScope.launch {
            repository.ensureSeeded()
        }
    }

    override fun onTerminate() {
        voiceEngine.shutdown()
        connectivityMonitor.release()
        networkManager.stopAll()
        super.onTerminate()
    }
}
