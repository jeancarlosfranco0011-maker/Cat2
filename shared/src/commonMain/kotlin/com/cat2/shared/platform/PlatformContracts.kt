package com.cat2.shared.platform

/** Resultado del selector de carpetas del sistema. */
data class PickedFolder(val location: String, val label: String)

/** Selector de carpetas de cada plataforma (SAF en Android, diálogo de archivos en Windows). */
interface FolderPicker {
    /** Devuelve null si el usuario cancela. */
    suspend fun pickFolder(): PickedFolder?
}

/** Carpeta predeterminada de cada plataforma. */
interface StorageInfoProvider {
    fun defaultLocation(): String
    fun defaultLabel(): String

    /**
     * Indica si una carpeta elegida sigue disponible y con permiso de escritura (p. ej. una carpeta de Android cuyo
     * permiso se revocó o una unidad de Windows desconectada). Si no, Cat2 usa la carpeta predeterminada.
     */
    fun isUsable(location: String): Boolean = true
}

/** Registro de errores inesperados (diagnóstico). La implementación escribe en un archivo propio de la app. */
interface ErrorLog {
    /** Ruta del archivo de registro, para mostrarla en Configuración. */
    val location: String

    fun log(message: String, error: Throwable? = null)
}
