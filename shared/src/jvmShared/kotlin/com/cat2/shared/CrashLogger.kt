package com.cat2.shared.platform

import com.cat2.shared.logic.LogRedactor
import java.io.File

/** Registro de errores en un archivo de texto (se reinicia al superar 256 KB). Sirve en Android y en Windows. */
class CrashLogger(private val file: File) : ErrorLog {
    override val location: String get() = file.absolutePath

    /** Registra también las excepciones no controladas antes de que la app se cierre. */
    fun install() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            log("Excepción no controlada en el hilo ${thread.name}", error)
            previous?.uncaughtException(thread, error)
        }
    }

    @Synchronized
    override fun log(message: String, error: Throwable?) {
        try {
            file.parentFile?.mkdirs()
            if (file.length() > MAX_BYTES) file.delete()
            val text = "[${formatDateTime(nowMillis())}] $message\n${error?.stackTraceToString().orEmpty()}\n"
            // Se ocultan credenciales y parámetros de consulta (pueden llevar tokens) de las URL.
            file.appendText(LogRedactor.redact(text))
        } catch (_: Exception) {
            // El registro nunca debe provocar un fallo.
        }
    }

    private companion object {
        const val MAX_BYTES = 256 * 1024L
    }
}
