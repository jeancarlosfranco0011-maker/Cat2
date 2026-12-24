package com.cat2.core

import androidx.room3.Room
import com.cat2.core.data.AppDatabase
import com.cat2.core.data.buildAppDatabase
import java.io.File

/** Carpeta de datos de Cat2 en Windows: %APPDATA%\Cat2 (o ~/.cat2 en otros sistemas). */
fun desktopDataDirectory(): File {
    val appData = System.getenv("APPDATA")
    val dir = if (appData != null) File(appData, "Cat2") else File(System.getProperty("user.home"), ".cat2")
    dir.mkdirs()
    return dir
}

fun createDesktopDatabase(): AppDatabase {
    val dbFile = File(desktopDataDirectory(), "cat2.db")
    return buildAppDatabase(Room.databaseBuilder<AppDatabase>(name = dbFile.absolutePath))
}
