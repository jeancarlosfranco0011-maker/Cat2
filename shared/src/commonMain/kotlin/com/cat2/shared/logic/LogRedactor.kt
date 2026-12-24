package com.cat2.shared.logic

/** Oculta credenciales y parámetros de consulta (que pueden llevar tokens) de los textos que se guardan en el registro. */
object LogRedactor {
    private val url = Regex("(https?://)([^\\s/?#@]*@)?([^\\s?#\"'<>]*)([?#][^\\s\"'<>]*)?")

    fun redact(text: String): String = url.replace(text) { match ->
        val credentials = if (match.groupValues[2].isNotEmpty()) "[usuario]@" else ""
        val query = if (match.groupValues[4].isNotEmpty()) "?[oculto]" else ""
        match.groupValues[1] + credentials + match.groupValues[3] + query
    }
}
