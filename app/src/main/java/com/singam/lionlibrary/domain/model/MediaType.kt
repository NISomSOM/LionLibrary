package com.singam.lionlibrary.domain.model

import androidx.annotation.Keep

// Navigation restores this enum by name, including in minified builds.
@Keep
enum class MediaType {
    MOVIE,
    TV_SHOW,
    ANIME,
}
