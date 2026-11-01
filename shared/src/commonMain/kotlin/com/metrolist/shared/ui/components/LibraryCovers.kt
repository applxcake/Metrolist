package com.metrolist.shared.ui.components

import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.library_cover_cached
import com.metrolist.shared.generated.resources.library_cover_downloaded
import com.metrolist.shared.generated.resources.library_cover_episodes_for_later
import com.metrolist.shared.generated.resources.library_cover_liked
import com.metrolist.shared.generated.resources.library_cover_podcasts
import com.metrolist.shared.generated.resources.library_cover_top100
import com.metrolist.shared.generated.resources.library_cover_uploaded
import org.jetbrains.compose.resources.DrawableResource

fun libraryCover(type: String): DrawableResource? =
    when (type) {
        "liked" -> Res.drawable.library_cover_liked
        "downloaded" -> Res.drawable.library_cover_downloaded
        "top100" -> Res.drawable.library_cover_top100
        "cached" -> Res.drawable.library_cover_cached
        "uploaded" -> Res.drawable.library_cover_uploaded
        "podcasts" -> Res.drawable.library_cover_podcasts
        "SE" -> Res.drawable.library_cover_episodes_for_later
        else -> null
    }
