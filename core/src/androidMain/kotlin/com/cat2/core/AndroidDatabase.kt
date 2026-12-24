package com.cat2.core

import android.content.Context
import androidx.room3.Room
import com.cat2.core.data.AppDatabase
import com.cat2.core.data.buildAppDatabase

fun createAndroidDatabase(context: Context): AppDatabase {
    val appContext = context.applicationContext
    val dbFile = appContext.getDatabasePath("cat2.db")
    return buildAppDatabase(Room.databaseBuilder<AppDatabase>(context = appContext, name = dbFile.absolutePath))
}
