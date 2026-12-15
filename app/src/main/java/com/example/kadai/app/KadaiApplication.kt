package com.example.kadai.app

import android.app.Application
import com.example.kadai.data.firebase.KadaiMessagingService
import com.example.kadai.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class KadaiApplication : Application() {
    lateinit var container: AppContainer
        private set

    /** Ámbito de vida de la aplicación para trabajos que no dependen de una pantalla. */
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        KadaiMessagingService.createChannels(this)
        container.pushRegistration?.start(applicationScope, container.authRepository)
    }
}
