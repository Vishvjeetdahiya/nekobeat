package echo.music.iad1tya.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.models.YTItem
import com.music.innertube.models.filterExplicit
import com.music.innertube.models.filterVideoSongs
import com.music.innertube.models.filterYoutubeShorts
import com.music.innertube.pages.SearchRanking
import com.music.innertube.utils.YouTubeUrlParser
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.constants.DislikedSongsKey
import echo.music.iad1tya.constants.HideExplicitKey
import echo.music.iad1tya.constants.HideVideoSongsKey
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.entities.SearchHistory
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.get
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class OnlineSearchSuggestionViewModel
@Inject
constructor(
  @ApplicationContext val context: Context,
  database: MusicDatabase,
) : ViewModel() {
  val query = MutableStateFlow("")
  private val _viewState = MutableStateFlow(SearchSuggestionViewState())
  val viewState = _viewState.asStateFlow()

  private val requestVersion = AtomicLong(0L)
  private var preload: Job? = null

  init {
    val debouncedQuery =
      query
        .map { it.trim() }
        .debounce { q ->
          if (q.isEmpty() || YouTubeUrlParser.isYouTubeUrl(q)) 0L else SEARCH_DEBOUNCE_MS
        }
        .distinctUntilChanged()

    val dislikedTitlesFlow =
      context.dataStore.data
        .map { prefs ->
          prefs[DislikedSongsKey]
            .orEmpty()
            .mapNotNull { it.split("||").getOrNull(1)?.trim()?.lowercase() }
            .filter { it.isNotBlank() }
            .toSet()
        }
        .distinctUntilChanged()

    viewModelScope.launch {
      combine(debouncedQuery, dislikedTitlesFlow) { q, dislikedTitles -> q to dislikedTitles }
        .flatMapLatest { (activeQuery, dislikedTitles) ->
          val version = requestVersion.incrementAndGet()
          preload?.cancel()

          val filterHistory: (List<SearchHistory>) -> List<SearchHistory> = { history ->
            if (dislikedTitles.isEmpty()) history
            else
              history.filterNot { h ->
                val qLower = h.query.trim().lowercase()
                dislikedTitles.any { title ->
                  qLower == title ||
                    (title.length >= 3 && (qLower.contains(title) || title.contains(qLower)))
                }
              }
          }

          if (activeQuery.isEmpty()) {
            database.searchHistory().map { history ->
              version to SearchSuggestionViewState(history = filterHistory(history))
            }
          } else {
            flow {
              val parsedUrl = YouTubeUrlParser.parse(activeQuery)
              if (parsedUrl != null) {
                emit(version to _viewState.value.copy(isLoading = true, error = null))
                val item = fetchParsedUrlItem(parsedUrl)
                emit(
                  version to
                    SearchSuggestionViewState(
                      items = listOfNotNull(item),
                      isFromLink = true,
                      isLoading = false,
                      error = if (item == null) "Could not load link" else null,
                      hasSearched = true,
                    ),
                )
                return@flow
              }

              val hideExplicit = context.dataStore.get(HideExplicitKey, false)
              val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)

              // Serve cached suggestions instantly without showing a loading spinner or flickering.
              val cached = SearchPreloader.cachedSearchSuggestions(activeQuery)
              if (cached != null) {
                val rankedItems =
                  SearchRanking.bestFirst(activeQuery, cached.recommendedItems)
                    .filterExplicit(hideExplicit)
                    .filterVideoSongs(hideVideoSongs)
                    .filterYoutubeShorts(true)
                emit(
                  version to
                    SearchSuggestionViewState(
                      suggestions = cached.queries,
                      items = rankedItems,
                      isLoading = false,
                      error = null,
                      hasSearched = true,
                    ),
                )
              } else {
                // Keep existing items visible while the new query loads to avoid flickering.
                val previous = _viewState.value
                emit(
                  version to
                    previous.copy(
                      history = emptyList(),
                      isFromLink = false,
                      isLoading = true,
                      error = null,
                    ),
                )
              }

              val suggestionsResult =
                if (cached != null) Result.success(cached)
                else SearchPreloader.searchSuggestions(activeQuery)

              suggestionsResult.fold(
                onSuccess = { response ->
                  var items =
                    SearchRanking.bestFirst(activeQuery, response.recommendedItems)
                      .filterExplicit(hideExplicit)
                      .filterVideoSongs(hideVideoSongs)
                      .filterYoutubeShorts(true)

                  // If autocomplete returned no playable items, fall back to full summary search
                  // so live search still shows real results as the user types.
                  var fallbackError: String? = null
                  if (items.isEmpty() && activeQuery.length >= MIN_SUMMARY_FALLBACK_LENGTH) {
                    val summaryResult = SearchPreloader.results(activeQuery).await()
                    summaryResult
                      .onSuccess { page ->
                        items =
                          page.ranked
                            .filterExplicit(hideExplicit)
                            .filterVideoSongs(hideVideoSongs)
                            .filterYoutubeShorts(true)
                      }
                      .onFailure { throwable ->
                        if (throwable is CancellationException) throw throwable
                        fallbackError = throwable.message ?: "Search failed"
                      }
                  }

                  emit(
                    version to
                      SearchSuggestionViewState(
                        suggestions = response.queries,
                        items = items,
                        isLoading = false,
                        error = if (items.isEmpty() && response.queries.isEmpty()) fallbackError else null,
                        hasSearched = true,
                      ),
                  )

                  if (activeQuery.length >= MIN_PRELOAD_LENGTH) {
                    preload?.cancel()
                    preload =
                      viewModelScope.launch {
                        delay(PRELOAD_AFTER_MS)
                        SearchPreloader.results(activeQuery)
                      }
                  }
                },
                onFailure = { throwable ->
                  if (throwable is CancellationException) throw throwable
                  emit(
                    version to
                      SearchSuggestionViewState(
                        suggestions = emptyList(),
                        items = emptyList(),
                        isLoading = false,
                        error = throwable.message ?: "Search failed",
                        hasSearched = true,
                      ),
                  )
                },
              )
            }.flowOn(Dispatchers.IO)
          }
        }
        .collect { (version, state) ->
          // Guard against any stale emission overwriting a newer query's results.
          if (version == requestVersion.get()) {
            _viewState.value = state
          }
        }
    }
  }

  private companion object {
    const val SEARCH_DEBOUNCE_MS = 300L
    const val MIN_SUMMARY_FALLBACK_LENGTH = 2
    const val MIN_PRELOAD_LENGTH = 3
    const val PRELOAD_AFTER_MS = 350L
  }

  private suspend fun fetchParsedUrlItem(parsedUrl: YouTubeUrlParser.ParsedUrl): YTItem? {
    return try {
      when (parsedUrl) {
        is YouTubeUrlParser.ParsedUrl.Video -> {
          YouTube.queue(listOf(parsedUrl.id)).getOrNull()?.firstOrNull()
        }
        is YouTubeUrlParser.ParsedUrl.Artist -> {
          YouTube.artist(parsedUrl.id).getOrNull()?.artist
        }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      null
    }
  }
}

data class SearchSuggestionViewState(
  val history: List<SearchHistory> = emptyList(),
  val suggestions: List<String> = emptyList(),
  val items: List<YTItem> = emptyList(),
  val isFromLink: Boolean = false,
  val isLoading: Boolean = false,
  val error: String? = null,
  val hasSearched: Boolean = false,
)
