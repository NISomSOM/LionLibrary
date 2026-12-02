package com.singam.lionlibrary.presentation.navigation

import java.net.URLEncoder

internal fun letterboxdPersonSearchUrl(name: String): String =
    "https://letterboxd.com/search/cast-crew/${URLEncoder.encode(name, Charsets.UTF_8.name())}/"
