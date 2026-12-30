package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.DataSaverMode
import com.example.domain.model.DualPageMode
import com.example.domain.model.ReaderDirection
import com.example.domain.model.ReaderLayout
import com.example.domain.model.ReaderSettings
import com.example.ui.components.FlowbornIcons
import com.example.ui.theme.LocalFlowbornColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun ReaderSettingsScreen(
    settings: ReaderSettings,
    onUpdate: ((ReaderSettings) -> ReaderSettings) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalFlowbornColors.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val showScrollToTop by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
        }
    }
    BackHandler(onBack = onBack)
    val isVerticalLayout = settings.layout == ReaderLayout.CONTINUOUS_STRIP ||
        settings.layout == ReaderLayout.VERTICAL_PAGE
    val directionOptions = if (isVerticalLayout) {
        listOf(ReaderDirection.TOP_TO_BOTTOM, ReaderDirection.BOTTOM_TO_TOP)
    } else {
        listOf(ReaderDirection.LEFT_TO_RIGHT, ReaderDirection.RIGHT_TO_LEFT)
    }

    Surface(
        color = colors.ink,
        modifier = modifier
            .fillMaxSize()
            .testTag("reader_settings_screen"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("reader_settings_back"),
                ) {
                    Icon(FlowbornIcons.ArrowBack, contentDescription = "Back", tint = colors.mist)
                }
                Text(
                    text = "Reader Settings",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.mist,
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    SettingsGroup {
                        SectionHeader("Layout", settings.layout.label)
                        IconOptionsRow {
                            ReaderLayout.entries.forEach { option ->
                                SelectableIcon(
                                    selected = settings.layout == option,
                                    icon = when (option) {
                                        ReaderLayout.VERTICAL_PAGE -> FlowbornIcons.SwapVert
                                        ReaderLayout.DUAL_PAGE -> FlowbornIcons.BookOpen
                                        ReaderLayout.CONTINUOUS_STRIP -> FlowbornIcons.List
                                    },
                                    label = option.label,
                                    onClick = {
                                        onUpdate { current ->
                                            val nextIsVertical = option == ReaderLayout.CONTINUOUS_STRIP ||
                                                option == ReaderLayout.VERTICAL_PAGE
                                            val currentIsVertical = current.direction == ReaderDirection.TOP_TO_BOTTOM ||
                                                current.direction == ReaderDirection.BOTTOM_TO_TOP
                                            val nextDirection = when {
                                                nextIsVertical && !currentIsVertical -> ReaderDirection.TOP_TO_BOTTOM
                                                !nextIsVertical && currentIsVertical -> ReaderDirection.LEFT_TO_RIGHT
                                                else -> current.direction
                                            }
                                            current.copy(layout = option, direction = nextDirection)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                item {
                    SettingsGroup {
                        SectionHeader("Direction", settings.direction.label)
                        IconOptionsRow {
                            directionOptions.forEach { option ->
                                SelectableIcon(
                                    selected = settings.direction == option,
                                    icon = when (option) {
                                        ReaderDirection.TOP_TO_BOTTOM -> FlowbornIcons.SwapVert
                                        ReaderDirection.BOTTOM_TO_TOP -> FlowbornIcons.SwapVert
                                        ReaderDirection.LEFT_TO_RIGHT -> FlowbornIcons.ArrowForward
                                        ReaderDirection.RIGHT_TO_LEFT -> FlowbornIcons.ArrowBack
                                    },
                                    label = option.label,
                                    rotate = if (option == ReaderDirection.BOTTOM_TO_TOP) 180f else 0f,
                                    onClick = { onUpdate { it.copy(direction = option) } },
                                )
                            }
                        }
                    }
                }

                if (settings.layout == ReaderLayout.DUAL_PAGE) {
                    item {
                        SettingsGroup {
                            SectionHeader("Dual Page", settings.dualPage.label)
                            IconOptionsRow {
                                DualPageMode.entries.forEach { option ->
                                    SelectableIcon(
                                        selected = settings.dualPage == option,
                                        icon = when (option) {
                                            DualPageMode.NONE -> FlowbornIcons.Close
                                            DualPageMode.ROTATE -> FlowbornIcons.Refresh
                                            DualPageMode.OPEN_BOOK -> FlowbornIcons.BookOpen
                                        },
                                        label = option.label,
                                        onClick = { onUpdate { it.copy(dualPage = option) } },
                                    )
                                }
                            }
                            HelperText("Shows 2 pages side by side in Dual Page layout.")
                        }
                    }
                }

                item {
                    SettingsGroup {
                        SwitchRow(
                            title = "Over Scroll to Next/Previous Chapter",
                            subtitle = "Moves to the previous or next chapter at the last page when using volume buttons.",
                            checked = settings.overScrollChapter,
                            onCheckedChange = { value -> onUpdate { it.copy(overScrollChapter = value) } },
                        )
                        SectionDivider()
                        SwitchRow(
                            title = "True Colors",
                            subtitle = "32-bit color mode. Reduces banding on images, may affect performance.",
                            checked = settings.trueColors,
                            onCheckedChange = { value -> onUpdate { it.copy(trueColors = value) } },
                        )
                        SectionDivider()
                        SwitchRow(
                            title = "Crop Borders",
                            subtitle = null,
                            checked = settings.cropBorders,
                            onCheckedChange = { value -> onUpdate { it.copy(cropBorders = value) } },
                        )
                        if (settings.layout == ReaderLayout.CONTINUOUS_STRIP) {
                            SectionDivider()
                            SwitchRow(
                                title = "Spaced Pages",
                                subtitle = null,
                                checked = settings.spacedPages,
                                onCheckedChange = { value -> onUpdate { it.copy(spacedPages = value) } },
                            )
                        }
                        SectionDivider()
                        SwitchRow(
                            title = "Hide Page Number",
                            subtitle = null,
                            checked = settings.hidePage,
                            onCheckedChange = { value -> onUpdate { it.copy(hidePage = value) } },
                        )
                        if (settings.layout != ReaderLayout.DUAL_PAGE) {
                            SectionDivider()
                            SwitchRow(
                                title = "Fit Width",
                                subtitle = if (settings.layout == ReaderLayout.VERTICAL_PAGE) {
                                    "Fill screen width instead of fitting the whole page."
                                } else {
                                    "Fill the full screen width in continuous mode."
                                },
                                checked = settings.horizontalSize,
                                onCheckedChange = { value -> onUpdate { it.copy(horizontalSize = value) } },
                            )
                        }
                        SectionDivider()
                        SwitchRow(
                            title = "Keep Screen On",
                            subtitle = null,
                            checked = settings.keepScreenOn,
                            onCheckedChange = { value -> onUpdate { it.copy(keepScreenOn = value) } },
                        )
                        SectionDivider()
                        SwitchRow(
                            title = "Change pages with Volume Buttons",
                            subtitle = null,
                            checked = settings.volumeButtons,
                            onCheckedChange = { value -> onUpdate { it.copy(volumeButtons = value) } },
                        )
                        SectionDivider()
                        SwitchRow(
                            title = "Tap edges to change pages",
                            subtitle = "Tap the page edge to turn pages in the reading direction.",
                            checked = settings.tapToTurnPage,
                            onCheckedChange = { value -> onUpdate { it.copy(tapToTurnPage = value) } },
                        )
                        if (settings.layout == ReaderLayout.CONTINUOUS_STRIP) {
                            SectionDivider()
                            SwitchRow(
                                title = "Wrap Images",
                                subtitle = "Removes gaps between pages for edge-to-edge reading.",
                                checked = settings.wrapImages,
                                onCheckedChange = { value -> onUpdate { it.copy(wrapImages = value) } },
                            )
                        }
                        SectionDivider()
                        SwitchRow(
                            title = "Manual Zoom (Pinch & Zoom)",
                            subtitle = "Zoom in and out of pages manually using two-finger gestures.",
                            checked = settings.manualZoom,
                            onCheckedChange = { value -> onUpdate { it.copy(manualZoom = value) } },
                            leading = {
                                TwoFingerZoomGlyph(
                                    tint = if (settings.manualZoom) colors.accent else colors.mistMuted,
                                )
                            },
                        )
                    }
                }

                item {
                    SettingsGroup {
                        SectionHeader("Data Saver", settings.dataSaverMode.label)
                        HelperText(
                            when (settings.dataSaverMode) {
                                DataSaverMode.DISABLED -> "Loads pages at the source's original resolution."
                                DataSaverMode.AUTOMATIC -> "Uses data-saver sources and decodes images at 70% of Image Quality."
                                DataSaverMode.CUSTOM -> "Uses data-saver sources and decodes at your Image Quality percentage."
                            }
                        )
                        IconOptionsRow {
                            DataSaverMode.entries.forEach { option ->
                                SelectableIcon(
                                    selected = settings.dataSaverMode == option,
                                    icon = when (option) {
                                        DataSaverMode.DISABLED -> FlowbornIcons.Close
                                        DataSaverMode.AUTOMATIC -> FlowbornIcons.Refresh
                                        DataSaverMode.CUSTOM -> FlowbornIcons.Download
                                    },
                                    label = option.label,
                                    onClick = { onUpdate { it.copy(dataSaverMode = option) } },
                                )
                            }
                        }
                    }
                }

                item {
                    SettingsGroup {
                        SectionHeader("Image Quality", "${settings.imageQuality}%")
                        QualityDotSlider(
                            value = settings.imageQuality,
                            onValueChange = { value -> onUpdate { it.copy(imageQuality = value) } },
                        )
                    }
                }

                item {
                    SettingsGroup {
                        SwitchRow(
                            title = "Skip JPEG images",
                            subtitle = null,
                            checked = settings.skipJpeg,
                            onCheckedChange = { value -> onUpdate { it.copy(skipJpeg = value) } },
                        )
                    }
                }
            }

                androidx.compose.animation.AnimatedVisibility(
                    visible = showScrollToTop,
                    enter = fadeIn(tween(160)) + scaleIn(tween(180), initialScale = 0.86f),
                    exit = fadeOut(tween(120)) + scaleOut(tween(140), targetScale = 0.86f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(18.dp),
                ) {
                    FloatingActionButton(
                        onClick = {
                            coroutineScope.launch { listState.animateScrollToItem(0) }
                        },
                        shape = CircleShape,
                        containerColor = colors.accent,
                        contentColor = colors.ink,
                        modifier = Modifier.testTag("reader_settings_scroll_top"),
                    ) {
                        Icon(
                            imageVector = FlowbornIcons.ArrowUp,
                            contentDescription = "Scroll to top",
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsGroup(content: @Composable () -> Unit) {
    val colors = LocalFlowbornColors.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colors.inkRaised,
        border = BorderStroke(0.75.dp, colors.mist.copy(alpha = 0.08f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun SectionHeader(title: String, value: String) {
    val colors = LocalFlowbornColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.mist,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = colors.mistMuted,
        )
    }
}

@Composable
private fun HelperText(text: String) {
    val colors = LocalFlowbornColors.current
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = colors.mistMuted,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun IconOptionsRow(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        content()
    }
}

@Composable
private fun SelectableIcon(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    rotate: Float = 0f,
    onClick: () -> Unit,
) {
    val colors = LocalFlowbornColors.current
    Surface(
        shape = CircleShape,
        color = if (selected) colors.accent.copy(alpha = 0.16f) else colors.inkCard,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) colors.accent else colors.mist.copy(alpha = 0.14f),
        ),
        modifier = Modifier.size(46.dp),
    ) {
        IconButton(onClick = onClick, modifier = Modifier.testTag("reader_option_$label")) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) colors.accent else colors.mistMuted,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = rotate },
            )
        }
    }
}

@Composable
private fun SectionDivider() {
    val colors = LocalFlowbornColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(colors.mist.copy(alpha = 0.08f)),
    )
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    leading: (@Composable () -> Unit)? = null,
) {
    val colors = LocalFlowbornColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (leading != null) leading()
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = colors.mist)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mistMuted,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.ink,
                checkedTrackColor = colors.accent,
                uncheckedThumbColor = colors.mistMuted,
                uncheckedTrackColor = colors.inkCard,
                uncheckedBorderColor = colors.mist.copy(alpha = 0.18f),
            ),
            modifier = Modifier.testTag("reader_switch_$title"),
        )
    }
}

@Composable
private fun TwoFingerZoomGlyph(tint: Color) {
    Canvas(modifier = Modifier.size(24.dp)) {
        val s = size.minDimension
        drawCircle(color = tint, radius = s * 0.07f, center = Offset(s * 0.32f, s * 0.5f))
        drawCircle(color = tint, radius = s * 0.07f, center = Offset(s * 0.68f, s * 0.5f))
        drawLine(
            color = tint,
            start = Offset(s * 0.20f, s * 0.22f),
            end = Offset(s * 0.44f, s * 0.46f),
            strokeWidth = s * 0.06f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(s * 0.80f, s * 0.78f),
            end = Offset(s * 0.56f, s * 0.54f),
            strokeWidth = s * 0.06f,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun QualityDotSlider(
    value: Int,
    onValueChange: (Int) -> Unit,
) {
    val colors = LocalFlowbornColors.current
    val steps = QualitySteps
    val selectedIndex = steps.indices.minByOrNull { kotlin.math.abs(steps[it] - value) } ?: 0

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .testTag("reader_quality_slider")
            .pointerInput(steps) {
                awaitEachGesture {
                    val inset = 10.dp.toPx()
                    val down = awaitFirstDown()
                    updateQualityFromX(down.position.x, size.width.toFloat(), steps, onValueChange, inset)
                    down.consume()
                    var event = awaitPointerEvent()
                    while (event.changes.any { it.pressed }) {
                        val change = event.changes.firstOrNull()
                        if (change != null && change.pressed) {
                            updateQualityFromX(change.position.x, size.width.toFloat(), steps, onValueChange, inset)
                            change.consume()
                        }
                        event = awaitPointerEvent()
                    }
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val count = steps.size
            val inset = 10.dp.toPx()
            val usable = (size.width - inset * 2).coerceAtLeast(1f)
            val gap = if (count > 1) usable / (count - 1) else 0f
            for (index in 0 until count) {
                val cx = inset + gap * index
                if (index == selectedIndex) {
                    drawRoundRect(
                        color = colors.accent,
                        topLeft = Offset(cx - 2.dp.toPx(), size.height * 0.12f),
                        size = Size(4.dp.toPx(), size.height * 0.76f),
                        cornerRadius = CornerRadius(2.dp.toPx()),
                    )
                } else {
                    val active = index <= selectedIndex
                    drawCircle(
                        color = if (active) colors.accent.copy(alpha = 0.55f) else colors.mistMuted.copy(alpha = 0.4f),
                        radius = 2.dp.toPx(),
                        center = Offset(cx, size.height / 2f),
                    )
                }
            }
        }
    }
}

private fun updateQualityFromX(
    x: Float,
    width: Float,
    steps: List<Int>,
    onValueChange: (Int) -> Unit,
    inset: Float = 0f,
) {
    val usable = width - inset * 2
    if (usable <= 0f || steps.isEmpty()) return
    val fraction = ((x - inset) / usable).coerceIn(0f, 1f)
    val index = (fraction * (steps.size - 1)).roundToInt().coerceIn(0, steps.lastIndex)
    onValueChange(steps[index])
}

private val QualitySteps: List<Int> =
    (ReaderSettings.MIN_QUALITY..ReaderSettings.MAX_QUALITY step ReaderSettings.QUALITY_STEP).toList()
