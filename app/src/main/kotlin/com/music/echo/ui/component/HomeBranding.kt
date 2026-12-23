package echo.music.iad1tya.ui.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import echo.music.iad1tya.R
import echo.music.iad1tya.ui.theme.NothingRed
import echo.music.iad1tya.ui.theme.NothingTextStyles
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing

enum class HomeBrandingElement(val key: String, val label: String) {
  EMOTICON("EMOTICON", "^_^"),
  NAME("NAME", "nekobeat"),
  LOGO("LOGO", "App logo"),
}

const val DEFAULT_HOME_BRANDING_ORDER = "LOGO,EMOTICON,NAME"
const val DEFAULT_HOME_BRANDING_TEXT = "^_^"

fun parseHomeBrandingOrder(raw: String): List<HomeBrandingElement> {
  val parsed =
    raw
      .split(",")
      .mapNotNull { token -> HomeBrandingElement.entries.firstOrNull { it.key == token.trim() } }
      .distinct()
      .toMutableList()
  HomeBrandingElement.entries.forEach { element ->
    if (element !in parsed) parsed.add(element)
  }
  return parsed
}

fun serializeHomeBrandingOrder(order: List<HomeBrandingElement>): String =
  order.joinToString(",") { it.key }

fun canDisableHomeBrandingElement(
  showEmoticon: Boolean,
  showName: Boolean,
  showLogo: Boolean,
  target: HomeBrandingElement,
): Boolean {
  val visibleCount = listOf(showEmoticon, showName, showLogo).count { it }
  val isTargetVisible =
    when (target) {
      HomeBrandingElement.EMOTICON -> showEmoticon
      HomeBrandingElement.NAME -> showName
      HomeBrandingElement.LOGO -> showLogo
    }
  return !isTargetVisible || visibleCount > 1
}

@Composable
fun HomeBrandingRow(
  showEmoticon: Boolean,
  showName: Boolean,
  showLogo: Boolean,
  order: List<HomeBrandingElement>,
  customText: String = DEFAULT_HOME_BRANDING_TEXT,
  modifier: Modifier = Modifier,
) {
  val isNothing = MaterialTheme.isNothingTheme
  val tokens = MaterialTheme.nothing
  val context = LocalContext.current

  val visibleElements =
    order.filter { element ->
      when (element) {
        HomeBrandingElement.EMOTICON -> showEmoticon
        HomeBrandingElement.NAME -> showName
        HomeBrandingElement.LOGO -> showLogo
      }
    }

  val logoBitmap =
    remember(showLogo) {
      if (!showLogo) null
      else ContextCompat.getDrawable(context, R.mipmap.ic_launcher)
        ?.toBitmap(width = 128, height = 128)
        ?.asImageBitmap()
    }

  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    if (isNothing) {
      Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(NothingRed))
    }

    visibleElements.forEach { element ->
      when (element) {
        HomeBrandingElement.EMOTICON -> {
          val displayText = customText.ifBlank { DEFAULT_HOME_BRANDING_TEXT }
          Text(
            text = displayText,
            style =
              if (isNothing) {
                NothingTextStyles.screenTitle.copy(fontSize = 18.sp)
              } else {
                MaterialTheme.typography.titleLarge.copy(
                  fontWeight = FontWeight.SemiBold,
                  fontSize = 20.sp,
                )
              },
            color =
              if (isNothing) tokens.textSecondary
              else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
            maxLines = 1,
            softWrap = false,
          )
        }
        HomeBrandingElement.NAME -> {
          Text(
            text = if (isNothing) "NEKOBEAT" else "nekobeat",
            style =
              if (isNothing) {
                NothingTextStyles.screenTitle
              } else {
                MaterialTheme.typography.titleLarge.copy(
                  fontWeight = FontWeight.Bold,
                  fontSize = 24.sp,
                )
              },
            color = if (isNothing) tokens.textPrimary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
          )
        }
        HomeBrandingElement.LOGO -> {
          if (logoBitmap != null) {
            Image(
              bitmap = logoBitmap,
              contentDescription = "nekobeat logo",
              modifier = Modifier.size(26.dp).clip(CircleShape),
            )
          }
        }
      }
    }
  }
}
