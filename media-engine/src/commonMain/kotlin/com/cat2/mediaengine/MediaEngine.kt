package com.cat2.mediaengine

/**
 * Qué transferir y dónde dejar el archivo parcial. Si ya existe un parcial en [partPath], el motor lo
 * reanuda; si el servidor no admite reanudar, empieza de cero.
 */
data class TransferRequest(
    val taskId: String,
    val url: String,
    val partPath: String,
    /** Tamaño total esperado, si la fuente lo publica. */
    val expectedSize: Long?,
)

sealed interface EngineEvent {
    /** La conexión está abierta. [totalBytes] es null si el servidor no informa el tamaño. */
    data class Started(val totalBytes: Long?, val resumedFrom: Long) : EngineEvent

    data class Progress(val downloadedBytes: Long) : EngineEvent

    /** Todos los bytes están en el archivo parcial (todavía sin verificar ni publicar). */
    data class Finished(val totalBytes: Long) : EngineEvent
}

/**
 * Contrato del motor de transferencias. Un fallo se comunica lanzando [Cat2Exception] desde el flujo.
 * Cancelar la recolección del flujo detiene la transferencia y corta la conexión.
 */
interface MediaEngine {
    val id: String
    val displayName: String
    fun transfer(request: TransferRequest): kotlinx.coroutines.flow.Flow<EngineEvent>
}
