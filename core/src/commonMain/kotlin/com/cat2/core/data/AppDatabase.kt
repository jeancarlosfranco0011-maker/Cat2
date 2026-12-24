package com.cat2.core.data

import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers

@Database(
    entities = [DownloadEntity::class, LibraryEntity::class, HistoryEntity::class, SettingEntity::class],
    version = 3,
    exportSchema = true,
)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun downloadDao(): DownloadDao
    abstract fun libraryDao(): LibraryDao
    abstract fun historyDao(): HistoryDao
    abstract fun settingsDao(): SettingsDao
}

// Room genera la implementación "actual" de este objeto para cada destino.
@Suppress("KotlinNoActualForExpect", "EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}

/** Configuración común: SQLite incluido en la app (mismo motor en Android y Windows). */
fun buildAppDatabase(builder: RoomDatabase.Builder<AppDatabase>): AppDatabase =
    builder
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.Default)
        .build()

/** Fase 4: columnas para transferencias reales y verificación de archivos. No borra datos existentes. */
val MIGRATION_1_2: Migration = object : Migration(1, 2) {
    override suspend fun migrate(connection: SQLiteConnection) {
        val textColumns = listOf("remoteUrl", "formatId", "formatLabel", "fileName", "licenseLabel", "authorization")
        textColumns.forEach { connection.execSQL("ALTER TABLE downloads ADD COLUMN $it TEXT NOT NULL DEFAULT ''") }
        connection.execSQL("ALTER TABLE downloads ADD COLUMN checksum TEXT")
        connection.execSQL("ALTER TABLE library ADD COLUMN verified INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE library ADD COLUMN checksum TEXT")
        connection.execSQL("ALTER TABLE library ADD COLUMN licenseLabel TEXT NOT NULL DEFAULT ''")
    }
}

/** Fase 5: reintentos automáticos y velocidad media en el historial. No borra datos existentes. */
val MIGRATION_2_3: Migration = object : Migration(2, 3) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE downloads ADD COLUMN retryCount INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE downloads ADD COLUMN nextRetryAt INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE history ADD COLUMN avgSpeedBps INTEGER NOT NULL DEFAULT 0")
    }
}
