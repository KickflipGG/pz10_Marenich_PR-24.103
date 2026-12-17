package com.example.pz10marenich.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.VideoFrameDecoder
import coil.request.ImageRequest
import com.example.pz10marenich.data.MediaRepository
import com.example.pz10marenich.model.MediaEntry
import kotlinx.coroutines.launch

private val tabTitles = listOf("Все", "Фото", "Видео")

/**
 * Главный экран галереи: вкладки, сетка миниатюр и действия с медиафайлами.
 *
 * Создан: 17-12-2026
 * Автор: Участник №1
 */
@Composable
fun GalleryScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val repository = remember { MediaRepository(context) }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var mediaList by remember { mutableStateOf<List<MediaEntry>>(emptyList()) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var hasPermission by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var viewerItem by remember { mutableStateOf<MediaEntry?>(null) }
    var pendingDelete by remember { mutableStateOf<MediaEntry?>(null) }
    var cameraPhotoFile by remember { mutableStateOf<java.io.File?>(null) }
    var cameraVideoFile by remember { mutableStateOf<java.io.File?>(null) }

    val imageLoader = remember {
        ImageLoader.Builder(context)
            .components { add(VideoFrameDecoder.Factory()) }
            .crossfade(true)
            .build()
    }

    fun requiredPermissions(): Array<String> = when {
        Build.VERSION.SDK_INT >= 34 -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        )

        Build.VERSION.SDK_INT >= 33 -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO
        )

        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    fun checkPermission(): Boolean = requiredPermissions().any { permission ->
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    fun refresh() {
        scope.launch {
            mediaList = repository.loadMedia()
            isLoading = false
        }
    }

    fun showMessage(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasPermission = checkPermission()
        if (hasPermission) refresh()
    }

    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        pendingDelete = null
        if (result.resultCode == Activity.RESULT_OK) {
            viewerItem = null
            refresh()
            showMessage("Файл удалён")
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) {
        val file = cameraPhotoFile
        cameraPhotoFile = null
        if (file != null) {
            scope.launch {
                val imported = repository.importToGallery(file, isVideo = false)
                if (imported) {
                    refresh()
                    showMessage("Снимок сохранён в галерею")
                } else {
                    file.delete()
                    showMessage("Снимок не сохранён")
                }
            }
        }
    }

    val captureVideoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CaptureVideo()
    ) {
        val file = cameraVideoFile
        cameraVideoFile = null
        if (file != null) {
            scope.launch {
                val imported = repository.importToGallery(file, isVideo = true)
                if (imported) {
                    refresh()
                    showMessage("Видео сохранено в галерею")
                } else {
                    file.delete()
                    showMessage("Видео не сохранено")
                }
            }
        }
    }

    fun launchCameraPhoto() {
        val file = repository.createCameraTempFile(isVideo = false)
        runCatching {
            val uri = repository.uriForFile(file)
            cameraPhotoFile = file
            takePictureLauncher.launch(uri)
        }.onFailure {
            file.delete()
            showMessage("Не удалось открыть камеру")
        }
    }

    fun launchCameraVideo() {
        val file = repository.createCameraTempFile(isVideo = true)
        runCatching {
            val uri = repository.uriForFile(file)
            cameraVideoFile = file
            captureVideoLauncher.launch(uri)
        }.onFailure {
            file.delete()
            showMessage("Не удалось открыть камеру")
        }
    }

    fun requestDelete(item: MediaEntry) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val sender = MediaStore.createDeleteRequest(
                    context.contentResolver,
                    listOf(item.uri)
                ).intentSender
                pendingDelete = item
                deleteLauncher.launch(IntentSenderRequest.Builder(sender).build())
            }.onFailure { showMessage("Не удалось запросить удаление") }
        } else {
            scope.launch {
                val deleted = repository.deleteMedia(item)
                if (deleted) {
                    viewerItem = null
                    refresh()
                    showMessage("Файл удалён")
                } else {
                    showMessage("Не удалось удалить файл")
                }
            }
        }
    }

    fun requestCopy(item: MediaEntry) {
        scope.launch {
            val result = repository.copyMedia(item)
            if (result.isSuccess) {
                showMessage("Копия сохранена в папку Pz10Gallery")
                refresh()
            } else {
                showMessage("Не удалось скопировать файл")
            }
        }
    }

    LaunchedEffect(Unit) {
        hasPermission = checkPermission()
        if (!hasPermission) {
            permissionLauncher.launch(requiredPermissions())
        }
        if (hasPermission) refresh()
    }

    val currentPermission by rememberUpdatedState(hasPermission)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && currentPermission) {
                refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val filteredMedia = when (selectedTab) {
        1 -> mediaList.filter { !it.isVideo }
        2 -> mediaList.filter { it.isVideo }
        else -> mediaList
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Галерея",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Фото и видео на устройстве: ${mediaList.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { launchCameraPhoto() }) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoCamera,
                        contentDescription = "Снять фото",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = { launchCameraVideo() }) {
                    Icon(
                        imageVector = Icons.Outlined.Videocam,
                        contentDescription = "Снять видео",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                tabTitles.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title, fontWeight = FontWeight.Medium) }
                    )
                }
            }

            when {
                !hasPermission -> PermissionPlaceholder(
                    onRequest = { permissionLauncher.launch(requiredPermissions()) }
                )

                isLoading && mediaList.isEmpty() -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }

                filteredMedia.isEmpty() -> EmptyPlaceholder(isVideoTab = selectedTab == 2)

                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 8.dp,
                        end = 8.dp,
                        top = 10.dp,
                        bottom = 96.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(
                        items = filteredMedia,
                        key = { it.uri.toString() }
                    ) { item ->
                        MediaThumbnail(
                            item = item,
                            imageLoader = imageLoader,
                            onClick = { viewerItem = item }
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 8.dp)
        )

        viewerItem?.let { item ->
            MediaViewerDialog(
                item = item,
                imageLoader = imageLoader,
                onDismiss = { viewerItem = null },
                onCopy = { requestCopy(item) },
                onDelete = { requestDelete(item) }
            )
        }
    }
}

@Composable
private fun PermissionPlaceholder(onRequest: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Outlined.PhotoLibrary,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp)
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Нет доступа к фотографиям и видео",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Разрешите приложению читать медиафайлы, чтобы показать галерею",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))
        Button(onClick = onRequest) {
            Text("Предоставить доступ")
        }
    }
}

@Composable
private fun EmptyPlaceholder(isVideoTab: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (isVideoTab) "Видео не найдены" else "Медиафайлы не найдены",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Снимите фото или видео с помощью кнопок вверху экрана",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MediaThumbnail(
    item: MediaEntry,
    imageLoader: ImageLoader,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(item.uri)
                .crossfade(true)
                .build(),
            imageLoader = imageLoader,
            contentDescription = item.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (item.isVideo) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Видео",
                    color = Color.White,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
