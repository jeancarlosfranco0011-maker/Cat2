package com.cat2.core.data

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String,
    val title: String,
    val sourceUrl: String,
    val providerId: String,
    val mediaType: String,
    val status: String,
    val progress: Float,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val durationSeconds: Int,
    val errorMessage: String?,
    val createdAt: Long,
    val updatedAt: Long,
    @ColumnInfo(defaultValue = "''") val remoteUrl: String = "",
    @ColumnInfo(defaultValue = "''") val formatId: String = "",
    @ColumnInfo(defaultValue = "''") val formatLabel: String = "",
    @ColumnInfo(defaultValue = "''") val fileName: String = "",
    val checksum: String? = null,
    @ColumnInfo(defaultValue = "''") val licenseLabel: String = "",
    @ColumnInfo(defaultValue = "''") val authorization: String = "",
    @ColumnInfo(defaultValue = "0") val retryCount: Int = 0,
    @ColumnInfo(defaultValue = "0") val nextRetryAt: Long = 0,
)

@Entity(tableName = "library")
data class LibraryEntity(
    @PrimaryKey val id: String,
    val title: String,
    val mediaType: String,
    val sizeBytes: Long,
    val durationSeconds: Int,
    val path: String,
    val addedAt: Long,
    val sourceUrl: String,
    @ColumnInfo(defaultValue = "0") val verified: Boolean = false,
    val checksum: String? = null,
    @ColumnInfo(defaultValue = "''") val licenseLabel: String = "",
)

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val event: String,
    val sizeBytes: Long,
    val timestamp: Long,
    val detail: String?,
    @ColumnInfo(defaultValue = "0") val avgSpeedBps: Long = 0,
)

@Entity(tableName = "settings")
data class SettingEntity(
    @PrimaryKey val key: String,
    val value: String,
)
