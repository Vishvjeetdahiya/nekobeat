package echo.music.iad1tya.ui.screens.constellation

import echo.music.iad1tya.db.entities.LyricsEntity
import echo.music.iad1tya.lyrics.LyricsEntry
import echo.music.iad1tya.lyrics.LyricsUtils
import kotlin.math.max

data class ConstellationTimeline(
  val words: List<ConstellationWord>,
  val syncMode: ConstellationSyncMode,
)

/**
 * Converts nekobeat's existing [LyricsEntity] into an ordered word-level timeline using:
 * 1. Genuine word timestamps ([WordTimestamp], seconds -> ms).
 * 2. Line-level LRC timestamps distributed proportionally by word length and punctuation pauses.
 * 3. Unsynchronized fallback for manual preview.
 */
object ConstellationPlaybackSynchronizer {
  private val WORD_SPLIT_REGEX = Regex("\\s+")
  private val TRAILING_PAUSE_REGEX = Regex("[,;:!?…—–.]$")
  private val STRONG_PAUSE_REGEX = Regex("[.!?…]$")

  fun buildTimeline(
    lyricsEntity: LyricsEntity?,
    trackDurationMs: Long,
  ): ConstellationTimeline {
    if (lyricsEntity == null) {
      return ConstellationTimeline(emptyList(), ConstellationSyncMode.LOADING)
    }
    val raw = lyricsEntity.lyrics
    if (raw.isBlank() || raw == LyricsEntity.LYRICS_NOT_FOUND) {
      return ConstellationTimeline(emptyList(), ConstellationSyncMode.MISSING)
    }

    val entries =
      runCatching { LyricsUtils.parseLyrics(raw) }
        .getOrElse { emptyList() }
        .filter { it.text.isNotBlank() }
        .sorted()

    if (entries.isEmpty()) {
      return ConstellationTimeline(emptyList(), ConstellationSyncMode.MISSING)
    }

    val hasWordTimestamps = entries.any { !it.words.isNullOrEmpty() }
    val hasLineSync = entries.size == 1 && entries[0].time > 0L || entries.any { it.time > 0L }

    return when {
      hasWordTimestamps -> buildFromWordSynced(entries, trackDurationMs)
      hasLineSync -> buildFromLineSynced(entries, trackDurationMs)
      else -> buildUnsynced(entries)
    }
  }

  private fun buildFromWordSynced(
    entries: List<LyricsEntry>,
    trackDurationMs: Long,
  ): ConstellationTimeline {
    val result = mutableListOf<ConstellationWord>()
    entries.forEachIndexed { lineIndex, entry ->
      val wordTimestamps = entry.words
      if (!wordTimestamps.isNullOrEmpty()) {
        wordTimestamps.forEach { wt ->
          val cleaned = wt.text.trim()
          if (cleaned.isNotEmpty()) {
            val startMs = max(0L, (wt.startTime * 1000.0).toLong())
            val endMs = max(startMs + 80L, (wt.endTime * 1000.0).toLong())
            result.add(
              ConstellationWord(
                index = result.size,
                text = cleaned,
                startMs = startMs,
                endMs = endMs,
                lineIndex = lineIndex,
                isEstimated = false,
                isBackground = entry.isBackground,
              ),
            )
          }
        }
      } else {
        // Mixed file: estimate this single line using neighboring line timing.
        val lineEndMs = resolveLineEndMs(entries, lineIndex, trackDurationMs)
        appendEstimatedLine(result, entry, lineIndex, lineEndMs)
      }
    }

    val sorted =
      result
        .sortedBy { it.startMs }
        .mapIndexed { idx, word -> word.copy(index = idx) }
    val mode =
      if (sorted.any { !it.isEstimated }) ConstellationSyncMode.WORD_SYNCED
      else ConstellationSyncMode.LINE_ESTIMATED
    return ConstellationTimeline(sorted, mode)
  }

  private fun buildFromLineSynced(
    entries: List<LyricsEntry>,
    trackDurationMs: Long,
  ): ConstellationTimeline {
    val result = mutableListOf<ConstellationWord>()
    entries.forEachIndexed { lineIndex, entry ->
      val lineEndMs = resolveLineEndMs(entries, lineIndex, trackDurationMs)
      appendEstimatedLine(result, entry, lineIndex, lineEndMs)
    }
    return ConstellationTimeline(result, ConstellationSyncMode.LINE_ESTIMATED)
  }

  private fun appendEstimatedLine(
    out: MutableList<ConstellationWord>,
    entry: LyricsEntry,
    lineIndex: Int,
    lineEndMs: Long,
  ) {
    val tokens = entry.text.trim().split(WORD_SPLIT_REGEX).filter { it.isNotBlank() }
    if (tokens.isEmpty()) return

    val lineStartMs = max(0L, entry.time)
    val rawDurationMs = max(300L * tokens.size, lineEndMs - lineStartMs).coerceAtMost(14_000L)
    val weights =
      tokens.map { token ->
        val base = token.length.coerceIn(1, 14).toFloat() * 0.65f + 1.2f
        val pause =
          when {
            STRONG_PAUSE_REGEX.containsMatchIn(token) -> 1.35f
            TRAILING_PAUSE_REGEX.containsMatchIn(token) -> 0.7f
            else -> 0f
          }
        base + pause
      }
    val totalWeight = weights.sum().coerceAtLeast(1f)
    var cursorMs = lineStartMs.toDouble()

    tokens.forEachIndexed { tokenIdx, token ->
      val sliceMs = (rawDurationMs * (weights[tokenIdx] / totalWeight)).toDouble()
      val wordStart = cursorMs.toLong()
      val wordEnd = max(wordStart + 90L, (cursorMs + sliceMs).toLong())
      out.add(
        ConstellationWord(
          index = out.size,
          text = token,
          startMs = wordStart,
          endMs = wordEnd,
          lineIndex = lineIndex,
          isEstimated = true,
          isBackground = entry.isBackground,
        ),
      )
      cursorMs += sliceMs
    }
  }

  private fun resolveLineEndMs(
    entries: List<LyricsEntry>,
    lineIndex: Int,
    trackDurationMs: Long,
  ): Long {
    val currentStart = max(0L, entries[lineIndex].time)
    val nextStart = entries.getOrNull(lineIndex + 1)?.time
    val fallbackEnd =
      if (trackDurationMs > currentStart) {
        (currentStart + 4_500L).coerceAtMost(trackDurationMs)
      } else {
        currentStart + 4_500L
      }
    return if (nextStart != null && nextStart > currentStart) {
      (nextStart - 120L).coerceAtLeast(currentStart + 350L)
    } else {
      fallbackEnd
    }
  }

  private fun buildUnsynced(entries: List<LyricsEntry>): ConstellationTimeline {
    val result = mutableListOf<ConstellationWord>()
    entries.forEachIndexed { lineIndex, entry ->
      entry.text.trim().split(WORD_SPLIT_REGEX).filter { it.isNotBlank() }.forEach { token ->
        val start = result.size * 900L
        result.add(
          ConstellationWord(
            index = result.size,
            text = token,
            startMs = start,
            endMs = start + 800L,
            lineIndex = lineIndex,
            isEstimated = true,
            isBackground = entry.isBackground,
          ),
        )
      }
    }
    return ConstellationTimeline(result, ConstellationSyncMode.UNSYNCED)
  }

  /**
   * Returns how many words have `startMs <= effectivePositionMs` using binary search (O(log n)).
   */
  fun findVisibleWordCount(
    words: List<ConstellationWord>,
    effectivePositionMs: Long,
  ): Int {
    if (words.isEmpty()) return 0
    var low = 0
    var high = words.size - 1
    var answer = 0
    while (low <= high) {
      val mid = (low + high) ushr 1
      if (words[mid].startMs <= effectivePositionMs) {
        answer = mid + 1
        low = mid + 1
      } else {
        high = mid - 1
      }
    }
    return answer
  }
}
