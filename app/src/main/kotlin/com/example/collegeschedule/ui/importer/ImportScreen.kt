package com.example.collegeschedule.ui.importer

import android.annotation.SuppressLint
import android.content.Intent
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.collegeschedule.domain.WeekUtils
import java.io.File
import org.json.JSONTokener

private const val EXTRACT_HTML_JS = """
(function() {
  function dump(doc) {
    var html = doc.documentElement ? doc.documentElement.outerHTML : '';
    var frames = doc.querySelectorAll('iframe, frame');
    for (var i = 0; i < frames.length; i++) {
      try {
        if (frames[i].contentDocument) {
          html += '\n<!-- IFRAME -->\n' + dump(frames[i].contentDocument);
        }
      } catch (e) {}
    }
    return html;
  }
  return dump(document);
})();
"""

private const val DESKTOP_UA =
  "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

private val DAY_NAMES = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportScreen(
  viewModel: ImportViewModel,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val jwxtUrl by viewModel.jwxtUrl.collectAsStateWithLifecycle()
  val previewCourses by viewModel.previewCourses.collectAsStateWithLifecycle()
  val parseFailed by viewModel.parseFailed.collectAsStateWithLifecycle()

  var webViewRef by remember { mutableStateOf<WebView?>(null) }
  var mobileUa by remember { mutableStateOf<String?>(null) }
  var desktopMode by remember { mutableStateOf(false) }
  var progress by remember { mutableIntStateOf(0) }
  var canGoBack by remember { mutableStateOf(false) }
  var showEditUrlDialog by remember { mutableStateOf(false) }

  BackHandler(enabled = canGoBack) {
    webViewRef?.goBack()
  }

  fun captureHtml(onCaptured: (String) -> Unit) {
    val wv = webViewRef ?: return
    wv.evaluateJavascript(EXTRACT_HTML_JS) { raw ->
      val decoded = runCatching { JSONTokener(raw).nextValue() as? String }.getOrNull().orEmpty()
      onCaptured(decoded)
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("从教务系统导入") },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
          }
        },
        actions = {
          if (jwxtUrl.isNotBlank()) {
            IconButton(
              onClick = {
                val nextDesktop = !desktopMode
                desktopMode = nextDesktop
                webViewRef?.let { wv ->
                  wv.settings.userAgentString = if (nextDesktop) DESKTOP_UA else (mobileUa ?: wv.settings.userAgentString)
                  wv.reload()
                }
              },
            ) {
              Icon(
                imageVector = if (desktopMode) Icons.Default.PhoneAndroid else Icons.Default.DesktopWindows,
                contentDescription = if (desktopMode) "切换手机版" else "切换电脑版",
              )
            }
            IconButton(onClick = { showEditUrlDialog = true }) {
              Icon(Icons.Default.Edit, contentDescription = "修改网址")
            }
          }
          IconButton(onClick = { webViewRef?.reload() }) {
            Icon(Icons.Default.Refresh, contentDescription = "刷新")
          }
        },
      )
    },
    bottomBar = {
      if (jwxtUrl.isNotBlank()) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          OutlinedButton(
            onClick = {
              captureHtml { html ->
                val dir = context.getExternalFilesDir(null) ?: context.filesDir
                val file = File(dir, "jwxt_dump_${System.currentTimeMillis()}.html")
                file.writeText(html, Charsets.UTF_8)
                val uri = FileProvider.getUriForFile(
                  context,
                  "${context.packageName}.fileprovider",
                  file,
                )
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                  type = "text/html"
                  putExtra(Intent.EXTRA_STREAM, uri)
                  addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "分享页面源码"))
              }
            },
            modifier = Modifier.weight(1f),
          ) {
            Text("保存页面源码")
          }
          Button(
            onClick = {
              captureHtml { html -> viewModel.parseHtml(html) }
            },
            modifier = Modifier.weight(1f),
          ) {
            Text("导入课表")
          }
        }
      }
    },
  ) { innerPadding ->
    Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      if (jwxtUrl.isBlank()) {
        var inputUrl by remember { mutableStateOf("") }
        Column(
          modifier = Modifier.fillMaxSize().padding(24.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text("请先填写学校的教务系统网址", style = MaterialTheme.typography.titleMedium)
          Text(
            "网址仅保存在手机本地，App 不会保存你的账号与密码。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = inputUrl,
            onValueChange = { inputUrl = it },
            label = { Text("教务系统网址") },
            placeholder = { Text("https://jwxt.example.edu.cn") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          Button(
            onClick = { viewModel.saveJwxtUrl(inputUrl) },
            enabled = inputUrl.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("保存并打开")
          }
        }
      } else {
        if (progress in 1..99) {
          LinearProgressIndicator(
            progress = { progress / 100f },
            modifier = Modifier.fillMaxWidth(),
          )
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
          AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
              WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                  ViewGroup.LayoutParams.MATCH_PARENT,
                  ViewGroup.LayoutParams.MATCH_PARENT,
                )
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.databaseEnabled = true
                settings.javaScriptCanOpenWindowsAutomatically = true
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
                settings.setSupportZoom(true)
                settings.builtInZoomControls = true
                settings.displayZoomControls = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                val cleanMobileUa = settings.userAgentString.replace("; wv", "")
                mobileUa = cleanMobileUa
                settings.userAgentString = if (desktopMode) DESKTOP_UA else cleanMobileUa

                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                webViewClient = object : WebViewClient() {
                  override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val scheme = request?.url?.scheme?.lowercase()
                    return scheme != "http" && scheme != "https"
                  }

                  override fun onPageFinished(view: WebView?, url: String?) {
                    canGoBack = view?.canGoBack() == true
                  }
                }
                webChromeClient = object : WebChromeClient() {
                  override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    progress = newProgress
                  }
                }
                loadUrl(jwxtUrl)
                webViewRef = this
              }
            },
          )
        }
      }
    }
  }

  if (showEditUrlDialog) {
    var editingUrl by remember(jwxtUrl) { mutableStateOf(jwxtUrl) }
    AlertDialog(
      onDismissRequest = { showEditUrlDialog = false },
      title = { Text("修改教务系统网址") },
      text = {
        OutlinedTextField(
          value = editingUrl,
          onValueChange = { editingUrl = it },
          label = { Text("教务系统网址") },
          placeholder = { Text("https://jwxt.example.edu.cn") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            val trimmed = editingUrl.trim()
            if (trimmed.isNotEmpty()) {
              val normalized = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                trimmed
              } else {
                "https://$trimmed"
              }
              viewModel.saveJwxtUrl(normalized)
              webViewRef?.loadUrl(normalized)
            }
            showEditUrlDialog = false
          },
        ) { Text("确定") }
      },
      dismissButton = {
        TextButton(onClick = { showEditUrlDialog = false }) { Text("取消") }
      },
    )
  }

  previewCourses?.let { list ->
    AlertDialog(
      onDismissRequest = { viewModel.dismissPreview() },
      title = { Text("识别到 ${list.size} 门课程") },
      text = {
        LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
          items(list) { c ->
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
              Text(c.name, fontWeight = FontWeight.SemiBold)
              val dayText = DAY_NAMES.getOrElse(c.dayOfWeek - 1) { "周${c.dayOfWeek}" }
              Text(
                text = "$dayText 第${c.startPeriod}-${c.endPeriod}节 · ${WeekUtils.formatWeeks(c.weeks)} · ${c.room}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { viewModel.confirmImport(onBack) }) {
          Text("确认导入")
        }
      },
      dismissButton = {
        TextButton(onClick = { viewModel.dismissPreview() }) {
          Text("取消")
        }
      },
    )
  }

  if (parseFailed) {
    AlertDialog(
      onDismissRequest = { viewModel.dismissFailure() },
      title = { Text("未识别到课表") },
      text = { Text("未识别到课表，请进入「学生课表查询」页面后再试，或点击「保存页面源码」发给开发者。") },
      confirmButton = {
        TextButton(onClick = { viewModel.dismissFailure() }) { Text("知道了") }
      },
    )
  }
}
