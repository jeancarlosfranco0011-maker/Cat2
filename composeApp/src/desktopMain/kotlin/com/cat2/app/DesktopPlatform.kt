package com.cat2.app

import com.cat2.core.desktopDataDirectory
import com.cat2.mediaengine.JvmTransferFiles
import com.cat2.mediaengine.TransferEvent
import com.cat2.mediaengine.TransferManager
import com.cat2.shared.platform.FolderPicker
import com.cat2.shared.platform.PickedFolder
import com.cat2.shared.platform.StorageInfoProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Color
import java.awt.RenderingHints
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.image.BufferedImage
import java.io.File
import javax.swing.JFileChooser
import javax.swing.SwingUtilities

/** Carpeta predeterminada en Windows: Descargas\Cat2 dentro del perfil del usuario. */
class DesktopStorageInfo : StorageInfoProvider {
    override fun defaultLocation(): String {
        val dir = File(File(System.getProperty("user.home"), "Downloads"), "Cat2")
        dir.mkdirs()
        return dir.absolutePath
    }

    override fun defaultLabel(): String = "Carpeta predeterminada · Descargas\\Cat2"

    override fun isUsable(location: String): Boolean {
        val dir = File(location)
        if (isProtected(dir)) return false
        return (dir.isDirectory && dir.canWrite()) || (!dir.exists() && dir.mkdirs())
    }

    /** Carpetas del sistema y los datos internos de Cat2 no se admiten como destino de descargas. */
    private fun isProtected(dir: File): Boolean {
        val canonical = try {
            dir.canonicalPath
        } catch (_: Exception) {
            return true
        }
        val roots = listOfNotNull(
            System.getenv("WINDIR"),
            System.getenv("ProgramFiles"),
            System.getenv("ProgramFiles(x86)"),
            System.getenv("ProgramData"),
            desktopDataDirectory().canonicalPath,
        )
        return roots.any { canonical.equals(it, ignoreCase = true) || canonical.startsWith(it + File.separator, ignoreCase = true) }
    }
}

/** Diálogo estándar de selección de carpetas. */
class DesktopFolderPicker : FolderPicker {
    override suspend fun pickFolder(): PickedFolder? = withContext(Dispatchers.IO) {
        var selected: File? = null
        SwingUtilities.invokeAndWait {
            val chooser = JFileChooser().apply {
                fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
                dialogTitle = "Elegir carpeta de descargas de Cat2"
                isAcceptAllFileFilterUsed = false
            }
            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) selected = chooser.selectedFile
        }
        selected?.let { PickedFolder(it.absolutePath, it.absolutePath) }
    }
}

/** Archivos de Windows: parciales en %APPDATA%\Cat2\transfers; publicación con java.io. */
class DesktopTransferFiles(dataDirectory: File) : JvmTransferFiles(File(dataDirectory, "transfers"))

/**
 * Avisos de transferencias en Windows mediante el icono de la bandeja del sistema.
 * Mientras Cat2 esté en ejecución, el icono permanece y muestra avisos de finalización y de error.
 */
class DesktopNotifier(private val transfers: TransferManager) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var icon: TrayIcon? = null

    fun start() {
        if (!SystemTray.isSupported()) return
        val trayIcon = TrayIcon(createImage(), "Cat2").apply { isImageAutoSize = true }
        try {
            SystemTray.getSystemTray().add(trayIcon)
        } catch (_: Exception) {
            return
        }
        icon = trayIcon
        scope.launch {
            transfers.events.collect { event ->
                when (event) {
                    is TransferEvent.Completed -> trayIcon.displayMessage("Transferencia completada", event.title, TrayIcon.MessageType.INFO)
                    is TransferEvent.Failed -> trayIcon.displayMessage("Transferencia con error: ${event.title}", event.message, TrayIcon.MessageType.ERROR)
                    is TransferEvent.Canceled -> Unit
                }
            }
        }
    }

    fun stop() {
        scope.cancel()
        icon?.let { SystemTray.getSystemTray().remove(it) }
        icon = null
    }

    /** Marca de Cat2 dibujada con Java2D (misma geometría que el logotipo, cuadrícula de 96). */
    private fun createImage(): BufferedImage {
        val size = 64
        val s = size / 96.0
        val image = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
        val g = image.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.color = Color(0x10, 0x18, 0x27)
        g.fillRoundRect(0, 0, size, size, (22 * s).toInt(), (22 * s).toInt())
        val xs = intArrayOf(24, 24, 40, 56, 72, 72, 66, 48, 30).map { (it * s).toInt() }.toIntArray()
        val ys = intArrayOf(60, 24, 36, 36, 24, 60, 72, 74, 72).map { (it * s).toInt() }.toIntArray()
        g.color = Color(0x55, 0xD9, 0xDC)
        g.fillPolygon(xs, ys, xs.size)
        g.color = Color(0x10, 0x18, 0x27)
        g.stroke = java.awt.BasicStroke((5 * s).toFloat(), java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND)
        g.drawLine((48 * s).toInt(), (44 * s).toInt(), (48 * s).toInt(), (62 * s).toInt())
        g.drawLine((41 * s).toInt(), (55 * s).toInt(), (48 * s).toInt(), (62 * s).toInt())
        g.drawLine((55 * s).toInt(), (55 * s).toInt(), (48 * s).toInt(), (62 * s).toInt())
        g.dispose()
        return image
    }
}
