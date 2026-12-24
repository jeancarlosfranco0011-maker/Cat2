package com.cat2.mediaengine

import kotlinx.coroutines.CancellationException

enum class ErrorCode {
    EMPTY_INPUT,
    UNSUPPORTED_SOURCE,
    NOT_AUTHORIZED,
    ACCESS_RESTRICTED,
    NOT_FOUND,
    NETWORK_UNAVAILABLE,
    TIMEOUT,
    SERVER_ERROR,
    INTERRUPTED,
    STORAGE_FULL,
    STORAGE_ERROR,
    VERIFICATION_FAILED,
    ALREADY_QUEUED,
    ALREADY_IN_LIBRARY,
    INVALID_LINK,
    UNKNOWN,
}

/** Error ya traducido a un mensaje comprensible. [retryable] indica si reintentar tiene sentido. */
data class Cat2Error(
    val code: ErrorCode,
    val message: String,
    val retryable: Boolean,
    val technicalDetail: String? = null,
)

class Cat2Exception(val error: Cat2Error, cause: Throwable? = null) : Exception(error.message, cause)

/** Convierte cualquier fallo (HTTP, red, disco, verificación) en un [Cat2Error] con mensaje en español. */
object ErrorHandler {
    fun of(code: ErrorCode, detail: String? = null): Cat2Error = when (code) {
        ErrorCode.EMPTY_INPUT -> Cat2Error(code, "Escribe o pega un enlace para continuar.", false, detail)
        ErrorCode.UNSUPPORTED_SOURCE -> Cat2Error(
            code,
            detail ?: "Este enlace no corresponde a una fuente compatible. Cat2 admite páginas de Internet Archive " +
                "(archive.org/details/...) y enlaces directos https a archivos de audio o vídeo.",
            false,
            detail,
        )
        ErrorCode.NOT_AUTHORIZED -> Cat2Error(
            code,
            detail ?: "No consta que la descarga de este contenido esté autorizada, por lo que Cat2 no lo transferirá.",
            false,
            detail,
        )
        ErrorCode.ACCESS_RESTRICTED -> Cat2Error(
            code,
            "El acceso a este contenido está restringido (requiere inicio de sesión, permisos o es de préstamo). " +
                "Cat2 no elude restricciones de acceso.",
            false,
            detail,
        )
        ErrorCode.NOT_FOUND -> Cat2Error(code, "No se encontró el contenido. Revisa que el enlace sea correcto y siga disponible.", false, detail)
        ErrorCode.NETWORK_UNAVAILABLE -> Cat2Error(code, "No se pudo conectar. Revisa tu conexión a Internet e inténtalo de nuevo.", true, detail)
        ErrorCode.TIMEOUT -> Cat2Error(code, "El servidor tardó demasiado en responder. Inténtalo de nuevo más tarde.", true, detail)
        ErrorCode.SERVER_ERROR -> Cat2Error(code, "El servidor no pudo atender la solicitud (${detail ?: "error"}). Inténtalo más tarde.", true, detail)
        ErrorCode.INTERRUPTED -> Cat2Error(code, "La transferencia se interrumpió antes de terminar. Puedes reanudarla.", true, detail)
        ErrorCode.STORAGE_FULL -> Cat2Error(code, "No hay espacio suficiente en el almacenamiento. Libera espacio o elige otra carpeta.", false, detail)
        ErrorCode.STORAGE_ERROR -> Cat2Error(
            code,
            detail ?: "No se pudo escribir en la carpeta de destino. Comprueba los permisos o elige otra carpeta en Configuración.",
            false,
            detail,
        )
        ErrorCode.VERIFICATION_FAILED -> Cat2Error(
            code,
            "El archivo descargado no superó la verificación (${detail ?: "datos incorrectos"}). Se descartó; puedes reintentar.",
            true,
            detail,
        )
        ErrorCode.INVALID_LINK -> Cat2Error(code, detail ?: "El enlace no es válido.", false, detail)
        ErrorCode.ALREADY_IN_LIBRARY -> Cat2Error(
            code,
            "Este archivo ya está en tu biblioteca${if (detail != null) ": $detail" else ""}. Si quieres descargarlo de nuevo, quita antes su registro.",
            false,
            detail,
        )
        ErrorCode.ALREADY_QUEUED -> Cat2Error(code, "Esta transferencia ya está en la lista (en curso, en cola o en pausa).", false, detail)
        ErrorCode.UNKNOWN -> Cat2Error(code, "Ocurrió un error inesperado${if (detail != null) ": $detail" else ""}.", false, detail)
    }

    /** Traduce un código de estado HTTP no exitoso. */
    fun http(status: Int): Cat2Error = when (status) {
        401, 403, 407 -> of(ErrorCode.ACCESS_RESTRICTED, "HTTP $status")
        404, 410 -> of(ErrorCode.NOT_FOUND, "HTTP $status")
        408, 504 -> of(ErrorCode.TIMEOUT, "HTTP $status")
        in 500..599, 429 -> of(ErrorCode.SERVER_ERROR, "HTTP $status")
        in 300..399 -> of(ErrorCode.SERVER_ERROR, "redirección no admitida (HTTP $status)")
        else -> of(ErrorCode.UNKNOWN, "HTTP $status")
    }

    /** Error al escribir en disco o en una carpeta elegida. */
    fun storage(throwable: Throwable): Cat2Error {
        val message = throwable.message.orEmpty()
        return when {
            message.contains("No space left", ignoreCase = true) || message.contains("ENOSPC") ->
                of(ErrorCode.STORAGE_FULL, message)
            else -> {
                val mapped = handle(throwable)
                if (mapped.code == ErrorCode.STORAGE_FULL || mapped.code == ErrorCode.STORAGE_ERROR) mapped
                else of(ErrorCode.STORAGE_ERROR, null)
            }
        }
    }

    fun handle(throwable: Throwable): Cat2Error {
        if (throwable is Cat2Exception) return throwable.error
        if (throwable is CancellationException) return of(ErrorCode.INTERRUPTED, "cancelada")
        val name = throwable::class.simpleName.orEmpty()
        val message = throwable.message.orEmpty()
        return when {
            name == "UnknownHostException" || name == "ConnectException" || name == "NoRouteToHostException" ||
                name == "SSLException" || name == "SSLHandshakeException" -> of(ErrorCode.NETWORK_UNAVAILABLE, name)
            name == "SocketTimeoutException" || name == "TimeoutCancellationException" -> of(ErrorCode.TIMEOUT, name)
            name == "SocketException" || name == "EOFException" || name == "InterruptedIOException" ->
                of(ErrorCode.INTERRUPTED, name)
            message.contains("No space left", ignoreCase = true) || message.contains("ENOSPC") ->
                of(ErrorCode.STORAGE_FULL, message)
            name == "SecurityException" || message.contains("Permission denied", ignoreCase = true) || message.contains("EACCES") ->
                of(
                    ErrorCode.STORAGE_ERROR,
                    "No hay permiso para escribir en la carpeta elegida. Vuelve a elegirla en Configuración.",
                )
            name == "FileNotFoundException" -> of(ErrorCode.STORAGE_ERROR, null)
            name == "IOException" -> of(ErrorCode.INTERRUPTED, message.ifBlank { name })
            else -> of(ErrorCode.UNKNOWN, if (message.isNotBlank()) message else name)
        }
    }
}
