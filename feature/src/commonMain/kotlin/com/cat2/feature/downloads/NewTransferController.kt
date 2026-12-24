package com.cat2.feature.downloads

import com.cat2.feature.AppServices
import com.cat2.mediaengine.AnalyzeOptions
import com.cat2.mediaengine.Authorization
import com.cat2.mediaengine.Cat2Exception
import com.cat2.mediaengine.FormatCatalog
import com.cat2.mediaengine.QualityPreference
import com.cat2.mediaengine.SourceInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface NewTransferUi {
    data class Input(val error: String? = null) : NewTransferUi
    data object Analyzing : NewTransferUi
    data class Ready(
        val info: SourceInfo,
        val preference: QualityPreference,
        val selectedId: String,
        val error: String? = null,
        val starting: Boolean = false,
    ) : NewTransferUi
}

/** Lógica del asistente "Nueva transferencia": analizar, elegir calidad/formato y poner en cola. Sin código de interfaz. */
class NewTransferController(
    private val services: AppServices,
    private val scope: CoroutineScope,
) {
    private val _ui = MutableStateFlow<NewTransferUi>(NewTransferUi.Input())
    val ui: StateFlow<NewTransferUi> = _ui.asStateFlow()
    private var analysisJob: Job? = null

    fun analyze(url: String, declaration: Authorization?, expectedSha256: String) {
        analysisJob?.cancel()
        _ui.value = NewTransferUi.Analyzing
        analysisJob = scope.launch {
            services.analyzer.analyze(url, AnalyzeOptions(declaration, expectedSha256.trim().ifEmpty { null }))
                .onSuccess { info ->
                    val preference = QualityPreference.BALANCED
                    val selected = FormatCatalog.select(info.formats, preference) ?: info.formats.first()
                    _ui.value = NewTransferUi.Ready(info, preference, selected.id)
                }
                .onFailure { _ui.value = NewTransferUi.Input(messageOf(it)) }
        }
    }

    fun setPreference(preference: QualityPreference) {
        val ready = _ui.value as? NewTransferUi.Ready ?: return
        val selected = FormatCatalog.select(ready.info.formats, preference) ?: return
        _ui.value = ready.copy(preference = preference, selectedId = selected.id, error = null)
    }

    fun selectFormat(id: String) {
        val ready = _ui.value as? NewTransferUi.Ready ?: return
        _ui.value = ready.copy(selectedId = id, error = null)
    }

    fun back() {
        analysisJob?.cancel()
        _ui.value = NewTransferUi.Input()
    }

    fun start(onStarted: () -> Unit) {
        val ready = _ui.value as? NewTransferUi.Ready ?: return
        if (ready.starting) return
        val format = ready.info.formats.firstOrNull { it.id == ready.selectedId } ?: return
        _ui.value = ready.copy(starting = true, error = null)
        scope.launch {
            services.transfers.enqueue(ready.info, format)
                .onSuccess {
                    services.notificationPermission.ensure()
                    onStarted()
                }
                .onFailure { _ui.value = ready.copy(starting = false, error = messageOf(it)) }
        }
    }

    private fun messageOf(error: Throwable): String =
        (error as? Cat2Exception)?.error?.message ?: error.message ?: "Error desconocido"
}
