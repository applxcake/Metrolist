package com.metrolist.shared.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

object MetrolistIconsRounded {
    val Favorite: ImageVector
        get() =
            _m_Rounded_Favorite ?: ImageVector
                .Builder(
                    name = "Favorite",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M13.35 20.13c-.76.69-1.93.69-2.69-.01l-.11-.1C5.3 15.27 1.87 12.16 2 8.28c.06-1.7.93-3.33 2.34-4.29 2.64-1.8 5.9-.96 7.66 1.1 1.76-2.06 5.02-2.91 7.66-1.1 1.41.96 2.28 2.59 2.34 4.29.14 3.88-3.3 6.99-8.55 11.76l-.1.09z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Rounded_Favorite = it }
    private var _m_Rounded_Favorite: ImageVector? = null

    val FavoriteBorder: ImageVector
        get() =
            _m_Rounded_FavoriteBorder ?: ImageVector
                .Builder(
                    name = "FavoriteBorder",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M19.66 3.99c-2.64-1.8-5.9-.96-7.66 1.1-1.76-2.06-5.02-2.91-7.66-1.1-1.4.96-2.28 2.58-2.34 4.29-.14 3.88 3.3 6.99 8.55 11.76l.1.09c.76.69 1.93.69 2.69-.01l.11-.1c5.25-4.76 8.68-7.87 8.55-11.75-.06-1.7-.94-3.32-2.34-4.28zM12.1 18.55l-.1.1-.1-.1C7.14 14.24 4 11.39 4 8.5 4 6.5 5.5 5 7.5 5c1.54 0 3.04.99 3.57 2.36h1.87C13.46 5.99 14.96 5 16.5 5c2 0 3.5 1.5 3.5 3.5 0 2.89-3.14 5.74-7.9 10.05z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Rounded_FavoriteBorder = it }
    private var _m_Rounded_FavoriteBorder: ImageVector? = null

    val KeyboardArrowDown: ImageVector
        get() =
            _m_Rounded_KeyboardArrowDown ?: ImageVector
                .Builder(
                    name = "KeyboardArrowDown",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M8.12 9.29L12 13.17l3.88-3.88c.39-.39 1.02-.39 1.41 0 .39.39.39 1.02 0 1.41l-4.59 4.59c-.39.39-1.02.39-1.41 0L6.7 10.7c-.39-.39-.39-1.02 0-1.41.39-.38 1.03-.39 1.42 0z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Rounded_KeyboardArrowDown = it }
    private var _m_Rounded_KeyboardArrowDown: ImageVector? = null

    val Lock: ImageVector
        get() =
            _m_Rounded_Lock ?: ImageVector
                .Builder(
                    name = "Lock",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M18 8h-1V6c0-2.76-2.24-5-5-5S7 3.24 7 6v2H6c-1.1 0-2 .9-2 2v10c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V10c0-1.1-.9-2-2-2zm-6 9c-1.1 0-2-.9-2-2s.9-2 2-2 2 .9 2 2-.9 2-2 2zm3.1-9H8.9V6c0-1.71 1.39-3.1 3.1-3.1s3.1 1.39 3.1 3.1v2z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Rounded_Lock = it }
    private var _m_Rounded_Lock: ImageVector? = null

    val LockOpen: ImageVector
        get() =
            _m_Rounded_LockOpen ?: ImageVector
                .Builder(
                    name = "LockOpen",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M12 13c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zm6-5h-1V6c0-2.76-2.24-5-5-5-2.28 0-4.27 1.54-4.84 3.75-.14.54.18 1.08.72 1.22.53.14 1.08-.18 1.22-.72C9.44 3.93 10.63 3 12 3c1.65 0 3 1.35 3 3v2H6c-1.1 0-2 .9-2 2v10c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V10c0-1.1-.9-2-2-2zm0 11c0 .55-.45 1-1 1H7c-.55 0-1-.45-1-1v-8c0-.55.45-1 1-1h10c.55 0 1 .45 1 1v8z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Rounded_LockOpen = it }
    private var _m_Rounded_LockOpen: ImageVector? = null

    val Mic: ImageVector
        get() =
            _m_Rounded_Mic ?: ImageVector
                .Builder(
                    name = "Mic",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M12 14c1.66 0 3-1.34 3-3V5c0-1.66-1.34-3-3-3S9 3.34 9 5v6c0 1.66 1.34 3 3 3zm5.91-3c-.49 0-.9.36-.98.85C16.52 14.2 14.47 16 12 16s-4.52-1.8-4.93-4.15c-.08-.49-.49-.85-.98-.85-.61 0-1.09.54-1 1.14.49 3 2.89 5.35 5.91 5.78V20c0 .55.45 1 1 1s1-.45 1-1v-2.08c3.02-.43 5.42-2.78 5.91-5.78.1-.6-.39-1.14-1-1.14z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Rounded_Mic = it }
    private var _m_Rounded_Mic: ImageVector? = null

    val MoreVert: ImageVector
        get() =
            _m_Rounded_MoreVert ?: ImageVector
                .Builder(
                    name = "MoreVert",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M12 8c1.1 0 2-.9 2-2s-.9-2-2-2-2 .9-2 2 .9 2 2 2zm0 2c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zm0 6c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Rounded_MoreVert = it }
    private var _m_Rounded_MoreVert: ImageVector? = null

    val MusicNote: ImageVector
        get() =
            _m_Rounded_MusicNote ?: ImageVector
                .Builder(
                    name = "MusicNote",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M12 5v8.55c-.94-.54-2.1-.75-3.33-.32-1.34.48-2.37 1.67-2.61 3.07-.46 2.74 1.86 5.08 4.59 4.65 1.96-.31 3.35-2.11 3.35-4.1V7h2c1.1 0 2-.9 2-2s-.9-2-2-2h-2c-1.1 0-2 .9-2 2z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Rounded_MusicNote = it }
    private var _m_Rounded_MusicNote: ImageVector? = null

    val Pause: ImageVector
        get() =
            _m_Rounded_Pause ?: ImageVector
                .Builder(
                    name = "Pause",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M8 19c1.1 0 2-.9 2-2V7c0-1.1-.9-2-2-2s-2 .9-2 2v10c0 1.1.9 2 2 2zm6-12v10c0 1.1.9 2 2 2s2-.9 2-2V7c0-1.1-.9-2-2-2s-2 .9-2 2z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Rounded_Pause = it }
    private var _m_Rounded_Pause: ImageVector? = null

    val PlayArrow: ImageVector
        get() =
            _m_Rounded_PlayArrow ?: ImageVector
                .Builder(
                    name = "PlayArrow",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M8 6.82v10.36c0 .79.87 1.27 1.54.84l8.14-5.18c.62-.39.62-1.29 0-1.69L9.54 5.98C8.87 5.55 8 6.03 8 6.82z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Rounded_PlayArrow = it }
    private var _m_Rounded_PlayArrow: ImageVector? = null

    val SkipNext: ImageVector
        get() =
            _m_Rounded_SkipNext ?: ImageVector
                .Builder(
                    name = "SkipNext",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M7.58 16.89l5.77-4.07c.56-.4.56-1.24 0-1.63L7.58 7.11C6.91 6.65 6 7.12 6 7.93v8.14c0 .81.91 1.28 1.58.82zM16 7v10c0 .55.45 1 1 1s1-.45 1-1V7c0-.55-.45-1-1-1s-1 .45-1 1z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Rounded_SkipNext = it }
    private var _m_Rounded_SkipNext: ImageVector? = null

    val SkipPrevious: ImageVector
        get() =
            _m_Rounded_SkipPrevious ?: ImageVector
                .Builder(
                    name = "SkipPrevious",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M7 6c.55 0 1 .45 1 1v10c0 .55-.45 1-1 1s-1-.45-1-1V7c0-.55.45-1 1-1zm3.66 6.82l5.77 4.07c.66.47 1.58-.01 1.58-.82V7.93c0-.81-.91-1.28-1.58-.82l-5.77 4.07c-.57.4-.57 1.24 0 1.64z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Rounded_SkipPrevious = it }
    private var _m_Rounded_SkipPrevious: ImageVector? = null

    val Shuffle: ImageVector
        get() =
            _m_Rounded_Shuffle ?: ImageVector
                .Builder(
                    name = "Shuffle",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M10.59,9.17L6.12,4.7c-0.39-0.39-1.02-0.39-1.41,0c-0.39,0.39-0.39,1.02,0,1.41l4.46,4.46L10.59,9.17z M14.89,15.55l3.13,3.13L16.03,20H20c0.55,0,1-0.45,1-1v-3.97l-1.99,1.99l-3.13-3.13L14.89,15.55z M18.02,7.48L5.41,20.09c-0.39,0.39-1.02,0.39-1.41,0c-0.39-0.39-0.39-1.02,0-1.41L16.59,6.09l-1.7-1.7C14.58,4.08,14.8,3.5,15.29,3.5H20c0.55,0,1,0.45,1,1v4.71c0,0.49-0.59,0.71-0.94,0.35L18.02,7.48z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Rounded_Shuffle = it }
    private var _m_Rounded_Shuffle: ImageVector? = null

    val Repeat: ImageVector
        get() =
            _m_Rounded_Repeat ?: ImageVector
                .Builder(
                    name = "Repeat",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M7 7h10v1.79c0 .45.54.67.85.35l2.79-2.79c.2-.2.2-.51 0-.71l-2.79-2.79c-.31-.31-.85-.09-.85.36V5H6c-.55 0-1 .45-1 1v4c0 .55.45 1 1 1s1-.45 1-1V7zm10 10H7v-1.79c0-.45-.54-.67-.85-.35l-2.79 2.79c-.2.2-.2.51 0 .71l2.79 2.79c.31.31.85.09.85-.36V19h11c.55 0 1-.45 1-1v-4c0-.55-.45-1-1-1s-1 .45-1 1v3z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Rounded_Repeat = it }
    private var _m_Rounded_Repeat: ImageVector? = null

    val RepeatOne: ImageVector
        get() =
            _m_Rounded_RepeatOne ?: ImageVector
                .Builder(
                    name = "RepeatOne",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M7 7h10v1.79c0 .45.54.67.85.35l2.79-2.79c.2-.2.2-.51 0-.71l-2.79-2.79c-.31-.31-.85-.09-.85.36V5H6c-.55 0-1 .45-1 1v4c0 .55.45 1 1 1s1-.45 1-1V7zm10 10H7v-1.79c0-.45-.54-.67-.85-.35l-2.79 2.79c-.2.2-.2.51 0 .71l2.79 2.79c.31.31.85.09.85-.36V19h11c.55 0 1-.45 1-1v-4c0-.55-.45-1-1-1s-1 .45-1 1v3zm-4-2.75V9.81c0-.45-.36-.81-.81-.81-.13 0-.25.03-.36.09l-1.49.74c-.21.1-.34.32-.34.55 0 .34.28.62.62.62h.88v3.25c0 .41.34.75.75.75s.75-.34.75-.75z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Rounded_RepeatOne = it }
    private var _m_Rounded_RepeatOne: ImageVector? = null
}
