package echo.music.iad1tya.ui.screens.constellation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import echo.music.iad1tya.constants.AppFont
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConstellationSettingsSheet(
  prefs: ConstellationPreferences,
  onUpdate: (ConstellationPreferences) -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Lyric Constellation",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.SemiBold,
        )
        TextButton(onClick = { onUpdate(ConstellationPreferences.Default) }) {
          Text("Reset")
        }
      }

      SectionLabel("Typography")
      LabeledSlider(
        label = "Word size",
        valueText = "${prefs.fontSizeSp.roundToInt()} sp",
        value = prefs.fontSizeSp,
        range = 12f..28f,
        onChange = { onUpdate(prefs.copy(fontSizeSp = it)) },
      )
      LabeledSlider(
        label = "Word opacity",
        valueText = "${(prefs.wordOpacity * 100).roundToInt()}%",
        value = prefs.wordOpacity,
        range = 0.3f..1.0f,
        onChange = { onUpdate(prefs.copy(wordOpacity = it)) },
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        val fontOptions =
          listOf(
            AppFont.SYSTEM.value to "System",
            AppFont.OUTFIT.value to "Outfit",
            AppFont.PLUS_JAKARTA_SANS.value to "Jakarta",
          )
        fontOptions.forEach { (value, label) ->
          FilterChip(
            selected = prefs.fontFamily == value,
            onClick = { onUpdate(prefs.copy(fontFamily = value)) },
            label = { Text(label) },
          )
        }
      }

      HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
      SectionLabel("Connecting lines")
      LabeledSlider(
        label = "Line thickness",
        valueText = String.format("%.1f dp", prefs.lineThicknessDp),
        value = prefs.lineThicknessDp,
        range = 0.4f..2.5f,
        onChange = { onUpdate(prefs.copy(lineThicknessDp = it)) },
      )
      LabeledSlider(
        label = "Line opacity",
        valueText = "${(prefs.lineOpacity * 100).roundToInt()}%",
        value = prefs.lineOpacity,
        range = 0.05f..0.7f,
        onChange = { onUpdate(prefs.copy(lineOpacity = it)) },
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        ConstellationLineStyle.entries.forEach { style ->
          FilterChip(
            selected = prefs.lineStyle == style,
            onClick = { onUpdate(prefs.copy(lineStyle = style)) },
            label = { Text(style.label) },
          )
        }
      }

      HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
      SectionLabel("Timing")
      Column(modifier = Modifier.fillMaxWidth()) {
        val formattedOffset =
          when {
            prefs.timingOffsetMs > 0 -> "+${prefs.timingOffsetMs} ms"
            else -> "${prefs.timingOffsetMs} ms"
          }
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(text = "Lyric timing offset", style = MaterialTheme.typography.bodyMedium)
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = formattedOffset,
              style = MaterialTheme.typography.bodySmall,
              color =
                if (prefs.timingOffsetMs == 0) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.primary,
            )
            if (prefs.timingOffsetMs != 0) {
              TextButton(onClick = { onUpdate(prefs.copy(timingOffsetMs = 0)) }) {
                Text("0 ms")
              }
            }
          }
        }
        Text(
          text = "Negative = earlier · Positive = later",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
        )
        Slider(
          value = prefs.timingOffsetMs.toFloat(),
          onValueChange = { raw ->
            val snapped = ((raw / 50f).roundToInt() * 50).coerceIn(-2000, 2000)
            onUpdate(prefs.copy(timingOffsetMs = snapped))
          },
          valueRange = -2000f..2000f,
          steps = 79,
        )
      }

      HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
      SectionLabel("Animation")
      LabeledSlider(
        label = "Animation speed",
        valueText = String.format("%.1fx", prefs.animationSpeed),
        value = prefs.animationSpeed,
        range = 0.5f..2.0f,
        onChange = { onUpdate(prefs.copy(animationSpeed = it)) },
      )
      LabeledSlider(
        label = "Word fade duration",
        valueText = "${prefs.wordFadeDurationMs} ms",
        value = prefs.wordFadeDurationMs.toFloat(),
        range = 150f..1200f,
        onChange = { onUpdate(prefs.copy(wordFadeDurationMs = it.roundToInt())) },
      )
      LabeledSlider(
        label = "Line draw duration",
        valueText = "${prefs.lineDrawDurationMs} ms",
        value = prefs.lineDrawDurationMs.toFloat(),
        range = 150f..1200f,
        onChange = { onUpdate(prefs.copy(lineDrawDurationMs = it.roundToInt())) },
      )
      LabeledSlider(
        label = "Active word glow",
        valueText = "${(prefs.glowIntensity * 100).roundToInt()}%",
        value = prefs.glowIntensity,
        range = 0f..1.0f,
        onChange = { onUpdate(prefs.copy(glowIntensity = it)) },
      )
      LabeledSlider(
        label = "Connection illumination",
        valueText = "${(prefs.connectionIllumination * 100).roundToInt()}%",
        value = prefs.connectionIllumination,
        range = 0f..1.0f,
        onChange = { onUpdate(prefs.copy(connectionIllumination = it)) },
      )
      LabeledSwitch(
        label = "Ambient background particles",
        checked = prefs.ambientParticles,
        onCheckedChange = { onUpdate(prefs.copy(ambientParticles = it)) },
      )

      HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
      SectionLabel("Positioning")
      LabeledSlider(
        label = "Randomness",
        valueText = "${(prefs.positionRandomness * 100).roundToInt()}%",
        value = prefs.positionRandomness,
        range = 0f..1.0f,
        onChange = { onUpdate(prefs.copy(positionRandomness = it)) },
      )
      LabeledSlider(
        label = "Minimum spacing",
        valueText = "${prefs.minDistanceDp.roundToInt()} dp",
        value = prefs.minDistanceDp,
        range = 6f..44f,
        onChange = { onUpdate(prefs.copy(minDistanceDp = it)) },
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        ConstellationDistribution.entries.forEach { dist ->
          FilterChip(
            selected = prefs.distribution == dist,
            onClick = { onUpdate(prefs.copy(distribution = dist)) },
            label = { Text(dist.label) },
          )
        }
      }

      HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
      SectionLabel("Behavior")
      LabeledSlider(
        label = "Visible words",
        valueText = "${prefs.maxVisibleWords}",
        value = prefs.maxVisibleWords.toFloat(),
        range = 3f..6f,
        onChange = { onUpdate(prefs.copy(maxVisibleWords = it.roundToInt().coerceIn(3, 6))) },
      )
      LabeledSwitch(
        label = "Highlight current word",
        checked = prefs.highlightCurrentWord,
        onCheckedChange = { onUpdate(prefs.copy(highlightCurrentWord = it)) },
      )
      LabeledSwitch(
        label = "Reset on track change",
        checked = prefs.resetOnTrackChange,
        onCheckedChange = { onUpdate(prefs.copy(resetOnTrackChange = it)) },
      )

      Spacer(modifier = Modifier.height(8.dp))
    }
  }
}

@Composable
private fun SectionLabel(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.labelLarge,
    color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(top = 4.dp),
  )
}

@Composable
private fun LabeledSlider(
  label: String,
  valueText: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  onChange: (Float) -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(text = label, style = MaterialTheme.typography.bodyMedium)
      Text(
        text = valueText,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Slider(value = value, onValueChange = onChange, valueRange = range)
  }
}

@Composable
private fun LabeledSwitch(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(text = label, style = MaterialTheme.typography.bodyMedium)
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}
