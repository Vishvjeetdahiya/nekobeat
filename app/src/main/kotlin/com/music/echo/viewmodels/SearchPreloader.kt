package echo.music.iad1tya.viewmodels

import com.music.innertube.YouTube
import com.music.innertube.models.YTItem
import com.music.innertube.models.YouTubeLocale
import com.music.innertube.pages.SearchSummaryPage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async

/**
 * What the search box already knows when a search is confirmed: the results are asked for as soon
 * as the typing pauses, so the results page finds them ready or on their way, and shows meanwhile
 * the suggestions of the same words.
 */
object SearchPreloader {
  private const val KEPT = 12
  private const val FRESH_MS = 5 * 60_000L

  private class Page(val result: Deferred<Result<SearchSummaryPage>>, val at: Long)

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val pages = LinkedHashMap<Key, Page>()
  private val suggestions = LinkedHashMap<Key, com.music.innertube.models.SearchSuggestions>()

  /** An answer holds for the words and for what shaped it: language, country, hidden songs and artists. */
  private data class Key(
    val words: String,
    val locale: YouTubeLocale,
    val blockedArtists: Set<String>,
    val dislikedSongs: Set<String>,
  )

  private fun key(query: String) =
    Key(query.trim().lowercase(), YouTube.locale, YouTube.blockedArtists, YouTube.dislikedSongs)

  /** The results for [query]: the ones already asked for, unless they failed or are old. */
  fun results(query: String): Deferred<Result<SearchSummaryPage>> =
    synchronized(pages) {
      val now = System.currentTimeMillis()
      val key = key(query)
      pages[key]
        ?.takeIf { now - it.at < FRESH_MS && !(it.result.isCompleted && it.failed()) }
        ?.let {
          return it.result
        }
      val page = Page(scope.async { YouTube.searchSummary(query.trim()) }, now)
      pages.remove(key)
      pages[key] = page
      while (pages.size > KEPT) pages.remove(pages.keys.first())
      page.result
    }

  @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
  private fun Page.failed(): Boolean =
    result.isCancelled || result.getCompletionExceptionOrNull() != null || result.getCompleted().isFailure

  fun suggested(query: String): List<YTItem>? =
    synchronized(suggestions) { suggestions[key(query)]?.recommendedItems }

  /** The full suggestion response (query strings + recommended items) cached for [query]. */
  fun cachedSearchSuggestions(query: String): com.music.innertube.models.SearchSuggestions? =
    synchronized(suggestions) { suggestions[key(query)] }

  /** The suggestions for [query], kept under the settings they were asked with. */
  suspend fun searchSuggestions(query: String): Result<com.music.innertube.models.SearchSuggestions> {
    val trimmed = query.trim()
    val key = key(trimmed)
    synchronized(suggestions) { suggestions[key] }?.let {
      return Result.success(it)
    }
    return YouTube.searchSuggestions(trimmed).map { response ->
      val deduped =
        com.music.innertube.models.SearchSuggestions(
          queries = response.queries.distinct(),
          recommendedItems = response.recommendedItems.distinctBy { it.id },
        )
      synchronized(suggestions) {
        suggestions.remove(key)
        suggestions[key] = deduped
        while (suggestions.size > KEPT * 4) suggestions.remove(suggestions.keys.first())
      }
      deduped
    }
  }

  /** The suggestions for [query], kept under the settings they were asked with. */
  suspend fun suggestions(query: String): List<YTItem>? =
    searchSuggestions(query).getOrNull()?.recommendedItems
}
