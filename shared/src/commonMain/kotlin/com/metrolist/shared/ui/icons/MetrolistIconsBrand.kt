package com.metrolist.shared.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Brand icons for integrations and special UI elements.
 * These are custom icons (Discord, Last.fm, Token) sourced from
 * drawable XML resources converted to ImageVector format.
 */
object MetrolistIconsBrand {
    val Discord: ImageVector
        get() =
            _Discord ?: ImageVector
                .Builder(
                    name = "Discord",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M20.317 4.37a19.791 19.791 0 0 0-4.885-1.515.074.074 0 0 0-.079.037c-.21.375-.444.864-.608 1.25a18.27 18.27 0 0 0-5.487 0 12.64 12.64 0 0 0-.617-1.25.077.077 0 0 0-.079-.037A19.736 19.736 0 0 0 3.677 4.37a.07.07 0 0 0-.032.027C.533 9.046-.32 13.58.099 18.057a.082.082 0 0 0 .031.057 19.9 19.9 0 0 0 5.993 3.03.078.078 0 0 0 .084-.028c.462-.63.874-1.295 1.226-1.994a.076.076 0 0 0-.041-.106 13.107 13.107 0 0 1-1.872-.892.077.077 0 0 1-.008-.128 10.2 10.2 0 0 0 .372-.292.074.074 0 0 1 .077-.01c3.928 1.793 8.18 1.793 12.062 0a.074.074 0 0 1 .078.01c.12.098.246.198.373.292a.077.077 0 0 1-.006.127 12.299 12.299 0 0 1-1.873.892.077.077 0 0 0-.041.107c.36.698.772 1.362 1.225 1.993a.076.076 0 0 0 .084.028 19.839 19.839 0 0 0 6.002-3.03.077.077 0 0 0 .032-.054c.5-5.177-.838-9.674-3.549-13.66a.061.061 0 0 0-.031-.028zM8.02 15.33c-1.183 0-2.157-1.085-2.157-2.419 0-1.333.956-2.419 2.157-2.419 1.21 0 2.176 1.096 2.157 2.42 0 1.333-.956 2.418-2.157 2.418zm7.975 0c-1.183 0-2.157-1.085-2.157-2.419 0-1.333.955-2.419 2.157-2.419 1.21 0 2.176 1.096 2.157 2.42 0 1.333-.946 2.418-2.157 2.418z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _Discord = it }
    private var _Discord: ImageVector? = null

    val LastFm: ImageVector
        get() =
            _LastFm ?: ImageVector
                .Builder(
                    name = "LastFm",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M12,2 A10,10 0 1,1 12,22 A10,10 0 1,1 12,2 Z M 13.5,18 L 10,18 L 10,12.5 L 7,12.5 L 7,11 L 10,11 L 10,7.5 C 10,5.5 14,5.5 14,7.5 L 14,11 L 16,11 L 16,12.5 L 14,12.5 L 14,18 Z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _LastFm = it }
    private var _LastFm: ImageVector? = null

    val Token: ImageVector
        get() =
            _Token ?: ImageVector
                .Builder(
                    name = "Token",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M21,7l-9-5L3,7v10l9,5l9-5L21,7z M12,4.29l5.91,3.28L14.9,9.24C14.17,8.48,13.14,8,12,8S9.83,8.48,9.1,9.24L6.09,7.57 L12,4.29z M11,19.16l-6-3.33V9.26l3.13,1.74C8.04,11.31,8,11.65,8,12c0,1.86,1.27,3.43,3,3.87V19.16z M10,12c0-1.1,0.9-2,2-2 s2,0.9,2,2s-0.9,2-2,2S10,13.1,10,12z M13,19.16v-3.28c1.73-0.44,3-2.01,3-3.87c0-0.35-0.04-0.69-0.13-1.01L19,9.26l0,6.57L13,19.16 z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _Token = it }
    private var _Token: ImageVector? = null

    val Github: ImageVector
        get() =
            _Github ?: ImageVector
                .Builder(
                    name = "Github",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M12 .3a12.1 12.1 0 0 0-3.8 23.6c.6.1.8-.3.8-.6v-2.1c-3.4.7-4.1-1.6-4.1-1.6-.5-1.4-1.3-1.8-1.3-1.8-1.1-.7.1-.7.1-.7 1.2.1 1.9 1.2 1.9 1.2 1.1 1.9 2.8 1.3 3.5 1 .1-.8.5-1.3.9-1.6-2.7-.3-5.5-1.3-5.5-5.9 0-1.3.5-2.4 1.3-3.2-.1-.3-.5-1.5.1-3.2 0 0 1-.3 3.3 1.2a11.5 11.5 0 0 1 6 0c2.3-1.5 3.3-1.2 3.3-1.2.6 1.7.2 2.9.1 3.2.8.8 1.3 1.9 1.3 3.2 0 4.6-2.8 5.6-5.5 5.9.4.4.8 1.1.8 2.2v3.3c0 .3.2.7.8.6A12.1 12.1 0 0 0 12 .3",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _Github = it }
    private var _Github: ImageVector? = null

    val Telegram: ImageVector
        get() =
            _Telegram ?: ImageVector
                .Builder(
                    name = "Telegram",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm4.64 6.8c-.15 1.58-.8 5.42-1.13 7.19-.14.75-.42 1-.68 1.03-.58.05-1.02-.38-1.58-.75-.88-.58-1.38-.94-2.23-1.5-.99-.65-.35-1.01.22-1.59.15-.15 2.71-2.48 2.76-2.69.01-.03.01-.14-.07-.18s-.21-.03-.3-.01c-.13.02-2.17 1.37-6.13 4.03-.58.4-1.1.59-1.57.58-.51-.01-1.5-.29-2.24-.53-.91-.3-1.61-.46-1.55-.98.03-.27.39-.55 1.07-.84 4.21-1.83 7.02-3.04 8.43-3.6.58-.24 2.1-.88 2.39-.88.06 0 .2.02.29.09.07.05.12.11.14.18.02.08.03.22.02.31z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _Telegram = it }
    private var _Telegram: ImageVector? = null

    val Instagram: ImageVector
        get() =
            _Instagram ?: ImageVector
                .Builder(
                    name = "Instagram",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M12 2.163c3.204 0 3.584.012 4.85.07 3.252.148 4.771 1.691 4.919 4.919.058 1.265.069 1.645.069 4.849 0 3.205-.012 3.584-.069 4.849-.149 3.225-1.664 4.771-4.919 4.919-1.266.058-1.644.07-4.85.07-3.204 0-3.584-.012-4.849-.07-3.26-.149-4.771-1.699-4.919-4.92-.058-1.265-.07-1.644-.07-4.849 0-3.204.013-3.583.07-4.849.149-3.227 1.664-4.771 4.919-4.919 1.266-.057 1.645-.069 4.849-.069zM12 0C8.741 0 8.333.014 7.053.072 2.695.272.273 2.69.073 7.052.014 8.333 0 8.741 0 12c0 3.259.014 3.668.072 4.948.2 4.358 2.618 6.78 6.98 6.98 1.281.058 1.689.072 4.948.072 3.259 0 3.668-.014 4.948-.072 4.354-.2 6.782-2.618 6.979-6.98.059-1.28.073-1.689.073-4.948 0-3.259-.014-3.667-.072-4.947-.196-4.354-2.617-6.78-6.979-6.98C15.668.014 15.259 0 12 0zm0 5.838a6.162 6.162 0 1 0 0 12.324 6.162 6.162 0 0 0 0-12.324zM12 16a4.162 4.162 0 1 1 0-8.324A4.162 4.162 0 0 1 12 16zm6.406-11.845a1.44 1.44 0 1 0 0 2.881 1.44 1.44 0 0 0 0-2.881z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _Instagram = it }
    private var _Instagram: ImageVector? = null

    val BuyMeACoffee: ImageVector
        get() =
            _BuyMeACoffee ?: ImageVector
                .Builder(
                    name = "BuyMeACoffee",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M20.2 7c-.4-1.2-1.3-2.1-2.5-2.5-1.1-.3-2.3-.1-3.2.5-.8.5-1.3 1.3-1.4 2.2H5c-1.1 0-2.1.4-2.8 1.2-.8.8-1.2 1.8-1.2 2.8 0 1.1.4 2.1 1.2 2.8.8.8 1.8 1.2 2.8 1.2h10c.8 0 1.5-.3 2.1-.8.6-.6.9-1.3.9-2.1V7.2c0-.1 0-.1-.1-.2zm-3.2 5c0 .6-.4 1-1 1H5c-.6 0-1-.4-1-1s.4-1 1-1h11c.6 0 1 .4 1 1zm2-5v3.1c0 .1-.1.2-.2.2h-1c-.1 0-.2-.1-.2-.2V7.1c0-.4.3-.8.7-.8s.7.4.7.7z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _BuyMeACoffee = it }
    private var _BuyMeACoffee: ImageVector? = null

    val Youtube: ImageVector
        get() =
            _Youtube ?: ImageVector
                .Builder(
                    name = "Youtube",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    addPath(
                        pathData =
                            PathParser()
                                .parsePathString(
                                    "M23.498 6.186a3.016 3.016 0 0 0-2.122-2.136C19.505 3.545 12 3.545 12 3.545s-7.505 0-9.377.505A3.017 3.017 0 0 0 .502 6.186C0 8.07 0 12 0 12s0 3.93.502 5.814a3.016 3.016 0 0 0 2.122 2.136c1.871.505 9.376.505 9.376.505s7.505 0 9.377-.505a3.015 3.016 0 0 0 2.122-2.136C24 15.93 24 12 24 12s0-3.93-.502-5.814zM9.545 15.568V8.432L15.818 12l-6.273 3.568z",
                                ).toNodes(),
                        fill = SolidColor(Color.Black),
                    )
                }.build()
                .also { _Youtube = it }
    private var _Youtube: ImageVector? = null
}
