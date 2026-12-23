package echo.music.iad1tya.ui.screens.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.navigation.NavController
import echo.music.iad1tya.BuildConfig
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.R
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.Material3SettingsGroup
import echo.music.iad1tya.ui.component.Material3SettingsItem
import echo.music.iad1tya.ui.utils.backToMain

private const val NEKOBEAT_REPO_URL = "https://github.com/Vishvjeetdahiya/nekobeat"
private const val NEKOBEAT_DEVELOPER_NAME = "विश्वजीत दहिया"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutSettingsScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
) {
  val context = LocalContext.current
  val scrollState = rememberScrollState()

  val appIconBitmap =
    remember(context) {
      runCatching {
        context.packageManager.getApplicationIcon(context.packageName).toBitmap(width = 256, height = 256).asImageBitmap()
      }.getOrNull()
        ?: runCatching {
          context.assets.open("app_icons/png/plum-lavender.png").use { stream ->
            BitmapFactory.decodeStream(stream)?.asImageBitmap()
          }
        }.getOrNull()
    }

  val openRepository: () -> Unit = {
    try {
      val intent = Intent(Intent.ACTION_VIEW, Uri.parse(NEKOBEAT_REPO_URL))
      context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
      Toast.makeText(context, "No browser available to open link", Toast.LENGTH_SHORT).show()
    } catch (_: Exception) {
      Toast.makeText(context, "Unable to open repository link", Toast.LENGTH_SHORT).show()
    }
  }

  Column(
    modifier =
      Modifier.fillMaxSize()
        .windowInsetsPadding(
          LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal),
        )
        .verticalScroll(scrollState)
        .padding(horizontal = 16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Spacer(
      Modifier.windowInsetsPadding(
        LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Top),
      ),
    )

    Spacer(modifier = Modifier.height(28.dp))

    if (appIconBitmap != null) {
      Image(
        bitmap = appIconBitmap,
        contentDescription = "nekobeat icon",
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(96.dp).clip(RoundedCornerShape(24.dp)),
      )
    }

    Spacer(modifier = Modifier.height(16.dp))

    Text(
      text = "nekobeat",
      style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.onBackground,
    )

    Spacer(modifier = Modifier.height(4.dp))

    Text(
      text = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Spacer(modifier = Modifier.height(16.dp))

    Text(
      text =
        "A clean, customizable Android music player focused on smooth playback, synchronized lyrics, offline listening, and thoughtful design.",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    )

    Spacer(modifier = Modifier.height(28.dp))

    Material3SettingsGroup(
      scrollState = scrollState,
      items =
        listOf(
          Material3SettingsItem(
            icon = painterResource(R.drawable.info),
            title = { Text("GitHub Repository") },
            description = { Text("github.com/Vishvjeetdahiya/nekobeat") },
            onClick = openRepository,
          ),
          Material3SettingsItem(
            icon = painterResource(R.drawable.person),
            title = { Text("Developer") },
            description = { Text(NEKOBEAT_DEVELOPER_NAME) },
            onClick = openRepository,
          ),
        ),
    )

    Spacer(modifier = Modifier.height(40.dp))

    Column(
      modifier = Modifier.fillMaxWidth(),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Text(
        text = "made with \uD83D\uDC97",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
        textAlign = TextAlign.Center,
      )
    }

    Spacer(modifier = Modifier.height(48.dp))
    Spacer(
      Modifier.windowInsetsPadding(
        LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom),
      ),
    )
  }

  TopAppBar(
    title = { Text("About") },
    navigationIcon = {
      IconButton(
        onClick = { navController.navigateUp() },
        onLongClick = navController::backToMain,
      ) {
        Icon(painterResource(R.drawable.arrow_back), contentDescription = null)
      }
    },
    scrollBehavior = scrollBehavior,
  )
}
