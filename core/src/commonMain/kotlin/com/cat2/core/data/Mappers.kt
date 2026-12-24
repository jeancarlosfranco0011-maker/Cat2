package com.cat2.core.data

import com.cat2.shared.model.DownloadItem
import com.cat2.shared.model.DownloadStatus
import com.cat2.shared.model.HistoryEntry
import com.cat2.shared.model.HistoryEvent
import com.cat2.shared.model.LibraryItem
import com.cat2.shared.model.MediaType

internal inline fun <reified T : Enum<T>> enumOr(value: String, fallback: T): T =
    enumValues<T>().firstOrNull { it.name == value } ?: fallback

internal fun DownloadEntity.toModel() = DownloadItem(
    id = id, title = title, sourceUrl = sourceUrl, providerId = providerId,
    mediaType = enumOr(mediaType, MediaType.VIDEO),
    status = enumOr(status, DownloadStatus.FAILED),
    progress = progress, totalBytes = totalBytes, downloadedBytes = downloadedBytes,
    durationSeconds = durationSeconds, errorMessage = errorMessage,
    createdAt = createdAt, updatedAt = updatedAt,
    remoteUrl = remoteUrl, formatId = formatId, formatLabel = formatLabel, fileName = fileName,
    checksum = checksum, licenseLabel = licenseLabel, authorization = authorization,
    retryCount = retryCount, nextRetryAt = nextRetryAt,
)

internal fun DownloadItem.toEntity() = DownloadEntity(
    id = id, title = title, sourceUrl = sourceUrl, providerId = providerId,
    mediaType = mediaType.name, status = status.name, progress = progress,
    totalBytes = totalBytes, downloadedBytes = downloadedBytes,
    durationSeconds = durationSeconds, errorMessage = errorMessage,
    createdAt = createdAt, updatedAt = updatedAt,
    remoteUrl = remoteUrl, formatId = formatId, formatLabel = formatLabel, fileName = fileName,
    checksum = checksum, licenseLabel = licenseLabel, authorization = authorization,
    retryCount = retryCount, nextRetryAt = nextRetryAt,
)

internal fun LibraryEntity.toModel() = LibraryItem(
    id = id, title = title, mediaType = enumOr(mediaType, MediaType.VIDEO),
    sizeBytes = sizeBytes, durationSeconds = durationSeconds, path = path,
    addedAt = addedAt, sourceUrl = sourceUrl, verified = verified, checksum = checksum, licenseLabel = licenseLabel,
)

internal fun LibraryItem.toEntity() = LibraryEntity(
    id = id, title = title, mediaType = mediaType.name, sizeBytes = sizeBytes,
    durationSeconds = durationSeconds, path = path, addedAt = addedAt, sourceUrl = sourceUrl,
    verified = verified, checksum = checksum, licenseLabel = licenseLabel,
)

internal fun HistoryEntity.toModel() = HistoryEntry(
    id = id, title = title, event = enumOr(event, HistoryEvent.FAILED),
    sizeBytes = sizeBytes, timestamp = timestamp, detail = detail, avgSpeedBps = avgSpeedBps,
)

internal fun HistoryEntry.toEntity() = HistoryEntity(
    id = id, title = title, event = event.name, sizeBytes = sizeBytes,
    timestamp = timestamp, detail = detail, avgSpeedBps = avgSpeedBps,
)
