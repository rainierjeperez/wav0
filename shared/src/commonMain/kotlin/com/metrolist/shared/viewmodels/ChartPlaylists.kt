package com.metrolist.shared.viewmodels

import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.ChartMarket
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.time.Clock

@Serializable
data class ChartPlaylistsSnapshot(
    val global: List<PlaylistItem> = emptyList(),
    val countries: List<PlaylistItem> = emptyList(),
    val savedAt: Long = 0L,
    /** The [ChartMarket.cacheKey] these lists were loaded for. */
    val cacheKey: String = "",
)

data class ChartCountry(
    val code: String,
    /** English name first (used in the query), then the names YouTube may use in the title. */
    val names: List<String>,
)

/**
 * WAV0: the YouTube Charts lists for the world and for every country, shared by Search and the countries screen.
 * The lists are found by their YouTube Charts titles and only lists published by YouTube are kept. The last result
 * is saved for the current app version, account, market and language, so Search shows it at once.
 */
object ChartPlaylists {
    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val publishMutex = Mutex()
    private var job: Job? = null

    private val _state = MutableStateFlow(restore())
    val state: StateFlow<ChartPlaylistsSnapshot> = _state.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    fun refresh(
        repository: YouTubeRepository,
        force: Boolean = false,
    ) {
        val cacheKey = ChartMarket.cacheKey()
        val replaced = _state.value.cacheKey != cacheKey
        if (job?.isActive == true && !replaced) return
        val previousJob = job
        if (replaced) {
            previousJob?.cancel()
            _state.value = ChartPlaylistsSnapshot(cacheKey = cacheKey)
        }
        val snapshot = _state.value
        val fresh = Clock.System.now().toEpochMilliseconds() - snapshot.savedAt < REFRESH_AFTER_MS
        if (!force && fresh && snapshot.countries.isNotEmpty() && snapshot.global.isNotEmpty()) return
        job =
            scope.launch {
                previousJob?.join()
                _loading.value = true
                try {
                    load(repository, cacheKey)
                } finally {
                    _loading.value = false
                }
            }
    }

    private suspend fun load(
        repository: YouTubeRepository,
        cacheKey: String,
    ) = coroutineScope {
        val cachedCountries = _state.value.countries
        val own = ChartMarket.countryCode()
        val ordered = CHART_COUNTRIES.sortedBy { if (it.code.equals(own, ignoreCase = true)) 0 else 1 }
        val found = arrayOfNulls<PlaylistItem>(ordered.size)
        val gate = Semaphore(MAX_PARALLEL_SEARCHES)
        launch {
            val global =
                GLOBAL_CHART_QUERIES
                    .map { query -> async { gate.withPermit { find(repository, query, GLOBAL_NAMES).take(2) } } }
                    .awaitAll()
                    .flatten()
                    .distinctBy { it.id }
            if (global.isNotEmpty()) update(cacheKey) { it.copy(global = global) }
        }
        ordered
            .mapIndexed { index, country ->
                launch {
                    val playlist =
                        gate.withPermit {
                            find(repository, "Top 100 Songs ${country.names.first()}", country.names).firstOrNull()
                        } ?: return@launch
                    publishMutex.withLock {
                        found[index] = playlist.copy(title = countryTitle(playlist.title, country.names))
                        val fresh = found.filterNotNull()
                        // A country can move to another list; its title keeps it from showing twice.
                        val freshKeys = fresh.flatMapTo(mutableSetOf()) { listOf(it.id, it.title) }
                        update(cacheKey) { current ->
                            current.copy(countries = fresh + cachedCountries.filterNot { it.id in freshKeys || it.title in freshKeys })
                        }
                    }
                }
            }.forEach { it.join() }
    }.also {
        update(cacheKey) { it.copy(savedAt = Clock.System.now().toEpochMilliseconds()) }
        val snapshot = _state.value
        if (snapshot.cacheKey != cacheKey) return@also
        if (snapshot.countries.isNotEmpty() || snapshot.global.isNotEmpty()) {
            runCatching { json.encodeToString(ChartPlaylistsSnapshot.serializer(), snapshot) }.getOrNull()?.let {
                Settings.shared.chartPlaylistsCacheJson = it
            }
        }
    }

    /** Drops results that arrive after the version, account, market or language changed. */
    private inline fun update(
        cacheKey: String,
        change: (ChartPlaylistsSnapshot) -> ChartPlaylistsSnapshot,
    ) = _state.update { if (it.cacheKey == cacheKey) change(it) else it }

    private suspend fun find(
        repository: YouTubeRepository,
        query: String,
        names: List<String>,
    ): List<PlaylistItem> =
        try {
            repository
                .searchFiltered(query, SearchFilter.FEATURED_PLAYLIST)
                .items
                .filterIsInstance<PlaylistItem>()
                .filter { item ->
                    // Titles come in the app language, so any known name counts, with or without accents.
                    item.author?.contains("YouTube", ignoreCase = true) == true &&
                        item.title.foldAccents().let { title -> names.any { title.contains(it.foldAccents()) } }
                }.let { BlockedContent.filterItems(it).filterIsInstance<PlaylistItem>() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            emptyList()
        }

    /** The country as the title writes it ("Mexico" stays with its accent), so cards show which country it is. */
    private fun countryTitle(
        title: String,
        names: List<String>,
    ): String {
        val folded = title.foldAccents()
        names.forEach { name ->
            val start = folded.indexOf(name.foldAccents())
            if (start >= 0 && start + name.length <= title.length) return title.substring(start, start + name.length)
        }
        return names.first()
    }

    private fun restore(): ChartPlaylistsSnapshot =
        Settings.shared.chartPlaylistsCacheJson
            .takeIf { it.isNotBlank() }
            ?.let { runCatching { json.decodeFromString(ChartPlaylistsSnapshot.serializer(), it) }.getOrNull() }
            ?: ChartPlaylistsSnapshot()

    private const val REFRESH_AFTER_MS = 6 * 60 * 60 * 1000L
    private const val MAX_PARALLEL_SEARCHES = 6

    private val GLOBAL_CHART_QUERIES = listOf("Top 100 Songs Global", "Top 100 Music Videos Global", "Trending 20 Global")
    private val GLOBAL_NAMES = listOf("Global", "mundial", "mundo", "world")

    val CHART_COUNTRIES =
        listOf(
            ChartCountry("AR", listOf("Argentina")),
            ChartCountry("AU", listOf("Australia")),
            ChartCountry("AT", listOf("Austria", "Austria")),
            ChartCountry("BE", listOf("Belgium", "Belgica")),
            ChartCountry("BO", listOf("Bolivia")),
            ChartCountry("BR", listOf("Brazil", "Brasil")),
            ChartCountry("CA", listOf("Canada")),
            ChartCountry("CL", listOf("Chile")),
            ChartCountry("CO", listOf("Colombia")),
            ChartCountry("CR", listOf("Costa Rica")),
            ChartCountry("CZ", listOf("Czech Republic", "Republica Checa", "Chequia")),
            ChartCountry("DK", listOf("Denmark", "Dinamarca")),
            ChartCountry("DO", listOf("Dominican Republic", "Republica Dominicana")),
            ChartCountry("EC", listOf("Ecuador")),
            ChartCountry("EG", listOf("Egypt", "Egipto")),
            ChartCountry("SV", listOf("El Salvador")),
            ChartCountry("EE", listOf("Estonia")),
            ChartCountry("FI", listOf("Finland", "Finlandia")),
            ChartCountry("FR", listOf("France", "Francia")),
            ChartCountry("DE", listOf("Germany", "Alemania")),
            ChartCountry("GT", listOf("Guatemala")),
            ChartCountry("HN", listOf("Honduras")),
            ChartCountry("HU", listOf("Hungary", "Hungria")),
            ChartCountry("IS", listOf("Iceland", "Islandia")),
            ChartCountry("IN", listOf("India")),
            ChartCountry("ID", listOf("Indonesia")),
            ChartCountry("IE", listOf("Ireland", "Irlanda")),
            ChartCountry("IL", listOf("Israel")),
            ChartCountry("IT", listOf("Italy", "Italia")),
            ChartCountry("JP", listOf("Japan", "Japon")),
            ChartCountry("KE", listOf("Kenya", "Kenia")),
            ChartCountry("LU", listOf("Luxembourg", "Luxemburgo")),
            ChartCountry("MX", listOf("Mexico")),
            ChartCountry("NL", listOf("Netherlands", "Paises Bajos")),
            ChartCountry("NZ", listOf("New Zealand", "Nueva Zelanda")),
            ChartCountry("NI", listOf("Nicaragua")),
            ChartCountry("NG", listOf("Nigeria")),
            ChartCountry("NO", listOf("Norway", "Noruega")),
            ChartCountry("PA", listOf("Panama")),
            ChartCountry("PY", listOf("Paraguay")),
            ChartCountry("PE", listOf("Peru")),
            ChartCountry("PL", listOf("Poland", "Polonia")),
            ChartCountry("PT", listOf("Portugal")),
            ChartCountry("PR", listOf("Puerto Rico")),
            ChartCountry("RO", listOf("Romania", "Rumania")),
            ChartCountry("RU", listOf("Russia", "Rusia")),
            ChartCountry("SA", listOf("Saudi Arabia", "Arabia Saudita", "Arabia Saudi")),
            ChartCountry("RS", listOf("Serbia")),
            ChartCountry("ZA", listOf("South Africa", "Sudafrica")),
            ChartCountry("KR", listOf("South Korea", "Corea del Sur")),
            ChartCountry("ES", listOf("Spain", "Espana")),
            ChartCountry("SE", listOf("Sweden", "Suecia")),
            ChartCountry("CH", listOf("Switzerland", "Suiza")),
            ChartCountry("TZ", listOf("Tanzania")),
            ChartCountry("TR", listOf("Turkey", "Turquia")),
            ChartCountry("UG", listOf("Uganda")),
            ChartCountry("UA", listOf("Ukraine", "Ucrania")),
            ChartCountry("AE", listOf("United Arab Emirates", "Emiratos Arabes Unidos")),
            ChartCountry("GB", listOf("United Kingdom", "Reino Unido")),
            ChartCountry("US", listOf("United States", "Estados Unidos", "EE. UU.", "EE.UU.")),
            ChartCountry("UY", listOf("Uruguay")),
            ChartCountry("VE", listOf("Venezuela")),
            ChartCountry("ZW", listOf("Zimbabwe")),
        )

    private val ACCENTS =
        mapOf(
            'a' to "\u00e1\u00e0\u00e4\u00e2\u00e3",
            'e' to "\u00e9\u00e8\u00eb\u00ea",
            'i' to "\u00ed\u00ec\u00ef\u00ee",
            'o' to "\u00f3\u00f2\u00f6\u00f4\u00f5",
            'u' to "\u00fa\u00f9\u00fc\u00fb",
            'n' to "\u00f1",
            'c' to "\u00e7",
        )

    internal fun String.foldAccents(): String =
        lowercase().map { ch -> ACCENTS.entries.firstOrNull { ch in it.value }?.key ?: ch }.joinToString("")
}
