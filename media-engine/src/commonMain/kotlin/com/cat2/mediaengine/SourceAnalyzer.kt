package com.cat2.mediaengine

import kotlinx.coroutines.CancellationException

/** Punto de entrada para analizar una fuente: elige el proveedor, valida el resultado y traduce errores. */
class SourceAnalyzer(
    private val registry: ProviderRegistry,
    private val policy: NetworkPolicy = NetworkPolicy.Strict,
) {
    suspend fun analyze(input: String, options: AnalyzeOptions = AnalyzeOptions()): Result<SourceInfo> {
        val text = input.trim()
        if (text.isEmpty()) return Result.failure(Cat2Exception(ErrorHandler.of(ErrorCode.EMPTY_INPUT)))
        // Validación previa a cualquier consulta: esquema, credenciales incrustadas, direcciones locales, caracteres.
        val problem = if (text.contains("://")) LinkValidator.check(text, policy) else LinkValidator.checkBasic(text)
        if (problem != null) return Result.failure(Cat2Exception(problem))
        val provider = registry.find(text)
            ?: return Result.failure(Cat2Exception(ErrorHandler.of(ErrorCode.UNSUPPORTED_SOURCE)))
        return try {
            val info = provider.analyze(text, options)
            if (info.formats.isEmpty()) {
                throw Cat2Exception(
                    ErrorHandler.of(ErrorCode.UNSUPPORTED_SOURCE, "No hay formatos de audio o vídeo disponibles en esta fuente."),
                )
            }
            Result.success(info)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(Cat2Exception(ErrorHandler.handle(e), e))
        }
    }
}
