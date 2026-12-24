package com.cat2.app

import android.app.Application
import android.content.Intent
import com.cat2.shared.platform.CrashLogger
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class Cat2Application : Application() {
    lateinit var platform: AndroidPlatform
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var serviceRequested = false

    override fun onCreate() {
        super.onCreate()
        // Registro de errores en filesDir/logs/cat2.log; también captura las excepciones no controladas.
        val errorLog = CrashLogger(File(filesDir, "logs/cat2.log")).also { it.install() }
        platform = AndroidPlatform(this, errorLog)
        TransferNotifications.ensureChannels(this)
        appScope.launch {
            val transfers = platform.services.transfers
            // Arranca el servicio en primer plano cuando empieza el trabajo y deja de pedirlo al terminar.
            launch {
                transfers.activeSummary.collect { summary ->
                    if (summary.hasWork && !serviceRequested) {
                        serviceRequested = true
                        try {
                            startForegroundService(Intent(this@Cat2Application, TransferService::class.java))
                        } catch (_: Exception) {
                            // Si el sistema no permite iniciarlo (app en segundo plano), las transferencias siguen mientras el proceso viva.
                            serviceRequested = false
                        }
                    } else if (!summary.hasWork) {
                        serviceRequested = false
                    }
                }
            }
            launch { transfers.events.collect { TransferNotifications.result(this@Cat2Application, it) } }
        }
    }
}
