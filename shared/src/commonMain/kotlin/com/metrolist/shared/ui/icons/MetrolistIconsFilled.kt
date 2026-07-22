package com.metrolist.shared.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object MetrolistIconsFilled {
    val AccountCircle: ImageVector
        get() =
            _m_Filled_AccountCircle ?: ImageVector
                .Builder(
                    name = "AccountCircle",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm0 4c1.93 0 3.5 1.57 3.5 3.5S13.93 13 12 13s-3.5-1.57-3.5-3.5S10.07 6 12 6zm0 14c-2.03 0-4.43-.82-6.14-2.88C7.55 15.8 9.68 15 12 15s4.45.8 6.14 2.12C16.43 19.18 14.03 20 12 20z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_AccountCircle = it }
    private var _m_Filled_AccountCircle: ImageVector? = null

    val Add: ImageVector
        get() =
            _m_Filled_Add ?: ImageVector
                .Builder(
                    name = "Add",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData = PathParser().parsePathString("M19 13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z").toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Add = it }
    private var _m_Filled_Add: ImageVector? = null

    val Album: ImageVector
        get() =
            _m_Filled_Album ?: ImageVector
                .Builder(
                    name = "Album",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm0 14.5c-2.49 0-4.5-2.01-4.5-4.5S9.51 7.5 12 7.5s4.5 2.01 4.5 4.5-2.01 4.5-4.5 4.5zm0-5.5c-.55 0-1 .45-1 1s.45 1 1 1 1-.45 1-1-.45-1-1-1z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Album = it }
    private var _m_Filled_Album: ImageVector? = null

    val Whatshot: ImageVector
        get() =
            _m_Filled_Whatshot ?: ImageVector
                .Builder(
                    name = "Whatshot",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    path(
                        fill = SolidColor(Color.Black),
                    ) {
                        moveTo(12f, 22f)
                        quadTo(10.35f, 22f, 8.81f, 21.49f)
                        quadTo(7.28f, 20.98f, 6f, 20f)
                        lineTo(7.45f, 18.55f)
                        quadToRelative(1.05f, 0.72f, 2.2f, 1.09f)
                        reflectiveQuadTo(12f, 20f)
                        quadToRelative(3.33f, 0f, 5.66f, -2.34f)
                        reflectiveQuadTo(20f, 12f)
                        quadTo(20f, 8.67f, 17.66f, 6.34f)
                        reflectiveQuadTo(12f, 4f)
                        quadTo(8.68f, 4f, 6.34f, 6.34f)
                        reflectiveQuadTo(4f, 12f)
                        lineTo(2f, 12f)
                        quadTo(2f, 9.92f, 2.79f, 8.1f)
                        quadTo(3.58f, 6.27f, 4.93f, 4.93f)
                        quadTo(6.28f, 3.57f, 8.1f, 2.79f)
                        quadTo(9.93f, 2f, 12f, 2f)
                        reflectiveQuadToRelative(3.89f, 0.79f)
                        reflectiveQuadToRelative(3.17f, 2.15f)
                        reflectiveQuadToRelative(2.15f, 3.17f)
                        reflectiveQuadTo(22f, 11.99f)
                        reflectiveQuadToRelative(-0.79f, 3.89f)
                        reflectiveQuadToRelative(-2.15f, 3.19f)
                        reflectiveQuadToRelative(-3.17f, 2.15f)
                        reflectiveQuadTo(12f, 22f)
                        close()
                        moveTo(3.98f, 17.93f)
                        lineTo(8.05f, 13.85f)
                        lineToRelative(3f, 2.5f)
                        lineTo(16f, 11.4f)
                        lineTo(16f, 14f)
                        lineTo(18f, 14f)
                        lineTo(18f, 8f)
                        lineTo(12f, 8f)
                        lineTo(12f, 10f)
                        lineTo(14.6f, 10f)
                        lineToRelative(-3.65f, 3.65f)
                        lineToRelative(-3f, -2.5f)
                        lineTo(2.93f, 16.18f)
                        quadToRelative(0.27f, 0.57f, 0.49f, 0.94f)
                        reflectiveQuadTo(3.98f, 17.93f)
                        close()
                        moveTo(12f, 12f)
                        close()
                    }
                }.build()
                .also { _m_Filled_Whatshot = it }
    private var _m_Filled_Whatshot: ImageVector? = null

    val SportsEsports: ImageVector
        get() =
            _m_Filled_SportsEsports ?: ImageVector
                .Builder(
                    name = "SportsEsports",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "m21.58 16.09-1.09-7.66A3.996 3.996 0 0 0 16.53 5H7.47C5.48 5 3.79 6.46 3.51 8.43l-1.09 7.66a2.545 2.545 0 0 0 4.32 2.16L9 16h6l2.25 2.25c.48.48 1.13.75 1.8.75 1.56 0 2.75-1.37 2.53-2.91zM11 11H9v2H8v-2H6v-1h2V8h1v2h2v1zm4-1c-.55 0-1-.45-1-1s.45-1 1-1 1 .45 1 1-.45 1-1 1zm2 3c-.55 0-1-.45-1-1s.45-1 1-1 1 .45 1 1-.45 1-1 1z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_SportsEsports = it }
    private var _m_Filled_SportsEsports: ImageVector? = null

    val Tv: ImageVector
        get() =
            _m_Filled_Tv ?: ImageVector
                .Builder(
                    name = "Tv",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M21 3H3c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h5v2h8v-2h5c1.1 0 1.99-.9 1.99-2L23 5c0-1.1-.9-2-2-2zm0 14H3V5h18v12z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Tv = it }
    private var _m_Filled_Tv: ImageVector? = null

    val HourglassBottom: ImageVector
        get() =
            _m_Filled_HourglassBottom ?: ImageVector
                .Builder(
                    name = "HourglassBottom",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString("m18 22-.01-6L14 12l3.99-4.01L18 2H6v6l4 4-4 3.99V22h12zM8 7.5V4h8v3.5l-4 4-4-4z")
                                .toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_HourglassBottom = it }
    private var _m_Filled_HourglassBottom: ImageVector? = null

    val BarChart: ImageVector
        get() =
            _m_Filled_BarChart ?: ImageVector
                .Builder(
                    name = "BarChart",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString("M4.0,9.0h4.0v11.0h-4.0Z M16.0,13.0h4.0v7.0h-4.0Z M10.0,4.0h4.0v16.0h-4.0Z")
                                .toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_BarChart = it }
    private var _m_Filled_BarChart: ImageVector? = null

    val Bedtime: ImageVector
        get() =
            _m_Filled_Bedtime ?: ImageVector
                .Builder(
                    name = "Bedtime",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M12.34 2.02C6.59 1.82 2 6.42 2 12c0 5.52 4.48 10 10 10 3.71 0 6.93-2.02 8.66-5.02-7.51-.25-12.09-8.43-8.32-14.96z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Bedtime = it }
    private var _m_Filled_Bedtime: ImageVector? = null

    val BrokenImage: ImageVector
        get() =
            _m_Filled_BrokenImage ?: ImageVector
                .Builder(
                    name = "BrokenImage",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M21 5v6.59l-3-3.01-4 4.01-4-4-4 4-3-3.01V5c0-1.1.9-2 2-2h14c1.1 0 2 .9 2 2zm-3 6.42l3 3.01V19c0 1.1-.9 2-2 2H5c-1.1 0-2-.9-2-2v-6.58l3 2.99 4-4 4 4 4-3.99z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_BrokenImage = it }
    private var _m_Filled_BrokenImage: ImageVector? = null

    val Check: ImageVector
        get() =
            _m_Filled_Check ?: ImageVector
                .Builder(
                    name = "Check",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData = PathParser().parsePathString("M9 16.17L4.83 12l-1.42 1.41L9 19 21 7l-1.41-1.41z").toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Check = it }
    private var _m_Filled_Check: ImageVector? = null

    val ChevronLeft: ImageVector
        get() =
            _m_Filled_ChevronLeft ?: ImageVector
                .Builder(
                    name = "ChevronLeft",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData = PathParser().parsePathString("M15.41 7.41L14 6l-6 6 6 6 1.41-1.41L10.83 12z").toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_ChevronLeft = it }
    private var _m_Filled_ChevronLeft: ImageVector? = null

    val ChevronRight: ImageVector
        get() =
            _m_Filled_ChevronRight ?: ImageVector
                .Builder(
                    name = "ChevronRight",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData = PathParser().parsePathString("M10 6L8.59 7.41 13.17 12l-4.58 4.59L10 18l6-6z").toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_ChevronRight = it }
    private var _m_Filled_ChevronRight: ImageVector? = null

    val Clear: ImageVector
        get() =
            _m_Filled_Clear ?: ImageVector
                .Builder(
                    name = "Clear",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M19 6.41L17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Clear = it }
    private var _m_Filled_Clear: ImageVector? = null

    val Close: ImageVector
        get() =
            _m_Filled_Close ?: ImageVector
                .Builder(
                    name = "Close",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M19 6.41L17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Close = it }
    private var _m_Filled_Close: ImageVector? = null

    val ContentCopy: ImageVector
        get() =
            _m_Filled_ContentCopy ?: ImageVector
                .Builder(
                    name = "ContentCopy",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M16 1H4c-1.1 0-2 .9-2 2v14h2V3h12V1zm3 4H8c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h11c1.1 0 2-.9 2-2V7c0-1.1-.9-2-2-2zm0 16H8V7h11v14z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_ContentCopy = it }
    private var _m_Filled_ContentCopy: ImageVector? = null

    val CropSquare: ImageVector
        get() =
            _m_Filled_CropSquare ?: ImageVector
                .Builder(
                    name = "CropSquare",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M18 4H6c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V6c0-1.1-.9-2-2-2zm0 14H6V6h12v12z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_CropSquare = it }
    private var _m_Filled_CropSquare: ImageVector? = null

    val Delete: ImageVector
        get() =
            _m_Filled_Delete ?: ImageVector
                .Builder(
                    name = "Delete",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString("M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM19 4h-3.5l-1-1h-5l-1 1H5v2h14V4z")
                                .toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Delete = it }
    private var _m_Filled_Delete: ImageVector? = null

    val Download: ImageVector
        get() =
            _m_Filled_Download ?: ImageVector
                .Builder(
                    name = "Download",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData = PathParser().parsePathString("M5,20h14v-2H5V20z M19,9h-4V3H9v6H5l7,7L19,9z").toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Download = it }
    private var _m_Filled_Download: ImageVector? = null

    val DragIndicator: ImageVector
        get() =
            _m_Filled_DragIndicator ?: ImageVector
                .Builder(
                    name = "DragIndicator",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M11 18c0 1.1-.9 2-2 2s-2-.9-2-2 .9-2 2-2 2 .9 2 2zm-2-8c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zm0-6c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zm6 4c1.1 0 2-.9 2-2s-.9-2-2-2-2 .9-2 2 .9 2 2 2zm0 2c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zm0 6c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_DragIndicator = it }
    private var _m_Filled_DragIndicator: ImageVector? = null

    val Edit: ImageVector
        get() =
            _m_Filled_Edit ?: ImageVector
                .Builder(
                    name = "Edit",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M3 17.25V21h3.75L17.81 9.94l-3.75-3.75L3 17.25zM20.71 7.04c.39-.39.39-1.02 0-1.41l-2.34-2.34c-.39-.39-1.02-.39-1.41 0l-1.83 1.83 3.75 3.75 1.83-1.83z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Edit = it }
    private var _m_Filled_Edit: ImageVector? = null

    val Error: ImageVector
        get() =
            _m_Filled_Error ?: ImageVector
                .Builder(
                    name = "Error",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm1 15h-2v-2h2v2zm0-4h-2V7h2v6z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Error = it }
    private var _m_Filled_Error: ImageVector? = null

    val Favorite: ImageVector
        get() =
            _m_Filled_Favorite ?: ImageVector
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
                                    "M12 21.35l-1.45-1.32C5.4 15.36 2 12.28 2 8.5 2 5.42 4.42 3 7.5 3c1.74 0 3.41.81 4.5 2.09C13.09 3.81 14.76 3 16.5 3 19.58 3 22 5.42 22 8.5c0 3.78-3.4 6.86-8.55 11.54L12 21.35z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Favorite = it }
    private var _m_Filled_Favorite: ImageVector? = null

    val FavoriteBorder: ImageVector
        get() =
            _m_Filled_FavoriteBorder ?: ImageVector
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
                                    "M16.5 3c-1.74 0-3.41.81-4.5 2.09C10.91 3.81 9.24 3 7.5 3 4.42 3 2 5.42 2 8.5c0 3.78 3.4 6.86 8.55 11.54L12 21.35l1.45-1.32C18.6 15.36 22 12.28 22 8.5 22 5.42 19.58 3 16.5 3zm-4.4 15.55l-.1.1-.1-.1C7.14 14.24 4 11.39 4 8.5 4 6.5 5.5 5 7.5 5c1.54 0 3.04.99 3.57 2.36h1.87C13.46 5.99 14.96 5 16.5 5c2 0 3.5 1.5 3.5 3.5 0 2.89-3.14 5.74-7.9 10.05z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_FavoriteBorder = it }
    private var _m_Filled_FavoriteBorder: ImageVector? = null

    val Fullscreen: ImageVector
        get() =
            _m_Filled_Fullscreen ?: ImageVector
                .Builder(
                    name = "Fullscreen",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString("M7 14H5v5h5v-2H7v-3zm-2-4h2V7h3V5H5v5zm12 7h-3v2h5v-5h-2v3zM14 5v2h3v3h2V5h-5z")
                                .toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Fullscreen = it }
    private var _m_Filled_Fullscreen: ImageVector? = null

    val FullscreenExit: ImageVector
        get() =
            _m_Filled_FullscreenExit ?: ImageVector
                .Builder(
                    name = "FullscreenExit",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString("M5 16h3v3h2v-5H5v2zm3-8H5v2h5V5H8v3zm6 11h2v-3h3v-2h-5v5zm2-11V5h-2v5h5V8h-3z")
                                .toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_FullscreenExit = it }
    private var _m_Filled_FullscreenExit: ImageVector? = null

    val GridView: ImageVector
        get() =
            _m_Filled_GridView ?: ImageVector
                .Builder(
                    name = "GridView",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M3 3v8h8V3H3zm6 6H5V5h4v4zm-6 4v8h8v-8H3zm6 6H5v-4h4v4zm4-16v8h8V3h-8zm6 6h-4V5h4v4zm-6 4v8h8v-8h-8zm6 6h-4v-4h4v4z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_GridView = it }
    private var _m_Filled_GridView: ImageVector? = null

    val Groups: ImageVector
        get() =
            _m_Filled_Groups ?: ImageVector
                .Builder(
                    name = "Groups",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M12,12.75c1.63,0,3.07,0.39,4.24,0.9c1.08,0.48,1.76,1.56,1.76,2.73L18,18H6l0-1.61c0-1.18,0.68-2.26,1.76-2.73 C8.93,13.14,10.37,12.75,12,12.75z M4,13c1.1,0,2-0.9,2-2c0-1.1-0.9-2-2-2s-2,0.9-2,2C2,12.1,2.9,13,4,13z M5.13,14.1 C4.76,14.04,4.39,14,4,14c-0.99,0-1.93,0.21-2.78,0.58C0.48,14.9,0,15.62,0,16.43V18l4.5,0v-1.61C4.5,15.56,4.73,14.78,5.13,14.1z M20,13c1.1,0,2-0.9,2-2c0-1.1-0.9-2-2-2s-2,0.9-2,2C18,12.1,18.9,13,20,13z M24,16.43c0-0.81-0.48-1.53-1.22-1.85 C21.93,14.21,20.99,14,20,14c-0.39,0-0.76,0.04-1.13,0.1c0.4,0.68,0.63,1.46,0.63,2.29V18l4.5,0V16.43z M12,6c1.66,0,3,1.34,3,3 c0,1.66-1.34,3-3,3s-3-1.34-3-3C9,7.34,10.34,6,12,6z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Groups = it }
    private var _m_Filled_Groups: ImageVector? = null

    val Headphones: ImageVector
        get() =
            _m_Filled_Headphones ?: ImageVector
                .Builder(
                    name = "Headphones",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M12,3c-4.97,0-9,4.03-9,9v7c0,1.1,0.9,2,2,2h4v-8H5v-1c0-3.87,3.13-7,7-7s7,3.13,7,7v1h-4v8h4c1.1,0,2-0.9,2-2v-7 C21,7.03,16.97,3,12,3z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Headphones = it }
    private var _m_Filled_Headphones: ImageVector? = null

    val History: ImageVector
        get() =
            _m_Filled_History ?: ImageVector
                .Builder(
                    name = "History",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M13 3c-4.97 0-9 4.03-9 9H1l3.89 3.89.07.14L9 12H6c0-3.87 3.13-7 7-7s7 3.13 7 7-3.13 7-7 7c-1.93 0-3.68-.79-4.94-2.06l-1.42 1.42C8.27 19.99 10.51 21 13 21c4.97 0 9-4.03 9-9s-4.03-9-9-9zm-1 5v5l4.28 2.54.72-1.21-3.5-2.08V8H12z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_History = it }
    private var _m_Filled_History: ImageVector? = null

    val Home: ImageVector
        get() =
            _m_Filled_Home ?: ImageVector
                .Builder(
                    name = "Home",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString("M4,21 V9 L12,3 l8,6 V21 H14 V14 H10 v7 H4 Z")
                                .toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Home = it }
    private var _m_Filled_Home: ImageVector? = null

    val HorizontalRule: ImageVector
        get() =
            _m_Filled_HorizontalRule ?: ImageVector
                .Builder(
                    name = "HorizontalRule",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData = PathParser().parsePathString("M4.0,11.0h16.0v2.0h-16.0Z").toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_HorizontalRule = it }
    private var _m_Filled_HorizontalRule: ImageVector? = null

    val Info: ImageVector
        get() =
            _m_Filled_Info ?: ImageVector
                .Builder(
                    name = "Info",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm1 15h-2v-6h2v6zm0-8h-2V7h2v2z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Info = it }
    private var _m_Filled_Info: ImageVector? = null

    val LibraryMusic: ImageVector
        get() =
            _m_Filled_LibraryMusic ?: ImageVector
                .Builder(
                    name = "LibraryMusic",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M20 2H8c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2zm-2 5h-3v5.5c0 1.38-1.12 2.5-2.5 2.5S10 13.88 10 12.5s1.12-2.5 2.5-2.5c.57 0 1.08.19 1.5.51V5h4v2zM4 6H2v14c0 1.1.9 2 2 2h14v-2H4V6z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_LibraryMusic = it }
    private var _m_Filled_LibraryMusic: ImageVector? = null

    val Link: ImageVector
        get() =
            _m_Filled_Link ?: ImageVector
                .Builder(
                    name = "Link",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M3.9 12c0-1.71 1.39-3.1 3.1-3.1h4V7H7c-2.76 0-5 2.24-5 5s2.24 5 5 5h4v-1.9H7c-1.71 0-3.1-1.39-3.1-3.1zM8 13h8v-2H8v2zm9-6h-4v1.9h4c1.71 0 3.1 1.39 3.1 3.1s-1.39 3.1-3.1 3.1h-4V17h4c2.76 0 5-2.24 5-5s-2.24-5-5-5z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Link = it }
    private var _m_Filled_Link: ImageVector? = null

    val Menu: ImageVector
        get() =
            _m_Filled_Menu ?: ImageVector
                .Builder(
                    name = "Menu",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData = PathParser().parsePathString("M3 18h18v-2H3v2zm0-5h18v-2H3v2zm0-7v2h18V6H3z").toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Menu = it }
    private var _m_Filled_Menu: ImageVector? = null

    val MoreHoriz: ImageVector
        get() =
            _m_Filled_MoreHoriz ?: ImageVector
                .Builder(
                    name = "MoreHoriz",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M6 10c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zm12 0c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zm-6 0c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_MoreHoriz = it }
    private var _m_Filled_MoreHoriz: ImageVector? = null

    val MoreVert: ImageVector
        get() =
            _m_Filled_MoreVert ?: ImageVector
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
                .also { _m_Filled_MoreVert = it }
    private var _m_Filled_MoreVert: ImageVector? = null

    val MusicNote: ImageVector
        get() =
            _m_Filled_MusicNote ?: ImageVector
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
                                .parsePathString("M12 3v10.55c-.59-.34-1.27-.55-2-.55-2.21 0-4 1.79-4 4s1.79 4 4 4 4-1.79 4-4V7h4V3h-6z")
                                .toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_MusicNote = it }
    private var _m_Filled_MusicNote: ImageVector? = null

    val Pause: ImageVector
        get() =
            _m_Filled_Pause ?: ImageVector
                .Builder(
                    name = "Pause",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData = PathParser().parsePathString("M6 19h4V5H6v14zm8-14v14h4V5h-4z").toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Pause = it }
    private var _m_Filled_Pause: ImageVector? = null

    val Person: ImageVector
        get() =
            _m_Filled_Person ?: ImageVector
                .Builder(
                    name = "Person",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M12 12c2.21 0 4-1.79 4-4s-1.79-4-4-4-4 1.79-4 4 1.79 4 4 4zm0 2c-2.67 0-8 1.34-8 4v2h16v-2c0-2.66-5.33-4-8-4z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Person = it }
    private var _m_Filled_Person: ImageVector? = null

    val PersonAdd: ImageVector
        get() =
            _m_Filled_PersonAdd ?: ImageVector
                .Builder(
                    name = "PersonAdd",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M15 12c2.21 0 4-1.79 4-4s-1.79-4-4-4-4 1.79-4 4 1.79 4 4 4zm-9-2V7H4v3H1v2h3v3h2v-3h3v-2H6zm9 4c-2.67 0-8 1.34-8 4v2h16v-2c0-2.66-5.33-4-8-4z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_PersonAdd = it }
    private var _m_Filled_PersonAdd: ImageVector? = null

    val PlayArrow: ImageVector
        get() =
            _m_Filled_PlayArrow ?: ImageVector
                .Builder(
                    name = "PlayArrow",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData = PathParser().parsePathString("M8 5v14l11-7z").toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_PlayArrow = it }
    private var _m_Filled_PlayArrow: ImageVector? = null

    val Podcasts: ImageVector
        get() =
            _m_Filled_Podcasts ?: ImageVector
                .Builder(
                    name = "Podcasts",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M14,12c0,0.74-0.4,1.38-1,1.72V22h-2v-8.28c-0.6-0.35-1-0.98-1-1.72c0-1.1,0.9-2,2-2S14,10.9,14,12z M12,6 c-3.31,0-6,2.69-6,6c0,1.74,0.75,3.31,1.94,4.4l1.42-1.42C8.53,14.25,8,13.19,8,12c0-2.21,1.79-4,4-4s4,1.79,4,4 c0,1.19-0.53,2.25-1.36,2.98l1.42,1.42C17.25,15.31,18,13.74,18,12C18,8.69,15.31,6,12,6z M12,2C6.48,2,2,6.48,2,12 c0,2.85,1.2,5.41,3.11,7.24l1.42-1.42C4.98,16.36,4,14.29,4,12c0-4.41,3.59-8,8-8s8,3.59,8,8c0,2.29-0.98,4.36-2.53,5.82l1.42,1.42 C20.8,17.41,22,14.85,22,12C22,6.48,17.52,2,12,2z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Podcasts = it }
    private var _m_Filled_Podcasts: ImageVector? = null

    val PushPin: ImageVector
        get() =
            _m_Filled_PushPin ?: ImageVector
                .Builder(
                    name = "PushPin",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M16,9V4l1,0c0.55,0,1-0.45,1-1v0c0-0.55-0.45-1-1-1H7C6.45,2,6,2.45,6,3v0 c0,0.55,0.45,1,1,1l1,0v5c0,1.66-1.34,3-3,3h0v2h5.97v7l1,1l1-1v-7H19v-2h0C17.34,12,16,10.66,16,9z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_PushPin = it }
    private var _m_Filled_PushPin: ImageVector? = null

    val QuestionMark: ImageVector
        get() =
            _m_Filled_QuestionMark ?: ImageVector
                .Builder(
                    name = "QuestionMark",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M11.07,12.85c0.77-1.39,2.25-2.21,3.11-3.44c0.91-1.29,0.4-3.7-2.18-3.7c-1.69,0-2.52,1.28-2.87,2.34L6.54,6.96 C7.25,4.83,9.18,3,11.99,3c2.35,0,3.96,1.07,4.78,2.41c0.7,1.15,1.11,3.3,0.03,4.9c-1.2,1.77-2.35,2.31-2.97,3.45 c-0.25,0.46-0.35,0.76-0.35,2.24h-2.89C10.58,15.22,10.46,13.95,11.07,12.85z M14,20c0,1.1-0.9,2-2,2s-2-0.9-2-2c0-1.1,0.9-2,2-2 S14,18.9,14,20z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_QuestionMark = it }
    private var _m_Filled_QuestionMark: ImageVector? = null

    val Radio: ImageVector
        get() =
            _m_Filled_Radio ?: ImageVector
                .Builder(
                    name = "Radio",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M3.24 6.15C2.51 6.43 2 7.17 2 8v12c0 1.1.89 2 2 2h16c1.11 0 2-.9 2-2V8c0-1.11-.89-2-2-2H8.3l8.26-3.34L15.88 1 3.24 6.15zM7 20c-1.66 0-3-1.34-3-3s1.34-3 3-3 3 1.34 3 3-1.34 3-3 3zm13-8h-2v-2h-2v2H4V8h16v4z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Radio = it }
    private var _m_Filled_Radio: ImageVector? = null

    val Refresh: ImageVector
        get() =
            _m_Filled_Refresh ?: ImageVector
                .Builder(
                    name = "Refresh",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M17.65 6.35C16.2 4.9 14.21 4 12 4c-4.42 0-7.99 3.58-7.99 8s3.57 8 7.99 8c3.73 0 6.84-2.55 7.73-6h-2.08c-.82 2.33-3.04 4-5.65 4-3.31 0-6-2.69-6-6s2.69-6 6-6c1.66 0 3.14.69 4.22 1.78L13 11h7V4l-2.35 2.35z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Refresh = it }
    private var _m_Filled_Refresh: ImageVector? = null

    val Remove: ImageVector
        get() =
            _m_Filled_Remove ?: ImageVector
                .Builder(
                    name = "Remove",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData = PathParser().parsePathString("M19 13H5v-2h14v2z").toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Remove = it }
    private var _m_Filled_Remove: ImageVector? = null

    val Repeat: ImageVector
        get() =
            _m_Filled_Repeat ?: ImageVector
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
                                .parsePathString("M7 7h10v3l4-4-4-4v3H5v6h2V7zm10 10H7v-3l-4 4 4 4v-3h12v-6h-2v4z")
                                .toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Repeat = it }
    private var _m_Filled_Repeat: ImageVector? = null

    val RepeatOne: ImageVector
        get() =
            _m_Filled_RepeatOne ?: ImageVector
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
                                    "M7 7h10v3l4-4-4-4v3H5v6h2V7zm10 10H7v-3l-4 4 4 4v-3h12v-6h-2v4zm-4-2V9h-1l-2 1v1h1.5v4H13z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_RepeatOne = it }
    private var _m_Filled_RepeatOne: ImageVector? = null

    val Search: ImageVector
        get() =
            _m_Filled_Search ?: ImageVector
                .Builder(
                    name = "Search",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M15.5 14h-.79l-.28-.27C15.41 12.59 16 11.11 16 9.5 16 5.91 13.09 3 9.5 3S3 5.91 3 9.5 5.91 16 9.5 16c1.61 0 3.09-.59 4.23-1.57l.27.28v.79l5 4.99L20.49 19l-4.99-5zm-6 0C7.01 14 5 11.99 5 9.5S7.01 5 9.5 5 14 7.01 14 9.5 11.99 14 9.5 14z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Search = it }
    private var _m_Filled_Search: ImageVector? = null

    val SearchOff: ImageVector
        get() =
            _m_Filled_SearchOff ?: ImageVector
                .Builder(
                    name = "SearchOff",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M15.5,14h-0.79l-0.28-0.27C15.41,12.59,16,11.11,16,9.5C16,5.91,13.09,3,9.5,3C6.08,3,3.28,5.64,3.03,9h2.02 C5.3,6.75,7.18,5,9.5,5C11.99,5,14,7.01,14,9.5S11.99,14,9.5,14c-0.17,0-0.33-0.03-0.5-0.05v2.02C9.17,15.99,9.33,16,9.5,16 c1.61,0,3.09-0.59,4.23-1.57L14,14.71v0.79l5,4.99L20.49,19L15.5,14z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_SearchOff = it }
    private var _m_Filled_SearchOff: ImageVector? = null

    val Settings: ImageVector
        get() =
            _m_Filled_Settings ?: ImageVector
                .Builder(
                    name = "Settings",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M19.14,12.94c0.04-0.3,0.06-0.61,0.06-0.94c0-0.32-0.02-0.64-0.07-0.94l2.03-1.58c0.18-0.14,0.23-0.41,0.12-0.61 l-1.92-3.32c-0.12-0.22-0.37-0.29-0.59-0.22l-2.39,0.96c-0.5-0.38-1.03-0.7-1.62-0.94L14.4,2.81c-0.04-0.24-0.24-0.41-0.48-0.41 h-3.84c-0.24,0-0.43,0.17-0.47,0.41L9.25,5.35C8.66,5.59,8.12,5.92,7.63,6.29L5.24,5.33c-0.22-0.08-0.47,0-0.59,0.22L2.74,8.87 C2.62,9.08,2.66,9.34,2.86,9.48l2.03,1.58C4.84,11.36,4.8,11.69,4.8,12s0.02,0.64,0.07,0.94l-2.03,1.58 c-0.18,0.14-0.23,0.41-0.12,0.61l1.92,3.32c0.12,0.22,0.37,0.29,0.59,0.22l2.39-0.96c0.5,0.38,1.03,0.7,1.62,0.94l0.36,2.54 c0.05,0.24,0.24,0.41,0.48,0.41h3.84c0.24,0,0.44-0.17,0.47-0.41l0.36-2.54c0.59-0.24,1.13-0.56,1.62-0.94l2.39,0.96 c0.22,0.08,0.47,0,0.59-0.22l1.92-3.32c0.12-0.22,0.07-0.47-0.12-0.61L19.14,12.94z M12,15.6c-1.98,0-3.6-1.62-3.6-3.6 s1.62-3.6,3.6-3.6s3.6,1.62,3.6,3.6S13.98,15.6,12,15.6z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Settings = it }
    private var _m_Filled_Settings: ImageVector? = null

    val Share: ImageVector
        get() =
            _m_Filled_Share ?: ImageVector
                .Builder(
                    name = "Share",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M18 16.08c-.76 0-1.44.3-1.96.77L8.91 12.7c.05-.23.09-.46.09-.7s-.04-.47-.09-.7l7.05-4.11c.54.5 1.25.81 2.04.81 1.66 0 3-1.34 3-3s-1.34-3-3-3-3 1.34-3 3c0 .24.04.47.09.7L8.04 9.81C7.5 9.31 6.79 9 6 9c-1.66 0-3 1.34-3 3s1.34 3 3 3c.79 0 1.5-.31 2.04-.81l7.12 4.16c-.05.21-.08.43-.08.65 0 1.61 1.31 2.92 2.92 2.92 1.61 0 2.92-1.31 2.92-2.92s-1.31-2.92-2.92-2.92z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Share = it }
    private var _m_Filled_Share: ImageVector? = null

    val Shuffle: ImageVector
        get() =
            _m_Filled_Shuffle ?: ImageVector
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
                                    "M10.59 9.17L5.41 4 4 5.41l5.17 5.17 1.42-1.41zM14.5 4l2.04 2.04L4 18.59 5.41 20 17.96 7.46 20 9.5V4h-5.5zm.33 9.41l-1.41 1.41 3.13 3.13L14.5 20H20v-5.5l-2.04 2.04-3.13-3.13z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Shuffle = it }
    private var _m_Filled_Shuffle: ImageVector? = null

    val SkipNext: ImageVector
        get() =
            _m_Filled_SkipNext ?: ImageVector
                .Builder(
                    name = "SkipNext",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData = PathParser().parsePathString("M6 18l8.5-6L6 6v12zM16 6v12h2V6h-2z").toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_SkipNext = it }
    private var _m_Filled_SkipNext: ImageVector? = null

    val Speed: ImageVector
        get() =
            _m_Filled_Speed ?: ImageVector
                .Builder(
                    name = "Speed",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M20.38 8.57l-1.23 1.85a8 8 0 0 1-.22 7.58H5.07A8 8 0 0 1 15.58 6.85l1.85-1.23A10 10 0 0 0 3.35 19a2 2 0 0 0 1.72 1h13.85a2 2 0 0 0 1.74-1 10 10 0 0 0-.27-10.44zm-9.79 6.84a2 2 0 0 0 2.83 0l5.66-8.49-8.49 5.66a2 2 0 0 0 0 2.83z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Speed = it }
    private var _m_Filled_Speed: ImageVector? = null

    val Star: ImageVector
        get() =
            _m_Filled_Star ?: ImageVector
                .Builder(
                    name = "Star",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString("M12 17.27 18.18 21l-1.64-7.03L22 9.24l-7.19-.61L12 2 9.19 8.63 2 9.24l5.46 4.73L5.82 21z")
                                .toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Star = it }
    private var _m_Filled_Star: ImageVector? = null

    val Sync: ImageVector
        get() =
            _m_Filled_Sync ?: ImageVector
                .Builder(
                    name = "Sync",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M12 4V1L8 5l4 4V6c3.31 0 6 2.69 6 6 0 1.01-.25 1.97-.7 2.8l1.46 1.46C19.54 15.03 20 13.57 20 12c0-4.42-3.58-8-8-8zm0 14c-3.31 0-6-2.69-6-6 0-1.01.25-1.97.7-2.8L5.24 7.74C4.46 8.97 4 10.43 4 12c0 4.42 3.58 8 8 8v3l4-4-4-4v3z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Sync = it }
    private var _m_Filled_Sync: ImageVector? = null

    val Visibility: ImageVector
        get() =
            _m_Filled_Visibility ?: ImageVector
                .Builder(
                    name = "Visibility",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M12 4.5C7 4.5 2.73 7.61 1 12c1.73 4.39 6 7.5 11 7.5s9.27-3.11 11-7.5c-1.73-4.39-6-7.5-11-7.5zM12 17c-2.76 0-5-2.24-5-5s2.24-5 5-5 5 2.24 5 5-2.24 5-5 5zm0-8c-1.66 0-3 1.34-3 3s1.34 3 3 3 3-1.34 3-3-1.34-3-3-3z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Visibility = it }
    private var _m_Filled_Visibility: ImageVector? = null

    val VisibilityOff: ImageVector
        get() =
            _m_Filled_VisibilityOff ?: ImageVector
                .Builder(
                    name = "VisibilityOff",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M12 7c2.76 0 5 2.24 5 5 0 .65-.13 1.26-.36 1.83l2.92 2.92c1.51-1.26 2.7-2.89 3.43-4.75-1.73-4.39-6-7.5-11-7.5-1.4 0-2.74.25-3.98.7l2.16 2.16C10.74 7.13 11.35 7 12 7zM2 4.27l2.28 2.28.46.46C3.08 8.3 1.78 10.02 1 12c1.73 4.39 6 7.5 11 7.5 1.55 0 3.03-.3 4.38-.84l.42.42L19.73 22 21 20.73 3.27 3 2 4.27zM7.53 9.8l1.55 1.55c-.05.21-.08.43-.08.65 0 1.66 1.34 3 3 3 .22 0 .44-.03.65-.08l1.55 1.55c-.67.33-1.41.53-2.2.53-2.76 0-5-2.24-5-5 0-.79.2-1.53.53-2.2zm4.31-.78l3.15 3.15.02-.16c0-1.66-1.34-3-3-3l-.17.01z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_VisibilityOff = it }
    private var _m_Filled_VisibilityOff: ImageVector? = null

    val Warning: ImageVector
        get() =
            _m_Filled_Warning ?: ImageVector
                .Builder(
                    name = "Warning",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData = PathParser().parsePathString("M1 21h22L12 2 1 21zm12-3h-2v-2h2v2zm0-4h-2v-4h2v4z").toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Filled_Warning = it }
    private var _m_Filled_Warning: ImageVector? = null
}
