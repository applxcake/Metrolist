package com.metrolist.desktop.window

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.FontLoadResult
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.zIndex
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinUser
import com.metrolist.desktop.window.jna.ComposeWindowProcedure
import com.metrolist.desktop.window.jna.structure.WinUserConst.HTCAPTION
import com.metrolist.desktop.window.jna.structure.WinUserConst.HTCLIENT
import com.metrolist.desktop.window.jna.structure.WinUserConst.HTCLOSE
import com.metrolist.desktop.window.jna.structure.WinUserConst.HTMAXBUTTON
import com.metrolist.desktop.window.jna.structure.WinUserConst.HTMINBUTTON
import java.awt.Window

val MinimizeIcon: ImageVector =
    ImageVector.Builder(
        name = "Minimize",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = SolidColor(Color.Black),
            fillAlpha = 1f,
            stroke = null,
            strokeAlpha = 1f,
            strokeLineWidth = 1f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Bevel,
            strokeLineMiter = 1f,
            pathFillType = PathFillType.NonZero,
        ) {
            moveTo(3.75f, 12.5f)
            horizontalLineToRelative(16.5f)
            arcToRelative(0.75f, 0.75f, 0.0f, false, false, 0.0f, -1.5f)
            horizontalLineTo(3.75f)
            arcToRelative(0.75f, 0.75f, 0.0f, false, false, 0.0f, 1.5f)
            close()
        }
    }.build()
val MaximizeIcon: ImageVector =
    ImageVector.Builder(
        name = "Maximize",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = SolidColor(Color.Black),
            fillAlpha = 1f,
            stroke = null,
            strokeAlpha = 1f,
            strokeLineWidth = 1f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Bevel,
            strokeLineMiter = 1f,
            pathFillType = PathFillType.NonZero,
        ) {
            moveTo(3.0f, 6.25f)
            curveTo(3.0f, 4.45f, 4.46f, 3.0f, 6.25f, 3.0f)
            horizontalLineToRelative(11.5f)
            curveTo(19.55f, 3.0f, 21.0f, 4.46f, 21.0f, 6.25f)
            verticalLineToRelative(11.5f)
            curveToRelative(0.0f, 1.8f, -1.46f, 3.25f, -3.25f, 3.25f)
            horizontalLineTo(6.25f)
            arcTo(3.25f, 3.25f, 0.0f, false, true, 3.0f, 17.75f)
            verticalLineTo(6.25f)
            close()
            moveTo(6.25f, 4.5f)
            curveToRelative(-0.97f, 0.0f, -1.75f, 0.78f, -1.75f, 1.75f)
            verticalLineToRelative(11.5f)
            curveToRelative(0.0f, 0.97f, 0.78f, 1.75f, 1.75f, 1.75f)
            horizontalLineToRelative(11.5f)
            curveToRelative(0.97f, 0.0f, 1.75f, -0.78f, 1.75f, -1.75f)
            verticalLineTo(6.25f)
            curveToRelative(0.0f, -0.97f, -0.78f, -1.75f, -1.75f, -1.75f)
            horizontalLineTo(6.25f)
            close()
        }
    }.build()
val RestoreIcon: ImageVector =
    ImageVector.Builder(
        name = "Restore",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = SolidColor(Color.Black),
            fillAlpha = 1f,
            stroke = null,
            strokeAlpha = 1f,
            strokeLineWidth = 1f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Bevel,
            strokeLineMiter = 1f,
            pathFillType = PathFillType.NonZero,
        ) {
            moveTo(7.52f, 5.0f)
            horizontalLineTo(6.0f)
            curveToRelative(0.13f, -1.68f, 1.53f, -3.0f, 3.24f, -3.0f)
            horizontalLineToRelative(8.0f)
            arcTo(4.75f, 4.75f, 0.0f, false, true, 22.0f, 6.75f)
            verticalLineToRelative(8.0f)
            arcToRelative(3.25f, 3.25f, 0.0f, false, true, -3.0f, 3.24f)
            verticalLineToRelative(-1.5f)
            curveToRelative(0.85f, -0.13f, 1.5f, -0.86f, 1.5f, -1.74f)
            verticalLineToRelative(-8.0f)
            curveToRelative(0.0f, -1.8f, -1.46f, -3.25f, -3.25f, -3.25f)
            horizontalLineToRelative(-8.0f)
            curveToRelative(-0.88f, 0.0f, -1.61f, 0.65f, -1.73f, 1.5f)
            close()
            moveTo(5.25f, 6.0f)
            arcTo(3.25f, 3.25f, 0.0f, false, false, 2.0f, 9.25f)
            verticalLineToRelative(9.5f)
            curveTo(2.0f, 20.55f, 3.46f, 22.0f, 5.25f, 22.0f)
            horizontalLineToRelative(9.5f)
            curveToRelative(1.8f, 0.0f, 3.25f, -1.46f, 3.25f, -3.25f)
            verticalLineToRelative(-9.5f)
            curveTo(18.0f, 7.45f, 16.55f, 6.0f, 14.75f, 6.0f)
            horizontalLineToRelative(-9.5f)
            close()
            moveTo(3.5f, 9.25f)
            curveToRelative(0.0f, -0.97f, 0.78f, -1.75f, 1.75f, -1.75f)
            horizontalLineToRelative(9.5f)
            curveToRelative(0.97f, 0.0f, 1.75f, 0.78f, 1.75f, 1.75f)
            verticalLineToRelative(9.5f)
            curveToRelative(0.0f, 0.97f, -0.78f, 1.75f, -1.75f, 1.75f)
            horizontalLineToRelative(-9.5f)
            curveToRelative(-0.97f, 0.0f, -1.75f, -0.78f, -1.75f, -1.75f)
            verticalLineToRelative(-9.5f)
            close()
        }
    }.build()
val CloseIcon: ImageVector =
    ImageVector.Builder(
        name = "menu",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = SolidColor(Color.Black),
            fillAlpha = 1f,
            stroke = null,
            strokeAlpha = 1f,
            strokeLineWidth = 1f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Bevel,
            strokeLineMiter = 1f,
            pathFillType = PathFillType.Companion.NonZero,
        ) {
            moveToRelative(4.4f, 4.55f)
            lineToRelative(0.07f, -0.08f)
            arcToRelative(0.75f, 0.75f, 0.0f, false, true, 0.98f, -0.07f)
            lineToRelative(0.08f, 0.07f)
            lineTo(12.0f, 10.94f)
            lineToRelative(6.47f, -6.47f)
            arcToRelative(0.75f, 0.75f, 0.0f, true, true, 1.06f, 1.06f)
            lineTo(13.06f, 12.0f)
            lineToRelative(6.47f, 6.47f)
            curveToRelative(0.27f, 0.27f, 0.3f, 0.68f, 0.07f, 0.98f)
            lineToRelative(-0.07f, 0.08f)
            arcToRelative(0.75f, 0.75f, 0.0f, false, true, -0.98f, 0.07f)
            lineToRelative(-0.08f, -0.07f)
            lineTo(12.0f, 13.06f)
            lineToRelative(-6.47f, 6.47f)
            arcToRelative(0.75f, 0.75f, 0.0f, false, true, -1.06f, -1.06f)
            lineTo(10.94f, 12.0f)
            lineTo(4.47f, 5.53f)
            arcToRelative(0.75f, 0.75f, 0.0f, false, true, -0.07f, -0.98f)
            lineToRelative(0.07f, -0.08f)
            lineToRelative(-0.07f, 0.08f)
            close()
        }
    }.build()

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FrameWindowScope.WindowsWindowFrame(
    onCloseRequest: () -> Unit,
    state: WindowState,
    captionBarHeight: Dp = 32.dp,
    content: @Composable (windowInset: WindowInsets, captionBarInset: WindowInsets, onMaximized: () -> Unit) -> Unit,
) {
    LaunchedEffect(window) {
        window.findSkiaLayer()?.transparency = true
    }
    //Won't need mica, since Material
    /*WindowStyle(
        isDarkTheme = FluentTheme.colors.darkMode,
        backdropType = when {
            isWindows11OrLater() -> WindowBackdrop.Mica
            else -> WindowBackdrop.Solid(FluentTheme.colors.background.mica.baseAlt)
        }
    )*/

    val paddingInset = remember { MutableWindowInsets() }
    val maxButtonRect = remember { mutableStateOf(Rect.Zero) }
    val minButtonRect = remember { mutableStateOf(Rect.Zero) }
    val closeButtonRect = remember { mutableStateOf(Rect.Zero) }
    val captionBarRect = remember { mutableStateOf(Rect.Zero) }
    val layoutHitTestOwner = rememberLayoutHitTestOwner()
    val contentPaddingInset = remember { MutableWindowInsets() }
    val procedure = remember(window) {
        ComposeWindowProcedure(
            window = window,
            hitTest = { x, y ->
                when {
                    maxButtonRect.value.contains(x, y) -> HTMAXBUTTON
                    minButtonRect.value.contains(x, y) -> HTMINBUTTON
                    closeButtonRect.value.contains(x, y) -> HTCLOSE
                    captionBarRect.value.contains(x, y) && !layoutHitTestOwner.hitTest(x, y) -> HTCAPTION

                    else -> HTCLIENT
                }
            },
            onWindowInsetUpdate = { paddingInset.insets = it }
        )
    }
    Box(
        //Weird ass padding bug
        modifier = Modifier.windowInsetsPadding(if (state.placement == WindowPlacement.Maximized || state.placement == WindowPlacement.Fullscreen) paddingInset else WindowInsets())
    ) {
        content(WindowInsets(top = if (state.placement == WindowPlacement.Fullscreen) 0.dp else captionBarHeight), contentPaddingInset, {})
        if (state.placement != WindowPlacement.Fullscreen) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.height(captionBarHeight)
                    .zIndex(1000f)
                    .onGloballyPositioned { captionBarRect.value = it.boundsInWindow() }
            ) {
                Spacer(modifier = Modifier.weight(1f))
                window.CaptionButtonRow(
                    windowHandle = procedure.windowHandle,
                    state = state,
                    isMaximize = state.placement == WindowPlacement.Maximized,
                    onCloseRequest = onCloseRequest,
                    onMaximizeButtonRectUpdate = {
                        maxButtonRect.value = it
                    },
                    onMinimizeButtonRectUpdate = {
                        minButtonRect.value = it
                    },
                    onCloseButtonRectUpdate = {
                        closeButtonRect.value = it
                    },
                    accentColor = procedure.windowFrameColor,
                    frameColorEnabled = procedure.isWindowFrameAccentColorEnabled,
                    isActive = procedure.isWindowActive,
                    modifier = Modifier.align(Alignment.Top).onSizeChanged {
                        contentPaddingInset.insets = WindowInsets(right = it.width, top = it.height)
                    }
                )
            }
        }
    }
}

@Composable
fun Window.CaptionButtonRow(
    windowHandle: HWND,
    state: WindowState,
    isMaximize: Boolean,
    isActive: Boolean,
    accentColor: Color,
    frameColorEnabled: Boolean,
    onCloseRequest: () -> Unit,
    modifier: Modifier = Modifier,
    onMaximizeButtonRectUpdate: (Rect) -> Unit,
    onMinimizeButtonRectUpdate: (Rect) -> Unit = {},
    onCloseButtonRectUpdate: (Rect) -> Unit = {}
) {
    //Draw the caption button
    Row(
        modifier = modifier
            .zIndex(1f)
    ) {
        CaptionButton(
            onClick = {
                User32.INSTANCE.ShowWindow(windowHandle, WinUser.SW_MINIMIZE)
            },
            icon = CaptionButtonIcon.Minimize,
            isActive = isActive,
            isCloseButton = false,
            modifier = Modifier.onGloballyPositioned {
                onMinimizeButtonRectUpdate(it.boundsInWindow())
            }
        )
        CaptionButton(
            onClick = {
                if (isMaximize) {
                    User32.INSTANCE.ShowWindow(
                        windowHandle,
                        WinUser.SW_RESTORE
                    )
                    state.placement = WindowPlacement.Floating
                } else {
                    User32.INSTANCE.ShowWindow(
                        windowHandle,
                        WinUser.SW_MAXIMIZE
                    )
                    state.placement = WindowPlacement.Maximized
                }
            },
            icon = if (isMaximize) {
                CaptionButtonIcon.Restore
            } else {
                CaptionButtonIcon.Maximize
            },
            isActive = isActive,
            isCloseButton = false,
            modifier = Modifier.onGloballyPositioned {
                onMaximizeButtonRectUpdate(it.boundsInWindow())
            }
        )
        CaptionButton(
            icon = CaptionButtonIcon.Close,
            onClick = onCloseRequest,
            isActive = isActive,
            isCloseButton = true,
            modifier = Modifier.onGloballyPositioned {
                onCloseButtonRectUpdate(it.boundsInWindow())
            }
        )
    }
}

@Composable
fun CaptionButton(
    onClick: () -> Unit,
    icon: CaptionButtonIcon,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    isCloseButton: Boolean,
    interaction: MutableInteractionSource = remember { MutableInteractionSource() },
    darkTheme: Boolean = isSystemInDarkTheme()
) {
    var hovering by remember { mutableStateOf(false) }
    var pressing by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .size(46.dp, 32.dp)
            .clickable(
                onClick = onClick,
                interactionSource = interaction,
                indication = null
            )
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        when (event.type) {
                            PointerEventType.Enter -> {
                                hovering = true
                            }
                            PointerEventType.Exit -> {
                                hovering = false
                            }
                            PointerEventType.Press -> {
                                pressing = true
                            }
                            PointerEventType.Release -> {
                                pressing = false
                            }
                        }
                    }
                }
            }
            .background(
                if (hovering) {
                    if (isCloseButton) {
                        if (pressing) Color(0xFFB3271E) else Color(0xFFC42B1C)
                    } else {
                        if (darkTheme) Color.White.copy(if (pressing) 0.1f else 0.05f)
                        else Color.Black.copy(if (pressing) 0.1f else 0.05f)
                    }
                } else Color.Transparent
            )
    ) {
        val fontFamily by rememberFontIconFamily()
        if (fontFamily != null) {
            Text(
                text = icon.glyph.toString(),
                color = if (darkTheme) {
                    if (isActive) {
                        if (pressing) Color.White.copy(0.7f) else Color.White
                    } else {
                        Color.White.copy(0.5f)
                    }
                } else {
                    if (isActive) {
                        if (pressing) Color.Black.copy(0.7f) else Color.Black
                    } else {
                        Color.Black.copy(0.5f)
                    }
                },
                fontFamily = fontFamily,
                textAlign = TextAlign.Center,
                fontSize = 10.sp,
                modifier = Modifier.fillMaxSize().wrapContentSize(Alignment.Center),
            )
        } else {
            Icon(
                imageVector = icon.imageVector,
                contentDescription = null,
                tint = if (darkTheme) {
                    if (isActive) {
                        if (pressing) Color.White.copy(0.7f) else Color.White
                    } else {
                        Color.White.copy(0.5f)
                    }
                } else {
                    if (isActive) {
                        if (pressing) Color.Black.copy(0.7f) else Color.Black
                    } else {
                        Color.Black.copy(0.5f)
                    }
                },
                modifier = Modifier.fillMaxSize().wrapContentSize(Alignment.Center).size(13.dp),
            )
        }
    }
}

@OptIn(ExperimentalTextApi::class)
@Composable
private fun rememberFontIconFamily(): State<FontFamily?> {
    val fontIconFamily = remember { mutableStateOf<FontFamily?>(null) }
    // Get windows system font icon, if get failed fall back to fluent svg icon.
    val fontFamilyResolver = LocalFontFamilyResolver.current
    LaunchedEffect(fontFamilyResolver) {
        fontIconFamily.value = sequenceOf("Segoe Fluent Icons", "Segoe MDL2 Assets").firstNotNullOfOrNull {
            val fontFamily = FontFamily(it)
            runCatching {
                val result = fontFamilyResolver.resolve(fontFamily).value as FontLoadResult
                if (result.typeface == null || result.typeface?.familyName != it) {
                    null
                } else {
                    fontFamily
                }
            }.getOrNull()
        }
    }
    return fontIconFamily
}

enum class CaptionButtonIcon(
    val glyph: Char,
    val imageVector: ImageVector
) {
    Minimize(
        glyph = '\uE921',
        imageVector = MinimizeIcon
    ),
    Maximize(
        glyph = '\uE922',
        imageVector = MaximizeIcon
    ),
    Restore(
        glyph = '\uE923',
        imageVector = RestoreIcon
    ),
    Close(
        glyph = '\uE8BB',
        imageVector = CloseIcon
    )
}

fun Rect.contains(x: Float, y: Float): Boolean {
    return x in left..<right && y >= top && y < bottom
}
