package com.metrolist.shared.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

val LyricsIcon: ImageVector
    get() =
        _lyricsIcon ?: ImageVector
            .Builder(
                name = "Lyrics",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 30f,
                viewportHeight = 30f,
            ).apply {
                // Horizontal lines representing lyrics text
                addPath(
                    pathData = PathParser().parsePathString("M 9.5,4.75 L 20.432,4.75 L 20.432,7.25 L 9.5,7.25 Z").toNodes(),
                    fill = SolidColor(Color.Black),
                )
                addPath(
                    pathData =
                        PathParser()
                            .parsePathString("M 11,21.802 L 19.03,21.802 L 19.03,24.302 L 11,24.302 Z")
                            .toNodes(),
                    fill = SolidColor(Color.Black),
                )
                addPath(
                    pathData =
                        PathParser()
                            .parsePathString("M 6.694,13.276 L 23.238,13.276 L 23.238,15.776 L 6.694,15.776 Z")
                            .toNodes(),
                    fill = SolidColor(Color.Black),
                )
                addPath(
                    pathData =
                        PathParser()
                            .parsePathString("M 4.5,17.802 L 25.577,17.802 L 25.577,19.802 L 4.5,19.802 Z")
                            .toNodes(),
                    fill = SolidColor(Color.Black),
                )
                addPath(
                    pathData =
                        PathParser()
                            .parsePathString("M 4.5,9.252 L 25.577,9.252 L 25.577,11.252 L 4.5,11.252 Z")
                            .toNodes(),
                    fill = SolidColor(Color.Black),
                )
            }.build()
            .also { _lyricsIcon = it }

private var _lyricsIcon: ImageVector? = null

val PictureInPictureIcon: ImageVector
    get() =
        _pictureInPictureIcon ?: ImageVector
            .Builder(
                name = "PictureInPicture",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            ).apply {
                addPath(
                    pathData =
                        PathParser()
                            .parsePathString(
                                "M19,7h-8v6h8V7z M21,3H3C1.9,3 1,3.9 1,5v14c0,1.1 0.9,2 2,2 " +
                                    "h18c1.1,0 2,-0.9 2,-2V5C23,3.9 22.1,3 21,3z M21,19H3V5h18V19z",
                            ).toNodes(),
                    fill = SolidColor(Color.Black),
                )
            }.build()
            .also { _pictureInPictureIcon = it }

private var _pictureInPictureIcon: ImageVector? = null
