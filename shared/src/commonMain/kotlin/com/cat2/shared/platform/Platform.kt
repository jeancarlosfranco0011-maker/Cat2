package com.cat2.shared.platform

import kotlinx.coroutines.CoroutineDispatcher

/** Hora actual en milisegundos desde 1970 (UTC). */
expect fun nowMillis(): Long

/** Identificador único (UUID en texto). */
expect fun newId(): String

/** Número de día local (días desde 1970-01-01) de una marca de tiempo. */
expect fun localDayNumber(millis: Long): Long

/** Fecha y hora local con el formato dd/MM/yyyy HH:mm. */
expect fun formatDateTime(millis: Long): String

/** Año y mes locales con el formato yyyy-MM (para organizar archivos por mes). */
expect fun localYearMonth(millis: Long): String

/** Dispatcher para operaciones bloqueantes de red y disco. */
expect val ioDispatcher: CoroutineDispatcher
