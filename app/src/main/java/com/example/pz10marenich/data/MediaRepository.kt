package com.example.pz10marenich.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.pz10marenich.model.MediaEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Репозиторий медиафайлов: чтение из MediaStore, копирование, удаление
 * и подготовка файлов для съёмки камерой.
 *
 * Создан: 17-12-2026
 * Автор: Участник №1
 */
class MediaRepository(private val context: Context) {

    /**
     * Загружает фотографии и видео из MediaStore, сортирует по дате добавления.
     * При отсутствии доступа к одной из коллекций возвращает то, что доступно.
     */
    suspend fun loadMedia(): List<MediaEntry> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val result = mutableListOf<MediaEntry>()
        val collections = listOf(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI to false,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI to true
        )

        collections.forEach { (collection, isVideo) ->
            val projection = arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.DATE_ADDED
            )
            val sortOrder = "${MediaStore.MediaColumns.DATE_ADDED} DESC"

            try {
                resolver.query(
                    collection,
                    projection,
                    null,
                    null,
                    sortOrder
                )?.use { cursor ->
                    val idColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                    val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                    val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idColumn)
                        val name = cursor.getString(nameColumn) ?: "Без имени"
                        val date = cursor.getLong(dateColumn)
                        val uri = ContentUris.withAppendedId(collection, id)
                        result.add(
                            MediaEntry(
                                id = id,
                                uri = uri,
                                name = name,
                                isVideo = isVideo,
                                dateAddedSeconds = date
                            )
                        )
                    }
                }
            } catch (exception: SecurityException) {
                // Доступ к этой коллекции не предоставлен — пропускаем её
            }
        }

        result.sortedByDescending { it.dateAddedSeconds }
    }

    /**
     * Создает запись в MediaStore для будущего снимка или видео с камеры.
     *
     * @param isVideo true для видеофайла
     * @return Uri нового файла или null при ошибке
     */
    fun createCameraUri(isVideo: Boolean): Uri? {
        val resolver = context.contentResolver
        val timestamp = System.currentTimeMillis()
        val values = ContentValues().apply {
            put(
                MediaStore.MediaColumns.DISPLAY_NAME,
                if (isVideo) "VID_$timestamp.mp4" else "IMG_$timestamp.jpg"
            )
            put(MediaStore.MediaColumns.MIME_TYPE, if (isVideo) "video/mp4" else "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    (if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES) +
                        "/Pz10Gallery"
                )
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }
        val collection = if (isVideo) {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        return runCatching { resolver.insert(collection, values) }.getOrNull()
    }

    /** Снимает признак IS_PENDING после успешной съёмки. */
    fun finishPending(uri: Uri) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            runCatching { context.contentResolver.update(uri, values, null, null) }
        }
    }

    /** Удаляет незавершенную запись, если съёмка отменена. */
    fun discardPending(uri: Uri) {
        runCatching { context.contentResolver.delete(uri, null, null) }
    }

    /**
     * Копирует файл в отдельную папку Pictures/Pz10Gallery или Movies/Pz10Gallery.
     *
     * @param entry исходный медиафайл
     */
    suspend fun copyMedia(entry: MediaEntry): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val collection = if (entry.isVideo) {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
            val mime = resolver.getType(entry.uri) ?: if (entry.isVideo) "video/mp4" else "image/jpeg"
            val stem = entry.name.substringBeforeLast('.')
            val extension = entry.name.substringAfterLast('.', if (entry.isVideo) "mp4" else "jpg")
            val values = ContentValues().apply {
                put(
                    MediaStore.MediaColumns.DISPLAY_NAME,
                    "copy_${stem}_${System.currentTimeMillis()}.$extension"
                )
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.MediaColumns.RELATIVE_PATH,
                        (if (entry.isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES) +
                            "/Pz10Gallery"
                    )
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            }
            val target = resolver.insert(collection, values)
                ?: throw IllegalStateException("Не удалось создать файл для копии")
            try {
                resolver.openInputStream(entry.uri).use { input ->
                    requireNotNull(input) { "Нет доступа к исходному файлу" }
                    resolver.openOutputStream(target).use { output ->
                        requireNotNull(output) { "Нет доступа к новому файлу" }
                        input.copyTo(output)
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                    resolver.update(target, done, null, null)
                }
            } catch (exception: Exception) {
                resolver.delete(target, null, null)
                throw exception
            }
        }
    }

    /**
     * Удаляет медиафайл напрямую (для старых версий Android).
     *
     * @return true, если файл удален
     */
    suspend fun deleteMedia(entry: MediaEntry): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.delete(entry.uri, null, null) > 0
        }.getOrDefault(false)
    }
}
