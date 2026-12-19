package com.metrolist.shared.api

import com.metrolist.shared.model.ArtistTiny

/**
 * WAV0: some distributors put a country in the artist credits (for example "Republica Dominicana",
 * which YouTube links to an unrelated channel). A credit that is only a country name is dropped when
 * the song has other artists and it is not the main one.
 */
/** WAV0: true when an artist credit is only a country name. */
fun isPlaceCreditName(name: String): Boolean = name.foldedPlaceName() in PLACE_NAMES

internal fun List<ArtistTiny>.withoutPlaceCredits(): List<ArtistTiny> {
    if (size < 2) return this
    return filterIndexed { index, artist -> index == 0 || artist.name.foldedPlaceName() !in PLACE_NAMES }
}

private fun String.foldedPlaceName(): String =
    trim()
        .lowercase()
        .map { char ->
            when (char) {
                '\u00e1', '\u00e0', '\u00e4', '\u00e2', '\u00e3' -> 'a'
                '\u00e9', '\u00e8', '\u00eb', '\u00ea' -> 'e'
                '\u00ed', '\u00ec', '\u00ef', '\u00ee' -> 'i'
                '\u00f3', '\u00f2', '\u00f6', '\u00f4', '\u00f5' -> 'o'
                '\u00fa', '\u00f9', '\u00fc', '\u00fb' -> 'u'
                '\u00f1' -> 'n'
                else -> char
            }
        }.joinToString("")

private val PLACE_NAMES =
    setOf(
            "alemania",
            "arabia saudi",
            "arabia saudita",
            "argentina",
            "australia",
            "austria",
            "belgica",
            "belgium",
            "bolivia",
            "brasil",
            "brazil",
            "canada",
            "chequia",
            "chile",
            "colombia",
            "corea del sur",
            "costa rica",
            "czech republic",
            "denmark",
            "dinamarca",
            "dominican republic",
            "ecuador",
            "egipto",
            "egypt",
            "el salvador",
            "emiratos arabes unidos",
            "espana",
            "estados unidos",
            "estonia",
            "finland",
            "finlandia",
            "france",
            "francia",
            "germany",
            "guatemala",
            "honduras",
            "hungary",
            "hungria",
            "iceland",
            "india",
            "indonesia",
            "ireland",
            "irlanda",
            "islandia",
            "israel",
            "italia",
            "italy",
            "japan",
            "japon",
            "kenia",
            "kenya",
            "luxembourg",
            "luxemburgo",
            "mexico",
            "netherlands",
            "new zealand",
            "nicaragua",
            "nigeria",
            "noruega",
            "norway",
            "nueva zelanda",
            "paises bajos",
            "panama",
            "paraguay",
            "peru",
            "poland",
            "polonia",
            "portugal",
            "puerto rico",
            "reino unido",
            "republica checa",
            "republica dominicana",
            "romania",
            "rumania",
            "rusia",
            "russia",
            "saudi arabia",
            "serbia",
            "south africa",
            "south korea",
            "spain",
            "sudafrica",
            "suecia",
            "suiza",
            "sweden",
            "switzerland",
            "tanzania",
            "turkey",
            "turquia",
            "ucrania",
            "uganda",
            "ukraine",
            "united arab emirates",
            "united kingdom",
            "united states",
            "uruguay",
            "venezuela",
            "zimbabwe",
            "r.d.",
            "ee.uu.",
        )
