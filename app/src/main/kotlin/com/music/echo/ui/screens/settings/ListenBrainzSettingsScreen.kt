package echo.music.iad1tya.ui.screens.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavController
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.ListenBrainzApiUrlKey
import echo.music.iad1tya.constants.ListenBrainzEnabledKey
import echo.music.iad1tya.constants.ListenBrainzSendNowPlayingKey
import echo.music.iad1tya.constants.ListenBrainzTokenKey
import echo.music.iad1tya.constants.ListenBrainzUsernameKey
import echo.music.iad1tya.constants.ScrobbleDelayPercentKey
import echo.music.iad1tya.constants.ScrobbleDelaySecondsKey
import echo.music.iad1tya.constants.ScrobbleMinSongDurationKey
import echo.music.iad1tya.ui.component.DefaultDialog
import echo.music.iad1tya.ui.component.EchoSwitch
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.Material3SettingsGroup
import echo.music.iad1tya.ui.component.Material3SettingsItem
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.utils.lastfm.LastFM
import echo.music.iad1tya.utils.makeTimeString
import echo.music.iad1tya.utils.rememberPreference
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private const val LISTENBRAINZ_SETTINGS_URL = "https://listenbrainz.org/settings/"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListenBrainzSettingsScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var token by rememberPreference(ListenBrainzTokenKey, defaultValue = "")
  var username by rememberPreference(ListenBrainzUsernameKey, defaultValue = "")
  val (apiUrl, onApiUrlChange) =
    rememberPreference(ListenBrainzApiUrlKey, defaultValue = ListenBrainzManager.DEFAULT_API_URL)
  val (enabled, onEnabledChange) = rememberPreference(ListenBrainzEnabledKey, defaultValue = false)
  val (sendNowPlaying, onSendNowPlayingChange) =
    rememberPreference(ListenBrainzSendNowPlayingKey, defaultValue = true)

  val (scrobbleDelayPercent, onScrobbleDelayPercentChange) =
    rememberPreference(
      ScrobbleDelayPercentKey,
      defaultValue = LastFM.DEFAULT_SCROBBLE_DELAY_PERCENT,
    )
  val (minTrackDuration, onMinTrackDurationChange) =
    rememberPreference(
      ScrobbleMinSongDurationKey,
      defaultValue = LastFM.DEFAULT_SCROBBLE_MIN_SONG_DURATION,
    )
  val (scrobbleDelaySeconds, onScrobbleDelaySecondsChange) =
    rememberPreference(
      ScrobbleDelaySecondsKey,
      defaultValue = LastFM.DEFAULT_SCROBBLE_DELAY_SECONDS,
    )

  val lastStatus by ListenBrainzManager.lastStatusFlow.collectAsState()
  val isLoggedIn = remember(token) { token.isNotBlank() }

  var showLoginDialog by rememberSaveable { mutableStateOf(false) }
  var isLoggingIn by rememberSaveable { mutableStateOf(false) }
  var loginError by rememberSaveable { mutableStateOf<String?>(null) }

  var showServerDialog by rememberSaveable { mutableStateOf(false) }
  var showMinTrackDurationDialog by rememberSaveable { mutableStateOf(false) }
  var showScrobbleDelayPercentDialog by rememberSaveable { mutableStateOf(false) }
  var showScrobbleDelaySecondsDialog by rememberSaveable { mutableStateOf(false) }

  val openUrl: (String) -> Unit = { url ->
    try {
      context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: ActivityNotFoundException) {
      Toast.makeText(context, "No browser available to open link", Toast.LENGTH_SHORT).show()
    }
  }

  if (showLoginDialog) {
    var tempToken by rememberSaveable { mutableStateOf(token) }
    var tempUrl by rememberSaveable { mutableStateOf(apiUrl) }

    AlertDialog(
      properties = DialogProperties(usePlatformDefaultWidth = false),
      onDismissRequest = {
        if (!isLoggingIn) {
          showLoginDialog = false
          loginError = null
        }
      },
      title = { Text("Connect ListenBrainz") },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = "Paste your user token from listenbrainz.org/settings.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = tempToken,
            onValueChange = {
              tempToken = it
              loginError = null
            },
            label = { Text("User token") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            enabled = !isLoggingIn,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = tempUrl,
            onValueChange = {
              tempUrl = it
              loginError = null
            },
            label = { Text("Server URL") },
            placeholder = { Text(ListenBrainzManager.DEFAULT_API_URL) },
            singleLine = true,
            enabled = !isLoggingIn,
            modifier = Modifier.fillMaxWidth(),
          )
          TextButton(
            onClick = { openUrl(LISTENBRAINZ_SETTINGS_URL) },
            enabled = !isLoggingIn,
          ) {
            Text("Get user token at listenbrainz.org")
          }
          loginError?.let { error ->
            Text(
              text = error,
              color = MaterialTheme.colorScheme.error,
              style = MaterialTheme.typography.bodySmall,
            )
          }
          if (isLoggingIn) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.Center,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              CircularProgressIndicator(modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.size(8.dp))
              Text(
                text = "Verifying token...",
                style = MaterialTheme.typography.bodySmall,
              )
            }
          }
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            val cleanedToken = tempToken.trim()
            val cleanedUrl = ListenBrainzManager.normalizeApiUrl(tempUrl)
            if (cleanedToken.isBlank()) {
              loginError = "Please enter your ListenBrainz user token"
              return@TextButton
            }
            if (!cleanedUrl.startsWith("https://") && !cleanedUrl.startsWith("http://")) {
              loginError = "Server URL must start with https:// or http://"
              return@TextButton
            }
            isLoggingIn = true
            loginError = null
            scope.launch {
              when (val result = ListenBrainzManager.validateToken(cleanedToken, cleanedUrl)) {
                is ListenBrainzTokenResult.Valid -> {
                  token = cleanedToken
                  username = result.username
                  onApiUrlChange(cleanedUrl)
                  onEnabledChange(true)
                  isLoggingIn = false
                  showLoginDialog = false
                }
                is ListenBrainzTokenResult.Invalid -> {
                  isLoggingIn = false
                  loginError = result.message
                }
                is ListenBrainzTokenResult.Error -> {
                  isLoggingIn = false
                  loginError = result.message
                }
              }
            }
          },
          enabled = !isLoggingIn,
        ) {
          Text(stringResource(R.string.login))
        }
      },
      dismissButton = {
        TextButton(
          onClick = {
            if (!isLoggingIn) {
              showLoginDialog = false
              loginError = null
            }
          },
          enabled = !isLoggingIn,
        ) {
          Text(stringResource(R.string.cancel))
        }
      },
    )
  }

  if (showServerDialog) {
    var tempUrl by rememberSaveable { mutableStateOf(apiUrl) }
    AlertDialog(
      onDismissRequest = { showServerDialog = false },
      title = { Text("Custom server URL") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Use the official ListenBrainz API or a compatible self-hosted server.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = tempUrl,
            onValueChange = { tempUrl = it },
            singleLine = true,
            label = { Text("API base URL") },
            placeholder = { Text(ListenBrainzManager.DEFAULT_API_URL) },
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            onApiUrlChange(ListenBrainzManager.normalizeApiUrl(tempUrl))
            showServerDialog = false
          },
        ) {
          Text(stringResource(android.R.string.ok))
        }
      },
      dismissButton = {
        Row {
          TextButton(onClick = { tempUrl = ListenBrainzManager.DEFAULT_API_URL }) {
            Text(stringResource(R.string.reset))
          }
          TextButton(onClick = { showServerDialog = false }) {
            Text(stringResource(android.R.string.cancel))
          }
        }
      },
    )
  }

  if (showMinTrackDurationDialog) {
    var tempMinTrackDuration by remember { mutableIntStateOf(minTrackDuration) }
    DefaultDialog(
      onDismiss = { showMinTrackDurationDialog = false },
      buttons = {
        TextButton(onClick = { tempMinTrackDuration = LastFM.DEFAULT_SCROBBLE_MIN_SONG_DURATION }) {
          Text(stringResource(R.string.reset))
        }
        Spacer(modifier = Modifier.weight(1f))
        TextButton(onClick = { showMinTrackDurationDialog = false }) {
          Text(stringResource(android.R.string.cancel))
        }
        TextButton(
          onClick = {
            onMinTrackDurationChange(tempMinTrackDuration)
            showMinTrackDurationDialog = false
          },
        ) {
          Text(stringResource(android.R.string.ok))
        }
      },
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(16.dp),
      ) {
        Text(
          text = stringResource(R.string.scrobble_min_track_duration),
          style = MaterialTheme.typography.headlineSmall,
          modifier = Modifier.padding(bottom = 16.dp),
        )
        Text(
          text = makeTimeString((tempMinTrackDuration * 1000).toLong()),
          style = MaterialTheme.typography.bodyLarge,
          modifier = Modifier.padding(bottom = 16.dp),
        )
        Slider(
          value = tempMinTrackDuration.toFloat(),
          onValueChange = { tempMinTrackDuration = it.toInt() },
          valueRange = 10f..60f,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }
  }

  if (showScrobbleDelayPercentDialog) {
    var tempScrobbleDelayPercent by remember { mutableFloatStateOf(scrobbleDelayPercent) }
    DefaultDialog(
      onDismiss = { showScrobbleDelayPercentDialog = false },
      buttons = {
        TextButton(onClick = { tempScrobbleDelayPercent = LastFM.DEFAULT_SCROBBLE_DELAY_PERCENT }) {
          Text(stringResource(R.string.reset))
        }
        Spacer(modifier = Modifier.weight(1f))
        TextButton(onClick = { showScrobbleDelayPercentDialog = false }) {
          Text(stringResource(android.R.string.cancel))
        }
        TextButton(
          onClick = {
            onScrobbleDelayPercentChange(tempScrobbleDelayPercent)
            showScrobbleDelayPercentDialog = false
          },
        ) {
          Text(stringResource(android.R.string.ok))
        }
      },
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(16.dp),
      ) {
        Text(
          text = stringResource(R.string.scrobble_delay_percent),
          style = MaterialTheme.typography.headlineSmall,
          modifier = Modifier.padding(bottom = 16.dp),
        )
        Text(
          text =
            stringResource(
              R.string.sensitivity_percentage,
              (tempScrobbleDelayPercent * 100).roundToInt(),
            ),
          style = MaterialTheme.typography.bodyLarge,
          modifier = Modifier.padding(bottom = 16.dp),
        )
        Slider(
          value = tempScrobbleDelayPercent,
          onValueChange = { tempScrobbleDelayPercent = it },
          valueRange = 0.3f..0.95f,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }
  }

  if (showScrobbleDelaySecondsDialog) {
    var tempScrobbleDelaySeconds by remember { mutableIntStateOf(scrobbleDelaySeconds) }
    DefaultDialog(
      onDismiss = { showScrobbleDelaySecondsDialog = false },
      buttons = {
        TextButton(onClick = { tempScrobbleDelaySeconds = LastFM.DEFAULT_SCROBBLE_DELAY_SECONDS }) {
          Text(stringResource(R.string.reset))
        }
        Spacer(modifier = Modifier.weight(1f))
        TextButton(onClick = { showScrobbleDelaySecondsDialog = false }) {
          Text(stringResource(android.R.string.cancel))
        }
        TextButton(
          onClick = {
            onScrobbleDelaySecondsChange(tempScrobbleDelaySeconds)
            showScrobbleDelaySecondsDialog = false
          },
        ) {
          Text(stringResource(android.R.string.ok))
        }
      },
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(16.dp),
      ) {
        Text(
          text = stringResource(R.string.scrobble_delay_minutes),
          style = MaterialTheme.typography.headlineSmall,
          modifier = Modifier.padding(bottom = 16.dp),
        )
        Text(
          text = makeTimeString((tempScrobbleDelaySeconds * 1000).toLong()),
          style = MaterialTheme.typography.bodyLarge,
          modifier = Modifier.padding(bottom = 16.dp),
        )
        Slider(
          value = tempScrobbleDelaySeconds.toFloat(),
          onValueChange = { tempScrobbleDelaySeconds = it.toInt() },
          valueRange = 30f..360f,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }
  }

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.surface,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    topBar = {
      TopAppBar(
        title = { Text("ListenBrainz Integration") },
        navigationIcon = {
          IconButton(
            onClick = navController::navigateUp,
            onLongClick = navController::backToMain,
          ) {
            Icon(painterResource(R.drawable.arrow_back), contentDescription = null)
          }
        },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
          ),
        scrollBehavior = scrollBehavior,
      )
    },
  ) { innerPadding ->
    Column(
      modifier =
        Modifier.padding(innerPadding)
          .windowInsetsPadding(
            LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal),
          )
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp)
          .padding(
            bottom = WindowInsets.systemBars.asPaddingValues().calculateBottomPadding() + 32.dp,
          ),
    ) {
      Spacer(modifier = Modifier.height(16.dp))

      Material3SettingsGroup(
        title = stringResource(R.string.account),
        items =
          listOf(
            Material3SettingsItem(
              title = {
                Text(
                  text =
                    if (isLoggedIn) username.ifBlank { "ListenBrainz user" }
                    else stringResource(R.string.not_logged_in),
                  modifier = Modifier.alpha(if (isLoggedIn) 1f else 0.5f),
                )
              },
              description =
                if (isLoggedIn) {
                  { Text(ListenBrainzManager.normalizeApiUrl(apiUrl).removePrefix("https://").removePrefix("http://")) }
                } else null,
              trailingContent = {
                if (isLoggedIn) {
                  OutlinedButton(
                    onClick = {
                      token = ""
                      username = ""
                      onEnabledChange(false)
                    },
                  ) {
                    Text(stringResource(R.string.action_logout))
                  }
                } else {
                  OutlinedButton(onClick = { showLoginDialog = true }) {
                    Text(stringResource(R.string.action_login))
                  }
                }
              },
              icon = painterResource(R.drawable.history),
            ),
          ),
      )

      Spacer(modifier = Modifier.height(24.dp))

      Material3SettingsGroup(
        title = stringResource(R.string.options),
        items =
          listOf(
            Material3SettingsItem(
              title = { Text(stringResource(R.string.enable_scrobbling)) },
              description = { Text(stringResource(R.string.enable_scrobbling_desc)) },
              trailingContent = {
                EchoSwitch(
                  checked = enabled,
                  onCheckedChange = onEnabledChange,
                  enabled = isLoggedIn,
                  thumbContent = {
                    Icon(
                      painter = painterResource(if (enabled) R.drawable.check else R.drawable.close),
                      contentDescription = null,
                      modifier = Modifier.size(SwitchDefaults.IconSize),
                    )
                  },
                )
              },
              enabled = isLoggedIn,
              icon = painterResource(R.drawable.queue_music),
            ),
            Material3SettingsItem(
              title = { Text(stringResource(R.string.lastfm_now_playing)) },
              description = { Text("Send currently playing track to ListenBrainz") },
              trailingContent = {
                EchoSwitch(
                  checked = sendNowPlaying,
                  onCheckedChange = onSendNowPlayingChange,
                  enabled = isLoggedIn && enabled,
                  thumbContent = {
                    Icon(
                      painter =
                        painterResource(
                          if (sendNowPlaying) R.drawable.check else R.drawable.close,
                        ),
                      contentDescription = null,
                      modifier = Modifier.size(SwitchDefaults.IconSize),
                    )
                  },
                )
              },
              enabled = isLoggedIn && enabled,
              icon = painterResource(R.drawable.play),
            ),
            Material3SettingsItem(
              title = { Text("Custom server URL") },
              description = { Text(ListenBrainzManager.normalizeApiUrl(apiUrl)) },
              onClick = { showServerDialog = true },
              icon = painterResource(R.drawable.language),
            ),
          ),
      )

      Spacer(modifier = Modifier.height(24.dp))

      Material3SettingsGroup(
        title = stringResource(R.string.scrobbling_configuration),
        items =
          listOf(
            Material3SettingsItem(
              title = { Text(stringResource(R.string.scrobble_min_track_duration)) },
              description = { Text(makeTimeString((minTrackDuration * 1000).toLong())) },
              onClick = { showMinTrackDurationDialog = true },
              icon = painterResource(R.drawable.timer),
            ),
            Material3SettingsItem(
              title = { Text(stringResource(R.string.scrobble_delay_percent)) },
              description = {
                Text(
                  stringResource(
                    R.string.sensitivity_percentage,
                    (scrobbleDelayPercent * 100).roundToInt(),
                  ),
                )
              },
              onClick = { showScrobbleDelayPercentDialog = true },
              icon = painterResource(R.drawable.timer),
            ),
            Material3SettingsItem(
              title = { Text(stringResource(R.string.scrobble_delay_minutes)) },
              description = { Text(makeTimeString((scrobbleDelaySeconds * 1000).toLong())) },
              onClick = { showScrobbleDelaySecondsDialog = true },
              icon = painterResource(R.drawable.timer),
            ),
          ),
      )

      Spacer(modifier = Modifier.height(24.dp))

      Material3SettingsGroup(
        title = "Activity",
        items =
          buildList {
            add(
              Material3SettingsItem(
                icon = painterResource(R.drawable.info),
                title = {
                  Text(
                    lastStatus?.let {
                      if (it.success) {
                        if (it.listenType == "playing_now") "Now playing sent" else "Last listen submitted"
                      } else {
                        "Last submission failed"
                      }
                    } ?: "No listens submitted yet",
                  )
                },
                description = {
                  Text(
                    lastStatus?.let { status ->
                      val time =
                        DateFormat.getTimeInstance(DateFormat.SHORT)
                          .format(Date(status.timestampMs))
                      val trackLine =
                        if (status.artist.isNotBlank()) "${status.title} • ${status.artist}"
                        else status.title
                      if (status.success) "$trackLine ($time)"
                      else "$trackLine • ${status.errorMessage ?: "Error"} ($time)"
                    } ?: "Play a song while connected to see live submission status",
                  )
                },
              ),
            )
            if (isLoggedIn && username.isNotBlank()) {
              add(
                Material3SettingsItem(
                  icon = painterResource(R.drawable.person),
                  title = { Text("Open profile") },
                  description = { Text("listenbrainz.org/user/$username") },
                  onClick = { openUrl("https://listenbrainz.org/user/$username/") },
                ),
              )
            }
          },
      )
    }
  }
}
