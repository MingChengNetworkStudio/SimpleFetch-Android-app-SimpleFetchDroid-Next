package cn.b4qaq.simplefetchdroid.ui.compose.pages

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import cn.b4qaq.simplefetchdroid.R
import cn.b4qaq.simplefetchdroid.sf.SfBridge
import cn.b4qaq.simplefetchdroid.ui.EclipseSyncActivity
import cn.b4qaq.simplefetchdroid.ui.EternalSyncActivity
import cn.b4qaq.simplefetchdroid.ui.compose.NextBackButton
import cn.b4qaq.simplefetchdroid.ui.compose.NextLinkManager
import cn.b4qaq.simplefetchdroid.ui.compose.NextNav
import cn.b4qaq.simplefetchdroid.ui.compose.Screen
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiDialogScrollContent
import ui.feice.mochi.basic.MochiLogView
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.theme.darkColorScheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ==================== Tab 1：请求 & 日志 ====================

@Composable
fun RequestsLogsPage(rev: Int, logRev: Int) {
    val context = LocalContext.current
    var mode by remember { mutableIntStateOf(0) } // 0=请求 1=日志
    var reqFilter by remember { mutableIntStateOf(0) } // 0=全部 1=成功 2=失败
    var showFile by remember { mutableStateOf(false) }
    var detail by remember { mutableStateOf<SfBridge.RequestEntry?>(null) }
    // 以 rev/logRev 为 key 生成快照并作为内容参数传入，保证新请求 / 新日志立即重组刷新
    val requests = remember(rev) { NextLinkManager.activeBridge()?.getRequests() ?: emptyList() }
    val logLines = remember(logRev) { NextLinkManager.logsSnapshot() }
    val bottomInset = with(androidx.compose.ui.platform.LocalDensity.current) {
        WindowInsets.systemBars.getBottom(this).toDp()
    }

    MochiLazyLargeTitleScaffold(title = "请求&日志", listState = NextNav.listStateFor("requests")) {
        mochiListSection(key = "switch") {
            row("mode_req") {
                MochiListRow(
                    title = "请求",
                    trailing = { Text(if (mode == 0) "✓" else "") },
                    onClick = { mode = 0 },
                )
            }
            row("mode_log") {
                MochiListRow(
                    title = "日志",
                    trailing = { Text(if (mode == 1) "✓" else "") },
                    onClick = { mode = 1 },
                )
            }
        }
        if (mode == 0) {
            RequestsContent(
                requests = requests,
                filter = reqFilter,
                onFilter = { reqFilter = it },
                context = context,
                onDetail = { detail = it },
            )
        } else {
            LogsContent(lines = logLines, showFile = showFile, onShowFile = { showFile = it }, context = context)
        }
        item(key = "bottom_pad") { Spacer(Modifier.height(112.dp + bottomInset)) }
    }
    val selected = detail
    if (selected != null) {
        RequestDetailDialog(entry = selected) { detail = null }
    }
}

private val ReqGreen = Color(0xFF34C759)
private val ReqRed = Color(0xFFFF3B30)

private fun androidx.compose.foundation.lazy.LazyListScope.RequestsContent(
    requests: List<SfBridge.RequestEntry>,
    filter: Int,
    onFilter: (Int) -> Unit,
    context: android.content.Context,
    onDetail: (SfBridge.RequestEntry) -> Unit,
) {
    val entries = requests
    val filtered = entries.filter {
        when (filter) {
            1 -> it.state == SfBridge.RequestEntry.State.SUCCESS
            2 -> it.state == SfBridge.RequestEntry.State.FAILURE
            else -> true
        }
    }
    mochiListSection(key = "req_filter") {
        for ((idx, label) in listOf("全部", "成功", "失败").withIndex()) {
            row("filter_$idx") {
                MochiListRow(
                    title = label,
                    trailing = { Text(if (filter == idx) "✓" else "") },
                    onClick = { onFilter(idx) },
                )
            }
        }
        row("clear") {
            MochiListRow(
                title = "清空请求记录",
                onClick = {
                    NextLinkManager.activeBridge()?.clearRequests()
                    NextLinkManager.notifyChanged()
                    Toast.makeText(context, "已清空", Toast.LENGTH_SHORT).show()
                },
            )
        }
    }
    mochiListSection(key = "req_list") {
        if (filtered.isEmpty()) {
            row("empty") { MochiListRow(title = "暂无请求记录") }
        } else {
            for (e in filtered.asReversed()) {
                row("req_" + e.id + "_" + e.time) {
                    RequestRow(e, onClick = { onDetail(e) })
                }
            }
        }
    }
}

/** 与主线 buildRequestRow 一致：绿色 [成功] / 红色 [失败] 徽标 + 方法 + 时间 + URL，点击查看详情。 */
@Composable
private fun RequestRow(e: SfBridge.RequestEntry, onClick: () -> Unit) {
    val scheme = NextNav.themeController?.currentColorScheme()
        ?: darkColorScheme(Color(0xFF3D7DFE))
    val (badge, badgeColor) = when (e.state) {
        SfBridge.RequestEntry.State.SUCCESS -> "[${e.statusCode}] [成功]" to ReqGreen
        SfBridge.RequestEntry.State.FAILURE -> "[失败]" to ReqRed
        else -> "[请求中]" to scheme.primary
    }
    val time = try {
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(e.time))
    } catch (_: Exception) { "" }
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                badge,
                color = badgeColor,
                style = TextStyle(fontSize = 12.sp, fontFamily = FontFamily.Monospace),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                (if (e.sse) "SSE " else "") + e.method.uppercase(Locale.getDefault()),
                color = scheme.onSurface,
                style = TextStyle(fontSize = 13.sp, fontFamily = FontFamily.Monospace),
                modifier = Modifier.weight(1f),
            )
            Text(time, color = scheme.onSurfaceVariant, style = TextStyle(fontSize = 11.sp))
        }
        Spacer(Modifier.height(4.dp))
        Text(
            e.url,
            color = scheme.onSurfaceVariant,
            style = TextStyle(fontSize = 12.sp, fontFamily = FontFamily.Monospace),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val detail = when (e.state) {
            SfBridge.RequestEntry.State.SUCCESS -> "HTTP ${e.statusCode}"
            SfBridge.RequestEntry.State.FAILURE -> e.detail.ifEmpty { "请求失败" }
            else -> ""
        }
        if (detail.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(
                detail,
                color = if (e.state == SfBridge.RequestEntry.State.FAILURE) ReqRed else scheme.onSurfaceVariant,
                style = TextStyle(fontSize = 11.sp),
            )
        }
    }
}

/** 与主线 showRequestDetail 一致：请求详情弹窗，支持复制链接。 */
@Composable
private fun RequestDetailDialog(entry: SfBridge.RequestEntry, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scheme = NextNav.themeController?.currentColorScheme()
        ?: darkColorScheme(Color(0xFF3D7DFE))
    val badge = when (entry.state) {
        SfBridge.RequestEntry.State.SUCCESS -> context.getString(R.string.req_success)
        SfBridge.RequestEntry.State.FAILURE -> context.getString(R.string.req_failed)
        else -> context.getString(R.string.req_requesting)
    }
    val time = try {
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(entry.time))
    } catch (_: Exception) { "" }
    MochiDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = context.getString(R.string.request_detail_title),
        actions = persistentListOf(
            MochiDialogAction(context.getString(R.string.cancel), MochiDialogActionRole.Cancel) {
                onDismiss()
            },
            MochiDialogAction(context.getString(R.string.request_detail_copy), MochiDialogActionRole.Primary) {
                val cb = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                    as android.content.ClipboardManager
                cb.setPrimaryClip(android.content.ClipData.newPlainText("SimpleFetchDroid", entry.url))
                Toast.makeText(context, R.string.request_detail_copied, Toast.LENGTH_SHORT).show()
            },
        ),
        content = {
            MochiDialogScrollContent {
                MochiListCard {
                    MochiListRow(title = context.getString(R.string.request_detail_status), value = badge)
                    MochiListRow(
                        title = context.getString(R.string.request_detail_method),
                        value = (if (entry.sse) "SSE " else "") + entry.method.uppercase(Locale.getDefault()),
                    )
                    MochiListRow(title = context.getString(R.string.request_detail_pkg), value = entry.pkg)
                    MochiListRow(title = context.getString(R.string.request_detail_time), value = time)
                    if (entry.state == SfBridge.RequestEntry.State.SUCCESS) {
                        MochiListRow(
                            title = context.getString(R.string.request_detail_code),
                            value = "HTTP ${entry.statusCode}",
                        )
                    } else if (entry.state == SfBridge.RequestEntry.State.FAILURE) {
                        MochiListRow(
                            title = context.getString(R.string.request_detail_reason),
                            value = entry.detail.ifEmpty { context.getString(R.string.req_failed) },
                        )
                    }
                    if (entry.sse) {
                        MochiListRow(title = context.getString(R.string.request_detail_sse), value = "✓")
                    }
                    MochiListRow(title = context.getString(R.string.request_detail_url), subtitle = entry.url)
                }
            }
        },
    )
}

private fun androidx.compose.foundation.lazy.LazyListScope.LogsContent(
    lines: List<String>,
    showFile: Boolean,
    onShowFile: (Boolean) -> Unit,
    context: android.content.Context,
) {
    mochiListSection(key = "live") {
        row("live") {
            MochiLogView(
                lines = (if (lines.isEmpty()) listOf("暂无日志") else lines.takeLast(200)).toImmutableList(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                followTail = true,
            )
        }
    }
    mochiListSection(key = "file") {
        row("load") {
            MochiListRow(
                title = if (showFile) "隐藏日志文件内容" else "加载日志文件内容",
                onClick = { onShowFile(!showFile) },
            )
        }
        if (showFile) {
            row("content") {
                val content = cn.b4qaq.simplefetchdroid.util.BandLogger.read(context)
                MochiLogView(
                    lines = content.lines().takeLast(300).map { it.ifEmpty { " " } }.toImmutableList(),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    followTail = true,
                )
            }
        }
        row("clear") {
            MochiListRow(title = "清空全部日志", onClick = {
                cn.b4qaq.simplefetchdroid.util.BandLogger.clear(context)
                cn.b4qaq.simplefetchdroid.util.CrashReporter.clearAll(context)
                Toast.makeText(context, "已清空", Toast.LENGTH_SHORT).show()
            })
        }
    }
}

// ==================== 设备上应用同步器选择页（与 SF 1.5.213 同步器弹窗一致） ====================

@Composable
fun SyncerPickerPage() {
    val context = LocalContext.current
    val dev = NextLinkManager.prefs().isDeveloperModeEnabled

    /** 按 MochiPageTransition.IosPush 参数启动原生同步器页：新页全幅推入，旧页 30% 视差压暗。 */
    fun openSyncer(cls: Class<*>) {
        context.startActivity(Intent(context, cls))
        (context as? android.app.Activity)?.overridePendingTransition(
            R.anim.mochi_ios_push_enter, R.anim.mochi_ios_push_exit
        )
    }

    MochiLazyLargeTitleScaffold(
        title = "设备上应用同步器",
        listState = NextNav.listStateFor("syncerpicker"),
        navigationIcon = { NextBackButton { NextNav.pop() } },
    ) {
        mochiListSection(key = "syncers") {
            row("eclipse") {
                MochiListRow(
                    title = "Eclipse 同步器",
                    subtitle = cn.b4qaq.simplefetchdroid.eclipse.EclipseClient.PKG + "\n将以兼容模式运行",
                    chevron = true,
                    onClick = { openSyncer(EclipseSyncActivity::class.java) },
                )
            }
            row("eternal") {
                MochiListRow(
                    title = "Eternal 天气同步器",
                    subtitle = cn.b4qaq.simplefetchdroid.eclipse.EternalClient.PKG + "\n将以兼容模式运行",
                    chevron = true,
                    onClick = { openSyncer(EternalSyncActivity::class.java) },
                )
            }
            if (dev) {
                row("filedrop") {
                    MochiListRow(
                        title = "文件投送（file_drop）",
                        subtitle = cn.b4qaq.simplefetchdroid.canopus.FileDropClient.MODULE_ID,
                        chevron = true,
                        onClick = { NextNav.push(Screen.FileDrop) },
                    )
                }
                row("wsbridge") {
                    MochiListRow(
                        title = "WS 消息上屏（ws_bridge）",
                        subtitle = cn.b4qaq.simplefetchdroid.canopus.WsBridgeClient.MODULE_ID,
                        chevron = true,
                        onClick = { NextNav.push(Screen.WsBridge) },
                    )
                }
            }
        }
    }
}
