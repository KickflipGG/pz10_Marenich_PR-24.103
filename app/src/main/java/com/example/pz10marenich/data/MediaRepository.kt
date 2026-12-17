package com.example.pz10marenich.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.pz10marenich.model.MediaEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Репозиторий медиафайлов: чтение из MediaStore, копирование, удаление
 * и импорт снимков и видео, снятых камерой.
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
     * Создает временный файл в кэше приложения для съёмки камерой.
     * Камера пишет снимок в этот файл, а затем он импортируется в MediaStore.
     *
     * @param isVideo true для видеофайла
     * @return новый пустой файл во внутренней папке camera
     */
    fun createCameraTempFile(isVideo: Boolean): File {
        val directory = File(context.cacheDir, "camera").apply { mkdirs() }
        val extension = if (isVideo) "mp4" else "jpg"
        return File(directory, "pz10_${System.currentTimeMillis()}.$extension")
    }

    /**
     * Возвращает content-URI для передачи камере через FileProvider.
     *
     * @param file временный файл, созданный createCameraTempFile
     */
    fun uriForFile(file: File): Uri =
        FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)

    /**
     * Импортирует снятый камерой файл в общую галерею от имени приложения.
     * После импорта файл принадлежит приложению и виден даже при ограниченном доступе.
     *
     * @param file временный файл с готовым фото или видео
     * @param isVideo true для видеофайла
     * @return true, если файл успешно добавлен в MediaStore
     */
    suspend fun importToGallery(file: File, isVideo: Boolean): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!file.exists() || file.length() == 0L) return@runCatching false
                val resolver = context.contentResolver
                val collection = if (isVideo) {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                } else {
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                }
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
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
                val target = resolver.insert(collection, values)
                    ?: throw IllegalStateException("Не удалось создать запись в MediaStore")
                try {
                    resolver.openOutputStream(target).use { output ->
                        requireNotNull(output) { "Нет доступа к новому файлу" }
                        file.inputStream().use { input -> input.copyTo(output) }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                        resolver.update(target, done, null, null)
                    }
                    file.delete()
                    true
                } catch (exception: Exception) {
                    resolver.delete(target, null, null)
                    throw exception
                }
            }.getOrDefault(false)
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
