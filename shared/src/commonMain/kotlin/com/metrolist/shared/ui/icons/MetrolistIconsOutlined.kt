package com.metrolist.shared.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object MetrolistIconsOutlined {
    val AccountCircle: ImageVector
        get() =
            _m_Outlined_AccountCircle ?: ImageVector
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
                                    "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zM7.35 18.5C8.66 17.56 10.26 17 12 17s3.34.56 4.65 1.5C15.34 19.44 13.74 20 12 20S8.66 19.44 7.35 18.5zM18.14 17.12h0C16.45 15.8 14.32 15 12 15s-4.45.8-6.14 2.12h0C4.7 15.73 4 13.95 4 12c0-4.42 3.58-8 8-8s8 3.58 8 8c0 1.95-.7 3.73-1.86 5.12z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M12 6c-1.93 0-3.5 1.57-3.5 3.5S10.07 13 12 13s3.5-1.57 3.5-3.5S13.93 6 12 6zm0 5c-.83 0-1.5-.67-1.5-1.5S11.17 8 12 8s1.5.67 1.5 1.5S12.83 11 12 11z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_AccountCircle = it }
    private var _m_Outlined_AccountCircle: ImageVector? = null

    val AccountTree: ImageVector
        get() =
            _m_Outlined_AccountTree ?: ImageVector
                .Builder(
                    name = "AccountTree",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M22,11V3h-7v3H9V3H2v8h7V8h2v10h4v3h7v-8h-7v3h-2V8h2v3H22z M7,9H4V5h3V9z M17,15h3v4h-3V15z M17,5h3v4h-3V5z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_AccountTree = it }
    private var _m_Outlined_AccountTree: ImageVector? = null

    val Adb: ImageVector
        get() =
            _m_Outlined_Adb ?: ImageVector
                .Builder(
                    name = "Adb",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M5 16c0 3.87 3.13 7 7 7s7-3.13 7-7v-4H5v4zM16.12 4.37l2.1-2.1-.82-.83-2.3 2.31C14.16 3.28 13.12 3 12 3s-2.16.28-3.09.75L6.6 1.44l-.82.83 2.1 2.1C6.14 5.64 5 7.68 5 10v1h14v-1c0-2.32-1.14-4.36-2.88-5.63zM9 9c-.55 0-1-.45-1-1s.45-1 1-1 1 .45 1 1-.45 1-1 1zm6 0c-.55 0-1-.45-1-1s.45-1 1-1 1 .45 1 1-.45 1-1 1z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Adb = it }
    private var _m_Outlined_Adb: ImageVector? = null

    val AddAlert: ImageVector
        get() =
            _m_Outlined_AddAlert ?: ImageVector
                .Builder(
                    name = "AddAlert",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M10.01 21.01c0 1.1.89 1.99 1.99 1.99s1.99-.89 1.99-1.99h-3.98zM12 6c2.76 0 5 2.24 5 5v7H7v-7c0-2.76 2.24-5 5-5zm0-4.5c-.83 0-1.5.67-1.5 1.5v1.17C7.36 4.85 5 7.65 5 11v6l-2 2v1h18v-1l-2-2v-6c0-3.35-2.36-6.15-5.5-6.83V3c0-.83-.67-1.5-1.5-1.5zM13 8h-2v3H8v2h3v3h2v-3h3v-2h-3z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_AddAlert = it }
    private var _m_Outlined_AddAlert: ImageVector? = null

    val AddLink: ImageVector
        get() =
            _m_Outlined_AddLink ?: ImageVector
                .Builder(
                    name = "AddLink",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M8,11h8v2H8V11z M20.1,12H22c0-2.76-2.24-5-5-5h-4v1.9h4C18.71,8.9,20.1,10.29,20.1,12z M3.9,12c0-1.71,1.39-3.1,3.1-3.1h4 V7H7c-2.76,0-5,2.24-5,5s2.24,5,5,5h4v-1.9H7C5.29,15.1,3.9,13.71,3.9,12z M19,12h-2v3h-3v2h3v3h2v-3h3v-2h-3V12z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_AddLink = it }
    private var _m_Outlined_AddLink: ImageVector? = null

    val Album: ImageVector
        get() =
            _m_Outlined_Album ?: ImageVector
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
                                    "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm0 18c-4.41 0-8-3.59-8-8s3.59-8 8-8 8 3.59 8 8-3.59 8-8 8zm0-12.5c-2.49 0-4.5 2.01-4.5 4.5s2.01 4.5 4.5 4.5 4.5-2.01 4.5-4.5-2.01-4.5-4.5-4.5zm0 5.5c-.55 0-1-.45-1-1s.45-1 1-1 1 .45 1 1-.45 1-1 1z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Album = it }
    private var _m_Outlined_Album: ImageVector? = null

    val AutoAwesome: ImageVector
        get() =
            _m_Outlined_AutoAwesome ?: ImageVector
                .Builder(
                    name = "AutoAwesome",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M11.5,9.5L9,4L6.5,9.5L1,12l5.5,2.5L9,20l2.5-5.5L17,12L11.5,9.5z M9.99,12.99L9,15.17l-0.99-2.18L5.83,12l2.18-0.99 L9,8.83l0.99,2.18L12.17,12L9.99,12.99z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_AutoAwesome = it }
    private var _m_Outlined_AutoAwesome: ImageVector? = null

    val Backup: ImageVector
        get() =
            _m_Outlined_Backup ?: ImageVector
                .Builder(
                    name = "Backup",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M19.35 10.04C18.67 6.59 15.64 4 12 4 9.11 4 6.6 5.64 5.35 8.04 2.34 8.36 0 10.91 0 14c0 3.31 2.69 6 6 6h13c2.76 0 5-2.24 5-5 0-2.64-2.05-4.78-4.65-4.96zM19 18H6c-2.21 0-4-1.79-4-4 0-2.05 1.53-3.76 3.56-3.97l1.07-.11.5-.95C8.08 7.14 9.94 6 12 6c2.62 0 4.88 1.86 5.39 4.43l.3 1.5 1.53.11c1.56.1 2.78 1.41 2.78 2.96 0 1.65-1.35 3-3 3zM8 13h2.55v3h2.9v-3H16l-4-4z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Backup = it }
    private var _m_Outlined_Backup: ImageVector? = null

    val Whatshot: ImageVector
        get() =
            _m_Outlined_Whatshot ?: ImageVector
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
                .also { _m_Outlined_Whatshot = it }
    private var _m_Outlined_Whatshot: ImageVector? = null

    val BarChart: ImageVector
        get() =
            _m_Outlined_BarChart ?: ImageVector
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
                .also { _m_Outlined_BarChart = it }
    private var _m_Outlined_BarChart: ImageVector? = null

    val Bedtime: ImageVector
        get() =
            _m_Outlined_Bedtime ?: ImageVector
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
                                    "M9.27 4.49c-1.63 7.54 3.75 12.41 7.66 13.8C15.54 19.38 13.81 20 12 20c-4.41 0-8-3.59-8-8 0-3.45 2.2-6.4 5.27-7.51m2.72-2.48C6.4 2.01 2 6.54 2 12c0 5.52 4.48 10 10 10 3.71 0 6.93-2.02 8.66-5.02-7.51-.25-12.09-8.43-8.32-14.97h-.35z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Bedtime = it }
    private var _m_Outlined_Bedtime: ImageVector? = null

    val Block: ImageVector
        get() =
            _m_Outlined_Block ?: ImageVector
                .Builder(
                    name = "Block",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zM4 12c0-4.42 3.58-8 8-8 1.85 0 3.55.63 4.9 1.69L5.69 16.9C4.63 15.55 4 13.85 4 12zm8 8c-1.85 0-3.55-.63-4.9-1.69L18.31 7.1C19.37 8.45 20 10.15 20 12c0 4.42-3.58 8-8 8z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Block = it }
    private var _m_Outlined_Block: ImageVector? = null

    val Brightness4: ImageVector
        get() =
            _m_Outlined_Brightness4 ?: ImageVector
                .Builder(
                    name = "Brightness4",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M20 8.69V4h-4.69L12 .69 8.69 4H4v4.69L.69 12 4 15.31V20h4.69L12 23.31 15.31 20H20v-4.69L23.31 12 20 8.69zm-2 5.79V18h-3.52L12 20.48 9.52 18H6v-3.52L3.52 12 6 9.52V6h3.52L12 3.52 14.48 6H18v3.52L20.48 12 18 14.48zM12.29 7c-.74 0-1.45.17-2.08.46 1.72.79 2.92 2.53 2.92 4.54s-1.2 3.75-2.92 4.54c.63.29 1.34.46 2.08.46 2.76 0 5-2.24 5-5s-2.24-5-5-5z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Brightness4 = it }
    private var _m_Outlined_Brightness4: ImageVector? = null

    val Cached: ImageVector
        get() =
            _m_Outlined_Cached ?: ImageVector
                .Builder(
                    name = "Cached",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "m19 8-4 4h3c0 3.31-2.69 6-6 6-1.01 0-1.97-.25-2.8-.7l-1.46 1.46C8.97 19.54 10.43 20 12 20c4.42 0 8-3.58 8-8h3l-4-4zM6 12c0-3.31 2.69-6 6-6 1.01 0 1.97.25 2.8.7l1.46-1.46C15.03 4.46 13.57 4 12 4c-4.42 0-8 3.58-8 8H1l4 4 4-4H6z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Cached = it }
    private var _m_Outlined_Cached: ImageVector? = null

    val ChevronRight: ImageVector
        get() =
            _m_Outlined_ChevronRight ?: ImageVector
                .Builder(
                    name = "ChevronRight",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData = PathParser().parsePathString("M10 6L8.59 7.41 13.17 12l-4.58 4.59L10 18l6-6-6-6z").toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_ChevronRight = it }
    private var _m_Outlined_ChevronRight: ImageVector? = null

    val Close: ImageVector
        get() =
            _m_Outlined_Close ?: ImageVector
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
                                    "M19 6.41L17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12 19 6.41z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Close = it }
    private var _m_Outlined_Close: ImageVector? = null

    val CloudUpload: ImageVector
        get() =
            _m_Outlined_CloudUpload ?: ImageVector
                .Builder(
                    name = "CloudUpload",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M19.35 10.04C18.67 6.59 15.64 4 12 4 9.11 4 6.6 5.64 5.35 8.04 2.34 8.36 0 10.91 0 14c0 3.31 2.69 6 6 6h13c2.76 0 5-2.24 5-5 0-2.64-2.05-4.78-4.65-4.96zM19 18H6c-2.21 0-4-1.79-4-4 0-2.05 1.53-3.76 3.56-3.97l1.07-.11.5-.95C8.08 7.14 9.94 6 12 6c2.62 0 4.88 1.86 5.39 4.43l.3 1.5 1.53.11c1.56.1 2.78 1.41 2.78 2.96 0 1.65-1.35 3-3 3zM8 13h2.55v3h2.9v-3H16l-4-4z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_CloudUpload = it }
    private var _m_Outlined_CloudUpload: ImageVector? = null

    val ContentCopy: ImageVector
        get() =
            _m_Outlined_ContentCopy ?: ImageVector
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
                .also { _m_Outlined_ContentCopy = it }
    private var _m_Outlined_ContentCopy: ImageVector? = null

    val DarkMode: ImageVector
        get() =
            _m_Outlined_DarkMode ?: ImageVector
                .Builder(
                    name = "DarkMode",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M9.37,5.51C9.19,6.15,9.1,6.82,9.1,7.5c0,4.08,3.32,7.4,7.4,7.4c0.68,0,1.35-0.09,1.99-0.27C17.45,17.19,14.93,19,12,19 c-3.86,0-7-3.14-7-7C5,9.07,6.81,6.55,9.37,5.51z M12,3c-4.97,0-9,4.03-9,9s4.03,9,9,9s9-4.03,9-9c0-0.46-0.04-0.92-0.1-1.36 c-0.98,1.37-2.58,2.26-4.4,2.26c-2.98,0-5.4-2.42-5.4-5.4c0-1.81,0.89-3.42,2.26-4.4C12.92,3.04,12.46,3,12,3L12,3z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_DarkMode = it }
    private var _m_Outlined_DarkMode: ImageVector? = null

    val Delete: ImageVector
        get() =
            _m_Outlined_Delete ?: ImageVector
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
                                .parsePathString(
                                    "M16 9v10H8V9h8m-1.5-6h-5l-1 1H5v2h14V4h-3.5l-1-1zM18 7H6v12c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Delete = it }
    private var _m_Outlined_Delete: ImageVector? = null

    val DirectionsCar: ImageVector
        get() =
            _m_Outlined_DirectionsCar ?: ImageVector
                .Builder(
                    name = "DirectionsCar",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M18.92 6.01C18.72 5.42 18.16 5 17.5 5h-11c-.66 0-1.21.42-1.42 1.01L3 12v8c0 .55.45 1 1 1h1c.55 0 1-.45 1-1v-1h12v1c0 .55.45 1 1 1h1c.55 0 1-.45 1-1v-8l-2.08-5.99zM6.85 7h10.29l1.08 3.11H5.77L6.85 7zM19 17H5v-5h14v5z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_DirectionsCar = it }
    private var _m_Outlined_DirectionsCar: ImageVector? = null

    val Download: ImageVector
        get() =
            _m_Outlined_Download ?: ImageVector
                .Builder(
                    name = "Download",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString("M19 9h-4V3H9v6H5l7 7 7-7zm-8 2V5h2v6h1.17L12 13.17 9.83 11H11zm-6 7h14v2H5z")
                                .toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Download = it }
    private var _m_Outlined_Download: ImageVector? = null

    val DragHandle: ImageVector
        get() =
            _m_Outlined_DragHandle ?: ImageVector
                .Builder(
                    name = "DragHandle",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData = PathParser().parsePathString("M20 9H4v2h16V9zM4 15h16v-2H4v2z").toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_DragHandle = it }
    private var _m_Outlined_DragHandle: ImageVector? = null

    val Edit: ImageVector
        get() =
            _m_Outlined_Edit ?: ImageVector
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
                                    "M14.06 9.02l.92.92L5.92 19H5v-.92l9.06-9.06M17.66 3c-.25 0-.51.1-.7.29l-1.83 1.83 3.75 3.75 1.83-1.83c.39-.39.39-1.02 0-1.41l-2.34-2.34c-.2-.2-.45-.29-.71-.29zm-3.6 3.19L3 17.25V21h3.75L17.81 9.94l-3.75-3.75z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Edit = it }
    private var _m_Outlined_Edit: ImageVector? = null

    val Equalizer: ImageVector
        get() =
            _m_Outlined_Equalizer ?: ImageVector
                .Builder(
                    name = "Equalizer",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData = PathParser().parsePathString("M10 20h4V4h-4v16zm-6 0h4v-8H4v8zM16 9v11h4V9h-4z").toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Equalizer = it }
    private var _m_Outlined_Equalizer: ImageVector? = null

    val Extension: ImageVector
        get() =
            _m_Outlined_Extension ?: ImageVector
                .Builder(
                    name = "Extension",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M10.5 4.5c.28 0 .5.22.5.5v2h6v6h2c.28 0 .5.22.5.5s-.22.5-.5.5h-2v6h-2.12c-.68-1.75-2.39-3-4.38-3s-3.7 1.25-4.38 3H4v-2.12c1.75-.68 3-2.39 3-4.38 0-1.99-1.24-3.7-2.99-4.38L4 7h6V5c0-.28.22-.5.5-.5m0-2C9.12 2.5 8 3.62 8 5H4c-1.1 0-1.99.9-1.99 2v3.8h.29c1.49 0 2.7 1.21 2.7 2.7s-1.21 2.7-2.7 2.7H2V20c0 1.1.9 2 2 2h3.8v-.3c0-1.49 1.21-2.7 2.7-2.7s2.7 1.21 2.7 2.7v.3H17c1.1 0 2-.9 2-2v-4c1.38 0 2.5-1.12 2.5-2.5S20.38 11 19 11V7c0-1.1-.9-2-2-2h-4c0-1.38-1.12-2.5-2.5-2.5z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Extension = it }
    private var _m_Outlined_Extension: ImageVector? = null

    val FastForward: ImageVector
        get() =
            _m_Outlined_FastForward ?: ImageVector
                .Builder(
                    name = "FastForward",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M15,9.86L18.03,12L15,14.14V9.86 M6,9.86L9.03,12L6,14.14V9.86 M13,6v12l8.5-6L13,6L13,6z M4,6v12l8.5-6L4,6L4,6z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_FastForward = it }
    private var _m_Outlined_FastForward: ImageVector? = null

    val FavoriteBorder: ImageVector
        get() =
            _m_Outlined_FavoriteBorder ?: ImageVector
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
                .also { _m_Outlined_FavoriteBorder = it }
    private var _m_Outlined_FavoriteBorder: ImageVector? = null

    val FormatAlignCenter: ImageVector
        get() =
            _m_Outlined_FormatAlignCenter ?: ImageVector
                .Builder(
                    name = "FormatAlignCenter",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString("M7 15v2h10v-2H7zm-4 6h18v-2H3v2zm0-8h18v-2H3v2zm4-6v2h10V7H7zM3 3v2h18V3H3z")
                                .toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_FormatAlignCenter = it }
    private var _m_Outlined_FormatAlignCenter: ImageVector? = null

    val Forum: ImageVector
        get() =
            _m_Outlined_Forum ?: ImageVector
                .Builder(
                    name = "Forum",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M15 4v7H5.17L4 12.17V4h11m1-2H3c-.55 0-1 .45-1 1v14l4-4h10c.55 0 1-.45 1-1V3c0-.55-.45-1-1-1zm5 4h-2v9H6v2c0 .55.45 1 1 1h11l4 4V7c0-.55-.45-1-1-1z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Forum = it }
    private var _m_Outlined_Forum: ImageVector? = null

    val Fullscreen: ImageVector
        get() =
            _m_Outlined_Fullscreen ?: ImageVector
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
                .also { _m_Outlined_Fullscreen = it }
    private var _m_Outlined_Fullscreen: ImageVector? = null

    val FullscreenExit: ImageVector
        get() =
            _m_Outlined_FullscreenExit ?: ImageVector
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
                .also { _m_Outlined_FullscreenExit = it }
    private var _m_Outlined_FullscreenExit: ImageVector? = null

    val GridView: ImageVector
        get() =
            _m_Outlined_GridView ?: ImageVector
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
                                    "M3,3v8h8V3H3z M9,9H5V5h4V9z M3,13v8h8v-8H3z M9,19H5v-4h4V19z M13,3v8h8V3H13z M19,9h-4V5h4V9z M13,13v8h8v-8H13z M19,19h-4v-4h4V19z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_GridView = it }
    private var _m_Outlined_GridView: ImageVector? = null

    val Group: ImageVector
        get() =
            _m_Outlined_Group ?: ImageVector
                .Builder(
                    name = "Group",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M9 13.75c-2.34 0-7 1.17-7 3.5V19h14v-1.75c0-2.33-4.66-3.5-7-3.5zM4.34 17c.84-.58 2.87-1.25 4.66-1.25s3.82.67 4.66 1.25H4.34zM9 12c1.93 0 3.5-1.57 3.5-3.5S10.93 5 9 5 5.5 6.57 5.5 8.5 7.07 12 9 12zm0-5c.83 0 1.5.67 1.5 1.5S9.83 10 9 10s-1.5-.67-1.5-1.5S8.17 7 9 7zm7.04 6.81c1.16.84 1.96 1.96 1.96 3.44V19h4v-1.75c0-2.02-3.5-3.17-5.96-3.44zM15 12c1.93 0 3.5-1.57 3.5-3.5S16.93 5 15 5c-.54 0-1.04.13-1.5.35.63.89 1 1.98 1 3.15s-.37 2.26-1 3.15c.46.22.96.35 1.5.35z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Group = it }
    private var _m_Outlined_Group: ImageVector? = null

    val History: ImageVector
        get() =
            _m_Outlined_History ?: ImageVector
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
                                    "M13 3c-4.97 0-9 4.03-9 9H1l3.89 3.89.07.14L9 12H6c0-3.87 3.13-7 7-7s7 3.13 7 7-3.13 7-7 7c-1.93 0-3.68-.79-4.94-2.06l-1.42 1.42C8.27 19.99 10.51 21 13 21c4.97 0 9-4.03 9-9s-4.03-9-9-9zm-1 5v5l4.25 2.52.77-1.28-3.52-2.09V8z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_History = it }
    private var _m_Outlined_History: ImageVector? = null

    val Home: ImageVector
        get() =
            _m_Outlined_Home ?: ImageVector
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
                                .parsePathString("M6,19 H9 V13 h6 v6 h3 V10 L12,5.5 L6,10 v9 Z M4,21 V9 L12,3 l8,6 V21 H13 V15 H11 v6 H4 Z")
                                .toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Home = it }
    private var _m_Outlined_Home: ImageVector? = null

    val Image: ImageVector
        get() =
            _m_Outlined_Image ?: ImageVector
                .Builder(
                    name = "Image",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M19 5v14H5V5h14m0-2H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2zm-4.86 8.86l-3 3.87L9 13.14 6 17h12l-3.86-5.14z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Image = it }
    private var _m_Outlined_Image: ImageVector? = null

    val Info: ImageVector
        get() =
            _m_Outlined_Info ?: ImageVector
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
                                    "M11 7h2v2h-2zm0 4h2v6h-2zm1-9C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm0 18c-4.41 0-8-3.59-8-8s3.59-8 8-8 8 3.59 8 8-3.59 8-8 8z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Info = it }
    private var _m_Outlined_Info: ImageVector? = null

    val InsertChart: ImageVector
        get() =
            _m_Outlined_InsertChart ?: ImageVector
                .Builder(
                    name = "InsertChart",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M19 3H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2zm0 16H5V5h14v14zM7 10h2v7H7zm4-3h2v10h-2zm4 6h2v4h-2z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_InsertChart = it }
    private var _m_Outlined_InsertChart: ImageVector? = null

    val Key: ImageVector
        get() =
            _m_Outlined_Key ?: ImageVector
                .Builder(
                    name = "Key",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M21,10h-8.35C11.83,7.67,9.61,6,7,6c-3.31,0-6,2.69-6,6s2.69,6,6,6c2.61,0,4.83-1.67,5.65-4H13l2,2l2-2l2,2l4-4.04L21,10z M7,15c-1.65,0-3-1.35-3-3c0-1.65,1.35-3,3-3s3,1.35,3,3C10,13.65,8.65,15,7,15z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Key = it }
    private var _m_Outlined_Key: ImageVector? = null

    val KeyboardArrowDown: ImageVector
        get() =
            _m_Outlined_KeyboardArrowDown ?: ImageVector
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
                                .parsePathString("M7.41 8.59L12 13.17l4.59-4.58L18 10l-6 6-6-6 1.41-1.41z")
                                .toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_KeyboardArrowDown = it }
    private var _m_Outlined_KeyboardArrowDown: ImageVector? = null

    val KeyboardArrowUp: ImageVector
        get() =
            _m_Outlined_KeyboardArrowUp ?: ImageVector
                .Builder(
                    name = "KeyboardArrowUp",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString("M7.41 15.41L12 10.83l4.59 4.58L18 14l-6-6-6 6 1.41 1.41z")
                                .toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_KeyboardArrowUp = it }
    private var _m_Outlined_KeyboardArrowUp: ImageVector? = null

    val Language: ImageVector
        get() =
            _m_Outlined_Language ?: ImageVector
                .Builder(
                    name = "Language",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M11.99 2C6.47 2 2 6.48 2 12s4.47 10 9.99 10C17.52 22 22 17.52 22 12S17.52 2 11.99 2zm6.93 6h-2.95c-.32-1.25-.78-2.45-1.38-3.56 1.84.63 3.37 1.91 4.33 3.56zM12 4.04c.83 1.2 1.48 2.53 1.91 3.96h-3.82c.43-1.43 1.08-2.76 1.91-3.96zM4.26 14C4.1 13.36 4 12.69 4 12s.1-1.36.26-2h3.38c-.08.66-.14 1.32-.14 2s.06 1.34.14 2H4.26zm.82 2h2.95c.32 1.25.78 2.45 1.38 3.56-1.84-.63-3.37-1.9-4.33-3.56zm2.95-8H5.08c.96-1.66 2.49-2.93 4.33-3.56C8.81 5.55 8.35 6.75 8.03 8zM12 19.96c-.83-1.2-1.48-2.53-1.91-3.96h3.82c-.43 1.43-1.08 2.76-1.91 3.96zM14.34 14H9.66c-.09-.66-.16-1.32-.16-2s.07-1.35.16-2h4.68c.09.65.16 1.32.16 2s-.07 1.34-.16 2zm.25 5.56c.6-1.11 1.06-2.31 1.38-3.56h2.95c-.96 1.65-2.49 2.93-4.33 3.56zM16.36 14c.08-.66.14-1.32.14-2s-.06-1.34-.14-2h3.38c.16.64.26 1.31.26 2s-.1 1.36-.26 2h-3.38z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Language = it }
    private var _m_Outlined_Language: ImageVector? = null

    val LibraryAdd: ImageVector
        get() =
            _m_Outlined_LibraryAdd ?: ImageVector
                .Builder(
                    name = "LibraryAdd",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M4 6H2v14c0 1.1.9 2 2 2h14v-2H4V6zm16-4H8c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2zm0 14H8V4h12v12zm-7-2h2v-3h3V9h-3V6h-2v3h-3v2h3z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_LibraryAdd = it }
    private var _m_Outlined_LibraryAdd: ImageVector? = null

    val LibraryAddCheck: ImageVector
        get() =
            _m_Outlined_LibraryAddCheck ?: ImageVector
                .Builder(
                    name = "LibraryAddCheck",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M20,4v12H8V4H20 M20,2H8C6.9,2,6,2.9,6,4v12c0,1.1,0.9,2,2,2h12c1.1,0,2-0.9,2-2V4C22,2.9,21.1,2,20,2L20,2z M12.47,14 L9,10.5l1.4-1.41l2.07,2.08L17.6,6L19,7.41L12.47,14z M4,6H2v14c0,1.1,0.9,2,2,2h14v-2H4V6z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_LibraryAddCheck = it }
    private var _m_Outlined_LibraryAddCheck: ImageVector? = null

    val LibraryMusic: ImageVector
        get() =
            _m_Outlined_LibraryMusic ?: ImageVector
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
                                    "M20 2H8c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2zm0 14H8V4h12v12zm-7.5-1c1.38 0 2.5-1.12 2.5-2.5V7h3V5h-4v5.51c-.42-.32-.93-.51-1.5-.51-1.38 0-2.5 1.12-2.5 2.5s1.12 2.5 2.5 2.5zM4 6H2v14c0 1.1.9 2 2 2h14v-2H4V6z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_LibraryMusic = it }
    private var _m_Outlined_LibraryMusic: ImageVector? = null

    val LightMode: ImageVector
        get() =
            _m_Outlined_LightMode ?: ImageVector
                .Builder(
                    name = "LightMode",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M12,9c1.65,0,3,1.35,3,3s-1.35,3-3,3s-3-1.35-3-3S10.35,9,12,9 M12,7c-2.76,0-5,2.24-5,5s2.24,5,5,5s5-2.24,5-5 S14.76,7,12,7L12,7z M2,13l2,0c0.55,0,1-0.45,1-1s-0.45-1-1-1l-2,0c-0.55,0-1,0.45-1,1S1.45,13,2,13z M20,13l2,0c0.55,0,1-0.45,1-1 s-0.45-1-1-1l-2,0c-0.55,0-1,0.45-1,1S19.45,13,20,13z M11,2v2c0,0.55,0.45,1,1,1s1-0.45,1-1V2c0-0.55-0.45-1-1-1S11,1.45,11,2z M11,20v2c0,0.55,0.45,1,1,1s1-0.45,1-1v-2c0-0.55-0.45-1-1-1C11.45,19,11,19.45,11,20z M5.99,4.58c-0.39-0.39-1.03-0.39-1.41,0 c-0.39,0.39-0.39,1.03,0,1.41l1.06,1.06c0.39,0.39,1.03,0.39,1.41,0s0.39-1.03,0-1.41L5.99,4.58z M18.36,16.95 c-0.39-0.39-1.03-0.39-1.41,0c-0.39,0.39-0.39,1.03,0,1.41l1.06,1.06c0.39,0.39,1.03,0.39,1.41,0c0.39-0.39,0.39-1.03,0-1.41 L18.36,16.95z M19.42,5.99c0.39-0.39,0.39-1.03,0-1.41c-0.39-0.39-1.03-0.39-1.41,0l-1.06,1.06c-0.39,0.39-0.39,1.03,0,1.41 s1.03,0.39,1.41,0L19.42,5.99z M7.05,18.36c0.39-0.39,0.39-1.03,0-1.41c-0.39-0.39-1.03-0.39-1.41,0l-1.06,1.06 c-0.39,0.39-0.39,1.03,0,1.41s1.03,0.39,1.41,0L7.05,18.36z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_LightMode = it }
    private var _m_Outlined_LightMode: ImageVector? = null

    val Link: ImageVector
        get() =
            _m_Outlined_Link ?: ImageVector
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
                                    "M17 7h-4v2h4c1.65 0 3 1.35 3 3s-1.35 3-3 3h-4v2h4c2.76 0 5-2.24 5-5s-2.24-5-5-5zm-6 8H7c-1.65 0-3-1.35-3-3s1.35-3 3-3h4V7H7c-2.76 0-5 2.24-5 5s2.24 5 5 5h4v-2zm-3-4h8v2H8z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Link = it }
    private var _m_Outlined_Link: ImageVector? = null

    val Lyrics: ImageVector
        get() =
            _m_Outlined_Lyrics ?: ImageVector
                .Builder(
                    name = "Lyrics",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M15,11.97V16H6l-2,2V4h11v2.03c0.52-0.69,1.2-1.25,2-1.6V4c0-1.1-0.9-2-2-2H4C2.9,2,2.01,2.9,2.01,4L2,22l4-4h9c1.1,0,2-0.9,2-2v-2.42C16.2,13.22,15.52,12.66,15,11.97z M20,6.18C19.69,6.07,19.35,6,19,6c-1.66,0-3,1.34-3,3c0,1.66,1.34,3,3,3s3-1.34,3-3V3h2V1h-4V6.18z M6,6 h7 v2 h-7 Z M6,9 h7 v2 h-7 Z M6,12 h4 v2 h-4 Z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Lyrics = it }
    private var _m_Outlined_Lyrics: ImageVector? = null

    val MoreVert: ImageVector
        get() =
            _m_Outlined_MoreVert ?: ImageVector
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
                .also { _m_Outlined_MoreVert = it }
    private var _m_Outlined_MoreVert: ImageVector? = null

    val MusicNote: ImageVector
        get() =
            _m_Outlined_MusicNote ?: ImageVector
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
                                    "M12 3l.01 10.55c-.59-.34-1.27-.55-2-.55C7.79 13 6 14.79 6 17s1.79 4 4.01 4S14 19.21 14 17V7h4V3h-6zm-1.99 16c-1.1 0-2-.9-2-2s.9-2 2-2 2 .9 2 2-.9 2-2 2z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_MusicNote = it }
    private var _m_Outlined_MusicNote: ImageVector? = null

    val NewReleases: ImageVector
        get() =
            _m_Outlined_NewReleases ?: ImageVector
                .Builder(
                    name = "NewReleases",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "m23 12-2.44-2.78.34-3.68-3.61-.82-1.89-3.18L12 3 8.6 1.54 6.71 4.72l-3.61.81.34 3.68L1 12l2.44 2.78-.34 3.69 3.61.82 1.89 3.18L12 21l3.4 1.46 1.89-3.18 3.61-.82-.34-3.68L23 12zm-4.51 2.11.26 2.79-2.74.62-1.43 2.41L12 18.82l-2.58 1.11-1.43-2.41-2.74-.62.26-2.8L3.66 12l1.85-2.12-.26-2.78 2.74-.61 1.43-2.41L12 5.18l2.58-1.11 1.43 2.41 2.74.62-.26 2.79L20.34 12l-1.85 2.11zM11 15h2v2h-2zm0-8h2v6h-2z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_NewReleases = it }
    private var _m_Outlined_NewReleases: ImageVector? = null

    val NotificationsNone: ImageVector
        get() =
            _m_Outlined_NotificationsNone ?: ImageVector
                .Builder(
                    name = "NotificationsNone",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M12 22c1.1 0 2-.9 2-2h-4c0 1.1.9 2 2 2zm6-6v-5c0-3.07-1.63-5.64-4.5-6.32V4c0-.83-.67-1.5-1.5-1.5s-1.5.67-1.5 1.5v.68C7.64 5.36 6 7.92 6 11v5l-2 2v1h16v-1l-2-2zm-2 1H8v-6c0-2.48 1.51-4.5 4-4.5s4 2.02 4 4.5v6z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_NotificationsNone = it }
    private var _m_Outlined_NotificationsNone: ImageVector? = null

    val OfflinePin: ImageVector
        get() =
            _m_Outlined_OfflinePin ?: ImageVector
                .Builder(
                    name = "OfflinePin",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M12 2C6.5 2 2 6.5 2 12s4.5 10 10 10 10-4.5 10-10S17.5 2 12 2zm0 18c-4.41 0-8-3.59-8-8s3.59-8 8-8 8 3.59 8 8-3.59 8-8 8zm-5-5h10v2H7zm3.3-3.8L8.4 9.3 7 10.7l3.3 3.3L17 7.3l-1.4-1.4z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_OfflinePin = it }
    private var _m_Outlined_OfflinePin: ImageVector? = null

    val Palette: ImageVector
        get() =
            _m_Outlined_Palette ?: ImageVector
                .Builder(
                    name = "Palette",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M12,22C6.49,22,2,17.51,2,12S6.49,2,12,2s10,4.04,10,9c0,3.31-2.69,6-6,6h-1.77c-0.28,0-0.5,0.22-0.5,0.5 c0,0.12,0.05,0.23,0.13,0.33c0.41,0.47,0.64,1.06,0.64,1.67C14.5,20.88,13.38,22,12,22z M12,4c-4.41,0-8,3.59-8,8s3.59,8,8,8 c0.28,0,0.5-0.22,0.5-0.5c0-0.16-0.08-0.28-0.14-0.35c-0.41-0.46-0.63-1.05-0.63-1.65c0-1.38,1.12-2.5,2.5-2.5H16 c2.21,0,4-1.79,4-4C20,7.14,16.41,4,12,4z M5,11.5 A1.5,1.5 0 1,0 8,11.5 A1.5,1.5 0 1,0 5,11.5 Z M8,7.5 A1.5,1.5 0 1,0 11,7.5 A1.5,1.5 0 1,0 8,7.5 Z M13,7.5 A1.5,1.5 0 1,0 16,7.5 A1.5,1.5 0 1,0 13,7.5 Z M16,11.5 A1.5,1.5 0 1,0 19,11.5 A1.5,1.5 0 1,0 16,11.5 Z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Palette = it }
    private var _m_Outlined_Palette: ImageVector? = null

    val PeopleOutline: ImageVector
        get() =
            _m_Outlined_PeopleOutline ?: ImageVector
                .Builder(
                    name = "PeopleOutline",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M9 13.75c-2.34 0-7 1.17-7 3.5V19h14v-1.75c0-2.33-4.66-3.5-7-3.5zM4.34 17c.84-.58 2.87-1.25 4.66-1.25s3.82.67 4.66 1.25H4.34zM9 12c1.93 0 3.5-1.57 3.5-3.5S10.93 5 9 5 5.5 6.57 5.5 8.5 7.07 12 9 12zm0-5c.83 0 1.5.67 1.5 1.5S9.83 10 9 10s-1.5-.67-1.5-1.5S8.17 7 9 7zm7.04 6.81c1.16.84 1.96 1.96 1.96 3.44V19h4v-1.75c0-2.02-3.5-3.17-5.96-3.44zM15 12c1.93 0 3.5-1.57 3.5-3.5S16.93 5 15 5c-.54 0-1.04.13-1.5.35.63.89 1 1.98 1 3.15s-.37 2.26-1 3.15c.46.22.96.35 1.5.35z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_PeopleOutline = it }
    private var _m_Outlined_PeopleOutline: ImageVector? = null

    val Person: ImageVector
        get() =
            _m_Outlined_Person ?: ImageVector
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
                                    "M12 6c1.1 0 2 .9 2 2s-.9 2-2 2-2-.9-2-2 .9-2 2-2m0 10c2.7 0 5.8 1.29 6 2H6c.23-.72 3.31-2 6-2m0-12C9.79 4 8 5.79 8 8s1.79 4 4 4 4-1.79 4-4-1.79-4-4-4zm0 10c-2.67 0-8 1.34-8 4v2h16v-2c0-2.66-5.33-4-8-4z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Person = it }
    private var _m_Outlined_Person: ImageVector? = null

    val PlayArrow: ImageVector
        get() =
            _m_Outlined_PlayArrow ?: ImageVector
                .Builder(
                    name = "PlayArrow",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData = PathParser().parsePathString("M10 8.64L15.27 12 10 15.36V8.64M8 5v14l11-7L8 5z").toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_PlayArrow = it }
    private var _m_Outlined_PlayArrow: ImageVector? = null

    val Podcasts: ImageVector
        get() =
            _m_Outlined_Podcasts ?: ImageVector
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
                .also { _m_Outlined_Podcasts = it }
    private var _m_Outlined_Podcasts: ImageVector? = null

    val Radio: ImageVector
        get() =
            _m_Outlined_Radio ?: ImageVector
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
                                    "M20 6H8.3l8.26-3.34L15.88 1 3.24 6.15C2.51 6.43 2 7.17 2 8v12c0 1.1.89 2 2 2h16c1.11 0 2-.9 2-2V8c0-1.11-.89-2-2-2zm0 2v3h-2V9h-2v2H4V8h16zM4 20v-7h16v7H4z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Radio = it }
    private var _m_Outlined_Radio: ImageVector? = null

    val Refresh: ImageVector
        get() =
            _m_Outlined_Refresh ?: ImageVector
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
                .also { _m_Outlined_Refresh = it }
    private var _m_Outlined_Refresh: ImageVector? = null

    val Repeat: ImageVector
        get() =
            _m_Outlined_Repeat ?: ImageVector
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
                .also { _m_Outlined_Repeat = it }
    private var _m_Outlined_Repeat: ImageVector? = null

    val RepeatOne: ImageVector
        get() =
            _m_Outlined_RepeatOne ?: ImageVector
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
                .also { _m_Outlined_RepeatOne = it }
    private var _m_Outlined_RepeatOne: ImageVector? = null

    val Replay: ImageVector
        get() =
            _m_Outlined_Replay ?: ImageVector
                .Builder(
                    name = "Replay",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M12,5V1L7,6l5,5V7c3.31,0,6,2.69,6,6s-2.69,6-6,6s-6-2.69-6-6H4c0,4.42,3.58,8,8,8s8-3.58,8-8S16.42,5,12,5z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Replay = it }
    private var _m_Outlined_Replay: ImageVector? = null

    val Search: ImageVector
        get() =
            _m_Outlined_Search ?: ImageVector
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
                .also { _m_Outlined_Search = it }
    private var _m_Outlined_Search: ImageVector? = null

    val Security: ImageVector
        get() =
            _m_Outlined_Security ?: ImageVector
                .Builder(
                    name = "Security",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M12 1L3 5v6c0 5.55 3.84 10.74 9 12 5.16-1.26 9-6.45 9-12V5l-9-4zm0 10.99h7c-.53 4.12-3.28 7.79-7 8.94V12H5V6.3l7-3.11v8.8z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Security = it }
    private var _m_Outlined_Security: ImageVector? = null

    val Sensors: ImageVector
        get() =
            _m_Outlined_Sensors ?: ImageVector
                .Builder(
                    name = "Sensors",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M7.76,16.24C6.67,15.16,6,13.66,6,12s0.67-3.16,1.76-4.24l1.42,1.42C8.45,9.9,8,10.9,8,12c0,1.1,0.45,2.1,1.17,2.83 L7.76,16.24z M16.24,16.24C17.33,15.16,18,13.66,18,12s-0.67-3.16-1.76-4.24l-1.42,1.42C15.55,9.9,16,10.9,16,12 c0,1.1-0.45,2.1-1.17,2.83L16.24,16.24z M12,10c-1.1,0-2,0.9-2,2s0.9,2,2,2s2-0.9,2-2S13.1,10,12,10z M20,12 c0,2.21-0.9,4.21-2.35,5.65l1.42,1.42C20.88,17.26,22,14.76,22,12s-1.12-5.26-2.93-7.07l-1.42,1.42C19.1,7.79,20,9.79,20,12z M6.35,6.35L4.93,4.93C3.12,6.74,2,9.24,2,12s1.12,5.26,2.93,7.07l1.42-1.42C4.9,16.21,4,14.21,4,12S4.9,7.79,6.35,6.35z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Sensors = it }
    private var _m_Outlined_Sensors: ImageVector? = null

    val Settings: ImageVector
        get() =
            _m_Outlined_Settings ?: ImageVector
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
                                    "M19.43 12.98c.04-.32.07-.64.07-.98 0-.34-.03-.66-.07-.98l2.11-1.65c.19-.15.24-.42.12-.64l-2-3.46c-.09-.16-.26-.25-.44-.25-.06 0-.12.01-.17.03l-2.49 1c-.52-.4-1.08-.73-1.69-.98l-.38-2.65C14.46 2.18 14.25 2 14 2h-4c-.25 0-.46.18-.49.42l-.38 2.65c-.61.25-1.17.59-1.69.98l-2.49-1c-.06-.02-.12-.03-.18-.03-.17 0-.34.09-.43.25l-2 3.46c-.13.22-.07.49.12.64l2.11 1.65c-.04.32-.07.65-.07.98 0 .33.03.66.07.98l-2.11 1.65c-.19.15-.24.42-.12.64l2 3.46c.09.16.26.25.44.25.06 0 .12-.01.17-.03l2.49-1c.52.4 1.08.73 1.69.98l.38 2.65c.03.24.24.42.49.42h4c.25 0 .46-.18.49-.42l.38-2.65c.61-.25 1.17-.59 1.69-.98l2.49 1c.06.02.12.03.18.03.17 0 .34-.09.43-.25l2-3.46c.12-.22.07-.49-.12-.64l-2.11-1.65zm-1.98-1.71c.04.31.05.52.05.73 0 .21-.02.43-.05.73l-.14 1.13.89.7 1.08.84-.7 1.21-1.27-.51-1.04-.42-.9.68c-.43.32-.84.56-1.25.73l-1.06.43-.16 1.13-.2 1.35h-1.4l-.19-1.35-.16-1.13-1.06-.43c-.43-.18-.83-.41-1.23-.71l-.91-.7-1.06.43-1.27.51-.7-1.21 1.08-.84.89-.7-.14-1.13c-.03-.31-.05-.54-.05-.74s.02-.43.05-.73l.14-1.13-.89-.7-1.08-.84.7-1.21 1.27.51 1.04.42.9-.68c.43-.32.84-.56 1.25-.73l1.06-.43.16-1.13.2-1.35h1.39l.19 1.35.16 1.13 1.06.43c.43.18.83.41 1.23.71l.91.7 1.06-.43 1.27-.51.7 1.21-1.07.85-.89.7.14 1.13zM12 8c-2.21 0-4 1.79-4 4s1.79 4 4 4 4-1.79 4-4-1.79-4-4-4zm0 6c-1.1 0-2-.9-2-2s.9-2 2-2 2 .9 2 2-.9 2-2 2z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Settings = it }
    private var _m_Outlined_Settings: ImageVector? = null

    val SettingsBackupRestore: ImageVector
        get() =
            _m_Outlined_SettingsBackupRestore ?: ImageVector
                .Builder(
                    name = "SettingsBackupRestore",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M14 12c0-1.1-.9-2-2-2s-2 .9-2 2 .9 2 2 2 2-.9 2-2zm-2-9c-4.97 0-9 4.03-9 9H0l4 4 4-4H5c0-3.87 3.13-7 7-7s7 3.13 7 7-3.13 7-7 7c-1.51 0-2.91-.49-4.06-1.3l-1.42 1.44C8.04 20.3 9.94 21 12 21c4.97 0 9-4.03 9-9s-4.03-9-9-9z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_SettingsBackupRestore = it }
    private var _m_Outlined_SettingsBackupRestore: ImageVector? = null

    val Share: ImageVector
        get() =
            _m_Outlined_Share ?: ImageVector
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
                                    "M18 16.08c-.76 0-1.44.3-1.96.77L8.91 12.7c.05-.23.09-.46.09-.7s-.04-.47-.09-.7l7.05-4.11c.54.5 1.25.81 2.04.81 1.66 0 3-1.34 3-3s-1.34-3-3-3-3 1.34-3 3c0 .24.04.47.09.7L8.04 9.81C7.5 9.31 6.79 9 6 9c-1.66 0-3 1.34-3 3s1.34 3 3 3c.79 0 1.5-.31 2.04-.81l7.12 4.16c-.05.21-.08.43-.08.65 0 1.61 1.31 2.92 2.92 2.92s2.92-1.31 2.92-2.92c0-1.61-1.31-2.92-2.92-2.92zM18 4c.55 0 1 .45 1 1s-.45 1-1 1-1-.45-1-1 .45-1 1-1zM6 13c-.55 0-1-.45-1-1s.45-1 1-1 1 .45 1 1-.45 1-1 1zm12 7.02c-.55 0-1-.45-1-1s.45-1 1-1 1 .45 1 1-.45 1-1 1z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Share = it }
    private var _m_Outlined_Share: ImageVector? = null

    val Shield: ImageVector
        get() =
            _m_Outlined_Shield ?: ImageVector
                .Builder(
                    name = "Shield",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M12,2L4,5v6.09c0,5.05,3.41,9.76,8,10.91c4.59-1.15,8-5.86,8-10.91V5L12,2z M18,11.09c0,4-2.55,7.7-6,8.83 c-3.45-1.13-6-4.82-6-8.83v-4.7l6-2.25l6,2.25V11.09z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Shield = it }
    private var _m_Outlined_Shield: ImageVector? = null

    val Shuffle: ImageVector
        get() =
            _m_Outlined_Shuffle ?: ImageVector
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
                .also { _m_Outlined_Shuffle = it }
    private var _m_Outlined_Shuffle: ImageVector? = null

    val Star: ImageVector
        get() =
            _m_Outlined_Star ?: ImageVector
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
                                .parsePathString(
                                    "M12 17.27 18.18 21l-1.64-7.03L22 9.24l-7.19-.61L12 2 9.19 8.63 2 9.24l5.46 4.73L5.82 21 12 17.27z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Star = it }
    private var _m_Outlined_Star: ImageVector? = null

    val Storage: ImageVector
        get() =
            _m_Outlined_Storage ?: ImageVector
                .Builder(
                    name = "Storage",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString("M2 20h20v-4H2v4zm2-3h2v2H4v-2zM2 4v4h20V4H2zm4 3H4V5h2v2zm-4 7h20v-4H2v4zm2-3h2v2H4v-2z")
                                .toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Storage = it }
    private var _m_Outlined_Storage: ImageVector? = null

    val Sync: ImageVector
        get() =
            _m_Outlined_Sync ?: ImageVector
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
                .also { _m_Outlined_Sync = it }
    private var _m_Outlined_Sync: ImageVector? = null

    val Translate: ImageVector
        get() =
            _m_Outlined_Translate ?: ImageVector
                .Builder(
                    name = "Translate",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M12.87 15.07l-2.54-2.51.03-.03c1.74-1.94 2.98-4.17 3.71-6.53H17V4h-7V2H8v2H1v1.99h11.17C11.5 7.92 10.44 9.75 9 11.35 8.07 10.32 7.3 9.19 6.69 8h-2c.73 1.63 1.73 3.17 2.98 4.56l-5.09 5.02L4 19l5-5 3.11 3.11.76-2.04zM18.5 10h-2L12 22h2l1.12-3h4.75L21 22h2l-4.5-12zm-2.62 7l1.62-4.33L19.12 17h-3.24z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Translate = it }
    private var _m_Outlined_Translate: ImageVector? = null

    val Tune: ImageVector
        get() =
            _m_Outlined_Tune ?: ImageVector
                .Builder(
                    name = "Tune",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M3 17v2h6v-2H3zM3 5v2h10V5H3zm10 16v-2h8v-2h-8v-2h-2v6h2zM7 9v2H3v2h4v2h2V9H7zm14 4v-2H11v2h10zm-6-4h2V7h4V5h-4V3h-2v6z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Tune = it }
    private var _m_Outlined_Tune: ImageVector? = null

    val Update: ImageVector
        get() =
            _m_Outlined_Update ?: ImageVector
                .Builder(
                    name = "Update",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M11,8v5l4.25,2.52l0.77-1.28l-3.52-2.09V8H11z M21,10V3l-2.64,2.64C16.74,4.01,14.49,3,12,3c-4.97,0-9,4.03-9,9 s4.03,9,9,9s9-4.03,9-9h-2c0,3.86-3.14,7-7,7s-7-3.14-7-7s3.14-7,7-7c1.93,0,3.68,0.79,4.95,2.05L14,10H21z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Update = it }
    private var _m_Outlined_Update: ImageVector? = null

    val Upgrade: ImageVector
        get() =
            _m_Outlined_Upgrade ?: ImageVector
                .Builder(
                    name = "Upgrade",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString("M16,18v2H8v-2H16z M11,7.99V16h2V7.99h3L12,4L8,7.99H11z")
                                .toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_Upgrade = it }
    private var _m_Outlined_Upgrade: ImageVector? = null

    val VpnKey: ImageVector
        get() =
            _m_Outlined_VpnKey ?: ImageVector
                .Builder(
                    name = "VpnKey",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M22 19h-6v-4h-2.68c-1.14 2.42-3.6 4-6.32 4-3.86 0-7-3.14-7-7s3.14-7 7-7c2.72 0 5.17 1.58 6.32 4H24v6h-2v4zm-4-2h2v-4h2v-2H11.94l-.23-.67C11.01 8.34 9.11 7 7 7c-2.76 0-5 2.24-5 5s2.24 5 5 5c2.11 0 4.01-1.34 4.71-3.33l.23-.67H18v4zM7 15c-1.65 0-3-1.35-3-3s1.35-3 3-3 3 1.35 3 3-1.35 3-3 3zm0-4c-.55 0-1 .45-1 1s.45 1 1 1 1-.45 1-1-.45-1-1-1z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _m_Outlined_VpnKey = it }
    private var _m_Outlined_VpnKey: ImageVector? = null

    val Warning: ImageVector
        get() =
            _m_Outlined_Warning ?: ImageVector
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
                .also { _m_Outlined_Warning = it }
    private var _m_Outlined_Warning: ImageVector? = null
}
