package com.metrolist.shared.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Custom Material Design icons for Metrolist.
 * Replaces the material-icons-extended dependency entirely.
 * Filled/Outlined/Rounded icons are in separate files (MetrolistIconsFilled.kt, etc.).
 * AutoMirrored icons are defined inline (Kotlin can't resolve nested objects through delegation).
 */
object MetrolistIcons {
    val Filled: MetrolistIconsFilled = MetrolistIconsFilled
    val Default: MetrolistIconsFilled = MetrolistIconsFilled
    val Outlined: MetrolistIconsOutlined = MetrolistIconsOutlined
    val Rounded: MetrolistIconsRounded = MetrolistIconsRounded

    object AutoMirrored {
        object Filled {
            val ArrowBack: ImageVector
                get() =
                    _am_Filled_ArrowBack ?: ImageVector
                        .Builder(
                            name = "AutoMirrored.Filled.ArrowBack",
                            defaultWidth = 24.dp,
                            defaultHeight = 24.dp,
                            viewportWidth = 24f,
                            viewportHeight = 24f,
                        ).apply {
                            addPath(
                                pathData =
                                    PathParser()
                                        .parsePathString("M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z")
                                        .toNodes(),
                                fill = SolidColor(Color.Black),
                            )
                        }.build()
                        .also { _am_Filled_ArrowBack = it }
            private var _am_Filled_ArrowBack: ImageVector? = null

            val ArrowForward: ImageVector
                get() =
                    _am_Filled_ArrowForward ?: ImageVector
                        .Builder(
                            name = "AutoMirrored.Filled.ArrowForward",
                            defaultWidth = 24.dp,
                            defaultHeight = 24.dp,
                            viewportWidth = 24f,
                            viewportHeight = 24f,
                        ).apply {
                            addPath(
                                pathData =
                                    PathParser()
                                        .parsePathString("M12 4l-1.41 1.41L16.17 11H4v2h12.17l-5.58 5.59L12 20l8-8z")
                                        .toNodes(),
                                fill = SolidColor(Color.Black),
                            )
                        }.build()
                        .also { _am_Filled_ArrowForward = it }
            private var _am_Filled_ArrowForward: ImageVector? = null

            val KeyboardArrowLeft: ImageVector
                get() =
                    _am_Filled_KeyboardArrowLeft ?: ImageVector
                        .Builder(
                            name = "AutoMirrored.Filled.KeyboardArrowLeft",
                            defaultWidth = 24.dp,
                            defaultHeight = 24.dp,
                            viewportWidth = 24f,
                            viewportHeight = 24f,
                        ).apply {
                            addPath(
                                pathData =
                                    PathParser()
                                        .parsePathString("M15.41 16.59L10.83 12l4.58-4.59L14 6l-6 6 6 6 1.41-1.41z")
                                        .toNodes(),
                                fill = SolidColor(Color.Black),
                            )
                        }.build()
                        .also { _am_Filled_KeyboardArrowLeft = it }
            private var _am_Filled_KeyboardArrowLeft: ImageVector? = null

            val KeyboardArrowRight: ImageVector
                get() =
                    _am_Filled_KeyboardArrowRight ?: ImageVector
                        .Builder(
                            name = "AutoMirrored.Filled.KeyboardArrowRight",
                            defaultWidth = 24.dp,
                            defaultHeight = 24.dp,
                            viewportWidth = 24f,
                            viewportHeight = 24f,
                        ).apply {
                            addPath(
                                pathData =
                                    PathParser()
                                        .parsePathString("M8.59 16.59L13.17 12 8.59 7.41 10 6l6 6-6 6-1.41-1.41z")
                                        .toNodes(),
                                fill = SolidColor(Color.Black),
                            )
                        }.build()
                        .also { _am_Filled_KeyboardArrowRight = it }
            private var _am_Filled_KeyboardArrowRight: ImageVector? = null

            val List: ImageVector
                get() =
                    _am_Filled_List ?: ImageVector
                        .Builder(
                            name = "AutoMirrored.Filled.List",
                            defaultWidth = 24.dp,
                            defaultHeight = 24.dp,
                            viewportWidth = 24f,
                            viewportHeight = 24f,
                        ).apply {
                            addPath(
                                pathData =
                                    PathParser()
                                        .parsePathString(
                                            "M3 13h2v-2H3v2zm0 4h2v-2H3v2zm0-8h2V7H3v2zm4 4h14v-2H7v2zm0 4h14v-2H7v2zM7 7v2h14V7H7z",
                                        ).toNodes(),
                                fill = SolidColor(Color.Black),
                            )
                        }.build()
                        .also { _am_Filled_List = it }
            private var _am_Filled_List: ImageVector? = null

            val Login: ImageVector
                get() =
                    _am_Filled_Login ?: ImageVector
                        .Builder(
                            name = "AutoMirrored.Filled.Login",
                            defaultWidth = 24.dp,
                            defaultHeight = 24.dp,
                            viewportWidth = 24f,
                            viewportHeight = 24f,
                        ).apply {
                            addPath(
                                pathData =
                                    PathParser()
                                        .parsePathString(
                                            "M11 7L9.6 8.4l2.6 2.6H2v2h10.2l-2.6 2.6L11 17l5-5-5-5zm9 12h-8v2h8c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2h-8v2h8v14z",
                                        ).toNodes(),
                                fill = SolidColor(Color.Black),
                            )
                        }.build()
                        .also { _am_Filled_Login = it }
            private var _am_Filled_Login: ImageVector? = null

            val Logout: ImageVector
                get() =
                    _am_Filled_Logout ?: ImageVector
                        .Builder(
                            name = "AutoMirrored.Filled.Logout",
                            defaultWidth = 24.dp,
                            defaultHeight = 24.dp,
                            viewportWidth = 24f,
                            viewportHeight = 24f,
                        ).apply {
                            addPath(
                                pathData =
                                    PathParser()
                                        .parsePathString(
                                            "M17 7l-1.41 1.41L18.17 11H8v2h10.17l-2.58 2.58L17 17l5-5zM4 5h8V3H4c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h8v-2H4V5z",
                                        ).toNodes(),
                                fill = SolidColor(Color.Black),
                            )
                        }.build()
                        .also { _am_Filled_Logout = it }
            private var _am_Filled_Logout: ImageVector? = null

            val MenuOpen: ImageVector
                get() =
                    _am_Filled_MenuOpen ?: ImageVector
                        .Builder(
                            name = "AutoMirrored.Filled.MenuOpen",
                            defaultWidth = 24.dp,
                            defaultHeight = 24.dp,
                            viewportWidth = 24f,
                            viewportHeight = 24f,
                        ).apply {
                            addPath(
                                pathData =
                                    PathParser()
                                        .parsePathString(
                                            "M3 18h13v-2H3v2zm0-5h10v-2H3v2zm0-7v2h13V6H3zm18 9.59L17.42 12 21 8.41 19.59 7l-5 5 5 5L21 15.59z",
                                        ).toNodes(),
                                fill = SolidColor(Color.Black),
                            )
                        }.build()
                        .also { _am_Filled_MenuOpen = it }
            private var _am_Filled_MenuOpen: ImageVector? = null

            val OpenInNew: ImageVector
                get() =
                    _am_Filled_OpenInNew ?: ImageVector
                        .Builder(
                            name = "AutoMirrored.Filled.OpenInNew",
                            defaultWidth = 24.dp,
                            defaultHeight = 24.dp,
                            viewportWidth = 24f,
                            viewportHeight = 24f,
                        ).apply {
                            addPath(
                                pathData =
                                    PathParser()
                                        .parsePathString(
                                            "M19 19H5V5h7V3H5c-1.11 0-2 .9-2 2v14c0 1.1.89 2 2 2h14c1.1 0 2-.9 2-2v-7h-2v7zM14 3v2h3.59l-9.83 9.83 1.41 1.41L19 6.41V10h2V3h-7z",
                                        ).toNodes(),
                                fill = SolidColor(Color.Black),
                            )
                        }.build()
                        .also { _am_Filled_OpenInNew = it }
            private var _am_Filled_OpenInNew: ImageVector? = null

            val PlaylistAdd: ImageVector
                get() =
                    _am_Filled_PlaylistAdd ?: ImageVector
                        .Builder(
                            name = "AutoMirrored.Filled.PlaylistAdd",
                            defaultWidth = 24.dp,
                            defaultHeight = 24.dp,
                            viewportWidth = 24f,
                            viewportHeight = 24f,
                        ).apply {
                            addPath(
                                pathData =
                                    PathParser()
                                        .parsePathString(
                                            "M14 10H3v2h11v-2zm0-4H3v2h11V6zm4 8v-4h-2v4h-4v2h4v4h2v-4h4v-2h-4zM3 16h7v-2H3v2z",
                                        ).toNodes(),
                                fill = SolidColor(Color.Black),
                            )
                        }.build()
                        .also { _am_Filled_PlaylistAdd = it }
            private var _am_Filled_PlaylistAdd: ImageVector? = null

            val QueueMusic: ImageVector
                get() =
                    _am_Filled_QueueMusic ?: ImageVector
                        .Builder(
                            name = "AutoMirrored.Filled.QueueMusic",
                            defaultWidth = 24.dp,
                            defaultHeight = 24.dp,
                            viewportWidth = 24f,
                            viewportHeight = 24f,
                        ).apply {
                            addPath(
                                pathData =
                                    PathParser()
                                        .parsePathString(
                                            "M2,12V10H14V12H2ZM2,16V14H10V16H2ZM2,8V6H14V8H2ZM17,20Q15.75,20 14.875,19.125Q14,18.25 14,17Q14,15.75 14.875,14.875Q15.75,14 17,14Q17.225,14 17.475,14.025Q17.725,14.05 18,14.15V8H22V10H20V17Q20,18.25 19.125,19.125Q18.25,20 17,20Z",
                                        ).toNodes(),
                                fill = SolidColor(Color.Black),
                            )
                        }.build()
                        .also { _am_Filled_QueueMusic = it }
            private var _am_Filled_QueueMusic: ImageVector? = null

            val VolumeDown: ImageVector
                get() =
                    _am_Filled_VolumeDown ?: ImageVector
                        .Builder(
                            name = "AutoMirrored.Filled.VolumeDown",
                            defaultWidth = 24.dp,
                            defaultHeight = 24.dp,
                            viewportWidth = 24f,
                            viewportHeight = 24f,
                        ).apply {
                            addPath(
                                pathData =
                                    PathParser()
                                        .parsePathString(
                                            "M18.5 12c0-1.77-1.02-3.29-2.5-4.03v8.05c1.48-.73 2.5-2.25 2.5-4.02zM5 9v6h4l5 5V4L9 9H5z",
                                        ).toNodes(),
                                fill = SolidColor(Color.Black),
                            )
                        }.build()
                        .also { _am_Filled_VolumeDown = it }
            private var _am_Filled_VolumeDown: ImageVector? = null

            val VolumeMute: ImageVector
                get() =
                    _am_Filled_VolumeMute ?: ImageVector
                        .Builder(
                            name = "AutoMirrored.Filled.VolumeMute",
                            defaultWidth = 24.dp,
                            defaultHeight = 24.dp,
                            viewportWidth = 24f,
                            viewportHeight = 24f,
                        ).apply {
                            addPath(
                                pathData = PathParser().parsePathString("M7 9v6h4l5 5V4l-5 5H7z").toNodes(),
                                fill = SolidColor(Color.Black),
                            )
                        }.build()
                        .also { _am_Filled_VolumeMute = it }
            private var _am_Filled_VolumeMute: ImageVector? = null

            val VolumeOff: ImageVector
                get() =
                    _am_Filled_VolumeOff ?: ImageVector
                        .Builder(
                            name = "AutoMirrored.Filled.VolumeOff",
                            defaultWidth = 24.dp,
                            defaultHeight = 24.dp,
                            viewportWidth = 24f,
                            viewportHeight = 24f,
                        ).apply {
                            addPath(
                                pathData =
                                    PathParser()
                                        .parsePathString(
                                            "M16.5 12c0-1.77-1.02-3.29-2.5-4.03v2.21l2.45 2.45c.03-.2.05-.41.05-.63zm2.5 0c0 .94-.2 1.82-.54 2.64l1.51 1.51C20.63 14.91 21 13.5 21 12c0-4.28-2.99-7.86-7-8.77v2.06c2.89.86 5 3.54 5 6.71zM4.27 3L3 4.27 7.73 9H3v6h4l5 5v-6.73l4.25 4.25c-.67.52-1.42.93-2.25 1.18v2.06c1.38-.31 2.63-.95 3.69-1.81L19.73 21 21 19.73l-9-9L4.27 3zM12 4L9.91 6.09 12 8.18V4z",
                                        ).toNodes(),
                                fill = SolidColor(Color.Black),
                            )
                        }.build()
                        .also { _am_Filled_VolumeOff = it }
            private var _am_Filled_VolumeOff: ImageVector? = null

            val VolumeUp: ImageVector
                get() =
                    _am_Filled_VolumeUp ?: ImageVector
                        .Builder(
                            name = "AutoMirrored.Filled.VolumeUp",
                            defaultWidth = 24.dp,
                            defaultHeight = 24.dp,
                            viewportWidth = 24f,
                            viewportHeight = 24f,
                        ).apply {
                            addPath(
                                pathData =
                                    PathParser()
                                        .parsePathString(
                                            "M3 9v6h4l5 5V4L7 9H3zm13.5 3c0-1.77-1.02-3.29-2.5-4.03v8.05c1.48-.73 2.5-2.25 2.5-4.02zM14 3.23v2.06c2.89.86 5 3.54 5 6.71s-2.11 5.85-5 6.71v2.06c4.01-.91 7-4.49 7-8.77s-2.99-7.86-7-8.77z",
                                        ).toNodes(),
                                fill = SolidColor(Color.Black),
                            )
                        }.build()
                        .also { _am_Filled_VolumeUp = it }
            private var _am_Filled_VolumeUp: ImageVector? = null
        }

        object Outlined {
            val FormatListBulleted: ImageVector
                get() =
                    _am_Outlined_FormatListBulleted ?: ImageVector
                        .Builder(
                            name = "AutoMirrored.Outlined.FormatListBulleted",
                            defaultWidth = 24.dp,
                            defaultHeight = 24.dp,
                            viewportWidth = 24f,
                            viewportHeight = 24f,
                        ).apply {
                            addPath(
                                pathData =
                                    PathParser()
                                        .parsePathString(
                                            "M11 7h6v2h-6V7zm0 4h6v2h-6v-2zm0 4h6v2h-6v-2zM7 7h2v2H7V7zm0 4h2v2H7v-2zm0 4h2v2H7v-2z",
                                        ).toNodes(),
                                fill = SolidColor(Color.Black),
                            )
                        }.build()
                        .also { _am_Outlined_FormatListBulleted = it }
            private var _am_Outlined_FormatListBulleted: ImageVector? = null

            val List: ImageVector
                get() =
                    _am_Outlined_List ?: ImageVector
                        .Builder(
                            name = "AutoMirrored.Outlined.List",
                            defaultWidth = 24.dp,
                            defaultHeight = 24.dp,
                            viewportWidth = 24f,
                            viewportHeight = 24f,
                        ).apply {
                            addPath(
                                pathData =
                                    PathParser()
                                        .parsePathString(
                                            "M3 13h2v-2H3v2zm0 4h2v-2H3v2zm0-8h2V7H3v2zm4 4h14v-2H7v2zm0 4h14v-2H7v2zM7 7v2h14V7H7z",
                                        ).toNodes(),
                                fill = SolidColor(Color.Black),
                            )
                        }.build()
                        .also { _am_Outlined_List = it }
            private var _am_Outlined_List: ImageVector? = null

            val Login: ImageVector
                get() =
                    _am_Outlined_Login ?: ImageVector
                        .Builder(
                            name = "AutoMirrored.Outlined.Login",
                            defaultWidth = 24.dp,
                            defaultHeight = 24.dp,
                            viewportWidth = 24f,
                            viewportHeight = 24f,
                        ).apply {
                            addPath(
                                pathData =
                                    PathParser()
                                        .parsePathString(
                                            "M11 7L9.6 8.4l2.6 2.6H2v2h10.2l-2.6 2.6L11 17l5-5-5-5zm9 12h-8v2h8c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2h-8v2h8v14z",
                                        ).toNodes(),
                                fill = SolidColor(Color.Black),
                            )
                        }.build()
                        .also { _am_Outlined_Login = it }
            private var _am_Outlined_Login: ImageVector? = null

            val Logout: ImageVector
                get() =
                    _am_Outlined_Logout ?: ImageVector
                        .Builder(
                            name = "AutoMirrored.Outlined.Logout",
                            defaultWidth = 24.dp,
                            defaultHeight = 24.dp,
                            viewportWidth = 24f,
                            viewportHeight = 24f,
                        ).apply {
                            addPath(
                                pathData =
                                    PathParser()
                                        .parsePathString(
                                            "M17 7l-1.41 1.41L18.17 11H8v2h10.17l-2.58 2.58L17 17l5-5zM4 5h8V3H4c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h8v-2H4V5z",
                                        ).toNodes(),
                                fill = SolidColor(Color.Black),
                            )
                        }.build()
                        .also { _am_Outlined_Logout = it }
            private var _am_Outlined_Logout: ImageVector? = null

            val NavigateNext: ImageVector
                get() =
                    _am_Outlined_NavigateNext ?: ImageVector
                        .Builder(
                            name = "AutoMirrored.Outlined.NavigateNext",
                            defaultWidth = 24.dp,
                            defaultHeight = 24.dp,
                            viewportWidth = 24f,
                            viewportHeight = 24f,
                        ).apply {
                            addPath(
                                pathData =
                                    PathParser()
                                        .parsePathString("M10.02 6L8.61 7.41 13.19 12l-4.58 4.59L10.02 18l6-6-6-6z")
                                        .toNodes(),
                                fill = SolidColor(Color.Black),
                            )
                        }.build()
                        .also { _am_Outlined_NavigateNext = it }
            private var _am_Outlined_NavigateNext: ImageVector? = null

            val PlaylistAdd: ImageVector
                get() =
                    _am_Outlined_PlaylistAdd ?: ImageVector
                        .Builder(
                            name = "AutoMirrored.Outlined.PlaylistAdd",
                            defaultWidth = 24.dp,
                            defaultHeight = 24.dp,
                            viewportWidth = 24f,
                            viewportHeight = 24f,
                        ).apply {
                            addPath(
                                pathData =
                                    PathParser()
                                        .parsePathString(
                                            "M14 10H3v2h11v-2zm0-4H3v2h11V6zm4 8v-4h-2v4h-4v2h4v4h2v-4h4v-2h-4zM3 16h7v-2H3v2z",
                                        ).toNodes(),
                                fill = SolidColor(Color.Black),
                            )
                        }.build()
                        .also { _am_Outlined_PlaylistAdd = it }
            private var _am_Outlined_PlaylistAdd: ImageVector? = null

            val QueueMusic: ImageVector
                get() =
                    _am_Outlined_QueueMusic ?: ImageVector
                        .Builder(
                            name = "AutoMirrored.Outlined.QueueMusic",
                            defaultWidth = 24.dp,
                            defaultHeight = 24.dp,
                            viewportWidth = 24f,
                            viewportHeight = 24f,
                        ).apply {
                            addPath(
                                pathData =
                                    PathParser()
                                        .parsePathString(
                                            "M2,12V10H14V12H2ZM2,16V14H10V16H2ZM2,8V6H14V8H2ZM17,20Q15.75,20 14.875,19.125Q14,18.25 14,17Q14,15.75 14.875,14.875Q15.75,14 17,14Q17.225,14 17.475,14.025Q17.725,14.05 18,14.15V8H22V10H20V17Q20,18.25 19.125,19.125Q18.25,20 17,20Z",
                                        ).toNodes(),
                                fill = SolidColor(Color.Black),
                            )
                        }.build()
                        .also { _am_Outlined_QueueMusic = it }
            private var _am_Outlined_QueueMusic: ImageVector? = null

            val TrendingUp: ImageVector
                get() =
                    _am_Outlined_TrendingUp ?: ImageVector
                        .Builder(
                            name = "AutoMirrored.Outlined.TrendingUp",
                            defaultWidth = 24.dp,
                            defaultHeight = 24.dp,
                            viewportWidth = 24f,
                            viewportHeight = 24f,
                        ).apply {
                            addPath(
                                pathData =
                                    PathParser()
                                        .parsePathString("M16 6l2.29 2.29-4.88 4.88-4-4L2 16.59 3.41 18l6-6 4 4 6.3-6.29L22 12V6h-6z")
                                        .toNodes(),
                                fill = SolidColor(Color.Black),
                            )
                        }.build()
                        .also { _am_Outlined_TrendingUp = it }
            private var _am_Outlined_TrendingUp: ImageVector? = null

            val VolumeDown: ImageVector
                get() =
                    _am_Outlined_VolumeDown ?: ImageVector
                        .Builder(
                            name = "AutoMirrored.Outlined.VolumeDown",
                            defaultWidth = 24.dp,
                            defaultHeight = 24.dp,
                            viewportWidth = 24f,
                            viewportHeight = 24f,
                        ).apply {
                            addPath(
                                pathData =
                                    PathParser()
                                        .parsePathString(
                                            "M16 7.97v8.05c1.48-.73 2.5-2.25 2.5-4.02 0-1.77-1.02-3.29-2.5-4.03zM5 9v6h4l5 5V4L9 9H5zm7-.17v6.34L9.83 13H7v-2h2.83L12 8.83z",
                                        ).toNodes(),
                                fill = SolidColor(Color.Black),
                            )
                        }.build()
                        .also { _am_Outlined_VolumeDown = it }
            private var _am_Outlined_VolumeDown: ImageVector? = null

            val VolumeMute: ImageVector
                get() =
                    _am_Outlined_VolumeMute ?: ImageVector
                        .Builder(
                            name = "AutoMirrored.Outlined.VolumeMute",
                            defaultWidth = 24.dp,
                            defaultHeight = 24.dp,
                            viewportWidth = 24f,
                            viewportHeight = 24f,
                        ).apply {
                            addPath(
                                pathData =
                                    PathParser()
                                        .parsePathString("M7 9v6h4l5 5V4l-5 5H7zm6 8.17L9.83 13H9v-2h.83L13 6.83v10.34z")
                                        .toNodes(),
                                fill = SolidColor(Color.Black),
                            )
                        }.build()
                        .also { _am_Outlined_VolumeMute = it }
            private var _am_Outlined_VolumeMute: ImageVector? = null

            val VolumeOff: ImageVector
                get() =
                    _am_Outlined_VolumeOff ?: ImageVector
                        .Builder(
                            name = "AutoMirrored.Outlined.VolumeOff",
                            defaultWidth = 24.dp,
                            defaultHeight = 24.dp,
                            viewportWidth = 24f,
                            viewportHeight = 24f,
                        ).apply {
                            addPath(
                                pathData =
                                    PathParser()
                                        .parsePathString(
                                            "M4.34 2.93L2.93 4.34 7.29 8.7 7 9H3v6h4l5 5v-6.59l4.18 4.18c-.65.52-1.4.93-2.25 1.18v2.06c1.38-.31 2.63-.95 3.69-1.81l2.61 2.61 1.41-1.41L4.34 2.93zM12 4v4.59l2.95 2.95c.03-.16.05-.33.05-.5 0-1.2-.53-2.27-1.38-3.02.14-.25.25-.53.33-.83.17-.66.13-1.37-.1-2 .23-.06.48-.09.75-.09 1.08 0 2.09.42 2.84 1.12V4.73c-.73-.45-1.56-.73-2.44-.73-.71 0-1.39.16-2 .42zm1.88 9.12L12 12.24v4.93l1.88-1.93v-1.12z",
                                        ).toNodes(),
                                fill = SolidColor(Color.Black),
                            )
                        }.build()
                        .also { _am_Outlined_VolumeOff = it }
            private var _am_Outlined_VolumeOff: ImageVector? = null

            val VolumeUp: ImageVector
                get() =
                    _am_Outlined_VolumeUp ?: ImageVector
                        .Builder(
                            name = "AutoMirrored.Outlined.VolumeUp",
                            defaultWidth = 24.dp,
                            defaultHeight = 24.dp,
                            viewportWidth = 24f,
                            viewportHeight = 24f,
                        ).apply {
                            addPath(
                                pathData =
                                    PathParser()
                                        .parsePathString(
                                            "M3 9v6h4l5 5V4L7 9H3zm7-.17v6.34L7.83 13H5v-2h2.83L10 8.83zM16.5 12c0-1.77-1.02-3.29-2.5-4.03v8.05c1.48-.73 2.5-2.25 2.5-4.02zM14 4.73v2.06c2.89.86 5 3.54 5 6.71s-2.11 5.85-5 6.71v2.06c4.01-.91 7-4.49 7-8.77s-2.99-7.86-7-8.77z",
                                        ).toNodes(),
                                fill = SolidColor(Color.Black),
                            )
                        }.build()
                        .also { _am_Outlined_VolumeUp = it }
            private var _am_Outlined_VolumeUp: ImageVector? = null
        }

        object Rounded {
            val QueueMusic: ImageVector
                get() =
                    _am_Rounded_QueueMusic ?: ImageVector
                        .Builder(
                            name = "AutoMirrored.Rounded.QueueMusic",
                            defaultWidth = 24.dp,
                            defaultHeight = 24.dp,
                            viewportWidth = 24f,
                            viewportHeight = 24f,
                        ).apply {
                            addPath(
                                pathData =
                                    PathParser()
                                        .parsePathString(
                                            "M2,12V10H14V12H2ZM2,16V14H10V16H2ZM2,8V6H14V8H2ZM17,20Q15.75,20 14.875,19.125Q14,18.25 14,17Q14,15.75 14.875,14.875Q15.75,14 17,14Q17.225,14 17.475,14.025Q17.725,14.05 18,14.15V8H22V10H20V17Q20,18.25 19.125,19.125Q18.25,20 17,20Z",
                                        ).toNodes(),
                                fill = SolidColor(Color.Black),
                            )
                        }.build()
                        .also { _am_Rounded_QueueMusic = it }
            private var _am_Rounded_QueueMusic: ImageVector? = null
        }
    }
}
