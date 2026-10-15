package com.metrolist.shared.ui.utils

import androidx.compose.ui.graphics.ImageBitmap
import coil3.Image

expect fun Image.toImageBitmap(): ImageBitmap

/** Freezes finished pixels so Skia draws them without copying and re-uploading them on every frame. */
internal expect fun ImageBitmap.markPixelsImmutable()
