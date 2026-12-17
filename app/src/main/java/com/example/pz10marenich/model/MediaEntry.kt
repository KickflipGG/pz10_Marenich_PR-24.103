package com.example.pz10marenich.model

import android.net.Uri

/**
 * Один элемент галереи: фотография или видео из MediaStore.
 *
 * Создан: 17-12-2026
 * Автор: Участник №1
 */
data class MediaEntry(
    val id: Long,
    val uri: Uri,
    val name: String,
    val isVideo: Boolean,
    val dateAddedSeconds: Long
)
