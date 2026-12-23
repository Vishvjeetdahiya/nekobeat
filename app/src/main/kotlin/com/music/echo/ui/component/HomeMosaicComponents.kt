package echo.music.iad1tya.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import echo.music.iad1tya.R

data class MosaicCardItem(
  val id: String,
  val title: String,
  val subtitle: String,
  val thumbnailUrl: String?,
  val onClick: () -> Unit,
  val onLongClick: (() -> Unit)? = null,
)

private val MosaicScrim =
  Brush.verticalGradient(
    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.82f)),
  )

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MosaicArtworkCard(
  item: MosaicCardItem,
  modifier: Modifier = Modifier,
  cornerRadius: Dp = 12.dp,
  isLarge: Boolean = false,
  isCircular: Boolean = false,
) {
  val shape = if (isCircular) CircleShape else RoundedCornerShape(cornerRadius)
  Box(
    modifier =
      modifier
        .clip(shape)
        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        .combinedClickable(onClick = item.onClick, onLongClick = item.onLongClick),
  ) {
    if (!item.thumbnailUrl.isNullOrBlank()) {
      AsyncImage(
        model = item.thumbnailUrl,
        contentDescription = item.title,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    }
    if (!isCircular) {
      Box(modifier = Modifier.fillMaxSize().background(MosaicScrim))
      Column(
        modifier =
          Modifier.align(Alignment.BottomStart)
            .fillMaxWidth()
            .padding(horizontal = if (isLarge) 12.dp else 8.dp, vertical = if (isLarge) 10.dp else 8.dp),
      ) {
        Text(
          text = item.title,
          color = Color.White,
          fontSize = if (isLarge) 19.sp else 12.sp,
          lineHeight = if (isLarge) 22.sp else 14.sp,
          fontWeight = FontWeight.ExtraBold,
          maxLines = if (isLarge) 3 else 2,
          overflow = TextOverflow.Ellipsis,
        )
        if (item.subtitle.isNotBlank()) {
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = item.subtitle,
            color = Color.White.copy(alpha = 0.78f),
            fontSize = if (isLarge) 12.sp else 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

/** 3-column square Mosaic grid used for Listen again and Trending songs for you. */
@Composable
fun MosaicGrid3Column(
  items: List<MosaicCardItem>,
  modifier: Modifier = Modifier,
) {
  val rows = items.take(6).chunked(3)
  Column(
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 6.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    rows.forEach { rowItems ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        rowItems.forEach { item ->
          MosaicArtworkCard(
            item = item,
            modifier = Modifier.weight(1f).aspectRatio(1f),
            cornerRadius = 12.dp,
            isLarge = false,
          )
        }
        repeat(3 - rowItems.size) {
          Spacer(modifier = Modifier.weight(1f))
        }
      }
    }
  }
}

/**
 * Exact 2-column Mosaic grid from the HTML prototype:
 * first item spans 2 rows on the left (248.dp tall), items 2 & 3 stack on the right (120.dp each).
 */
@Composable
fun MosaicFeatureGrid2Column(
  items: List<MosaicCardItem>,
  modifier: Modifier = Modifier,
) {
  if (items.isEmpty()) return
  Row(
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    if (items.size >= 3) {
      MosaicArtworkCard(
        item = items[0],
        modifier = Modifier.weight(1f).height(250.dp),
        cornerRadius = 14.dp,
        isLarge = true,
      )
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        MosaicArtworkCard(
          item = items[1],
          modifier = Modifier.fillMaxWidth().height(120.dp),
          cornerRadius = 12.dp,
          isLarge = false,
        )
        MosaicArtworkCard(
          item = items[2],
          modifier = Modifier.fillMaxWidth().height(120.dp),
          cornerRadius = 12.dp,
          isLarge = false,
        )
      }
    } else {
      items.take(2).forEach { item ->
        MosaicArtworkCard(
          item = item,
          modifier = Modifier.weight(1f).height(160.dp),
          cornerRadius = 14.dp,
          isLarge = true,
        )
      }
      if (items.size == 1) {
        Spacer(modifier = Modifier.weight(1f))
      }
    }
  }
}

/** Large full-width Daily Discover featured card. */
@Composable
fun MosaicDailyDiscoverCard(
  item: MosaicCardItem,
  badge: String = "Daily discover",
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp)
        .height(210.dp)
        .clip(RoundedCornerShape(22.dp))
        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        .clickable(onClick = item.onClick),
  ) {
    if (!item.thumbnailUrl.isNullOrBlank()) {
      AsyncImage(
        model = item.thumbnailUrl,
        contentDescription = item.title,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    }
    Box(modifier = Modifier.fillMaxSize().background(MosaicScrim))
    Surface(
      color = Color.Black.copy(alpha = 0.55f),
      shape = RoundedCornerShape(20.dp),
      modifier = Modifier.align(Alignment.TopStart).padding(14.dp),
    ) {
      Text(
        text = badge,
        color = Color.White,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
      )
    }
    Box(
      modifier =
        Modifier.align(Alignment.TopEnd)
          .padding(14.dp)
          .size(44.dp)
          .clip(CircleShape)
          .background(Color.White),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        painter = painterResource(R.drawable.play),
        contentDescription = "Play",
        tint = Color.Black,
        modifier = Modifier.size(22.dp),
      )
    }
    Column(
      modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
    ) {
      Text(
        text = item.title,
        color = Color.White,
        fontSize = 24.sp,
        lineHeight = 27.sp,
        fontWeight = FontWeight.ExtraBold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      if (item.subtitle.isNotBlank()) {
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = item.subtitle,
          color = Color.White.copy(alpha = 0.8f),
          fontSize = 13.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

/** Wide horizontal card used for From the community and Long listens. */
@Composable
fun MosaicWideCard(
  item: MosaicCardItem,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    modifier = modifier.width(268.dp).height(92.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = item.onClick),
  ) {
    Row(
      modifier = Modifier.fillMaxSize().padding(10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier =
          Modifier.size(72.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
      ) {
        if (!item.thumbnailUrl.isNullOrBlank()) {
          AsyncImage(
            model = item.thumbnailUrl,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = item.title,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        if (item.subtitle.isNotBlank()) {
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = item.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

/** Circular artist card used for Similar artists. */
@Composable
fun MosaicCircularArtistCard(
  item: MosaicCardItem,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.width(96.dp).clickable(onClick = item.onClick),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    MosaicArtworkCard(
      item = item,
      modifier = Modifier.size(88.dp),
      isCircular = true,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = item.title,
      style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Center,
    )
    if (item.subtitle.isNotBlank()) {
      Text(
        text = item.subtitle,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
      )
    }
  }
}
