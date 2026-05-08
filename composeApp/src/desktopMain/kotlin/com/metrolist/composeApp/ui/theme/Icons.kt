/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

val MetrolistShareIcon: ImageVector
    get() =
        ImageVector
            .Builder(
                name = "MetrolistShare",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            ).path(fill = SolidColor(Color.Black)) {
                moveTo(15f, 5.63f)
                lineTo(20.66f, 12f)
                lineTo(15f, 18.37f)
                verticalLineTo(15f)
                verticalLineToRelative(-1f)
                horizontalLineToRelative(-1f)
                curveTo(10.04f, 14f, 6.86f, 15f, 4.25f, 17.09f)
                curveTo(6.09f, 13.02f, 9.36f, 10.69f, 14.14f, 9.99f)
                lineTo(15f, 9.86f)
                verticalLineTo(9f)
                verticalLineTo(5.63f)
                moveTo(14f, 3f)
                verticalLineToRelative(6f)
                curveTo(6.22f, 10.13f, 3.11f, 15.33f, 2f, 21f)
                curveToRelative(2.78f, -3.97f, 6.44f, -6f, 12f, -6f)
                verticalLineToRelative(6f)
                lineTo(8f, 12f)
                lineTo(14f, 3f)
                lineTo(14f, 3f)
                close()
            }.build()

val MetrolistSkipPreviousIcon: ImageVector
    get() =
        ImageVector
            .Builder(
                name = "MetrolistSkipPrevious",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            ).path(fill = SolidColor(Color.Black)) {

                moveTo(7f, 5f)
                curveTo(5.34f, 5f, 4f, 6.34f, 4f, 8f)
                verticalLineToRelative(8f)
                curveTo(4f, 17.66f, 5.34f, 19f, 7f, 19f)
                curveTo(8.66f, 19f, 10f, 17.66f, 10f, 16f)
                verticalLineTo(8f)
                curveTo(10f, 6.34f, 8.66f, 5f, 7f, 5f)
                close()

                moveTo(20f, 5f)
                curveTo(20.5f, 5f, 21f, 5.3f, 21f, 5.8f)
                verticalLineToRelative(12.4f)
                curveTo(21f, 18.7f, 20.5f, 19f, 20f, 19f)
                curveTo(19.6f, 19f, 19.3f, 18.8f, 19.1f, 18.5f)
                lineTo(10f, 12f)
                curveTo(9.8f, 11.8f, 9.8f, 12.2f, 10f, 12f)
                lineTo(19.1f, 5.5f)
                curveTo(19.3f, 5.2f, 19.6f, 5f, 20f, 5f)
                close()
            }.build()

val MetrolistSkipNextIcon: ImageVector
    get() =
        ImageVector
            .Builder(
                name = "MetrolistSkipNext",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            ).path(fill = SolidColor(Color.Black)) {

                moveTo(17f, 5f)
                curveTo(18.66f, 5f, 20f, 6.34f, 20f, 8f)
                verticalLineToRelative(8f)
                curveTo(20f, 17.66f, 18.66f, 19f, 17f, 19f)
                curveTo(15.34f, 19f, 14f, 17.66f, 14f, 16f)
                verticalLineTo(8f)
                curveTo(14f, 6.34f, 15.34f, 5f, 17f, 5f)
                close()

                moveTo(4f, 5f)
                curveTo(4.5f, 5f, 5f, 5.3f, 5f, 5.8f)
                verticalLineToRelative(12.4f)
                curveTo(5f, 18.7f, 4.5f, 19f, 4f, 19f)
                curveTo(3.6f, 19f, 3.3f, 18.8f, 3.1f, 18.5f)
                lineTo(14f, 12f)
                curveTo(14.2f, 11.8f, 14.2f, 12.2f, 14f, 12f)
                lineTo(3.1f, 5.5f)
                curveTo(3.3f, 5.2f, 3.6f, 5f, 4f, 5f)
                close()
            }.build()

val MetrolistPauseIcon: ImageVector
    get() =
        ImageVector
            .Builder(
                name = "MetrolistPause",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            ).path(fill = SolidColor(Color.Black)) {

                moveTo(6f, 4f)
                curveTo(4.9f, 4f, 4f, 4.9f, 4f, 6f)
                verticalLineTo(18f)
                curveTo(4f, 19.1f, 4.9f, 20f, 6f, 20f)
                curveTo(7.1f, 20f, 8f, 19.1f, 8f, 18f)
                verticalLineTo(6f)
                curveTo(8f, 4.9f, 7.1f, 4f, 6f, 4f)
                close()

                moveTo(18f, 4f)
                curveTo(16.9f, 4f, 16f, 4.9f, 16f, 6f)
                verticalLineTo(18f)
                curveTo(16f, 19.1f, 16.9f, 20f, 18f, 20f)
                curveTo(19.1f, 20f, 20f, 19.1f, 20f, 18f)
                verticalLineTo(6f)
                curveTo(20f, 4.9f, 19.1f, 4f, 18f, 4f)
                close()
            }.build()

val MetrolistPlayArrowIcon: ImageVector
    get() =
        ImageVector
            .Builder(
                name = "MetrolistPlayArrow",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            ).path(fill = SolidColor(Color.Black)) {

                moveTo(8f, 4f)
                curveTo(6.5f, 3f, 4.5f, 4f, 4.5f, 5.5f)
                verticalLineTo(18.5f)
                curveTo(4.5f, 20f, 6.5f, 21f, 8f, 20f)
                lineTo(19f, 12f)
                curveTo(20.5f, 11f, 20.5f, 13f, 19f, 12f)
                lineTo(8f, 4f)
                close()
            }.build()

val MetrolistVolumeUpIcon: ImageVector
    get() =
        ImageVector
            .Builder(
                name = "VolumeUp",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 960f,
                viewportHeight = 960f,
            ).path(fill = SolidColor(Color.Black)) {
                moveTo(560f, 829f)
                verticalLineToRelative(-82f)
                quadToRelative(90f, -26f, 145f, -100f)
                reflectiveQuadTo(760f, 479f)
                quadToRelative(0f, -94f, -55f, -168f)
                reflectiveQuadTo(560f, 211f)
                verticalLineToRelative(-82f)
                quadToRelative(124f, 28f, 202f, 125.5f)
                reflectiveQuadTo(840f, 479f)
                quadToRelative(0f, 127f, -78f, 224.5f)
                reflectiveQuadTo(560f, 829f)
                close()
                moveTo(120f, 600f)
                verticalLineToRelative(-240f)
                horizontalLineToRelative(160f)
                lineToRelative(200f, -200f)
                verticalLineToRelative(640f)
                lineTo(280f, 600f)
                lineTo(120f, 600f)
                close()
                moveTo(560f, 640f)
                verticalLineToRelative(-322f)
                quadToRelative(47f, 22f, 73.5f, 66f)
                reflectiveQuadTo(660f, 480f)
                quadToRelative(0f, 51f, -26.5f, 94.5f)
                reflectiveQuadTo(560f, 640f)
                close()
                moveTo(400f, 354f)
                lineToRelative(-86f, 86f)
                lineTo(200f, 440f)
                verticalLineToRelative(80f)
                horizontalLineToRelative(114f)
                lineToRelative(86f, 86f)
                verticalLineToRelative(-252f)
                close()
                moveTo(300f, 480f)
                close()
            }.build()

val MetrolistVolumeDownIcon: ImageVector
    get() =
        ImageVector
            .Builder(
                name = "VolumeDown",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 960f,
                viewportHeight = 960f,
            ).path(fill = SolidColor(Color.Black)) {
                moveTo(200f, 600f)
                verticalLineToRelative(-240f)
                horizontalLineToRelative(160f)
                lineToRelative(200f, -200f)
                verticalLineToRelative(640f)
                lineTo(360f, 600f)
                lineTo(200f, 600f)
                close()
                moveTo(560f, 640f)
                verticalLineToRelative(-322f)
                quadToRelative(47f, 22f, 73.5f, 66f)
                reflectiveQuadTo(660f, 480f)
                quadToRelative(0f, 51f, -26.5f, 94.5f)
                reflectiveQuadTo(560f, 640f)
                close()
                moveTo(480f, 354f)
                lineToRelative(-86f, 86f)
                lineTo(280f, 440f)
                verticalLineToRelative(80f)
                horizontalLineToRelative(114f)
                lineToRelative(86f, 86f)
                verticalLineToRelative(-252f)
                close()
                moveTo(380f, 480f)
                close()
            }.build()

val MetrolistVolumeMuteIcon: ImageVector
    get() =
        ImageVector
            .Builder(
                name = "VolumeMute",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 960f,
                viewportHeight = 960f,
            ).path(fill = SolidColor(Color.Black)) {
                moveTo(280f, 600f)
                verticalLineToRelative(-240f)
                horizontalLineToRelative(160f)
                lineToRelative(200f, -200f)
                verticalLineToRelative(640f)
                lineTo(440f, 600f)
                lineTo(280f, 600f)
                close()
                moveTo(560f, 354f)
                lineToRelative(-86f, 86f)
                lineTo(360f, 440f)
                verticalLineToRelative(80f)
                horizontalLineToRelative(114f)
                lineToRelative(86f, -86f)
                verticalLineToRelative(-252f)
                close()
                moveTo(460f, 480f)
                close()
            }.build()

val MetrolistVolumeOffIcon: ImageVector
    get() =
        ImageVector
            .Builder(
                name = "VolumeOff",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 960f,
                viewportHeight = 960f,
            ).path(fill = SolidColor(Color.Black)) {
                moveTo(792f, 904f)
                lineTo(671f, 783f)
                quadToRelative(-25f, 16f, -53f, 27.5f)
                reflectiveQuadTo(560f, 829f)
                verticalLineToRelative(-82f)
                quadToRelative(14f, -5f, 27.5f, -10f)
                reflectiveQuadTo(613f, 725f)
                lineTo(480f, 592f)
                verticalLineToRelative(208f)
                lineTo(280f, 600f)
                lineTo(120f, 600f)
                verticalLineToRelative(-240f)
                horizontalLineToRelative(128f)
                lineTo(56f, 168f)
                lineToRelative(56f, -56f)
                lineToRelative(736f, 736f)
                lineToRelative(-56f, 56f)
                close()
                moveTo(784f, 672f)
                lineTo(726f, 614f)
                quadToRelative(17f, -31f, 25.5f, -65f)
                reflectiveQuadTo(760f, 479f)
                quadToRelative(0f, -94f, -55f, -168f)
                reflectiveQuadTo(560f, 211f)
                verticalLineToRelative(-82f)
                quadToRelative(124f, 28f, 202f, 125.5f)
                reflectiveQuadTo(840f, 479f)
                quadToRelative(0f, 53f, -14.5f, 102f)
                reflectiveQuadTo(784f, 672f)
                close()
                moveTo(650f, 538f)
                lineToRelative(-90f, -90f)
                verticalLineToRelative(-130f)
                quadToRelative(47f, 22f, 73.5f, 66f)
                reflectiveQuadTo(660f, 480f)
                quadToRelative(0f, 15f, -2.5f, 29.5f)
                reflectiveQuadTo(650f, 538f)
                close()
                moveTo(480f, 368f)
                lineTo(376f, 264f)
                lineToRelative(104f, -104f)
                verticalLineToRelative(208f)
                close()
                moveTo(400f, 606f)
                verticalLineToRelative(-94f)
                lineToRelative(-72f, -72f)
                lineTo(200f, 440f)
                verticalLineToRelative(80f)
                horizontalLineToRelative(114f)
                lineToRelative(86f, 86f)
                close()
                moveTo(364f, 476f)
                close()
            }.build()

val MetrolistTogetherIcon: ImageVector
    get() =
        ImageVector
            .Builder(
                name = "MetrolistTogether",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 960f,
                viewportHeight = 960f,
            ).path(fill = SolidColor(Color.Black)) {
                moveTo(40f, 800f)
                verticalLineToRelative(-112f)
                quadToRelative(0f, -34f, 17.5f, -62.5f)
                reflectiveQuadTo(104f, 582f)
                quadToRelative(62f, -31f, 126f, -46.5f)
                reflectiveQuadTo(360f, 520f)
                quadToRelative(66f, 0f, 130f, 15.5f)
                reflectiveQuadTo(616f, 582f)
                quadToRelative(29f, 15f, 46.5f, 43.5f)
                reflectiveQuadTo(680f, 688f)
                verticalLineToRelative(112f)
                horizontalLineTo(40f)
                close()
                moveTo(760f, 800f)
                verticalLineToRelative(-120f)
                quadToRelative(0f, -44f, -24.5f, -84.5f)
                reflectiveQuadTo(666f, 526f)
                quadToRelative(51f, 6f, 96f, 20.5f)
                reflectiveQuadToRelative(84f, 35.5f)
                quadToRelative(36f, 20f, 55f, 44.5f)
                reflectiveQuadTo(840f, 680f)
                verticalLineTo(800f)
                horizontalLineTo(760f)
                close()
                moveTo(360f, 480f)
                quadToRelative(-66f, 0f, -113f, -47f)
                reflectiveQuadToRelative(-47f, -113f)
                quadToRelative(0f, -66f, 47f, -113f)
                reflectiveQuadTo(360f, 240f)
                quadToRelative(66f, 0f, 113f, 47f)
                reflectiveQuadTo(473f, 367f)
                quadToRelative(0f, 66f, -47f, 113f)
                reflectiveQuadTo(360f, 480f)
                close()
                moveTo(760f, 320f)
                quadToRelative(0f, 66f, -47f, 113f)
                reflectiveQuadToRelative(-113f, 47f)
                quadToRelative(-11f, 0f, -28f, -2.5f)
                reflectiveQuadTo(-28f, -5.5f)
                quadToRelative(27f, -32f, 41.5f, -71f)
                reflectiveQuadTo(544f, 168f)
                quadToRelative(14f, -5f, 28f, -6.5f)
                reflectiveQuadTo(28f, -1.5f)
                quadToRelative(66f, 0f, 113f, 47f)
                reflectiveQuadTo(760f, 320f)
                close()
                moveTo(120f, 720f)
                horizontalLineTo(600f)
                verticalLineToRelative(-32f)
                quadToRelative(0f, -11f, -5.5f, -20f)
                reflectiveQuadTo(580f, 654f)
                quadToRelative(-54f, -27f, -109f, -40.5f)
                reflectiveQuadTo(360f, 600f)
                quadToRelative(-56f, 0f, -111f, 13.5f)
                reflectiveQuadTo(140f, 654f)
                quadToRelative(-9f, 5f, -14.5f, 14f)
                reflectiveQuadTo(120f, 688f)
                verticalLineTo(720f)
                close()
                moveTo(360f, 400f)
                quadToRelative(33f, 0f, 56.5f, -23.5f)
                reflectiveQuadTo(440f, 320f)
                quadToRelative(0f, -33f, -23.5f, -56.5f)
                reflectiveQuadTo(360f, 240f)
                quadToRelative(-33f, 0f, -56.5f, 23.5f)
                reflectiveQuadTo(280f, 320f)
                quadToRelative(0f, 33f, 23.5f, 56.5f)
                reflectiveQuadTo(360f, 400f)
                close()
            }.build()

val MetrolistStatsIcon: ImageVector
    get() =
        ImageVector
            .Builder(
                name = "MetrolistStats",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 960f,
                viewportHeight = 960f,
            ).path(fill = SolidColor(Color.Black)) {
                moveTo(480f, 880f)
                quadToRelative(-66f, 0f, -127.5f, -20.5f)
                reflectiveQuadTo(240f, 800f)
                lineTo(298f, 742f)
                quadToRelative(42f, 29f, 88f, 43.5f)
                reflectiveQuadTo(480f, 800f)
                quadToRelative(133f, 0f, 226.5f, -93.5f)
                reflectiveQuadTo(800f, 480f)
                quadToRelative(0f, -133f, -93.5f, -226.5f)
                reflectiveQuadTo(480f, 160f)
                quadToRelative(-133f, 0f, -226.5f, 93.5f)
                reflectiveQuadTo(160f, 480f)
                horizontalLineTo(80f)
                quadToRelative(0f, 83f, 31.5f, 156f)
                reflectiveQuadTo(197f, 763f)
                quadToRelative(54f, 54f, 127f, 85.5f)
                reflectiveQuadTo(480f, 880f)
                close()
                moveTo(159f, 717f)
                lineToRelative(163f, -163f)
                lineTo(442f, 654f)
                lineToRelative(198f, -198f)
                verticalLineTo(352f)
                horizontalLineTo(80f)
                verticalLineTo(592f)
                horizontalLineTo(-104f)
                lineTo(530f, 582f)
                lineTo(384f, 728f)
                lineTo(183f, 527f)
                quadToRelative(11f, -23f, 19.5f, -37.5f)
                reflectiveQuadTo(210.5f, 469f)
                close()
                moveTo(480f, 480f)
                close()
            }.build()
