package echo.music.iad1tya.ui.screens.search

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.utils.YouTubeUrlParser
import com.valentinilk.shimmer.ShimmerBounds
import com.valentinilk.shimmer.defaultShimmerTheme
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.ListItemHeight
import echo.music.iad1tya.constants.ListThumbnailSize
import echo.music.iad1tya.constants.SuggestionItemHeight
import echo.music.iad1tya.constants.ThumbnailCornerRadius
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.queues.YouTubeQueue
import echo.music.iad1tya.ui.component.EmptyPlaceholder
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.YouTubeListItem
import echo.music.iad1tya.ui.menu.YouTubeAlbumMenu
import echo.music.iad1tya.ui.menu.YouTubeArtistMenu
import echo.music.iad1tya.ui.menu.YouTubePlaylistMenu
import echo.music.iad1tya.ui.menu.YouTubeSongMenu
import echo.music.iad1tya.ui.theme.NothingTextStyles
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import echo.music.iad1tya.utils.getGroupedShape
import echo.music.iad1tya.utils.listItemShape
import echo.music.iad1tya.viewmodels.OnlineSearchSuggestionViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.drop

@OptIn(
  ExperimentalFoundationApi::class,
  ExperimentalComposeUiApi::class,
  ExperimentalMaterial3Api::class,
  FlowPreview::class,
)
@Composable
fun OnlineSearchScreen(
  query: String,
  onQueryChange: (TextFieldValue) -> Unit,
  navController: NavController,
  onSearch: (String) -> Unit,
  onDismiss: () -> Unit,
  pureBlack: Boolean,
  viewModel: OnlineSearchSuggestionViewModel = hiltViewModel(),
) {
  val database = LocalDatabase.current
  val keyboardController = LocalSoftwareKeyboardController.current
  val menuState = LocalMenuState.current
  val playerConnection = LocalPlayerConnection.current ?: return

  val scope = rememberCoroutineScope()

  val haptic = LocalHapticFeedback.current
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

  val coroutineScope = rememberCoroutineScope()
  val viewState by viewModel.viewState.collectAsState()

  val lazyListState = rememberLazyListState()

  LaunchedEffect(Unit) {
    snapshotFlow { lazyListState.firstVisibleItemScrollOffset }
      .drop(1)
      .collect { keyboardController?.hide() }
  }

  LaunchedEffect(query) { viewModel.query.value = query }

  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val canvasBg =
    when {
      isNothing -> nothingTokens.canvas
      pureBlack -> Color.Black
      else -> MaterialTheme.colorScheme.background
    }

  val contentPadding =
    LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom).asPaddingValues()

  val skeletonAlpha by
    animateFloatAsState(
      targetValue = if (viewState.isLoading) 1f else 0f,
      animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
      label = "search_skeleton_alpha",
    )
  val resultsAlpha by
    animateFloatAsState(
      targetValue = if (viewState.isLoading) 0f else 1f,
      animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
      label = "search_results_alpha",
    )

  Box(
    modifier = Modifier.fillMaxSize().background(canvasBg),
  ) {
    LazyColumn(
      state = lazyListState,
      contentPadding = contentPadding,
      modifier = Modifier.fillMaxSize().graphicsLayer { alpha = resultsAlpha },
    ) {
      if (viewState.history.isNotEmpty()) {
      item(key = "history_header") {
        Text(
          text =
            if (isNothing) stringResource(R.string.search_history).uppercase()
            else stringResource(R.string.search_history),
          style =
            if (isNothing) NothingTextStyles.sectionHeader
            else MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = if (isNothing) nothingTokens.textPrimary else MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp).animateItem(),
        )
      }
    }

    itemsIndexed(viewState.history, key = { _, it -> "history_${it.query}" }) { index, history ->
      SuggestionItem(
        query = history.query,
        online = false,
        shape = getGroupedShape(index, viewState.history.size),
        onClick = {
          onSearch(history.query)
          onDismiss()
        },
        onDelete = { database.query { delete(history) } },
        onFillTextField = {
          onQueryChange(TextFieldValue(history.query, TextRange(history.query.length)))
        },
        modifier = Modifier.animateItem(),
        pureBlack = pureBlack,
      )
    }

    if (viewState.history.isNotEmpty() && viewState.suggestions.isNotEmpty()) {
      item(key = "history_suggestion_spacer") {
        Spacer(modifier = Modifier.height(16.dp).animateItem())
      }
    }

    if (viewState.suggestions.isNotEmpty()) {
      item(key = "suggestions_header") {
        Text(
          text =
            if (isNothing) stringResource(R.string.suggestions).uppercase()
            else stringResource(R.string.suggestions),
          style =
            if (isNothing) NothingTextStyles.sectionHeader
            else MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = if (isNothing) nothingTokens.textPrimary else MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp).animateItem(),
        )
      }
    }

    itemsIndexed(viewState.suggestions, key = { _, it -> "suggestion_$it" }) { index, query ->
      SuggestionItem(
        query = query,
        online = true,
        shape = getGroupedShape(index, viewState.suggestions.size),
        onClick = {
          onSearch(query)
          onDismiss()
        },
        onFillTextField = { onQueryChange(TextFieldValue(query, TextRange(query.length))) },
        modifier = Modifier.animateItem(),
        pureBlack = pureBlack,
      )
    }

    if (viewState.suggestions.isNotEmpty()) {
      item(key = "suggestions_bottom_spacer") {
        Spacer(modifier = Modifier.height(16.dp).animateItem())
      }
    }

    if (viewState.items.isNotEmpty()) {
      item(key = "search_divider") {
        Text(
          text =
            stringResource(
              if (viewState.isFromLink) R.string.parsed_from_link else R.string.top_result,
            ),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(start = 16.dp, top = 8.dp).animateItem(),
        )
      }
      item(key = "search_divider_spacer") { Spacer(modifier = Modifier.height(8.dp)) }
    }

    itemsIndexed(viewState.items, key = { _, it -> "item_${it.id}" }) { index, item ->
      YouTubeListItem(
        item = item,
        isActive =
          when (item) {
            is SongItem -> mediaMetadata?.id == item.id
            is AlbumItem -> mediaMetadata?.album?.id == item.id
            else -> false
          },
        isPlaying = isPlaying,
        shape = listItemShape(index, viewState.items.size),
        trailingContent = {
          IconButton(
            onClick = {
              menuState.show {
                when (item) {
                  is SongItem ->
                    YouTubeSongMenu(
                      song = item,
                      navController = navController,
                      onDismiss = {
                        menuState.dismiss()
                        onDismiss()
                      },
                    )
                  is AlbumItem ->
                    YouTubeAlbumMenu(
                      albumItem = item,
                      navController = navController,
                      onDismiss = {
                        menuState.dismiss()
                        onDismiss()
                      },
                    )
                  is ArtistItem ->
                    YouTubeArtistMenu(
                      artist = item,
                      onDismiss = {
                        menuState.dismiss()
                        onDismiss()
                      },
                    )
                  is PlaylistItem ->
                    YouTubePlaylistMenu(
                      playlist = item,
                      coroutineScope = scope,
                      onDismiss = {
                        menuState.dismiss()
                        onDismiss()
                      },
                    )
                }
              }
            },
          ) {
            Icon(painter = painterResource(R.drawable.more_vert), contentDescription = null)
          }
        },
        modifier =
          Modifier.combinedClickable(
              onClick = {
                when (item) {
                  is SongItem -> {
                    if (item.id == mediaMetadata?.id) {
                      playerConnection.togglePlayPause()
                    } else {
                      playerConnection.playQueue(YouTubeQueue.radio(item.toMediaMetadata()))
                      onDismiss()
                    }
                  }
                  is AlbumItem -> {
                    navController.navigate("album/${item.id}")
                    onDismiss()
                  }
                  is ArtistItem -> {
                    navController.navigate("artist/${item.id}")
                    onDismiss()
                  }
                  is PlaylistItem -> {
                    navController.navigate("online_playlist/${item.id}")
                    onDismiss()
                  }
                }
              },
              onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                menuState.show {
                  when (item) {
                    is SongItem ->
                      YouTubeSongMenu(
                        song = item,
                        navController = navController,
                        onDismiss = {
                          menuState.dismiss()
                          onDismiss()
                        },
                      )
                    is AlbumItem ->
                      YouTubeAlbumMenu(
                        albumItem = item,
                        navController = navController,
                        onDismiss = {
                          menuState.dismiss()
                          onDismiss()
                        },
                      )
                    is ArtistItem ->
                      YouTubeArtistMenu(
                        artist = item,
                        onDismiss = {
                          menuState.dismiss()
                          onDismiss()
                        },
                      )
                    is PlaylistItem ->
                      YouTubePlaylistMenu(
                        playlist = item,
                        coroutineScope = coroutineScope,
                        onDismiss = {
                          menuState.dismiss()
                          onDismiss()
                        },
                      )
                  }
                }
              },
            )
            .background(
              when {
                isNothing -> nothingTokens.surface1
                pureBlack -> Color.Black
                else -> MaterialTheme.colorScheme.surface
              },
            )
            .animateItem(),
      )
    }

    if (
      viewState.hasSearched &&
        !viewState.isLoading &&
        viewState.items.isEmpty() &&
        viewState.suggestions.isEmpty()
    ) {
      item(key = "live_search_empty") {
        EmptyPlaceholder(
          icon = if (viewState.error != null) R.drawable.error else R.drawable.search,
          text =
            viewState.error
              ?: stringResource(R.string.no_results_found),
        )
      }
    }
    }

    if (skeletonAlpha > 0f || viewState.isLoading) {
      SearchResultsSkeletonList(
        pureBlack = pureBlack,
        isNothing = isNothing,
        contentPadding = contentPadding,
        modifier = Modifier.fillMaxSize().graphicsLayer { alpha = skeletonAlpha },
      )
    }
  }
}

@Composable
private fun SearchResultsSkeletonList(
  pureBlack: Boolean,
  isNothing: Boolean,
  contentPadding: androidx.compose.foundation.layout.PaddingValues,
  modifier: Modifier = Modifier,
) {
  val baseColor =
    when {
      isNothing -> MaterialTheme.nothing.surface2
      pureBlack -> Color(0xFF151515)
      else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
  val midColor =
    when {
      isNothing -> MaterialTheme.nothing.surface2.copy(alpha = 0.85f)
      pureBlack -> Color(0xFF1E1E1E)
      else -> Color.White.copy(alpha = 0.08f)
    }
  val highlightColor =
    when {
      pureBlack -> Color(0xFF2B2B2B)
      else -> Color.White.copy(alpha = 0.16f)
    }
  val searchShimmerTheme =
    remember(baseColor, midColor, highlightColor) {
      defaultShimmerTheme.copy(
        animationSpec =
          infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
          ),
        shaderColors =
          listOf(baseColor, midColor, highlightColor, midColor, baseColor),
        shaderColorStops = listOf(0.0f, 0.25f, 0.5f, 0.75f, 1.0f),
        shimmerWidth = 360.dp,
        rotation = 18f,
      )
    }
  // Single shared shimmer instance so the header and every row sweep together in one fluid wave.
  val shimmerInstance =
    rememberShimmer(
      shimmerBounds = ShimmerBounds.View,
      theme = searchShimmerTheme,
    )
  val titleFractions = remember { listOf(0.68f, 0.56f, 0.76f, 0.62f, 0.71f, 0.52f, 0.66f, 0.60f) }
  val subtitleFractions =
    remember { listOf(0.42f, 0.36f, 0.48f, 0.34f, 0.45f, 0.38f, 0.40f, 0.32f) }

  Column(
    modifier =
      modifier
        .verticalScroll(rememberScrollState())
        .padding(contentPadding)
        .shimmer(shimmerInstance),
  ) {
    Box(
      modifier =
        Modifier.padding(start = 16.dp, top = 16.dp, bottom = 10.dp)
          .width(96.dp)
          .height(16.dp)
          .clip(RoundedCornerShape(6.dp))
          .background(baseColor),
    )
    titleFractions.forEachIndexed { index, titleFraction ->
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier.fillMaxWidth()
            .height(ListItemHeight)
            .padding(horizontal = 16.dp, vertical = 4.dp),
      ) {
        Box(
          modifier =
            Modifier.padding(6.dp)
              .size(ListThumbnailSize)
              .clip(RoundedCornerShape(ThumbnailCornerRadius))
              .background(baseColor),
        )
        Column(
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
        ) {
          Box(
            modifier =
              Modifier.fillMaxWidth(titleFraction)
                .height(14.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(baseColor),
          )
          Box(
            modifier =
              Modifier.fillMaxWidth(subtitleFractions[index])
                .height(11.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(baseColor),
          )
        }
      }
    }
  }
}

@Composable
fun SuggestionItem(
  modifier: Modifier = Modifier,
  query: String,
  online: Boolean,
  shape: Shape,
  onClick: () -> Unit,
  onDelete: () -> Unit = {},
  onFillTextField: () -> Unit,
  pureBlack: Boolean,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      modifier
        .padding(horizontal = 16.dp, vertical = 1.dp)
        .fillMaxWidth()
        .height(SuggestionItemHeight)
        // On the background like the other lists; the shape still rounds the touch ripple.
        .clip(shape)
        .clickable(onClick = onClick)
        .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal)),
  ) {
    Icon(
      painterResource(if (online) R.drawable.search else R.drawable.history),
      contentDescription = null,
      modifier = Modifier.padding(horizontal = 16.dp).alpha(0.5f),
    )

    Text(
      text = query,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )

    if (!online) {
      IconButton(
        onClick = onDelete,
        modifier = Modifier.alpha(0.5f),
      ) {
        Icon(
          painter = painterResource(R.drawable.close),
          contentDescription = null,
        )
      }
    }

    IconButton(
      onClick = onFillTextField,
      modifier = Modifier.alpha(0.5f),
    ) {
      Icon(
        painter = painterResource(R.drawable.arrow_top_left),
        contentDescription = null,
      )
    }
  }
}
