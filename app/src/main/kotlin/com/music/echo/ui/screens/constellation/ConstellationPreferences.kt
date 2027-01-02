package echo.music.iad1tya.ui.screens.constellation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.edit
import echo.music.iad1tya.constants.ConstellationAmbientParticlesKey
import echo.music.iad1tya.constants.ConstellationAnimSpeedKey
import echo.music.iad1tya.constants.ConstellationConnectionIlluminationKey
import echo.music.iad1tya.constants.ConstellationDistributionKey
import echo.music.iad1tya.constants.ConstellationFontFamilyKey
import echo.music.iad1tya.constants.ConstellationFontSizeKey
import echo.music.iad1tya.constants.ConstellationGlowIntensityKey
import echo.music.iad1tya.constants.ConstellationHighlightCurrentKey
import echo.music.iad1tya.constants.ConstellationKeepHistoryKey
import echo.music.iad1tya.constants.ConstellationMaxVisibleWordsKey
import echo.music.iad1tya.constants.ConstellationLineDrawMsKey
import echo.music.iad1tya.constants.ConstellationLineOpacityKey
import echo.music.iad1tya.constants.ConstellationLineStyleKey
import echo.music.iad1tya.constants.ConstellationLineThicknessKey
import echo.music.iad1tya.constants.ConstellationMinDistanceKey
import echo.music.iad1tya.constants.ConstellationRandomnessKey
import echo.music.iad1tya.constants.ConstellationResetOnTrackKey
import echo.music.iad1tya.constants.ConstellationTimingOffsetMsKey
import echo.music.iad1tya.constants.ConstellationWordFadeMsKey
import echo.music.iad1tya.constants.ConstellationWordOpacityKey
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.rememberPreference
import kotlinx.coroutines.launch

@Composable
fun rememberConstellationPreferences(): Pair<ConstellationPreferences, (ConstellationPreferences) -> Unit> {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val d = ConstellationPreferences.Default

  val (fontSize, _) = rememberPreference(ConstellationFontSizeKey, d.fontSizeSp)
  val (fontFamily, _) = rememberPreference(ConstellationFontFamilyKey, d.fontFamily)
  val (wordOpacity, _) = rememberPreference(ConstellationWordOpacityKey, d.wordOpacity)
  val (lineThickness, _) = rememberPreference(ConstellationLineThicknessKey, d.lineThicknessDp)
  val (lineOpacity, _) = rememberPreference(ConstellationLineOpacityKey, d.lineOpacity)
  val (lineStyleStr, _) = rememberPreference(ConstellationLineStyleKey, d.lineStyle.value)
  val (animSpeed, _) = rememberPreference(ConstellationAnimSpeedKey, d.animationSpeed)
  val (wordFadeMs, _) = rememberPreference(ConstellationWordFadeMsKey, d.wordFadeDurationMs)
  val (lineDrawMs, _) = rememberPreference(ConstellationLineDrawMsKey, d.lineDrawDurationMs)
  val (glowIntensity, _) = rememberPreference(ConstellationGlowIntensityKey, d.glowIntensity)
  val (connectionIllumination, _) =
    rememberPreference(ConstellationConnectionIlluminationKey, d.connectionIllumination)
  val (ambientParticles, _) =
    rememberPreference(ConstellationAmbientParticlesKey, d.ambientParticles)
  val (timingOffsetMs, _) =
    rememberPreference(ConstellationTimingOffsetMsKey, d.timingOffsetMs)
  val (randomness, _) = rememberPreference(ConstellationRandomnessKey, d.positionRandomness)
  val (minDistance, _) = rememberPreference(ConstellationMinDistanceKey, d.minDistanceDp)
  val (distributionStr, _) = rememberPreference(ConstellationDistributionKey, d.distribution.value)
  val (keepHistory, _) = rememberPreference(ConstellationKeepHistoryKey, d.keepHistory)
  val (maxVisibleWords, _) = rememberPreference(ConstellationMaxVisibleWordsKey, d.maxVisibleWords)
  val (highlightCurrent, _) = rememberPreference(ConstellationHighlightCurrentKey, d.highlightCurrentWord)
  val (resetOnTrack, _) = rememberPreference(ConstellationResetOnTrackKey, d.resetOnTrackChange)

  val prefs =
    remember(
      fontSize,
      fontFamily,
      wordOpacity,
      lineThickness,
      lineOpacity,
      lineStyleStr,
      animSpeed,
      wordFadeMs,
      lineDrawMs,
      glowIntensity,
      connectionIllumination,
      ambientParticles,
      timingOffsetMs,
      randomness,
      minDistance,
      distributionStr,
      keepHistory,
      maxVisibleWords,
      highlightCurrent,
      resetOnTrack,
    ) {
      ConstellationPreferences(
        fontSizeSp = fontSize.coerceIn(12f, 28f),
        fontFamily = fontFamily,
        wordOpacity = wordOpacity.coerceIn(0.3f, 1.0f),
        lineThicknessDp = lineThickness.coerceIn(0.4f, 2.5f),
        lineOpacity = lineOpacity.coerceIn(0.05f, 0.7f),
        lineStyle = ConstellationLineStyle.fromValue(lineStyleStr),
        animationSpeed = animSpeed.coerceIn(0.5f, 2.0f),
        wordFadeDurationMs = wordFadeMs.coerceIn(150, 1200),
        lineDrawDurationMs = lineDrawMs.coerceIn(150, 1200),
        glowIntensity = glowIntensity.coerceIn(0f, 1.0f),
        connectionIllumination = connectionIllumination.coerceIn(0f, 1.0f),
        ambientParticles = ambientParticles,
        timingOffsetMs = timingOffsetMs.coerceIn(-2000, 2000),
        positionRandomness = randomness.coerceIn(0f, 1.0f),
        minDistanceDp = minDistance.coerceIn(6f, 44f),
        distribution = ConstellationDistribution.fromValue(distributionStr),
        keepHistory = keepHistory,
        maxVisibleWords = maxVisibleWords.coerceIn(3, 6),
        highlightCurrentWord = highlightCurrent,
        resetOnTrackChange = resetOnTrack,
      )
    }

  val update: (ConstellationPreferences) -> Unit =
    remember(context, scope) {
      { updated ->
        scope.launch {
          context.dataStore.edit { store ->
            store[ConstellationFontSizeKey] = updated.fontSizeSp
            store[ConstellationFontFamilyKey] = updated.fontFamily
            store[ConstellationWordOpacityKey] = updated.wordOpacity
            store[ConstellationLineThicknessKey] = updated.lineThicknessDp
            store[ConstellationLineOpacityKey] = updated.lineOpacity
            store[ConstellationLineStyleKey] = updated.lineStyle.value
            store[ConstellationAnimSpeedKey] = updated.animationSpeed
            store[ConstellationWordFadeMsKey] = updated.wordFadeDurationMs
            store[ConstellationLineDrawMsKey] = updated.lineDrawDurationMs
            store[ConstellationGlowIntensityKey] = updated.glowIntensity
            store[ConstellationConnectionIlluminationKey] = updated.connectionIllumination
            store[ConstellationAmbientParticlesKey] = updated.ambientParticles
            store[ConstellationTimingOffsetMsKey] = updated.timingOffsetMs.coerceIn(-2000, 2000)
            store[ConstellationRandomnessKey] = updated.positionRandomness
            store[ConstellationMinDistanceKey] = updated.minDistanceDp
            store[ConstellationDistributionKey] = updated.distribution.value
            store[ConstellationKeepHistoryKey] = updated.keepHistory
            store[ConstellationMaxVisibleWordsKey] = updated.maxVisibleWords.coerceIn(3, 6)
            store[ConstellationHighlightCurrentKey] = updated.highlightCurrentWord
            store[ConstellationResetOnTrackKey] = updated.resetOnTrackChange
          }
        }
      }
    }

  return prefs to update
}
