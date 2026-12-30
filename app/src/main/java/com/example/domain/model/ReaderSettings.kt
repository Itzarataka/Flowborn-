package com.example.domain.model

enum class ReaderLayout(val key: String, val label: String) {
    VERTICAL_PAGE("vertical_page", "Vertical Page"),
    DUAL_PAGE("dual_page", "Dual Page"),
    CONTINUOUS_STRIP("continuous_strip", "Continuous Strip"),
    ;

    companion object {
        fun fromKey(key: String?): ReaderLayout =
            entries.firstOrNull { it.key == key } ?: CONTINUOUS_STRIP
    }
}

enum class ReaderDirection(val key: String, val label: String) {
    TOP_TO_BOTTOM("top_to_bottom", "Top to Bottom"),
    BOTTOM_TO_TOP("bottom_to_top", "Bottom to Top"),
    LEFT_TO_RIGHT("left_to_right", "Left to Right"),
    RIGHT_TO_LEFT("right_to_left", "Right to Left"),
    ;

    companion object {
        fun fromKey(key: String?): ReaderDirection =
            entries.firstOrNull { it.key == key } ?: TOP_TO_BOTTOM
    }
}

enum class DualPageMode(val key: String, val label: String) {
    NONE("none", "No"),
    ROTATE("rotate", "Rotate / Flip"),
    OPEN_BOOK("open_book", "Open Book"),
    ;

    companion object {
        fun fromKey(key: String?): DualPageMode =
            entries.firstOrNull { it.key == key } ?: NONE
    }
}

enum class DataSaverMode(val key: String, val label: String) {
    DISABLED("disabled", "Disabled"),
    AUTOMATIC("automatic", "Automatic"),
    CUSTOM("custom", "Custom"),
    ;

    companion object {
        fun fromKey(key: String?): DataSaverMode =
            entries.firstOrNull { it.key == key } ?: DISABLED
    }
}

data class ReaderSettings(
    val layout: ReaderLayout = ReaderLayout.CONTINUOUS_STRIP,
    val direction: ReaderDirection = ReaderDirection.TOP_TO_BOTTOM,
    val dualPage: DualPageMode = DualPageMode.NONE,
    val overScrollChapter: Boolean = true,
    val trueColors: Boolean = true,
    val cropBorders: Boolean = false,
    val spacedPages: Boolean = false,
    val hidePage: Boolean = false,
    val horizontalSize: Boolean = true,
    val keepScreenOn: Boolean = false,
    val volumeButtons: Boolean = false,
    val tapToTurnPage: Boolean = false,
    val wrapImages: Boolean = false,
    val manualZoom: Boolean = true,
    val dataSaverMode: DataSaverMode = DataSaverMode.DISABLED,
    val imageQuality: Int = 100,
    val skipJpeg: Boolean = false,
) {
    fun normalized(): ReaderSettings = copy(
        imageQuality = ((imageQuality / 5f).toInt() * 5).coerceIn(10, 100),
        direction = when (layout) {
            ReaderLayout.CONTINUOUS_STRIP, ReaderLayout.VERTICAL_PAGE -> when (direction) {
                ReaderDirection.LEFT_TO_RIGHT, ReaderDirection.RIGHT_TO_LEFT -> ReaderDirection.TOP_TO_BOTTOM
                else -> direction
            }
            ReaderLayout.DUAL_PAGE -> when (direction) {
                ReaderDirection.TOP_TO_BOTTOM, ReaderDirection.BOTTOM_TO_TOP -> ReaderDirection.LEFT_TO_RIGHT
                else -> direction
            }
        },
    )

    fun toLegacyReaderMode(): ReaderMode = when (layout) {
        ReaderLayout.CONTINUOUS_STRIP -> ReaderMode.WEBTOON
        ReaderLayout.VERTICAL_PAGE,
        ReaderLayout.DUAL_PAGE -> if (direction == ReaderDirection.RIGHT_TO_LEFT) {
            ReaderMode.RTL_MANGA
        } else {
            ReaderMode.LTR_PAGED
        }
    }

    companion object {
        const val MIN_QUALITY = 10
        const val MAX_QUALITY = 100
        const val QUALITY_STEP = 5
    }
}
