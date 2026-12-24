package echo.music.iad1tya.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Message
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.datastore.preferences.core.edit
import androidx.navigation.NavController
import com.music.innertube.YouTube
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.AccountChannelHandleKey
import echo.music.iad1tya.constants.AccountEmailKey
import echo.music.iad1tya.constants.AccountNameKey
import echo.music.iad1tya.constants.DataSyncIdKey
import echo.music.iad1tya.constants.InnerTubeCookieKey
import echo.music.iad1tya.constants.SavedAccountsKey
import echo.music.iad1tya.constants.VisitorDataKey
import echo.music.iad1tya.models.AccountData
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.rememberPreference
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber

private val ALLOWED_LOGIN_HOSTS_REGEX =
  Regex(
    """(^|\.)(google|youtube|gstatic|googleusercontent|googleapis|googlevideo)\.[a-z.]+$|^g\.co$""",
    RegexOption.IGNORE_CASE,
  )

private fun isAllowedLoginHost(host: String): Boolean {
  if (host.isEmpty()) return false
  return ALLOWED_LOGIN_HOSTS_REGEX.containsMatchIn(host)
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class, DelicateCoroutinesApi::class)
@Composable
fun LoginScreen(navController: NavController) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val capturedVisitorData = remember { java.util.concurrent.atomic.AtomicReference("") }
  val capturedDataSyncId = remember { java.util.concurrent.atomic.AtomicReference("") }
  var innerTubeCookie by rememberPreference(InnerTubeCookieKey, "")
  var accountName by rememberPreference(AccountNameKey, "")
  var accountEmail by rememberPreference(AccountEmailKey, "")
  var accountChannelHandle by rememberPreference(AccountChannelHandleKey, "")
  var savedAccountsJson by rememberPreference(SavedAccountsKey, "[]")
  val hasCompletedLogin = remember { java.util.concurrent.atomic.AtomicBoolean(false) }

  var webViewRef by remember { mutableStateOf<WebView?>(null) }

  fun processSuccessfulAuth(capturedCookie: String) {
    if (!hasCompletedLogin.compareAndSet(false, true)) return
    val isOtherAccount = innerTubeCookie != capturedCookie
    val vData = capturedVisitorData.get()
    val dSyncId = capturedDataSyncId.get()

    coroutineScope.launch {
      // Persist directly to DataStore before leaving LoginScreen so Home/Account see SAPISID immediately.
      context.dataStore.edit { prefs ->
        prefs[InnerTubeCookieKey] = capturedCookie
        if (vData.isNotBlank()) prefs[VisitorDataKey] = vData
        if (dSyncId.isNotBlank()) prefs[DataSyncIdKey] = dSyncId
      }
      delay(300)

      YouTube.cookie = capturedCookie
      YouTube.dataSyncId = dSyncId.takeIf { it.isNotBlank() }
      YouTube.visitorData = vData.takeIf { it.isNotBlank() }

      Timber.d("Login: YouTube object initialized, validating...")

      YouTube.accountInfo()
        .onSuccess {
          accountName = it.name
          accountEmail = it.email.orEmpty()
          accountChannelHandle = it.channelHandle.orEmpty()

          val newAccount =
            AccountData(
              name = it.name,
              email = it.email.orEmpty(),
              channelHandle = it.channelHandle.orEmpty(),
              cookie = capturedCookie,
              visitorData = vData,
              dataSyncId = dSyncId,
              avatarUrl = it.thumbnailUrl.orEmpty(),
            )
          val accounts =
            try {
                Json.decodeFromString<List<AccountData>>(savedAccountsJson)
              } catch (e: Exception) {
                emptyList()
              }
              .toMutableList()
          accounts.removeAll { acc -> acc.name == newAccount.name }
          accounts.add(newAccount)
          savedAccountsJson = Json.encodeToString(accounts)

          Timber.d("Login: Successfully logged in as ${it.name}, navigating back...")

          webViewRef?.apply {
            stopLoading()
            clearHistory()
            clearCache(true)
            clearFormData()
          }

          android.widget.Toast.makeText(
              context,
              "Logged in as ${it.name}",
              android.widget.Toast.LENGTH_SHORT,
            )
            .show()

          if (!navController.navigateUp()) {
            navController.backToMain()
          }
        }
        .onFailure { error ->
          Timber.e(error, "Login: Authentication validation failed, saving fallback and returning")
          val fallbackName = if (isOtherAccount) "" else accountName
          val fallbackEmail = if (isOtherAccount) "" else accountEmail
          val fallbackHandle = if (isOtherAccount) "" else accountChannelHandle
          if (isOtherAccount) {
            context.dataStore.edit { prefs ->
              prefs.remove(AccountNameKey)
              prefs.remove(AccountEmailKey)
              prefs.remove(AccountChannelHandleKey)
            }
          }
          val newAccount =
            AccountData(
              name = fallbackName.ifBlank { "YouTube Music" },
              email = fallbackEmail,
              channelHandle = fallbackHandle,
              cookie = capturedCookie,
              visitorData = vData,
              dataSyncId = dSyncId,
              avatarUrl = "",
            )
          val accounts =
            try {
                Json.decodeFromString<List<AccountData>>(savedAccountsJson)
              } catch (e: Exception) {
                emptyList()
              }
              .toMutableList()
          accounts.removeAll { acc -> acc.cookie == capturedCookie }
          accounts.add(newAccount)
          savedAccountsJson = Json.encodeToString(accounts)

          webViewRef?.apply {
            stopLoading()
            clearHistory()
            clearCache(true)
            clearFormData()
          }

          if (!navController.navigateUp()) {
            navController.backToMain()
          }
        }
    }
  }

  AndroidView(
    modifier = Modifier.windowInsetsPadding(LocalPlayerAwareWindowInsets.current).fillMaxSize(),
    factory = { webViewContext ->
      WebView(webViewContext).apply {
        webViewClient =
          object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
              view: WebView,
              request: WebResourceRequest,
            ): Boolean {
              val url = request.url ?: return false
              val host = url.host?.lowercase().orEmpty()
              val scheme = url.scheme?.lowercase().orEmpty()

              if (scheme != "http" && scheme != "https") {
                try {
                  context.startActivity(Intent(Intent.ACTION_VIEW, url))
                } catch (e: Exception) {
                  Timber.w(e, "Cannot open scheme: $url")
                }
                return true
              }

              if (isAllowedLoginHost(host)) {
                return false
              }

              try {
                context.startActivity(Intent(Intent.ACTION_VIEW, url))
              } catch (e: Exception) {
                Timber.w(e, "Cannot open external URL: $url")
              }
              return true
            }

            override fun onPageFinished(view: WebView, url: String?) {
              if (url?.contains("youtube.com") == true) {
                evaluateJavascript(
                  "(function() { return (window.yt && window.yt.config_) ? (window.yt.config_.VISITOR_DATA || '') : ''; })();",
                ) { value ->
                  val unquoted = value?.removeSurrounding("\"")
                  if (!unquoted.isNullOrEmpty() && unquoted != "null") {
                    capturedVisitorData.set(unquoted)
                  }
                }
                evaluateJavascript(
                  "(function() { return (window.yt && window.yt.config_) ? (window.yt.config_.DATASYNC_ID || '') : ''; })();",
                ) { value ->
                  val unquoted = value?.removeSurrounding("\"")
                  if (!unquoted.isNullOrEmpty() && unquoted != "null") {
                    capturedDataSyncId.set(unquoted.substringBefore("||"))
                  }
                }
              }

              val musicCookie = CookieManager.getInstance().getCookie("https://music.youtube.com")
              val ytCookie = CookieManager.getInstance().getCookie("https://www.youtube.com")
              val currentCookie =
                if (!url.isNullOrEmpty()) CookieManager.getInstance().getCookie(url) else null
              val effectiveCookie =
                listOfNotNull(musicCookie, ytCookie, currentCookie)
                  .firstOrNull { it.contains("SAPISID=") }
                  ?: musicCookie
                  ?: currentCookie

              val isYouTubeHost =
                url?.startsWith("https://music.youtube.com") == true ||
                  url?.contains("youtube.com") == true
              val hasSapisid =
                effectiveCookie != null &&
                  "SAPISID" in com.music.innertube.utils.parseCookieString(effectiveCookie)

              if (isYouTubeHost && hasSapisid && !hasCompletedLogin.get()) {
                processSuccessfulAuth(effectiveCookie)
              }
            }
          }

        webChromeClient =
          object : WebChromeClient() {
            override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
              Timber.d(
                "Login WebView: ${consoleMessage?.message()} [${consoleMessage?.sourceId()}:${consoleMessage?.lineNumber()}]",
              )
              return super.onConsoleMessage(consoleMessage)
            }
          }

        settings.apply {
          javaScriptEnabled = true
          domStorageEnabled = true
          databaseEnabled = true
          javaScriptCanOpenWindowsAutomatically = false
          setSupportMultipleWindows(false)
          allowFileAccess = false
          allowContentAccess = false
          setSupportZoom(true)
          builtInZoomControls = true
          displayZoomControls = false
          mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW

          // Mask embedded WebView signature so Google 2FA and modern auth flows execute without
          // rejection
          val defaultUa = userAgentString ?: WebSettings.getDefaultUserAgent(context)
          userAgentString =
            defaultUa.replace("; wv", "").replace(Regex("Version/\\d+\\.\\d+\\s*"), "")
        }

        webViewRef = this

        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(this, true)
        cookieManager.removeAllCookies {
          cookieManager.flush()
          post {
            loadUrl("https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fmusic.youtube.com")
          }
        }
      }
    },
    onRelease = { view ->
      view.stopLoading()
      view.destroy()
      webViewRef = null
    },
  )

  TopAppBar(
    title = { Text(stringResource(R.string.login)) },
    navigationIcon = {
      IconButton(onClick = navController::navigateUp, onLongClick = navController::backToMain) {
        Icon(painterResource(R.drawable.arrow_back), contentDescription = null)
      }
    },
  )

  BackHandler(enabled = webViewRef?.canGoBack() == true) { webViewRef?.goBack() }
}
