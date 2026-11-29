package com.nanzbeatles.nanas.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.navigation.NavController
import com.nanzbeatles.nanas.LocalPlayerAwareWindowInsets
import com.nanzbeatles.nanas.LocalSyncUtils
import com.nanzbeatles.nanas.R
import com.nanzbeatles.nanas.spotify.SpotifyApiHolder
import com.nanzbeatles.nanas.spotify.SpotifyAuthHolder
import com.nanzbeatles.nanas.spotify.SpotifyAuthManager
import com.nanzbeatles.nanas.ui.component.IconButton
import com.nanzbeatles.nanas.ui.component.InfoLabel
import com.nanzbeatles.nanas.ui.component.SpotifyBrandGreen
import com.nanzbeatles.nanas.ui.component.TextFieldDialog
import com.nanzbeatles.nanas.ui.utils.backToMain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

private const val SPOTIFY_LOGIN_URL =
    "https://accounts.spotify.com/login?continue=https%3A%2F%2Fopen.spotify.com%2F"

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpotifyLoginScreen(
    navController: NavController,
) {
    val context = LocalContext.current
    val syncUtils = LocalSyncUtils.current
    val scope = rememberCoroutineScope()

    var webView: WebView? by remember { mutableStateOf(null) }
    var isVerifying by remember { mutableStateOf(false) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var pageErrorMessage by remember { mutableStateOf<String?>(null) }
    var showManualTokenDialog by remember { mutableStateOf(false) }
    val loginCompleted = remember { AtomicBoolean(false) }

    fun extractSpDcFromCookieManager(): String? {
        val cm = CookieManager.getInstance()
        cm.flush()
        val origins = listOf(
            "https://open.spotify.com",
            "https://accounts.spotify.com",
            "https://spotify.com",
        )
        for (origin in origins) {
            val raw = cm.getCookie(origin).orEmpty()
            if (raw.contains("sp_dc=")) {
                val extracted = SpotifyAuthManager.extractSpDcValue(raw)
                if (extracted.isNotBlank()) return extracted
            }
        }
        return null
    }

    fun completeSpotifyLogin(
        rawSpDc: String?,
        rawAccessToken: String?,
        rawClientToken: String?,
        expiryMs: Long?,
    ) {
        if (loginCompleted.get()) return
        val authManager = SpotifyAuthHolder.instance ?: return
        val apiClient = SpotifyApiHolder.instance ?: return

        val spDc = rawSpDc?.let { SpotifyAuthManager.extractSpDcValue(it) }.orEmpty()
            .ifBlank { extractSpDcFromCookieManager().orEmpty() }
        val token = rawAccessToken?.trim().orEmpty()
        if (spDc.isBlank() && token.isBlank()) return

        if (!loginCompleted.compareAndSet(false, true)) return
        isVerifying = true

        scope.launch(Dispatchers.IO) {
            authManager.saveSession(
                spDcCookie = spDc.takeIf { it.isNotBlank() },
                accessToken = token.takeIf { it.isNotBlank() },
                clientToken = rawClientToken?.takeIf { it.isNotBlank() },
                expiresAtMs = expiryMs?.takeIf { it > 0L },
            )

            val activeToken = token.takeIf { it.isNotBlank() }
                ?: authManager.ensureValidAccessToken(forceRefresh = true)

            val profile = if (!activeToken.isNullOrBlank()) {
                apiClient.getMe(explicitToken = activeToken)
            } else null

            if (profile != null || spDc.isNotBlank()) {
                authManager.saveSession(
                    spDcCookie = spDc.takeIf { it.isNotBlank() },
                    accessToken = activeToken,
                    clientToken = rawClientToken?.takeIf { it.isNotBlank() },
                    expiresAtMs = expiryMs,
                    userId = profile?.id,
                    displayName = profile?.displayName ?: "Akun Spotify",
                    email = profile?.email,
                    imageUrl = profile?.imageUrl,
                )
                // Immediately pull playlists, liked songs, artists & albums from Spotify
                syncUtils.performFullSync()

                withContext(Dispatchers.Main) {
                    isVerifying = false
                    Toast.makeText(
                        context,
                        "Terhubung ke Spotify (${profile?.displayName ?: "Berhasil"})",
                        Toast.LENGTH_SHORT
                    ).show()
                    navController.navigateUp()
                }
            } else {
                loginCompleted.set(false)
                withContext(Dispatchers.Main) {
                    isVerifying = false
                    Toast.makeText(
                        context,
                        "Gagal memverifikasi sesi Spotify. Coba muat ulang atau masukkan cookie sp_dc.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    if (showManualTokenDialog) {
        TextFieldDialog(
            title = { Text("Login Manual Spotify (sp_dc)") },
            initialTextFieldValue = TextFieldValue(""),
            onDone = { input ->
                showManualTokenDialog = false
                val cleaned = input.trim()
                if (cleaned.startsWith("BQ")) {
                    completeSpotifyLogin(null, cleaned, null, System.currentTimeMillis() + 3_300_000L)
                } else {
                    completeSpotifyLogin(cleaned, null, null, null)
                }
            },
            onDismiss = { showManualTokenDialog = false },
            singleLine = false,
            maxLines = 8,
            isInputValid = { it.isNotBlank() && it.trim().length >= 20 },
            extraContent = {
                InfoLabel(
                    text = "Tempel nilai cookie sp_dc dari open.spotify.com atau Bearer access token Spotify."
                )
            }
        )
    }

    val captureJs = remember {
        """
        (function() {
            if (window.__BeatlesSpotifyHooked) return;
            window.__BeatlesSpotifyHooked = true;
            var lastClientToken = "";

            function reportToken(token, expiry) {
                try {
                    if (token && token.length > 30 && window.SpotifyAuthBridge) {
                        window.SpotifyAuthBridge.onTokenCaptured(token, lastClientToken, expiry || 0);
                    }
                } catch (e) {}
            }

            // 1. Check SSR <script id="session">
            function checkSessionTag() {
                try {
                    var el = document.getElementById("session");
                    if (el && el.textContent) {
                        var data = JSON.parse(el.textContent);
                        if (data && data.accessToken && !data.isAnonymous) {
                            reportToken(data.accessToken, data.accessTokenExpirationTimestampMs || 0);
                            return true;
                        }
                    }
                } catch (e) {}
                return false;
            }
            checkSessionTag();

            // 2. Hook fetch to capture live Bearer + client-token headers used by open.spotify.com
            var origFetch = window.fetch;
            if (origFetch) {
                window.fetch = function(input, init) {
                    try {
                        var headers = init && init.headers;
                        if (headers) {
                            if (typeof headers.get === 'function') {
                                var ct = headers.get('client-token');
                                if (ct) lastClientToken = ct;
                                var auth = headers.get('authorization') || headers.get('Authorization');
                                if (auth && auth.indexOf('Bearer ') === 0) {
                                    reportToken(auth.substring(7), Date.now() + 3300000);
                                }
                            } else {
                                if (headers['client-token']) lastClientToken = headers['client-token'];
                                var auth2 = headers['authorization'] || headers['Authorization'];
                                if (auth2 && auth2.indexOf('Bearer ') === 0) {
                                    reportToken(auth2.substring(7), Date.now() + 3300000);
                                }
                            }
                        }
                    } catch (e) {}
                    return origFetch.apply(this, arguments);
                };
            }

            // 3. Hook XMLHttpRequest headers
            var origSetHeader = XMLHttpRequest.prototype.setRequestHeader;
            if (origSetHeader) {
                XMLHttpRequest.prototype.setRequestHeader = function(name, value) {
                    try {
                        var lower = (name || "").toLowerCase();
                        if (lower === 'client-token' && value) lastClientToken = value;
                        if (lower === 'authorization' && value && value.indexOf('Bearer ') === 0) {
                            reportToken(value.substring(7), Date.now() + 3300000);
                        }
                    } catch (e) {}
                    return origSetHeader.apply(this, arguments);
                };
            }
        })();
        """.trimIndent()
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                webView?.stopLoading()
                webView?.destroy()
            }
            webView = null
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Masuk Spotify",
                        fontWeight = FontWeight.Bold,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = navController::navigateUp,
                        onLongClick = navController::backToMain,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.arrow_back),
                            contentDescription = "Kembali",
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            pageErrorMessage = null
                            val wv = webView
                            if (wv != null) {
                                if (wv.url.isNullOrBlank() || wv.url == "about:blank") {
                                    wv.loadUrl(SPOTIFY_LOGIN_URL)
                                } else {
                                    wv.reload()
                                }
                            }
                        },
                        onLongClick = {
                            pageErrorMessage = null
                            webView?.loadUrl(SPOTIFY_LOGIN_URL)
                        },
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.sync),
                            contentDescription = "Muat ulang",
                        )
                    }
                    TextButton(
                        onClick = { showManualTokenDialog = true },
                        modifier = Modifier.testTag("spotify_manual_token_button"),
                    ) {
                        Text("Token", color = SpotifyBrandGreen, fontWeight = FontWeight.SemiBold)
                    }
                },
            )
        },
        contentWindowInsets = LocalPlayerAwareWindowInsets.current.only(
            WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
        ),
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        // Opaque dark Spotify canvas so there's never a transparent compositor glitch
                        setBackgroundColor(AndroidColor.parseColor("#121212"))

                        val cm = CookieManager.getInstance()
                        cm.setAcceptCookie(true)
                        cm.setAcceptThirdPartyCookies(this, true)

                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            databaseEnabled = true
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            javaScriptCanOpenWindowsAutomatically = true
                            setSupportMultipleWindows(false)
                            setSupportZoom(true)
                            builtInZoomControls = true
                            displayZoomControls = false
                            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            // Keep native Android Chrome UA (only strip "; wv" token so Google/Spotify login doesn't block WebView)
                            val defaultUa = userAgentString.orEmpty()
                            if (defaultUa.isNotBlank()) {
                                userAgentString = defaultUa
                                    .replace("; wv)", ")")
                                    .replace("Version/4.0 ", "")
                            }
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                loadProgress = newProgress
                            }
                        }

                        fun checkAndCaptureSession(view: WebView, currentUrl: String?) {
                            val safeUrl = currentUrl.orEmpty()
                            val spDc = extractSpDcFromCookieManager()

                            if (safeUrl.startsWith("https://open.spotify.com")) {
                                view.evaluateJavascript(captureJs, null)
                                if (!spDc.isNullOrBlank()) {
                                    view.postDelayed({
                                        if (!loginCompleted.get()) {
                                            val latestSpDc = extractSpDcFromCookieManager()
                                            if (!latestSpDc.isNullOrBlank()) {
                                                completeSpotifyLogin(latestSpDc, null, null, null)
                                            }
                                        }
                                    }, 2000L)
                                }
                            } else if (
                                !spDc.isNullOrBlank() &&
                                (safeUrl.contains("accounts.spotify.com") && safeUrl.contains("/status"))
                            ) {
                                // Spotify sometimes lands on /status after login; redirect to open.spotify.com
                                // or complete directly with sp_dc cookie
                                view.loadUrl("https://open.spotify.com/")
                                view.postDelayed({
                                    if (!loginCompleted.get()) {
                                        completeSpotifyLogin(spDc, null, null, null)
                                    }
                                }, 2500L)
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                val url = request?.url?.toString().orEmpty()
                                // Keep authentication strictly inside the in-app WebView; block native app intents
                                if (url.startsWith("spotify:") ||
                                    url.startsWith("intent:") ||
                                    url.startsWith("market:")
                                ) {
                                    // If open.spotify.com tries to bounce to native app after login, check cookie
                                    val spDc = extractSpDcFromCookieManager()
                                    if (!spDc.isNullOrBlank()) {
                                        completeSpotifyLogin(spDc, null, null, null)
                                    }
                                    return true
                                }
                                return false
                            }

                            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                                pageErrorMessage = null
                                checkAndCaptureSession(view, url)
                            }

                            override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                                super.doUpdateVisitedHistory(view, url, isReload)
                                checkAndCaptureSession(view, url)
                            }

                            override fun onPageFinished(view: WebView, url: String?) {
                                loadProgress = 100
                                checkAndCaptureSession(view, url)
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?,
                            ) {
                                if (request?.isForMainFrame == true) {
                                    val desc = error?.description?.toString().orEmpty()
                                    if (desc.isNotBlank() && !desc.contains("ERR_ABORTED", ignoreCase = true)) {
                                        pageErrorMessage = "Halaman login Spotify gagal dimuat ($desc)."
                                    }
                                }
                            }
                        }

                        addJavascriptInterface(
                            object {
                                @JavascriptInterface
                                fun onTokenCaptured(token: String?, clientToken: String?, expiryMs: Long) {
                                    val spDc = extractSpDcFromCookieManager()
                                    if (!token.isNullOrBlank()) {
                                        completeSpotifyLogin(
                                            rawSpDc = spDc,
                                            rawAccessToken = token,
                                            rawClientToken = clientToken,
                                            expiryMs = if (expiryMs > 0L) expiryMs else System.currentTimeMillis() + 3_300_000L,
                                        )
                                    }
                                }
                            },
                            "SpotifyAuthBridge",
                        )

                        webView = this
                        loadUrl(SPOTIFY_LOGIN_URL)
                    }
                }
            )

            // Visible loading bar while WebView loads Spotify login
            if (loadProgress in 1..99) {
                LinearProgressIndicator(
                    progress = { loadProgress / 100f },
                    color = SpotifyBrandGreen,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .align(Alignment.TopCenter),
                )
            } else if (loadProgress == 0 && pageErrorMessage == null) {
                LinearProgressIndicator(
                    color = SpotifyBrandGreen,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .align(Alignment.TopCenter),
                )
            }

            // Friendly error recovery overlay if network/page fails
            pageErrorMessage?.let { errorText ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Gagal Membuka Login Spotify",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = errorText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = {
                                    pageErrorMessage = null
                                    webView?.loadUrl(SPOTIFY_LOGIN_URL)
                                },
                                modifier = Modifier.testTag("spotify_login_retry_button"),
                            ) {
                                Text("Coba Lagi")
                            }
                            OutlinedButton(
                                onClick = { showManualTokenDialog = true },
                                modifier = Modifier.testTag("spotify_login_fallback_token_button"),
                            ) {
                                Text("Pakai Token")
                            }
                        }
                    }
                }
            }

            if (isVerifying) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 22.dp, vertical = 16.dp)
                    ) {
                        CircularProgressIndicator(
                            color = SpotifyBrandGreen,
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.5.dp,
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = "Menyinkronkan akun Spotify...",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }

    BackHandler(enabled = webView?.canGoBack() == true) {
        webView?.goBack()
    }
}
