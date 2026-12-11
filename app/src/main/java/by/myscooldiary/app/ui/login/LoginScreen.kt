package by.myscooldiary.app.ui.login

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import by.myscooldiary.app.R
import by.myscooldiary.app.data.AuthSession
import by.myscooldiary.app.data.StoredCredentials
import by.myscooldiary.app.util.SessionParser
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json

@Composable
fun LoginScreen(
    onLoggedIn: (AuthSession, String?, StoredCredentials?) -> Unit,
) {
    var showWeb by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier.size(192.dp),
        )
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.login_title), style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.login_subtitle),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.login_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(32.dp))
        Button(
            onClick = { showWeb = true },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp),
        ) {
            Text(stringResource(R.string.login_button))
        }
    }

    if (showWeb) {
        WebLoginDialog(
            rememberCredentials = true,
            onDismiss = { showWeb = false },
            onSuccess = { session, activeChildId, credentials ->
                showWeb = false
                onLoggedIn(session, activeChildId, credentials)
            },
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WebLoginDialog(
    rememberCredentials: Boolean,
    onDismiss: () -> Unit,
    onSuccess: (AuthSession, String?, StoredCredentials?) -> Unit,
) {
    val context = LocalContext.current
    val webView = remember { WebView(context) }
    var captured by remember { mutableStateOf(false) }
    var activeChildId by remember { mutableStateOf<String?>(null) }
    var session by remember { mutableStateOf<AuthSession?>(null) }
    var capturedCredentials by remember { mutableStateOf<StoredCredentials?>(null) }

    DisposableEffect(webView) {
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.settings.loadWithOverviewMode = true
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                // Scale the web form down to 85% (minus 15%) on every page.
                view?.evaluateJavascript(
                    "(function(){document.documentElement.style.zoom='0.85';})()",
                    null,
                )
            }
        }
        // Never reuse an old web session: otherwise the first poll can pick
        // up a stale token before the user has actually signed in.
        runCatching {
            CookieManager.getInstance().removeAllCookies(null)
            WebStorage.getInstance().deleteAllData()
        }
        webView.loadUrl("https://diary.e-schools.by/")
        onDispose {
            webView.stopLoading()
            webView.destroy()
        }
    }

    BackHandler {
        if (webView.canGoBack()) webView.goBack() else onDismiss()
    }

    androidx.compose.runtime.LaunchedEffect(webView) {
        while (isActive && session == null) {
            delay(500)
            val credentials = runCatching { readCredentials(webView) }.getOrNull()
            if (credentials != null) capturedCredentials = credentials
            val raw = runCatching { readSession(webView) }.getOrNull() ?: continue
            val parsed = SessionParser.parse(raw) ?: continue
            session = parsed.first
            activeChildId = parsed.second
            captured = true
            onSuccess(
                parsed.first,
                parsed.second,
                if (rememberCredentials) capturedCredentials else null,
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        ) {
            TopAppBar(
                title = { Text(stringResource(R.string.login_web_title)) },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cancel))
                    }
                },
            )
            androidx.compose.ui.viewinterop.AndroidView(
                factory = { webView },
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
            if (captured) {
                Text(
                    stringResource(R.string.login_closing),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
    }
}

/**
 * Reads the credentials the user typed into the website form. No selectors are
 * hard-coded: it looks for a visible password field and the nearest text field
 * in the same form. Returns null until both values are present.
 */
private suspend fun readCredentials(webView: WebView): StoredCredentials? = withTimeout(1_000L) {
    kotlinx.coroutines.suspendCancellableCoroutine { cont ->
        val script = """
            (function(){
              try {
                var sep = String.fromCharCode(1);
                var inputs = Array.prototype.slice.call(document.querySelectorAll('input'));
                var visible = function(e){
                  var r = e.getBoundingClientRect();
                  return r.width > 0 && r.height > 0 && !e.disabled;
                };
                var pw = inputs.filter(function(e){
                  return ((e.type || '').toLowerCase() === 'password') && visible(e) && e.value;
                })[0];
                if (!pw) return '';
                var form = pw.form || pw.closest('form') || document;
                var texts = Array.prototype.slice.call(form.querySelectorAll('input')).filter(function(e){
                  return visible(e) && (e.type || '').toLowerCase() !== 'password' &&
                         e.value && e.value.trim();
                });
                var pattern = /login|user|email|phone|tel|username|логин|почта|телефон/i;
                var field = texts.filter(function(e){
                  return pattern.test(((e.name || '') + ' ' + (e.id || '') + ' ' +
                    (e.placeholder || '') + ' ' + (e.type || '')).toLowerCase());
                })[0] || texts[0];
                if (!field || !field.value.trim() || pw.value.length < 4) return '';
                return field.value.trim() + sep + pw.value;
              } catch (e) { return ''; }
            })()
        """.trimIndent()
        webView.evaluateJavascript(script) { value ->
            if (cont.isActive) {
                val raw = runCatching { Json.decodeFromString<String>(value ?: "\"\"") }.getOrNull()
                val parts = raw?.split('\u0001', limit = 2)
                val result = if (parts?.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                    StoredCredentials(parts[0], parts[1])
                } else null
                cont.resumeWith(Result.success(result))
            }
        }
    }
}

private suspend fun readSession(webView: WebView): String? = withTimeout(1_000L) {
    kotlinx.coroutines.suspendCancellableCoroutine { cont ->
        val script = "(function(){try{return localStorage.getItem('e-school-auth-diary')||''}catch(e){return ''}})()"
        webView.evaluateJavascript(script) { value ->
            if (cont.isActive) {
                cont.resumeWith(Result.success(value.takeIf { it.isNotBlank() && it != "\"\"" }))
            }
        }
    }
}
