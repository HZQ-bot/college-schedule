package com.example.collegeschedule.ui.importer

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.Surface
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

private const val EXTRACT_SMART_JS = """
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

  function extractExamTableFromDoc(doc) {
    var tables = doc.querySelectorAll('table');
    for (var t = 0; t < tables.length; t++) {
      var txt = tables[t].innerText || tables[t].textContent || '';
      if (txt.indexOf('考试课程') !== -1 && txt.indexOf('考试时间') !== -1) {
        return tables[t].outerHTML;
      }
    }
    var frames = doc.querySelectorAll('iframe, frame');
    for (var i = 0; i < frames.length; i++) {
      try {
        if (frames[i].contentDocument) {
          var found = extractExamTableFromDoc(frames[i].contentDocument);
          if (found) return found;
        }
      } catch (e) {}
    }
    return '';
  }

  var isChaoXingAdmin = (window.location.pathname.indexOf('/admin') === 0 && window.location.pathname.indexOf('/login') === -1) || !!document.getElementById('kbxx');
  if (!isChaoXingAdmin || !window.fetch) {
    window.AndroidImportBridge.onResult('html', dump(document));
    return;
  }

  (async function() {
    try {
      var now = new Date();
      var todayStr = now.getFullYear() + '-' + (now.getMonth() + 1) + '-' + now.getDate();

      var examHtml = extractExamTableFromDoc(document);
      if (!examHtml) {
        try {
          var rExam = await fetch('/admin/xsd/kwglXsdKscx', { credentials: 'same-origin' });
          var examText = await rExam.text();
          if (examText && examText.indexOf('考试时间') !== -1) {
            examHtml = examText;
          }
        } catch (e) {}
      }

      var allWeeks = [];
      try {
        var r1 = await fetch('/admin/getCurrentPkZc', { credentials: 'same-origin' });
        var j1 = await r1.json();
        if (j1 && j1.ret === 0 && Array.isArray(j1.data)) {
          allWeeks = j1.data;
        }
      } catch (e) {}

      var currentWeek = 0;
      try {
        var r2 = await fetch('/admin/getDayBz?rq=' + todayStr, { credentials: 'same-origin' });
        var j2 = await r2.json();
        if (j2 && j2.ret === 0 && j2.data && j2.data.xlrq && j2.data.xlrq.zc) {
          currentWeek = parseInt(j2.data.xlrq.zc, 10) || 0;
        }
      } catch (e) {}

      var targetWeeks = allWeeks.filter(function(w) { return w > 0; });
      if (targetWeeks.length === 0) {
        for (var k = 1; k <= 20; k++) targetWeeks.push(k);
      }

      var weeksData = {};
      var hasAnyCourseData = false;
      for (var i = 0; i < targetWeeks.length; i += 5) {
        var batch = targetWeeks.slice(i, i + 5);
        await Promise.all(batch.map(async function(w) {
          try {
            var res = await fetch('/admin/getXsdSykb', {
              method: 'POST',
              credentials: 'same-origin',
              headers: { 'Content-Type': 'application/x-www-form-urlencoded; charset=UTF-8' },
              body: 'type=&zc=' + encodeURIComponent(w)
            });
            var json = await res.json();
            if (!json || json.ret !== 0 || !json.data || !json.data.jcKcxx) {
              res = await fetch('/admin/getXsdSykb', {
                method: 'POST',
                credentials: 'same-origin',
                headers: { 'Content-Type': 'application/x-www-form-urlencoded; charset=UTF-8' },
                body: 'type=1&zc=' + encodeURIComponent(w)
              });
              json = await res.json();
            }
            if (json && json.ret === 0 && json.data && json.data.jcKcxx) {
              weeksData[String(w)] = json.data;
              hasAnyCourseData = true;
            }
          } catch (e) {}
        }));
      }

      if (hasAnyCourseData) {
        window.AndroidImportBridge.onResult('chaoxing_json', JSON.stringify({
          currentWeek: currentWeek,
          allWeeks: allWeeks,
          weeksData: weeksData,
          examHtml: examHtml
        }));
      } else {
        window.AndroidImportBridge.onResult('html', dump(document));
      }
    } catch (err) {
      window.AndroidImportBridge.onResult('html', dump(document));
    }
  })();
})();
"""

private const val DESKTOP_UA =
  "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

private val DAY_NAMES = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

class ImportJsBridge(
  private val onResultCallback: (kind: String, payload: String) -> Unit,
) {
  private val mainHandler = Handler(Looper.getMainLooper())

  @JavascriptInterface
  fun onResult(kind: String, payload: String) {
    mainHandler.post {
      onResultCallback(kind, payload)
    }
  }
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportScreen(
  viewModel: ImportViewModel,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val jwxtUrl by viewModel.jwxtUrl.collectAsStateWithLifecycle()
  val importPreview by viewModel.importPreview.collectAsStateWithLifecycle()
  val parseFailed by viewModel.parseFailed.collectAsStateWithLifecycle()
  val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()

  var webViewRef by remember { mutableStateOf<WebView?>(null) }
  var mobileUa by remember { mutableStateOf<String?>(null) }
  var desktopMode by remember { mutableStateOf(false) }
  var progress by remember { mutableIntStateOf(0) }
  var canGoBack by remember { mutableStateOf(false) }
  var showEditUrlDialog by remember { mutableStateOf(false) }

  val jsBridge = remember(viewModel) {
    ImportJsBridge { kind, payload ->
      if (kind == "chaoxing_json") {
        viewModel.parseChaoXingJson(payload)
      } else {
        viewModel.parseHtml(payload)
      }
    }
  }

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
            enabled = !isLoading,
            modifier = Modifier.weight(1f),
          ) {
            Text("保存页面源码")
          }
          Button(
            onClick = {
              val wv = webViewRef ?: return@Button
              viewModel.setLoading(true)
              wv.evaluateJavascript(EXTRACT_SMART_JS, null)
            },
            enabled = !isLoading,
            modifier = Modifier.weight(1f),
          ) {
            Text(if (isLoading) "正在读取课表..." else "导入课表")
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
        if (progress in 1..99 || isLoading) {
          if (isLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
          } else {
            LinearProgressIndicator(
              progress = { progress / 100f },
              modifier = Modifier.fillMaxWidth(),
            )
          }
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

                addJavascriptInterface(jsBridge, "AndroidImportBridge")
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

  importPreview?.let { result ->
    val examCount = result.courses.count { it.isExam }
    val courseCount = result.courses.size - examCount
    val previewTitle = if (examCount > 0) {
      "识别到 $courseCount 门课程、$examCount 场考试"
    } else {
      "识别到 ${result.courses.size} 门课程"
    }
    AlertDialog(
      onDismissRequest = { viewModel.dismissPreview() },
      title = { Text(previewTitle) },
      text = {
        Column {
          val metaParts = buildList {
            result.semesterStartDate?.let { add("第1周周一：$it") }
            result.totalWeeks?.let { add("共 $it 周") }
            if (result.periodTimes.isNotEmpty()) {
              add("每天 ${result.periodTimes.size} 节（${result.periodTimes.first().start}起）")
            }
          }
          if (metaParts.isNotEmpty()) {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
              shape = RoundedCornerShape(8.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = "已自动同步作息与校历：\n" + metaParts.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(10.dp),
              )
            }
            Spacer(modifier = Modifier.height(8.dp))
          }

          LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
            items(result.courses) { c ->
              Column(modifier = Modifier.padding(vertical = 4.dp)) {
                Text(c.name, fontWeight = FontWeight.SemiBold)
                val dayText = DAY_NAMES.getOrElse(c.dayOfWeek - 1) { "周${c.dayOfWeek}" }
                val periodText = if (c.startPeriod == c.endPeriod) {
                  "第${c.startPeriod}节"
                } else {
                  "第${c.startPeriod}-${c.endPeriod}节"
                }
                val detail = buildString {
                  append("$dayText $periodText · ${WeekUtils.formatWeeks(c.weeks)}")
                  if (c.room.isNotBlank()) append(" · ${c.room}")
                  if (c.teacher.isNotBlank()) append(" · ${c.teacher}")
                }
                Text(
                  text = detail,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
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
