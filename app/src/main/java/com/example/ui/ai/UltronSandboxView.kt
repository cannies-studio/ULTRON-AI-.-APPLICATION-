package com.example.ui.ai

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.theme.CoralError
import com.example.ui.theme.Emerald
import com.example.ui.theme.JetBrainsMonoFamily

data class SandboxConsoleEntry(
    val level: String,
    val message: String
)

private class UltronConsoleBridge(
    private val onEntry: (SandboxConsoleEntry) -> Unit
) {
    @JavascriptInterface
    fun postLog(level: String, message: String) {
        onEntry(SandboxConsoleEntry(level.uppercase(), message.take(500)))
    }
}

private fun injectConsoleHook(rawHtml: String): String {
    val fullHtml = if (rawHtml.contains("<html", ignoreCase = true)) {
        rawHtml
    } else {
        "<!DOCTYPE html><html><head><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"></head><body>$rawHtml</body></html>"
    }
    val hook = """
        <script>
          (function(){
            function send(lvl, args){
              try {
                if (window.UltronConsole) {
                  var msg = Array.prototype.slice.call(args).map(function(a){
                    try { return typeof a === 'object' ? JSON.stringify(a) : String(a); } catch(e) { return String(a); }
                  }).join(' ');
                  window.UltronConsole.postLog(lvl, msg);
                }
              } catch(e){}
            }
            var origLog = console.log, origWarn = console.warn, origErr = console.error;
            console.log = function(){ send('LOG', arguments); origLog.apply(console, arguments); };
            console.warn = function(){ send('WARN', arguments); origWarn.apply(console, arguments); };
            console.error = function(){ send('ERR', arguments); origErr.apply(console, arguments); };
            window.addEventListener('error', function(ev){
              send('ERR', [ev.message + ' (line ' + ev.lineno + ')']);
            });
          })();
        </script>
    """.trimIndent()

    return when {
        fullHtml.contains("<head>", ignoreCase = true) ->
            fullHtml.replaceFirst("<head>", "<head>$hook", ignoreCase = true)
        fullHtml.contains("<body>", ignoreCase = true) ->
            fullHtml.replaceFirst("<body>", "$hook<body>", ignoreCase = true)
        else -> "$hook\n$fullHtml"
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun UltronSandboxView(
    title: String = "Live Preview Sandbox",
    htmlCode: String,
    onClose: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val consoleLogs = remember(htmlCode) { mutableStateListOf<SandboxConsoleEntry>() }
    var runVersion by remember(htmlCode) { mutableIntStateOf(0) }
    val instrumentedHtml = remember(htmlCode, runVersion) { injectConsoleHook(htmlCode) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("ultron_live_sandbox")
    ) {
        Column {
            // Toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            consoleLogs.clear()
                            runVersion += 1
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Rerun sandbox", modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = { consoleLogs.clear() },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear console", modifier = Modifier.size(18.dp))
                    }
                    if (onClose != null) {
                        IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Close sandbox", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
            ) {
                val wide = maxWidth >= 560.dp
                if (wide) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        SandboxWebPane(
                            instrumentedHtml = instrumentedHtml,
                            runVersion = runVersion,
                            onLog = { entry -> consoleLogs.add(entry) },
                            modifier = Modifier
                                .weight(1.25f)
                                .fillMaxHeight()
                        )
                        SandboxConsolePane(
                            entries = consoleLogs,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        SandboxWebPane(
                            instrumentedHtml = instrumentedHtml,
                            runVersion = runVersion,
                            onLog = { entry -> consoleLogs.add(entry) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1.45f)
                        )
                        SandboxConsolePane(
                            entries = consoleLogs,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SandboxWebPane(
    instrumentedHtml: String,
    runVersion: Int,
    onLog: (SandboxConsoleEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        val scheme = request?.url?.scheme.orEmpty()
                        return scheme != "about" && scheme != "data"
                    }
                }
                addJavascriptInterface(
                    UltronConsoleBridge { entry ->
                        post { onLog(entry) }
                    },
                    "UltronConsole"
                )
                loadDataWithBaseURL("https://sandbox.ultron.local/", instrumentedHtml, "text/html", "UTF-8", null)
                tag = runVersion to instrumentedHtml.hashCode()
            }
        },
        update = { webView ->
            val currentTag = runVersion to instrumentedHtml.hashCode()
            if (webView.tag != currentTag) {
                webView.tag = currentTag
                webView.loadDataWithBaseURL("https://sandbox.ultron.local/", instrumentedHtml, "text/html", "UTF-8", null)
            }
        }
    )
}

@Composable
private fun SandboxConsolePane(
    entries: List<SandboxConsoleEntry>,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xFF0A0F1A),
        modifier = modifier.testTag("sandbox_console_pane")
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Terminal,
                    contentDescription = null,
                    tint = Color(0xFF94A3B8),
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Console (${entries.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF94A3B8)
                )
            }
            Spacer(Modifier.height(6.dp))
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (entries.isEmpty()) {
                    Text(
                        text = "Ready — console.log() & runtime errors appear here.",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = Color(0xFF64748B)
                    )
                } else {
                    entries.forEach { entry ->
                        val color = when (entry.level) {
                            "ERR" -> CoralError
                            "WARN" -> Color(0xFFFBBF24)
                            else -> Emerald
                        }
                        Text(
                            text = "[${entry.level}] ${entry.message}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = color
                        )
                    }
                }
            }
        }
    }
}
