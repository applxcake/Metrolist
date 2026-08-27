@file:Suppress("ktlint:standard:max-line-length")

package com.metrolist.shared.ui.icons

import androidx.compose.ui.graphics.vector.ImageVector

// Compatibility aliases for player controls that predate MetrolistIcons.
val LyricsIcon: ImageVector by lazy {
    materialSymbol(
        name = "Lyrics",
        pathData = "M80-80v-720q0-33 23.5-56.5T160-880h440q33 0 56.5 23.5T680-800v17q-24 11-44 27t-36 36v-80H160v527l47-47h393v-160q16 20 36 36t44 27v97q0 33-23.5 56.5T600-240H240L80-80Zm160-320h160v-80H240v80Zm520-80q-50 0-85-35t-35-85q0-50 35-85t85-35q11 0 21 2t19 5v-207h160v80h-80v240q0 50-35 85t-85 35Zm-520-40h280v-80H240v80Zm0-120h280v-80H240v80Zm-80 320v-480 480Z",
    )
}

val PictureInPictureIcon: ImageVector by lazy {
    materialSymbol(
        name = "PictureInPicture",
        pathData = "M160-160q-33 0-56.5-23.5T80-240v-480q0-33 23.5-56.5T160-800h640q33 0 56.5 23.5T880-720v480q0 33-23.5 56.5T800-160H160Zm0-80h640v-480H160v480Zm0 0v-480 480Zm280-40h320v-240H440v240Zm80-80v-80h160v80H520Z",
    )
}

val MovieIcon: ImageVector by lazy {
    materialSymbol(
        name = "Movie",
        pathData = "M160-160q-33 0-56.5-23.5T80-240v-480q0-33 23.5-56.5T160-800h640q33 0 56.5 23.5T880-720v480q0 33-23.5 56.5T800-160H160Zm0-80h640v-480H160v480Zm240-120 240-120-240-120v240ZM160-240v-480 480Z",
    )
}

val CastIcon: ImageVector by lazy {
    materialSymbol(
        name = "Cast",
        pathData = "M80-120v-120q50 0 85 35t35 85H80Zm240 0q0-100-70-170T80-360v-120q75 0 140.5 28.5T334-374q48 48 77 113.5T440-120H320Zm240 0q0-100-38-186.5T418-458Q352-524 265.5-562T80-600v-120q125 0 233.5 47.5T502-542q83 83 130.5 191.5T680-120H560Zm200 0v-640H200v80H80v-80q0-50 35-85t85-35h560q50 0 85 35t35 85v560q0 50-35 85t-85 35h-80v-120h80Z",
    )
}
