package com.singam.lionlibrary.data.remote.dto

import com.singam.lionlibrary.domain.model.CastMember
import com.singam.lionlibrary.domain.model.TitleCredits
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MovieCreditsDto(
    val crew: List<CrewCreditDto> = emptyList(),
    val cast: List<CastCreditDto> = emptyList(),
)

@Serializable
data class SeriesCreditsDto(
    @SerialName("created_by") val creators: List<CrewCreditDto> = emptyList(),
    @SerialName("aggregate_credits") val aggregateCredits: SeriesCastDto? = null,
)

@Serializable data class SeriesCastDto(val cast: List<CastCreditDto> = emptyList())

@Serializable data class CrewCreditDto(val name: String = "", val job: String? = null)

@Serializable
data class CastCreditDto(
    val name: String = "",
    val order: Int? = null,
    val character: String? = null,
    val roles: List<CastRoleDto> = emptyList(),
)

@Serializable
data class CastRoleDto(
    val character: String = "",
    @SerialName("episode_count") val episodeCount: Int = 0,
)

internal fun MovieCreditsDto.toTitleCredits(): TitleCredits =
    TitleCredits(crew.filter { it.job == "Director" }.names(), cast.toCast())

internal fun SeriesCreditsDto.toTitleCredits(): TitleCredits =
    TitleCredits(creators.names(), aggregateCredits?.cast.orEmpty().toCast())

private fun List<CrewCreditDto>.names(): List<String> {
    val trimmedNames = map { it.name.trim() }
    return trimmedNames.filter(String::isNotEmpty).distinct()
}

private fun List<CastCreditDto>.toCast(): List<CastMember> =
    asSequence()
        .sortedBy { it.order ?: Int.MAX_VALUE }
        .mapNotNull { credit ->
            val name = credit.name.trim().takeIf(String::isNotEmpty) ?: return@mapNotNull null
            val character =
                credit.character?.trim()?.takeIf(String::isNotEmpty)
                    ?: credit.roles
                        .filter { it.character.isNotBlank() }
                        .maxByOrNull { it.episodeCount }
                        ?.character
                        ?.trim()
            CastMember(name, character)
        }
        .distinct()
        .take(16)
        .toList()
