package com.singam.lionlibrary.domain.model

import kotlinx.serialization.Serializable

@Serializable data class TitleCredits(val leadNames: List<String>, val cast: List<CastMember>)

@Serializable data class CastMember(val name: String, val character: String? = null)
