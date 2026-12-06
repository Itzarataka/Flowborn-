package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.model.DataSaverMode
import com.example.domain.model.DualPageMode
import com.example.domain.model.ReaderDirection
import com.example.domain.model.ReaderLayout
import com.example.domain.model.ReaderSettings
import com.example.ui.components.FlowbornIcons
import kotlin.math.roundToInt

private val ReaderBg = Color(0xFF141117)
private val ReaderCard = Color(0xFF1C1720)
private val ReaderLavender = Color(0xFFD8A7FF)
private val ReaderSecondary = Color(0xFF8E8596)
private val ReaderPrimary = Color(0xFFF4EFF8)
private val ReaderSeparator = Color(0xFF2A242F)

@Composable
fun ReaderSettingsScreen(
    settings: ReaderSettings,
    onUpdate: ((ReaderSettings) -> ReaderSettings) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(color = ReaderBg, modifier = modifier.fillMaxSize().testTag("reader_settings_screen")) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("reader_settings_back")) {
                    Icon(FlowbornIcons.ArrowBack, contentDescription = "Back", tint = ReaderPrimary)
                }
                Text(
                    text = "Reader Settings",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = ReaderPrimary,
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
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
                                    onClick = { onUpdate { it.copy(layout = option) } },
                                )
                            }
                        }
                    }
                }

                item {
                    SettingsGroup {
                        SectionHeader("Direction", settings.direction.label)
                        IconOptionsRow {
                            ReaderDirection.entries.forEach { option ->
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
                        HelperText("Shows 2 Images in 1 page, will look weird if the images aren't the same size")
                    }
                }

                item {
                    SettingsGroup {
                        SwitchRow(
                            title = "Over Scroll to Next/Previous Chapter",
                            subtitle = null,
                            checked = settings.overScrollChapter,
                            onCheckedChange = { value -> onUpdate { it.copy(overScrollChapter = value) } },
                        )
                        SectionDivider()
                        SwitchRow(
                            title = "True Colors",
                            subtitle = "(32-bit color Mode) Reduces Banding on the images, may affect performance.",
                            checked = settings.trueColors,
                            onCheckedChange = { value -> onUpdate { it.copy(trueColors = value) } },
                        )
                        SectionDivider()
                        SwitchRow(
                            title = "Image Rotation",
                            subtitle = null,
                            checked = settings.imageRotation,
                            onCheckedChange = { value -> onUpdate { it.copy(imageRotation = value) } },
                        )
                        SectionDivider()
                        SwitchRow(
                            title = "Crop Borders",
                            subtitle = null,
                            checked = settings.cropBorders,
                            onCheckedChange = { value -> onUpdate { it.copy(cropBorders = value) } },
                        )
                        SectionDivider()
                        SwitchRow(
                            title = "Spaced Pages",
                            subtitle = null,
                            checked = settings.spacedPages,
                            onCheckedChange = { value -> onUpdate { it.copy(spacedPages = value) } },
                        )
                        SectionDivider()
                        SwitchRow(
                            title = "Hide Scroll Bar",
                            subtitle = null,
                            checked = settings.hideScrollBar,
                            onCheckedChange = { value -> onUpdate { it.copy(hideScrollBar = value) } },
                        )
                        SectionDivider()
                        SwitchRow(
                            title = "Hide Page",
                            subtitle = null,
                            checked = settings.hidePage,
                            onCheckedChange = { value -> onUpdate { it.copy(hidePage = value) } },
                        )
                        SectionDivider()
                        SwitchRow(
                            title = "Horizontal Size",
                            subtitle = null,
                            checked = settings.horizontalSize,
                            onCheckedChange = { value -> onUpdate { it.copy(horizontalSize = value) } },
                        )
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
                            title = "Wrap Images",
                            subtitle = "Mostly useful for larger devices, removes space between images, if they exist.",
                            checked = settings.wrapImages,
                            onCheckedChange = { value -> onUpdate { it.copy(wrapImages = value) } },
                        )
                        SectionDivider()
                        SwitchRow(
                            title = "Manual Zoom (Pinch & Zoom)",
                            subtitle = "Zoom in and out of pages manually using two-finger pinch and spread gestures.",
                            checked = settings.manualZoom,
                            onCheckedChange = { value -> onUpdate { it.copy(manualZoom = value) } },
                            leading = { TwoFingerZoomGlyph(tint = if (settings.manualZoom) ReaderLavender else ReaderSecondary) },
                        )
                    }
                }

                item {
                    SettingsGroup {
                        SectionHeader("Data Saver", settings.dataSaverMode.label)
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
        }
    }
}

@Composable
private fun SettingsGroup(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ReaderCard,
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
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = ReaderPrimary,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = ReaderSecondary,
        )
    }
}

@Composable
private fun HelperText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = ReaderSecondary,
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
    Surface(
        shape = CircleShape,
        color = if (selected) ReaderLavender.copy(alpha = 0.16f) else ReaderBg,
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = if (selected) ReaderLavender else ReaderSeparator,
        ),
        modifier = Modifier.size(46.dp),
    ) {
        IconButton(onClick = onClick, modifier = Modifier.testTag("reader_option_$label")) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) ReaderLavender else ReaderSecondary,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = rotate },
            )
        }
    }
}

@Composable
private fun SectionDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(ReaderSeparator),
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
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (leading != null) leading()
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = ReaderPrimary)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ReaderSecondary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ReaderBg,
                checkedTrackColor = ReaderLavender,
                uncheckedThumbColor = ReaderSecondary,
                uncheckedTrackColor = Color(0xFF2A242F),
                uncheckedBorderColor = ReaderSeparator,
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
    val steps = QualitySteps
    val selectedIndex = steps.indexOf(value).coerceAtLeast(0)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .testTag("reader_quality_slider")
            .pointerInput(steps) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    updateQualityFromX(down.position.x, size.width.toFloat(), steps, onValueChange)
                    down.consume()
                    var event = awaitPointerEvent()
                    while (event.changes.any { it.pressed }) {
                        val change = event.changes.firstOrNull()
                        if (change != null && change.pressed) {
                            updateQualityFromX(change.position.x, size.width.toFloat(), steps, onValueChange)
                            change.consume()
                        }
                        event = awaitPointerEvent()
                    }
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val count = steps.size
            val gap = if (count > 1) size.width / (count - 1) else 0f
            for (index in 0 until count) {
                val cx = gap * index
                if (index == selectedIndex) {
                    drawRoundRect(
                        color = ReaderLavender,
                        topLeft = Offset(cx - 2.dp.toPx(), size.height * 0.12f),
                        size = Size(4.dp.toPx(), size.height * 0.76f),
                        cornerRadius = CornerRadius(2.dp.toPx()),
                    )
                } else {
                    val active = index <= selectedIndex
                    drawCircle(
                        color = if (active) ReaderLavender.copy(alpha = 0.55f) else ReaderSecondary.copy(alpha = 0.45f),
                        radius = 2.dp.toPx(),
                        center = Offset(cx, size.height / 2f),
                    )
                }
            }
        }
        Text(
            text = "${steps[selectedIndex]}%",
            style = MaterialTheme.typography.labelSmall,
            color = ReaderLavender,
            textAlign = TextAlign.End,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 0.dp),
        )
    }
}

private fun updateQualityFromX(
    x: Float,
    width: Float,
    steps: List<Int>,
    onValueChange: (Int) -> Unit,
) {
    if (width <= 0f || steps.isEmpty()) return
    val fraction = (x / width).coerceIn(0f, 1f)
    val index = (fraction * (steps.size - 1)).roundToInt().coerceIn(0, steps.lastIndex)
    onValueChange(steps[index])
}

private val QualitySteps: List<Int> =
    (ReaderSettings.MIN_QUALITY..ReaderSettings.MAX_QUALITY step ReaderSettings.QUALITY_STEP).toList()