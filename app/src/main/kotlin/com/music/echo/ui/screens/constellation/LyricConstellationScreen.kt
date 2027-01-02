package echo.music.iad1tya.ui.screens.constellation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import dagger.hilt.android.EntryPointAccessors
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.AppFont
import echo.music.iad1tya.db.entities.LyricsEntity
import echo.music.iad1tya.di.LyricsHelperEntryPoint
import echo.music.iad1tya.ui.theme.OutfitFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

/**
 * Dedicated immersive screen that transforms synchronized lyrics into a growing constellation
 * where every word itself is a star node connected sequentially to its predecessor.
 */
@Composable
fun LyricConstellationScreen(navController: NavController) {
  val context = LocalContext.current
  val database = LocalDatabase.current
  val playerConnection = LocalPlayerConnection.current
  val view = LocalView.current

  // Keep the screen awake while viewing the generative artwork.
  DisposableEffect(view) {
    val previous = view.keepScreenOn
    view.keepScreenOn = true
    onDispose { view.keepScreenOn = previous }
  }

  val (prefs, updatePrefs) = rememberConstellationPreferences()
  var showSettings by remember { mutableStateOf(false) }
  var showControls by remember { mutableStateOf(true) }
  var controlTapToken by remember { mutableIntStateOf(0) }

  val mediaMetadata by playerConnection?.mediaMetadata?.collectAsState() ?: remember { mutableStateOf(null) }
  val isPlaying by playerConnection?.isEffectivelyPlaying?.collectAsState() ?: remember { mutableStateOf(false) }
  val currentSong by playerConnection?.currentSong?.collectAsState(initial = null) ?: remember { mutableStateOf(null) }
  val lyricsEntity by playerConnection?.currentLyrics?.collectAsState(initial = null) ?: remember { mutableStateOf(null) }
  val durationMs by playerConnection?.duration?.collectAsState() ?: remember { mutableLongStateOf(0L) }

  val trackId = mediaMetadata?.id.orEmpty()
  val lyricsOffsetMs = currentSong?.song?.lyricsOffset?.toLong() ?: 0L

  // Fetch lyrics through the existing LyricsHelper if this track isn't saved in Room yet.
  LaunchedEffect(trackId, lyricsEntity == null) {
    val meta = mediaMetadata ?: return@LaunchedEffect
    if (trackId.isBlank() || lyricsEntity != null) return@LaunchedEffect
    withContext(Dispatchers.IO) {
      runCatching {
        val helper =
          EntryPointAccessors.fromApplication(
            context.applicationContext,
            LyricsHelperEntryPoint::class.java,
          ).lyricsHelper()
        val fetched = helper.getLyrics(meta)
        val lyricsText = fetched.lyrics ?: return@runCatching
        database.query {
          upsert(
            LyricsEntity(
              id = meta.id,
              lyrics = lyricsText,
              provider = fetched.providerName,
            ),
          )
        }
      }
    }
  }

  // Build synchronized word timeline from existing LyricsEntity.
  val timeline =
    remember(trackId, lyricsEntity?.lyrics, durationMs) {
      ConstellationPlaybackSynchronizer.buildTimeline(lyricsEntity, durationMs)
    }

  // Track effective playback position:
  //   playerPositionMs + songLyricsOffsetMs - constellationTimingOffsetMs
  // Positive constellation offset makes words appear LATER; negative makes them appear EARLIER.
  var effectivePositionMs by remember(trackId) { mutableLongStateOf(0L) }
  var manualPreviewCount by remember(trackId) { mutableIntStateOf(1) }

  // Vsync-locked position clock while playing for silky 60/90/120 Hz choreography;
  // stops completely when paused and reacts immediately to timing offset changes.
  LaunchedEffect(
    playerConnection,
    trackId,
    isPlaying,
    lyricsOffsetMs,
    prefs.timingOffsetMs,
    timeline.syncMode,
  ) {
    val connection = playerConnection ?: return@LaunchedEffect
    if (timeline.syncMode == ConstellationSyncMode.UNSYNCED) return@LaunchedEffect

    val readPosition = {
      runCatching {
          (connection.player.currentPosition.coerceAtLeast(0L) +
              lyricsOffsetMs -
              prefs.timingOffsetMs.toLong())
            .coerceAtLeast(0L)
        }
        .getOrDefault(0L)
    }
    effectivePositionMs = readPosition()
    if (!isPlaying) return@LaunchedEffect

    while (isActive) {
      withFrameNanos {
        effectivePositionMs = readPosition()
      }
    }
  }

  // Auto-hide controls gently during immersive playback.
  LaunchedEffect(showControls, controlTapToken, isPlaying, showSettings) {
    if (showControls && isPlaying && !showSettings) {
      delay(4_000L)
      showControls = false
    }
  }

  // Compute deterministic layout and cached TextLayoutResults outside onDraw.
  val fontFamily =
    remember(prefs.fontFamily) {
      when (prefs.fontFamily) {
        AppFont.OUTFIT.value -> OutfitFontFamily
        AppFont.PLUS_JAKARTA_SANS.value -> FontFamily(Font(R.font.plus_jakarta_sans))
        else -> FontFamily.Default
      }
    }
  val textStyle =
    remember(prefs.fontSizeSp, fontFamily) {
      TextStyle(
        fontSize = prefs.fontSizeSp.sp,
        fontFamily = fontFamily,
        fontWeight = FontWeight.Medium,
        color = Color.White,
        letterSpacing = 0.3.sp,
      )
    }
  val textMeasurer = rememberTextMeasurer(cacheSize = 512)
  val density = LocalDensity.current
  val systemBarPadding = WindowInsets.systemBars.asPaddingValues()

  val visibleCount =
    if (timeline.syncMode == ConstellationSyncMode.UNSYNCED) {
      manualPreviewCount.coerceIn(0, timeline.words.size)
    } else {
      ConstellationPlaybackSynchronizer.findVisibleWordCount(timeline.words, effectivePositionMs)
    }
  val effectiveRenderTimeMs =
    if (timeline.syncMode == ConstellationSyncMode.UNSYNCED) {
      // Keep unsynced manual preview words fully settled.
      timeline.words.getOrNull((visibleCount - 1).coerceAtLeast(0))?.startMs?.plus(2_000L) ?: 0L
    } else {
      effectivePositionMs
    }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(Color.Black)
        .clickable(
          indication = null,
          interactionSource = remember { MutableInteractionSource() },
        ) {
          showControls = !showControls
          controlTapToken++
        },
  ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val widthPx = with(density) { maxWidth.toPx() }
      val heightPx = with(density) { maxHeight.toPx() }
      val padLeftPx = with(density) { (20.dp + systemBarPadding.calculateLeftPadding(androidx.compose.ui.unit.LayoutDirection.Ltr)).toPx() }
      val padRightPx = with(density) { (20.dp + systemBarPadding.calculateRightPadding(androidx.compose.ui.unit.LayoutDirection.Ltr)).toPx() }
      val padTopPx = with(density) { (68.dp + systemBarPadding.calculateTopPadding()).toPx() }
      val padBottomPx = with(density) { (56.dp + systemBarPadding.calculateBottomPadding()).toPx() }
      val minSpacingPx = with(density) { prefs.minDistanceDp.dp.toPx() }

      val trackSeed =
        remember(trackId, prefs.resetOnTrackChange) {
          if (prefs.resetOnTrackChange) trackId.hashCode().toLong() * 2654435761L else 42L
        }

      val (textLayouts, nodes, connections) =
        remember(
          timeline.words,
          textStyle,
          widthPx,
          heightPx,
          padLeftPx,
          padRightPx,
          padTopPx,
          padBottomPx,
          minSpacingPx,
          prefs.positionRandomness,
          prefs.distribution,
          prefs.maxVisibleWords,
          trackSeed,
        ) {
          val layouts =
            timeline.words.map { word ->
              textMeasurer.measure(text = word.text, style = textStyle, maxLines = 1)
            }
          val sizes =
            layouts.map { layout ->
              layout.size.width.toFloat() to layout.size.height.toFloat()
            }
          val bounds =
            ConstellationLayoutEngine.CanvasBounds(
              widthPx = widthPx,
              heightPx = heightPx,
              padLeftPx = padLeftPx,
              padTopPx = padTopPx,
              padRightPx = padRightPx,
              padBottomPx = padBottomPx,
            )
          val computedNodes =
            ConstellationLayoutEngine.layout(
              words = timeline.words,
              sizes = sizes,
              bounds = bounds,
              prefs = prefs,
              minSpacingPx = minSpacingPx,
              trackSeed = trackSeed,
            )
          val computedConnections = ConstellationLayoutEngine.buildConnections(computedNodes)
          Triple(layouts, computedNodes, computedConnections)
        }

      ConstellationCanvas(
        nodes = nodes,
        connections = connections,
        textLayouts = textLayouts,
        visibleCount = visibleCount,
        effectivePositionMs = effectiveRenderTimeMs,
        prefs = prefs,
        modifier = Modifier.fillMaxSize(),
      )
    }

    // Minimal, unobtrusive fallback overlays when lyrics aren't synchronized/available.
    when (timeline.syncMode) {
      ConstellationSyncMode.LOADING -> {
        CenteredStatusMessage(text = "Listening for lyrics…")
      }
      ConstellationSyncMode.MISSING -> {
        CenteredStatusMessage(text = "No lyrics available for this track")
      }
      ConstellationSyncMode.UNSYNCED -> {
        AnimatedVisibility(
          visible = showControls,
          enter = fadeIn(),
          exit = fadeOut(),
          modifier =
            Modifier.align(Alignment.BottomCenter)
              .padding(
                bottom = systemBarPadding.calculateBottomPadding() + 72.dp,
                start = 24.dp,
                end = 24.dp,
              ),
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
              text = "Synced lyrics unavailable · Manual preview",
              style = MaterialTheme.typography.bodySmall,
              color = Color.White.copy(alpha = 0.55f),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              TextButton(
                onClick = { manualPreviewCount = (manualPreviewCount - 1).coerceAtLeast(1) },
              ) {
                Text("Previous", color = Color.White.copy(alpha = 0.8f))
              }
              TextButton(
                onClick = {
                  manualPreviewCount = (manualPreviewCount + 1).coerceAtMost(timeline.words.size)
                },
              ) {
                Text("Next word", color = Color.White)
              }
            }
          }
        }
      }
      ConstellationSyncMode.WORD_SYNCED,
      ConstellationSyncMode.LINE_ESTIMATED -> Unit
    }

    // Discreet top overlay: back, song metadata, settings.
    AnimatedVisibility(
      visible = showControls,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier.fillMaxWidth()
            .padding(
              top = systemBarPadding.calculateTopPadding() + 6.dp,
              start = 8.dp,
              end = 8.dp,
            ),
      ) {
        IconButton(onClick = { navController.popBackStack() }) {
          Icon(
            painter = painterResource(R.drawable.arrow_back),
            contentDescription = "Back",
            tint = Color.White.copy(alpha = 0.85f),
          )
        }

        Column(
          modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(
            text = mediaMetadata?.title.orEmpty(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = Color.White.copy(alpha = 0.86f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          val artistText = mediaMetadata?.artists?.joinToString { it.name }.orEmpty()
          if (artistText.isNotBlank()) {
            Text(
              text = artistText,
              style = MaterialTheme.typography.labelSmall,
              color = Color.White.copy(alpha = 0.48f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        IconButton(
          onClick = {
            showSettings = true
            controlTapToken++
          },
        ) {
          Icon(
            painter = painterResource(R.drawable.settings),
            contentDescription = "Constellation settings",
            tint = Color.White.copy(alpha = 0.78f),
          )
        }
      }
    }

    // Discreet bottom overlay: subtle play/pause & sync mode indicator.
    AnimatedVisibility(
      visible = showControls && playerConnection != null,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.align(Alignment.BottomCenter),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier =
          Modifier.padding(bottom = systemBarPadding.calculateBottomPadding() + 18.dp),
      ) {
        if (timeline.syncMode == ConstellationSyncMode.LINE_ESTIMATED) {
          Text(
            text = "Estimated word timing",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.38f),
          )
        } else if (timeline.syncMode == ConstellationSyncMode.WORD_SYNCED) {
          Text(
            text = "Word-synced",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.38f),
          )
        }
        Spacer(modifier = Modifier.width(2.dp))
        IconButton(
          onClick = {
            playerConnection?.togglePlayPause()
            controlTapToken++
          },
          modifier =
            Modifier.size(40.dp)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.10f)),
        ) {
          Icon(
            painter = painterResource(if (isPlaying) R.drawable.pause else R.drawable.play),
            contentDescription = if (isPlaying) "Pause" else "Play",
            tint = Color.White.copy(alpha = 0.9f),
            modifier = Modifier.size(20.dp),
          )
        }
      }
    }
  }

  if (showSettings) {
    ConstellationSettingsSheet(
      prefs = prefs,
      onUpdate = updatePrefs,
      onDismiss = { showSettings = false },
    )
  }
}

@Composable
private fun CenteredStatusMessage(text: String) {
  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier.fillMaxSize().padding(32.dp),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.bodyMedium,
      color = Color.White.copy(alpha = 0.45f),
      textAlign = TextAlign.Center,
    )
  }
}
