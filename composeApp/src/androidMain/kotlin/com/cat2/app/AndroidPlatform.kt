package com.cat2.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import com.cat2.core.createAndroidDatabase
import com.cat2.feature.AppServices
import com.cat2.feature.NotificationPermission
import com.cat2.mediaengine.Cat2Exception
import com.cat2.mediaengine.ErrorCode
import com.cat2.mediaengine.ErrorHandler
import com.cat2.mediaengine.FileNames
import com.cat2.mediaengine.JvmTransferFiles
import com.cat2.mediaengine.MediaExtensions
import com.cat2.mediaengine.PublishedFile
import com.cat2.shared.platform.CrashLogger
import com.cat2.shared.platform.FolderPicker
import com.cat2.shared.platform.PickedFolder
import com.cat2.shared.platform.StorageInfoProvider
import kotlinx.coroutines.CompletableDeferred
import java.io.File

/** Memoria interna: carpeta propia de la app (no requiere permisos de almacenamiento). */
class AndroidStorageInfo(private val context: Context) : StorageInfoProvider {
    override fun defaultLocation(): String {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        return File(base, "Cat2").apply { mkdirs() }.absolutePath
    }

    override fun defaultLabel(): String = "Memoria interna · Cat2"

    override fun isUsable(location: String): Boolean {
        if (location.startsWith("content://")) {
            // Carpeta del selector del sistema: el permiso persistente debe seguir concedido.
            return context.contentResolver.persistedUriPermissions.any {
                it.uri.toString() == location && it.isWritePermission
            }
        }
        val dir = File(location)
        return (dir.isDirectory && dir.canWrite()) || (!dir.exists() && dir.mkdirs())
    }
}

/** Nombre legible de una carpeta elegida con el selector del sistema. */
fun describeTreeUri(uri: Uri): String {
    val docId = DocumentsContract.getTreeDocumentId(uri)
    val volume = docId.substringBefore(':')
    val path = docId.substringAfter(':', "")
    val volumeLabel = if (volume == "primary") "Memoria interna" else "Almacenamiento externo"
    return if (path.isEmpty()) volumeLabel else "$volumeLabel › $path"
}

/** Selector de carpetas del sistema (Storage Access Framework). */
class AndroidFolderPicker(private val context: Context) : FolderPicker {
    private var launcher: ActivityResultLauncher<Uri?>? = null
    private var pending: CompletableDeferred<Uri?>? = null

    /** Debe llamarse en onCreate de la actividad, antes de que pase a STARTED. */
    fun attach(activity: ComponentActivity) {
        launcher = activity.registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            pending?.complete(uri)
            pending = null
        }
    }

    fun detach() {
        pending?.complete(null)
        pending = null
        launcher = null
    }

    override suspend fun pickFolder(): PickedFolder? {
        val activeLauncher = launcher ?: return null
        val deferred = CompletableDeferred<Uri?>()
        pending = deferred
        activeLauncher.launch(null)
        val uri = deferred.await() ?: return null
        context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
        return PickedFolder(uri.toString(), describeTreeUri(uri))
    }
}

/**
 * Archivos de Android. Los parciales viven en la carpeta propia de la app. Al publicar:
 * - carpeta normal (memoria interna de la app): se mueve el archivo;
 * - carpeta elegida con el selector del sistema (content://): se crea el documento con SAF y se copia.
 */
class AndroidTransferFiles(private val context: Context, partsDir: File) : JvmTransferFiles(partsDir) {
    override fun publish(partPath: String, location: String, fileName: String, subfolder: String?): PublishedFile {
        if (!location.startsWith("content://")) return super.publish(partPath, location, fileName, subfolder)

        val treeUri = Uri.parse(location)
        val resolver = context.contentResolver
        val root = DocumentsContract.buildDocumentUriUsingTree(treeUri, DocumentsContract.getTreeDocumentId(treeUri))
        val folder = subfolder?.takeIf { it.isNotBlank() }?.let { FileNames.sanitize(it) }
        val parent = if (folder == null) root else findOrCreateDirectory(treeUri, root, folder)
        val clean = FileNames.sanitize(fileName)
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(FileNames.extensionOf(clean))
            ?: MediaExtensions.mimeOf(FileNames.extensionOf(clean))
        val source = File(partPath)
        var document: Uri? = null
        try {
            document = DocumentsContract.createDocument(resolver, parent, mime, clean)
                ?: throw Cat2Exception(ErrorHandler.of(ErrorCode.STORAGE_ERROR))
            val output = resolver.openOutputStream(document, "w")
                ?: throw Cat2Exception(ErrorHandler.of(ErrorCode.STORAGE_ERROR))
            output.use { out -> source.inputStream().use { input -> input.copyTo(out) } }
        } catch (e: Exception) {
            // Si la copia falla no se deja un documento vacío o incompleto en la carpeta del usuario.
            document?.let {
                try {
                    DocumentsContract.deleteDocument(resolver, it)
                } catch (_: Exception) {
                }
            }
            if (e is Cat2Exception) throw e
            throw Cat2Exception(ErrorHandler.storage(e), e)
        }
        val size = source.length()
        source.delete()
        return PublishedFile("${describeTreeUri(treeUri)}/${if (folder != null) "$folder/" else ""}$clean", size)
    }

    /** Busca una subcarpeta por nombre dentro de la carpeta elegida o la crea. */
    private fun findOrCreateDirectory(treeUri: Uri, parent: Uri, name: String): Uri {
        val resolver = context.contentResolver
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, DocumentsContract.getDocumentId(parent))
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )
        try {
            resolver.query(children, projection, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val isDirectory = cursor.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR
                    if (isDirectory && cursor.getString(1) == name) {
                        return DocumentsContract.buildDocumentUriUsingTree(treeUri, cursor.getString(0))
                    }
                }
            }
            return DocumentsContract.createDocument(resolver, parent, DocumentsContract.Document.MIME_TYPE_DIR, name)
                ?: throw Cat2Exception(ErrorHandler.of(ErrorCode.STORAGE_ERROR))
        } catch (e: Cat2Exception) {
            throw e
        } catch (e: Exception) {
            throw Cat2Exception(ErrorHandler.storage(e), e)
        }
    }
}

/** Pide el permiso de notificaciones (Android 13+) la primera vez que se inicia una transferencia. */
class AndroidNotificationPermission(private val context: Context) : NotificationPermission {
    private var launcher: ActivityResultLauncher<String>? = null
    private var asked = false

    fun attach(activity: ComponentActivity) {
        launcher = activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
    }

    fun detach() {
        launcher = null
    }

    override fun ensure() {
        if (Build.VERSION.SDK_INT < 33 || asked) return
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        asked = true
        launcher?.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

/** Agrupa los servicios de Android. Se crea una sola vez en la clase Application. */
class AndroidPlatform(context: Context, val errorLog: CrashLogger) {
    private val appContext = context.applicationContext
    val folderPicker = AndroidFolderPicker(appContext)
    val notificationPermission = AndroidNotificationPermission(appContext)
    private val storage = AndroidStorageInfo(appContext)
    // Los parciales viven en el almacenamiento interno privado (no legible por otras apps, ni en Android antiguos).
    private val files = AndroidTransferFiles(appContext, File(appContext.filesDir, "transfers")).also {
        // Versiones anteriores guardaban los parciales en el almacenamiento externo de la app: se retiran.
        appContext.getExternalFilesDir(null)?.let { external -> File(external, "transfers").deleteRecursively() }
    }

    val services: AppServices by lazy {
        createAppServices(createAndroidDatabase(appContext), folderPicker, storage, files, notificationPermission, errorLog)
    }
}
