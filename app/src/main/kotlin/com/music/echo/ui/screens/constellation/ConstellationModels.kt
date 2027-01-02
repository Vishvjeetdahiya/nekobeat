package echo.music.iad1tya.ui.screens.constellation

import androidx.compose.runtime.Immutable

enum class ConstellationLineStyle(val value: String, val label: String) {
  STRAIGHT("straight", "Straight"),
  CURVED("curved", "Curved"),
  DASHED("dashed", "Dashed");

  companion object {
    fun fromValue(value: String): ConstellationLineStyle =
      entries.find { it.value == value } ?: STRAIGHT
  }
}

enum class ConstellationDistribution(val value: String, val label: String) {
  BALANCED("balanced", "Balanced"),
  SPREAD("spread", "Wide spread"),
  CLUSTERED("clustered", "Flowing cluster");

  companion object {
    fun fromValue(value: String): ConstellationDistribution =
      entries.find { it.value == value } ?: BALANCED
  }
}

enum class ConstellationSyncMode {
  LOADING,
  WORD_SYNCED,
  LINE_ESTIMATED,
  UNSYNCED,
  MISSING,
}

@Immutable
data class ConstellationWord(
  val index: Int,
  val text: String,
  val startMs: Long,
  val endMs: Long,
  val lineIndex: Int,
  val isEstimated: Boolean,
  val isBackground: Boolean = false,
)

@Immutable
data class ConstellationNode(
  val word: ConstellationWord,
  val centerX: Float,
  val centerY: Float,
  val widthPx: Float,
  val heightPx: Float,
)

@Immutable
data class ConstellationConnection(
  val fromIndex: Int,
  val toIndex: Int,
  val startX: Float,
  val startY: Float,
  val endX: Float,
  val endY: Float,
)

@Immutable
data class ConstellationPreferences(
  val fontSizeSp: Float = 17f,
  val fontFamily: String = "system",
  val wordOpacity: Float = 0.86f,
  val lineThicknessDp: Float = 0.9f,
  val lineOpacity: Float = 0.24f,
  val lineStyle: ConstellationLineStyle = ConstellationLineStyle.STRAIGHT,
  val animationSpeed: Float = 1.0f,
  val wordFadeDurationMs: Int = 520,
  val lineDrawDurationMs: Int = 460,
  val glowIntensity: Float = 0.55f,
  val connectionIllumination: Float = 0.70f,
  val ambientParticles: Boolean = true,
  val timingOffsetMs: Int = 0,
  val positionRandomness: Float = 0.65f,
  val minDistanceDp: Float = 18f,
  val distribution: ConstellationDistribution = ConstellationDistribution.BALANCED,
  val keepHistory: Boolean = false,
  val maxVisibleWords: Int = 4,
  val highlightCurrentWord: Boolean = true,
  val resetOnTrackChange: Boolean = true,
) {
  companion object {
    val Default = ConstellationPreferences()
  }
}
