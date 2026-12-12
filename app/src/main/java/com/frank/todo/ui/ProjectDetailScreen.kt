package com.frank.todo.ui

import android.app.Activity
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.SubcomposeAsyncImage
import com.frank.todo.data.AppDatabase
import com.frank.todo.preferences.PageEffect
import com.frank.todo.preferences.SettingsManager
import com.frank.todo.viewmodel.ProjectDetailViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectDetailScreen(projectId: Long, onBack: () -> Unit) {
    val context = LocalContext.current
    val dao = remember { AppDatabase.getInstance(context).projectDao() }
    val vm: ProjectDetailViewModel = viewModel(
        key = "project_$projectId",
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                ProjectDetailViewModel(dao, projectId) as T
        }
    )
    val project by vm.project.collectAsState()
    val images by vm.images.collectAsState()

    val settingsManager = remember { SettingsManager(context) }
    val currentEffect by settingsManager.pageEffect.collectAsState(initial = PageEffect.PARALLAX)

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris: List<Uri> -> vm.importImages(context, uris) }

    val pagerState = rememberPagerState(pageCount = { images.size })
    val scope = rememberCoroutineScope()

    // UI 显隐控制
    var isUiVisible by remember { mutableStateOf(true) }

    // 缩放状态：记录当前图片是否被放大（放大后锁死翻页）
    var isZoomedIn by remember { mutableStateOf(false) }

    // 沉浸式状态栏
    val view = LocalView.current
    val window = (context as Activity).window
    val insetsController = WindowCompat.getInsetsController(window, view)

    LaunchedEffect(isUiVisible) {
        if (isUiVisible) {
            insetsController.show(WindowInsetsCompat.Type.systemBars())
        } else {
            insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    DisposableEffect(Unit) {
        onDispose { insetsController.show(WindowInsetsCompat.Type.systemBars()) }
    }

    // 1.5 秒自动隐藏逻辑：如果 UI 可见，且没放大，1.5秒后隐藏
    LaunchedEffect(isUiVisible, pagerState.currentPage, isZoomedIn) {
        if (isUiVisible && !isZoomedIn) {
            delay(1500)
            isUiVisible = false
        }
    }

    // 放大图片时，立即强制隐藏 UI
    LaunchedEffect(isZoomedIn) {
        if (isZoomedIn) {
            isUiVisible = false
        }
    }

    // 切换图片时重置缩放状态
    LaunchedEffect(pagerState.currentPage) {
        isZoomedIn = false
    }

    // 手势处理
    val interactionModifier = Modifier
        .pointerInput(currentEffect, isZoomedIn) {
            // 只有在原大状态下，单击才控制 UI 显隐
            if (!isZoomedIn) {
                detectTapGestures(onTap = {
                    if (images.isNotEmpty()) isUiVisible = !isUiVisible
                })
            }
        }
        .then(
            if (currentEffect == PageEffect.HARD_CUT && !isZoomedIn) {
                Modifier.pointerInput(images.size) {
                    var totalDrag = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { totalDrag = 0f },
                        onDragEnd = {
                            if (totalDrag < -50f && pagerState.currentPage < images.size - 1) {
                                scope.launch { pagerState.scrollToPage(pagerState.currentPage + 1) }
                            } else if (totalDrag > 50f && pagerState.currentPage > 0) {
                                scope.launch { pagerState.scrollToPage(pagerState.currentPage - 1) }
                            }
                        }
                    ) { change, dragAmount ->
                        totalDrag += dragAmount
                        change.consume()
                    }
                }
            } else Modifier
        )

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusable()
            .onKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown) {
                    val targetPage = when (keyEvent.key) {
                        Key.PageDown, Key.DirectionRight -> pagerState.currentPage + 1
                        Key.PageUp, Key.DirectionLeft -> pagerState.currentPage - 1
                        else -> pagerState.currentPage
                    }
                    if (targetPage != pagerState.currentPage && targetPage in images.indices) {
                        scope.launch {
                            if (currentEffect == PageEffect.HARD_CUT) {
                                pagerState.scrollToPage(targetPage)
                            } else {
                                pagerState.animateScrollToPage(targetPage)
                            }
                        }
                        true
                    } else false
                } else false
            }
            .then(interactionModifier)
    ) {
        if (images.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("还没有图片", color = Color.White.copy(alpha = 0.5f), fontSize = 16.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }) {
                        Text("从相册导入")
                    }
                }
            }
        } else {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = !isZoomedIn && currentEffect != PageEffect.HARD_CUT
            ) { page ->
                val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                val absOffset = abs(pageOffset)

                ZoomableImage(
                    filePath = images[page].filePath,
                    currentEffect = currentEffect,
                    pageOffset = pageOffset,
                    absOffset = absOffset,
                    onZoomChanged = { zoomed -> isZoomedIn = zoomed }
                )
            }
        }

        // 顶部栏
        AnimatedVisibility(
            visible = isUiVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.6f))
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 44.dp, start = 8.dp, end = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = Color.White)
                    }
                    Text(
                        project?.name ?: "",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }) {
                        Icon(Icons.Rounded.Add, contentDescription = "导入图片", tint = Color.White)
                    }
                }
            }
        }

        // 底部页码
        AnimatedVisibility(
            visible = isUiVisible && images.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Text(
                "${pagerState.currentPage + 1} / ${images.size}",
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 14.sp,
                modifier = Modifier
                    .padding(bottom = 40.dp)
                    .background(Color.Black.copy(alpha = 0.3f), shape = MaterialTheme.shapes.small)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun ZoomableImage(
    filePath: String,
    currentEffect: PageEffect,
    pageOffset: Float,
    absOffset: Float,
    onZoomChanged: (Boolean) -> Unit
) {
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var isZoomed by remember { mutableStateOf(false) }

    LaunchedEffect(scale) {
        val zoomed = scale > 1.05f
        if (zoomed != isZoomed) {
            isZoomed = zoomed
            onZoomChanged(zoomed)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val zoomChange = event.calculateZoom()
                        val panChange = event.calculatePan()

                        if (scale > 1f || event.changes.size > 1) {
                            val oldScale = scale
                            val newScale = (oldScale * zoomChange).coerceIn(1f, 5f)
                            scale = newScale

                            if (scale > 1f) {
                                val maxX = (scale - 1) * size.width / 2
                                val maxY = (scale - 1) * size.height / 2
                                offset = Offset(
                                    x = (offset.x + panChange.x).coerceIn(-maxX, maxX),
                                    y = (offset.y + panChange.y).coerceIn(-maxY, maxY)
                                )
                            } else {
                                offset = Offset.Zero
                            }

                            event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = {
                    if (scale > 1f) {
                        scale = 1f
                        offset = Offset.Zero
                    } else {
                        scale = 2f
                    }
                })
            }
    ) {
        SubcomposeAsyncImage(
            model = File(filePath),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (scale == 1f) {
                        when (currentEffect) {
                            PageEffect.NORMAL -> {}
                            PageEffect.PARALLAX -> {
                                translationX = pageOffset * size.width * 0.3f
                                scaleX = 1f - absOffset * 0.15f
                                scaleY = 1f - absOffset * 0.15f
                                alpha = 1f - absOffset * 0.6f
                            }
                            PageEffect.CARD_STACK -> {
                                val s = 1f - absOffset * 0.3f
                                scaleX = s
                                scaleY = s
                                translationX = pageOffset * size.width * 0.5f
                                alpha = 1f - absOffset * 0.4f
                            }
                            PageEffect.HARD_CUT -> {
                                translationX = 0f
                                scaleX = 1f
                                scaleY = 1f
                            }
                        }
                    }

                    if (scale > 1f) {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
                },
            loading = {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = Color.Gray,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        )
    }
}