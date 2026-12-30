package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.Coil
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.request.ImageRequest
import coil.size.Dimension
import coil.size.Size
import com.example.domain.model.DataSaverMode
import com.example.domain.model.DualPageMode
import com.example.domain.model.ReaderDirection
import com.example.domain.model.ReaderLayout
import com.example.data.discord.DiscordPresenceManager
import com.example.ui.components.FlowbornIcons
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.NovelReaderTheme
import com.example.domain.model.ReaderContentType
import com.example.domain.model.ReaderMode
import com.example.domain.model.ReaderSettings
import com.example.ui.components.KindBadge
import com.example.ui.components.rememberReducedMotionEnabled
import com.example.ui.theme.LocalFlowbornColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    viewModel: ReaderViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val readerSettings by viewModel.readerSettings.collectAsStateWithLifecycle()
    val colors = LocalFlowbornColors.current

    var hudVisible by remember { mutableStateOf(true) }
    var showChapterSheet by remember { mutableStateOf(false) }
    var showSourceSheet by remember { mutableStateOf(false) }
    var showReaderSettings by remember { mutableStateOf(false) }

    val view = LocalView.current
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lightSystemBars = colors.isLight

    LaunchedEffect(state.title, state.currentChapter?.displayLabel) {
        DiscordPresenceManager.showReader(state.title, state.currentChapter?.displayLabel)
    }

    DisposableEffect(Unit) {
        onDispose { DiscordPresenceManager.showBrowsing() }
    }

    DisposableEffect(readerSettings.keepScreenOn) {
        view.keepScreenOn = readerSettings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    DisposableEffect(activity, showReaderSettings) {
        if (activity == null || showReaderSettings) {
            onDispose { }
        } else {
            val window = activity.window
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            WindowCompat.setDecorFitsSystemWindows(window, false)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
            controller.hide(WindowInsetsCompat.Type.systemBars())
            onDispose {
                controller.show(WindowInsetsCompat.Type.systemBars())
                controller.isAppearanceLightStatusBars = lightSystemBars
                controller.isAppearanceLightNavigationBars = lightSystemBars
            }
        }
    }

    LaunchedEffect(hudVisible, state.isLoading, showChapterSheet, showSourceSheet, showReaderSettings) {
        if (hudVisible && !state.isLoading && !showChapterSheet && !showSourceSheet && !showReaderSettings) {
            delay(4000)
            hudVisible = false
        }
    }

    if (showReaderSettings) {
        ReaderSettingsScreen(
            settings = readerSettings,
            onUpdate = viewModel::updateReaderSettings,
            onBack = { showReaderSettings = false },
        )
        return
    }

    val novelBg = when (state.novelTheme) {
        NovelReaderTheme.DARK -> colors.ink
        NovelReaderTheme.SEPIA -> Color(0xFFF4ECD8)
        NovelReaderTheme.LIGHT -> Color(0xFFFAFAFA)
    }
    val novelTextColor = when (state.novelTheme) {
        NovelReaderTheme.DARK -> colors.mist
        NovelReaderTheme.SEPIA -> Color(0xFF3A2D1F)
        NovelReaderTheme.LIGHT -> Color(0xFF181A1F)
    }
    val novelSubColor = when (state.novelTheme) {
        NovelReaderTheme.DARK -> colors.mistMuted
        NovelReaderTheme.SEPIA -> Color(0xFF6B5A45)
        NovelReaderTheme.LIGHT -> Color(0xFF5A6170)
    }

    val canvasBackground = if (state.contentType == ReaderContentType.NOVEL_TEXT) novelBg else Color.Black

    val stripLayout = readerSettings.layout == ReaderLayout.CONTINUOUS_STRIP
    val dualPage = readerSettings.layout == ReaderLayout.DUAL_PAGE &&
        readerSettings.dualPage != DualPageMode.NONE
    val reversePaged = readerSettings.direction == ReaderDirection.RIGHT_TO_LEFT
    val reverseVertical = readerSettings.direction == ReaderDirection.BOTTOM_TO_TOP
    val visiblePages = remember(state.pageUrls, readerSettings.skipJpeg) {
        if (readerSettings.skipJpeg) state.pageUrls.filterNot { isJpegUrl(it) } else state.pageUrls
    }

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    val effectiveQuality = if (readerSettings.dataSaverMode == DataSaverMode.AUTOMATIC) {
        (readerSettings.imageQuality * 70 / 100).coerceIn(ReaderSettings.MIN_QUALITY, ReaderSettings.MAX_QUALITY)
    } else {
        readerSettings.imageQuality.coerceIn(ReaderSettings.MIN_QUALITY, ReaderSettings.MAX_QUALITY)
    }

    LaunchedEffect(state.currentPageIndex, visiblePages, readerSettings.trueColors, effectiveQuality, readerSettings.dataSaverMode) {
        if (visiblePages.isEmpty()) return@LaunchedEffect
        if (state.contentType == ReaderContentType.NOVEL_TEXT) return@LaunchedEffect
        val screenWidth = context.resources.displayMetrics.widthPixels
        if (screenWidth <= 0) return@LaunchedEffect
        val widthPx = (screenWidth * effectiveQuality / 100f)
            .toInt()
            .coerceAtLeast(1)
        val requestSize = Size(Dimension.Pixels(widthPx), Dimension.Undefined)
        val bitmapConfig = if (readerSettings.trueColors) {
            Bitmap.Config.ARGB_8888
        } else {
            Bitmap.Config.RGB_565
        }
        val loader = Coil.imageLoader(context)
        val start = state.currentPageIndex
        buildList {
            add(start - 1)
            addAll((start + 1)..(start + 3))
        }
            .filter { it in visiblePages.indices }
            .forEach { index ->
                loader.enqueue(
                    ImageRequest.Builder(context)
                        .data(visiblePages[index])
                        .size(requestSize)
                        .allowRgb565(!readerSettings.trueColors)
                        .bitmapConfig(bitmapConfig)
                        .build()
                )
            }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(canvasBackground),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .focusRequester(focusRequester)
                .focusable()
                .onPreviewKeyEvent { event ->
                if (!readerSettings.volumeButtons || event.type != KeyEventType.KeyDown) {
                    false
                } else {
                    val delta = when (event.key) {
                        Key.VolumeUp -> 1
                        Key.VolumeDown -> -1
                        else -> 0
                    }
                    if (delta == 0) {
                        false
                    } else {
                        val total = if (state.contentType == ReaderContentType.NOVEL_TEXT) {
                            state.novelParagraphs.size
                        } else {
                            state.pageUrls.size
                        }
                        val next = state.currentPageIndex + delta
                        when {
                            next in 0 until total -> viewModel.requestPage(next)
                            readerSettings.overScrollChapter && delta > 0 -> viewModel.openNextChapter()
                            readerSettings.overScrollChapter && delta < 0 -> viewModel.openPreviousChapter()
                        }
                        true
                    }
                }
            }
                .pointerInput(
                    readerSettings.tapToTurnPage,
                    readerSettings.layout,
                    readerSettings.dualPage,
                    readerSettings.direction,
                    readerSettings.overScrollChapter,
                    state.currentPageIndex,
                    state.pageUrls.size,
                    state.novelParagraphs.size,
                    state.contentType,
                ) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val downTime = down.uptimeMillis
                        var moved = false
                        var multiTouch = false
                        var finalUptime = downTime
                        do {
                            val event = awaitPointerEvent()
                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount > 1) multiTouch = true
                            event.changes.forEach { change ->
                                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                    moved = true
                                }
                                if (!change.pressed) finalUptime = change.uptimeMillis
                            }
                        } while (event.changes.any { it.pressed })
                        if (!moved && !multiTouch && finalUptime - downTime < 350L) {
                            val delta = if (
                                readerSettings.tapToTurnPage &&
                                size.width > 0 &&
                                size.height > 0
                            ) {
                                readerTapPageDelta(
                                    settings = readerSettings,
                                    xFraction = down.position.x / size.width,
                                    yFraction = down.position.y / size.height,
                                )
                            } else {
                                null
                            }
                            if (delta == null) {
                                hudVisible = !hudVisible
                            } else {
                                val total = if (state.contentType == ReaderContentType.NOVEL_TEXT) {
                                    state.novelParagraphs.size
                                } else {
                                    state.pageUrls.size
                                }
                                val pageStep = if (
                                    readerSettings.layout == ReaderLayout.DUAL_PAGE &&
                                    readerSettings.dualPage != DualPageMode.NONE
                                ) 2 else 1
                                val pageDelta = delta * pageStep
                                val next = state.currentPageIndex + pageDelta
                                when {
                                    next in 0 until total -> viewModel.requestPage(next)
                                    readerSettings.overScrollChapter && pageDelta > 0 -> viewModel.openNextChapter()
                                    readerSettings.overScrollChapter && pageDelta < 0 -> viewModel.openPreviousChapter()
                                }
                            }
                        }
                    }
                }
                .testTag("reader_screen"),
        ) {
        when {
            state.isLoading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(color = colors.accent)
                        Text(
                            text = if (state.isNovel) {
                                "Extracting novel chapter from ${state.activeSourceName}…"
                            } else {
                                "Loading pages from ${state.activeSourceName}…"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (state.contentType == ReaderContentType.NOVEL_TEXT) novelSubColor else colors.mistMuted,
                        )
                    }
                }
            }

            state.errorMessage != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = colors.inkRaised,
                        border = BorderStroke(1.dp, colors.inkBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = if (state.isNovel) "Novel chapter unavailable" else "Pages unavailable",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.mist,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = state.errorMessage ?: "Could not load chapter.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.mistMuted,
                                textAlign = TextAlign.Center,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedButton(
                                    onClick = viewModel::retry,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, colors.inkBorder),
                                ) {
                                    Icon(
                                        imageVector = FlowbornIcons.Refresh,
                                        contentDescription = null,
                                        tint = colors.mist,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.retry), color = colors.mist)
                                }
                                Button(
                                    onClick = { showSourceSheet = true },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.accent,
                                        contentColor = colors.ink,
                                    ),
                                    modifier = Modifier.testTag("reader_error_switch_source"),
                                ) {
                                    Icon(
                                        imageVector = FlowbornIcons.SwapHoriz,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Switch Source")
                                }
                            }
                        }
                    }
                }
            }

            state.contentType == ReaderContentType.NOVEL_TEXT -> {
                key(state.currentChapter?.id, state.activeSourceId) {
                    val startIdx = state.initialScrollIndex.coerceIn(
                        0,
                        (state.novelParagraphs.size - 1).coerceAtLeast(0),
                    )
                    val listState = rememberLazyListState(initialFirstVisibleItemIndex = startIdx)
                    LaunchedEffect(listState.firstVisibleItemIndex) {
                        val paragraphIndex = (listState.firstVisibleItemIndex - 1).coerceAtLeast(0)
                        viewModel.onPageVisible(paragraphIndex)
                    }
                    val fontFamily = if (state.novelSerif) FontFamily.Serif else FontFamily.SansSerif

                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(top = 92.dp, bottom = 148.dp, start = 20.dp, end = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("novel_reader_list"),
                    ) {
                        item(key = "novel_header") {
                            Column(
                                modifier = Modifier
                                    .widthIn(max = 680.dp)
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = state.chapterTitle.ifBlank {
                                        state.currentChapter?.displayLabel ?: state.title
                                    },
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = fontFamily,
                                    ),
                                    color = novelTextColor,
                                )
                                Text(
                                    text = "${state.activeSourceName} • ~${state.estimatedMinutes.coerceAtLeast(1)} min read • ${state.novelParagraphs.size} paragraphs",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = novelSubColor,
                                )
                            }
                        }

                        if (state.novelImages.isNotEmpty()) {
                            itemsIndexed(state.novelImages, key = { idx, url -> "ill_${idx}_$url" }) { idx, url ->
                                ReaderPageImage(
                                    url = url,
                                    pageNumber = idx + 1,
                                    contentScale = ContentScale.FillWidth,
                                    manualZoom = false,
                                    trueColors = readerSettings.trueColors,
                                    reserveAspectRatio = true,
                                    imageQuality = effectiveQuality,
                                    modifier = Modifier
                                        .widthIn(max = 640.dp)
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp)),
                                )
                            }
                        }

                        itemsIndexed(
                            state.novelParagraphs,
                            key = { idx, _ -> "p_$idx" },
                        ) { _, paragraph ->
                            Text(
                                text = paragraph,
                                color = novelTextColor,
                                fontSize = state.novelFontSizeSp.sp,
                                lineHeight = (state.novelFontSizeSp * 1.65f).sp,
                                fontFamily = fontFamily,
                                modifier = Modifier
                                    .widthIn(max = 680.dp)
                                    .fillMaxWidth(),
                            )
                        }

                        item(key = "novel_footer_nav") {
                            Row(
                                modifier = Modifier
                                    .widthIn(max = 680.dp)
                                    .fillMaxWidth()
                                    .padding(top = 18.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                OutlinedButton(
                                    onClick = viewModel::openPreviousChapter,
                                    border = BorderStroke(1.dp, novelSubColor.copy(alpha = 0.45f)),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Previous", color = novelTextColor)
                                }
                                Button(
                                    onClick = viewModel::openNextChapter,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.accent,
                                        contentColor = colors.ink,
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Next Chapter", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            stripLayout -> {
                key(state.currentChapter?.id, state.activeSourceId) {
                    val startIdx = state.initialScrollIndex.coerceIn(
                        0,
                        (visiblePages.size - 1).coerceAtLeast(0),
                    )
                    val listState = rememberLazyListState(initialFirstVisibleItemIndex = startIdx)
                    LaunchedEffect(listState.firstVisibleItemIndex) {
                        viewModel.onPageVisible(listState.firstVisibleItemIndex)
                    }
                    LaunchedEffect(state.pageRequest) {
                        val requested = state.pageRequest ?: return@LaunchedEffect
                        if (visiblePages.isNotEmpty()) {
                            listState.animateScrollToItem(
                                requested.coerceIn(0, visiblePages.lastIndex),
                            )
                        }
                        viewModel.onPageRequestHandled()
                    }
                    val stripScale = when {
                        readerSettings.cropBorders -> ContentScale.Crop
                        readerSettings.horizontalSize || readerSettings.wrapImages -> ContentScale.FillWidth
                        else -> ContentScale.Fit
                    }
                    val pageSpacing = if (readerSettings.spacedPages && !readerSettings.wrapImages) 8.dp else 0.dp
                    LazyColumn(
                        state = listState,
                        reverseLayout = reverseVertical,
                        verticalArrangement = if (pageSpacing > 0.dp) Arrangement.spacedBy(pageSpacing) else Arrangement.Top,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        itemsIndexed(visiblePages, key = { idx, url -> "${idx}_$url" }) { idx, url ->
                            ReaderPageImage(
                                url = url,
                                pageNumber = idx + 1,
                                contentScale = stripScale,
                                manualZoom = readerSettings.manualZoom,
                                trueColors = readerSettings.trueColors,
                                reserveAspectRatio = stripScale != ContentScale.Crop,
                                imageQuality = effectiveQuality,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            readerSettings.layout == ReaderLayout.VERTICAL_PAGE -> {
                key(state.currentChapter?.id, state.activeSourceId) {
                    val startIdx = state.initialScrollIndex.coerceIn(
                        0,
                        (visiblePages.size - 1).coerceAtLeast(0),
                    )
                    val pagerState = rememberPagerState(
                        initialPage = startIdx,
                        pageCount = { visiblePages.size },
                    )
                    LaunchedEffect(pagerState.currentPage) {
                        viewModel.onPageVisible(pagerState.currentPage)
                    }
                    LaunchedEffect(state.pageRequest) {
                        val requested = state.pageRequest ?: return@LaunchedEffect
                        if (visiblePages.isNotEmpty()) {
                            pagerState.animateScrollToPage(
                                requested.coerceIn(0, visiblePages.lastIndex),
                            )
                        }
                        viewModel.onPageRequestHandled()
                    }
                    val verticalScale = when {
                        readerSettings.cropBorders -> ContentScale.Crop
                        readerSettings.horizontalSize || readerSettings.wrapImages -> ContentScale.FillWidth
                        else -> ContentScale.Fit
                    }
                    VerticalPager(
                        state = pagerState,
                        reverseLayout = reverseVertical,
                        modifier = Modifier.fillMaxSize(),
                    ) { page ->
                        if (page in visiblePages.indices) {
                            ReaderPageImage(
                                url = visiblePages[page],
                                pageNumber = page + 1,
                                contentScale = verticalScale,
                                manualZoom = readerSettings.manualZoom,
                                trueColors = readerSettings.trueColors,
                                reserveAspectRatio = false,
                                imageQuality = effectiveQuality,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }

            else -> {
                key(state.currentChapter?.id, state.activeSourceId) {
                    val pagesPerSpread = if (dualPage) 2 else 1
                    val spreadCount =
                        ((visiblePages.size + pagesPerSpread - 1) / pagesPerSpread).coerceAtLeast(0)
                    val startSpread = (state.initialScrollIndex / pagesPerSpread)
                        .coerceIn(0, (spreadCount - 1).coerceAtLeast(0))
                    val pagerState = rememberPagerState(
                        initialPage = startSpread,
                        pageCount = { spreadCount },
                    )
                    LaunchedEffect(pagerState.currentPage) {
                        viewModel.onPageVisible(pagerState.currentPage * pagesPerSpread)
                    }
                    LaunchedEffect(state.pageRequest) {
                        val requested = state.pageRequest ?: return@LaunchedEffect
                        if (spreadCount > 0) {
                            pagerState.animateScrollToPage(
                                (requested / pagesPerSpread).coerceIn(0, spreadCount - 1),
                            )
                        }
                        viewModel.onPageRequestHandled()
                    }
                    HorizontalPager(
                        state = pagerState,
                        reverseLayout = reversePaged,
                        modifier = Modifier.fillMaxSize(),
                    ) { spread ->
                        if (dualPage) {
                            val first = spread * 2
                            val order = if (reversePaged) intArrayOf(1, 0) else intArrayOf(0, 1)
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                order.forEach { offset ->
                                    val index = first + offset
                                    if (index in visiblePages.indices) {
                                        ReaderPageImage(
                                            url = visiblePages[index],
                                            pageNumber = index + 1,
                                            contentScale = if (readerSettings.cropBorders) {
                                                ContentScale.Crop
                                            } else {
                                                ContentScale.Fit
                                            },
                                            manualZoom = readerSettings.manualZoom,
                                            trueColors = readerSettings.trueColors,
                                            reserveAspectRatio = false,
                                            imageQuality = effectiveQuality,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight(),
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        } else {
                            val index = spread
                            if (index in visiblePages.indices) {
                                ReaderPageImage(
                                    url = visiblePages[index],
                                    pageNumber = index + 1,
                                    contentScale = if (readerSettings.cropBorders) {
                                        ContentScale.Crop
                                    } else {
                                        ContentScale.Fit
                                    },
                                    manualZoom = readerSettings.manualZoom,
                                    trueColors = readerSettings.trueColors,
                                    reserveAspectRatio = false,
                                    imageQuality = effectiveQuality,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }
            }
        }
        }

        // Top Floating HUD
        AnimatedVisibility(
            visible = hudVisible,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Surface(
                color = colors.ink.copy(alpha = 0.95f),
                border = BorderStroke(0.5.dp, colors.mist.copy(alpha = 0.10f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(
                                WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                            )
                        )
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("reader_back_button"),
                    ) {
                        Icon(
                            imageVector = FlowbornIcons.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                            tint = colors.mist,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp),
                    ) {
                        Text(
                            text = state.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.mist,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val subtitle = state.currentChapter?.displayLabel
                            ?.takeIf { it.isNotBlank() }
                            ?.let { "$it · ${state.activeSourceName}" }
                            ?: state.activeSourceName
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = { showSourceSheet = true },
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("reader_source_switcher"),
                    ) {
                        Icon(
                            imageVector = FlowbornIcons.SwapHoriz,
                            contentDescription = "Switch Source",
                            tint = colors.accent,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    if (!state.isNovel && state.contentType != ReaderContentType.NOVEL_TEXT) {
                        IconButton(
                            onClick = viewModel::toggleDataSaver,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                imageVector = FlowbornIcons.Download,
                                contentDescription = "Toggle Data Saver",
                                tint = if (state.dataSaver) colors.accent else colors.mistMuted,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    IconButton(
                        onClick = { showReaderSettings = true },
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("reader_settings_button"),
                    ) {
                        Icon(
                            imageVector = FlowbornIcons.Settings,
                            contentDescription = "Reader Settings",
                            tint = colors.mist,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = { showChapterSheet = true },
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = FlowbornIcons.List,
                            contentDescription = "Chapters",
                            tint = colors.mist,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        // Bottom Floating HUD
        AnimatedVisibility(
            visible = hudVisible,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Surface(
                color = colors.ink.copy(alpha = 0.95f),
                border = BorderStroke(0.5.dp, colors.mist.copy(alpha = 0.10f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(
                                WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal,
                            )
                        )
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val progressText = when {
                        state.contentType == ReaderContentType.NOVEL_TEXT && state.novelParagraphs.isNotEmpty() -> {
                            "¶ ${state.currentPageIndex + 1} / ${state.novelParagraphs.size} • ~${state.estimatedMinutes.coerceAtLeast(1)}m"
                        }
                        state.pageUrls.isNotEmpty() -> {
                            "Page ${state.currentPageIndex + 1} / ${state.pageUrls.size}"
                        }
                        else -> state.currentChapter?.displayLabel ?: ""
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = viewModel::openPreviousChapter,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                imageVector = FlowbornIcons.ArrowBack,
                                contentDescription = "Previous chapter",
                                tint = colors.mist,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            if (!readerSettings.hidePage && progressText.isNotBlank()) {
                                Text(
                                    text = progressText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.mist,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            val chapterLabel = state.currentChapter?.displayLabel
                            if (!chapterLabel.isNullOrBlank()) {
                                Text(
                                    text = chapterLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.mistMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        IconButton(
                            onClick = viewModel::openNextChapter,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                imageVector = FlowbornIcons.ArrowForward,
                                contentDescription = "Next chapter",
                                tint = colors.mist,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    if (state.isNovel || state.contentType == ReaderContentType.NOVEL_TEXT) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FilterChip(
                                selected = false,
                                onClick = { viewModel.adjustNovelFontSize(-1.5f) },
                                label = { Text("A-", style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = colors.inkRaised,
                                    labelColor = colors.mist,
                                ),
                            )
                            FilterChip(
                                selected = false,
                                onClick = { viewModel.adjustNovelFontSize(1.5f) },
                                label = { Text("A+", style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = colors.inkRaised,
                                    labelColor = colors.mist,
                                ),
                            )
                            FilterChip(
                                selected = state.novelSerif,
                                onClick = viewModel::toggleNovelSerif,
                                label = {
                                    Text(
                                        text = if (state.novelSerif) "Serif" else "Sans",
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.accentGlow,
                                    selectedLabelColor = colors.accent,
                                    containerColor = colors.inkRaised,
                                    labelColor = colors.mistMuted,
                                ),
                            )
                            NovelReaderTheme.entries.forEach { theme ->
                                FilterChip(
                                    selected = state.novelTheme == theme,
                                    onClick = { viewModel.setNovelTheme(theme) },
                                    label = { Text(theme.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = colors.accentGlow,
                                        selectedLabelColor = colors.accent,
                                        containerColor = colors.inkRaised,
                                        labelColor = colors.mistMuted,
                                    ),
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ReaderMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = state.readerMode == mode,
                                    onClick = { viewModel.setReaderMode(mode) },
                                    label = {
                                        Text(
                                            text = when (mode) {
                                                ReaderMode.WEBTOON -> "Webtoon"
                                                ReaderMode.RTL_MANGA -> "RTL Manga"
                                                ReaderMode.LTR_PAGED -> "LTR Paged"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = colors.accentGlow,
                                        selectedLabelColor = colors.accent,
                                        containerColor = colors.inkRaised,
                                        labelColor = colors.mistMuted,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showChapterSheet) {
        ModalBottomSheet(
            onDismissRequest = { showChapterSheet = false },
            containerColor = colors.inkRaised,
        ) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.chapters, key = { it.id }) { ch ->
                    val current = ch.id == state.currentChapter?.id
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (current) colors.accentGlow else colors.inkCard,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showChapterSheet = false
                                viewModel.selectChapter(ch)
                            },
                    ) {
                        Text(
                            text = ch.displayLabel,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (current) colors.accent else colors.mist,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }
        }
    }

    if (showSourceSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSourceSheet = false },
            containerColor = colors.inkRaised,
        ) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text(
                        text = "Switch In-App Source",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.mist,
                    )
                    Text(
                        text = "Every native mirror and EverythingMoe site extracts directly inside Flowborn",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mistMuted,
                    )
                }

                item {
                    Text(
                        text = "IN-APP NATIVE READERS (${state.nativeSources.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accent,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }

                items(state.nativeSources, key = { it.id }) { src ->
                    val isSelected = src.id == state.activeSourceId
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) colors.accentGlow else colors.inkCard,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) colors.accent else colors.inkBorder,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showSourceSheet = false
                                viewModel.switchSource(src.id)
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = src.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isSelected) colors.accent else colors.mist,
                                )
                                Text(
                                    text = src.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.mistMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = FlowbornIcons.CheckBadge,
                                    contentDescription = "Active",
                                    tint = colors.accent,
                                )
                            }
                        }
                    }
                }

                if (state.everythingMoeSources.isNotEmpty()) {
                    item {
                        Text(
                            text = "EVERYTHINGMOE IN-APP SOURCES (${state.everythingMoeSources.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.sky,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }

                    items(state.everythingMoeSources, key = { it.id }) { src ->
                        val isActive = state.activeSourceName.equals(src.name, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isActive) colors.accentGlow else colors.inkCard,
                            border = BorderStroke(1.dp, if (isActive) colors.accent else colors.inkBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showSourceSheet = false
                                    viewModel.switchEverythingMoeSource(src)
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    src.supportedKinds.firstOrNull()?.let { KindBadge(kind = it) }
                                    Column {
                                        Text(
                                            text = src.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (isActive) colors.accent else colors.mist,
                                        )
                                        Text(
                                            text = src.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.mistMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = if (isActive) FlowbornIcons.CheckBadge else FlowbornIcons.BookOpen,
                                    contentDescription = "Switch to ${src.name}",
                                    tint = colors.accent,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderPageImage(
    url: String,
    pageNumber: Int,
    contentScale: ContentScale,
    manualZoom: Boolean,
    trueColors: Boolean,
    reserveAspectRatio: Boolean,
    imageQuality: Int,
    modifier: Modifier = Modifier,
) {
    if (!manualZoom) {
        ReaderPageImageContent(
            url = url,
            pageNumber = pageNumber,
            contentScale = contentScale,
            trueColors = trueColors,
            reserveAspectRatio = reserveAspectRatio,
            imageQuality = imageQuality,
            modifier = modifier,
        )
        return
    }

    val reducedMotion = rememberReducedMotionEnabled()
    val scope = rememberCoroutineScope()
    var viewport by remember(url) { mutableStateOf(IntSize.Zero) }
    var scale by remember(url) { mutableStateOf(ReaderZoom.MIN_SCALE) }
    var offset by remember(url) { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .clipToBounds()
            .onSizeChanged { viewport = it }
            .pointerInput(url, viewport) {
                if (viewport.width == 0 || viewport.height == 0) return@pointerInput
                val viewportWidth = viewport.width.toFloat()
                val viewportHeight = viewport.height.toFloat()
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var multiTouch = false
                    do {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount >= 2) {
                            multiTouch = true
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = true)
                            if (zoom != 1f || pan != Offset.Zero) {
                                val (newScale, newOffset) = ReaderZoom.transform(
                                    scale = scale,
                                    offset = offset,
                                    centroid = centroid,
                                    pan = pan,
                                    zoom = zoom,
                                    viewportWidth = viewportWidth,
                                    viewportHeight = viewportHeight,
                                )
                                scale = newScale
                                offset = newOffset
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        } else if (
                            pressedCount == 1 &&
                            !multiTouch &&
                            scale > ReaderZoom.MIN_SCALE
                        ) {
                            val pan = event.calculatePan()
                            if (pan != Offset.Zero) {
                                val before = offset
                                val after = ReaderZoom.pan(
                                    offset = before,
                                    pan = pan,
                                    scale = scale,
                                    viewportWidth = viewportWidth,
                                    viewportHeight = viewportHeight,
                                )
                                if (after != before) {
                                    offset = after
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            .pointerInput(url) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > ReaderZoom.MIN_SCALE || offset != Offset.Zero) {
                            val startScale = scale
                            val startOffset = offset
                            if (reducedMotion) {
                                scale = ReaderZoom.MIN_SCALE
                                offset = Offset.Zero
                            } else {
                                scope.launch {
                                    animate(
                                        initialValue = 0f,
                                        targetValue = 1f,
                                        animationSpec = tween(240, easing = FastOutSlowInEasing),
                                    ) { fraction, _ ->
                                        scale = startScale +
                                            (ReaderZoom.MIN_SCALE - startScale) * fraction
                                        offset = Offset(
                                            x = startOffset.x + (0f - startOffset.x) * fraction,
                                            y = startOffset.y + (0f - startOffset.y) * fraction,
                                        )
                                    }
                                }
                            }
                        }
                    },
                )
            },
    ) {
        ReaderPageImageContent(
            url = url,
            pageNumber = pageNumber,
            contentScale = contentScale,
            trueColors = trueColors,
            reserveAspectRatio = reserveAspectRatio,
            imageQuality = imageQuality,
            modifier = (if (reserveAspectRatio) Modifier else Modifier.fillMaxSize()).graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offset.x
                translationY = offset.y
            },
        )
    }
}

@Composable
private fun ReaderPageImageContent(
    url: String,
    pageNumber: Int,
    contentScale: ContentScale,
    trueColors: Boolean,
    reserveAspectRatio: Boolean,
    imageQuality: Int,
    modifier: Modifier = Modifier,
) {
    val colors = LocalFlowbornColors.current
    val context = LocalContext.current
    var retryKey by remember(url) { mutableStateOf(0) }
    var aspectRatio by remember(url) { mutableStateOf<Float?>(null) }
    var painterState by remember(url) { mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty) }
    val reservedModifier = if (reserveAspectRatio) {
        Modifier
            .fillMaxWidth()
            .aspectRatio((aspectRatio ?: 0.7f).coerceIn(0.2f, 2.5f))
    } else {
        Modifier
    }
    val bitmapConfig = if (trueColors) Bitmap.Config.ARGB_8888 else Bitmap.Config.RGB_565
    val decodedWidth = remember(imageQuality, context) {
        val screenWidth = context.resources.displayMetrics.widthPixels
        (screenWidth * imageQuality.coerceIn(ReaderSettings.MIN_QUALITY, ReaderSettings.MAX_QUALITY) / 100f)
            .toInt()
            .coerceAtLeast(1)
    }

    Box(
        modifier = modifier.then(reservedModifier),
        contentAlignment = Alignment.Center,
    ) {
        key(retryKey) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(url)
                    .size(Size(Dimension.Pixels(decodedWidth), Dimension.Undefined))
                    .crossfade(false)
                    .allowRgb565(!trueColors)
                    .bitmapConfig(bitmapConfig)
                    .build(),
                contentDescription = "Page $pageNumber",
                contentScale = contentScale,
                onState = { state ->
                    painterState = state
                    if (state is AsyncImagePainter.State.Success) {
                        val size = state.painter.intrinsicSize
                        if (size.width > 0f && size.height > 0f) {
                            aspectRatio = size.width / size.height
                        }
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
        when (painterState) {
            is AsyncImagePainter.State.Loading, AsyncImagePainter.State.Empty -> {
                CircularProgressIndicator(
                    color = colors.accent,
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.dp,
                )
            }
            is AsyncImagePainter.State.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.inkRaised.copy(alpha = 0.92f))
                        .clickable { retryKey += 1 }
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = "Page $pageNumber failed to load",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mist,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Tap to retry",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accent,
                    )
                }
            }
            is AsyncImagePainter.State.Success -> Unit
        }
    }
}

private fun isJpegUrl(url: String): Boolean {
    val path = url.substringBefore('?').lowercase()
    return path.endsWith(".jpg") || path.endsWith(".jpeg")
}

internal fun readerTapPageDelta(
    settings: ReaderSettings,
    xFraction: Float,
    yFraction: Float,
): Int? {
    val isVertical = settings.layout != ReaderLayout.DUAL_PAGE
    val direction = if (isVertical) {
        when {
            yFraction < 0.25f -> -1
            yFraction > 0.75f -> 1
            else -> return null
        }.let { if (settings.direction == ReaderDirection.BOTTOM_TO_TOP) -it else it }
    } else {
        when {
            xFraction < 0.25f -> -1
            xFraction > 0.75f -> 1
            else -> return null
        }.let { if (settings.direction == ReaderDirection.RIGHT_TO_LEFT) -it else it }
    }
    return direction
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
