package cn.b4qaq.simplefetchdroid.ui.compose.pages

import android.content.Context
import android.content.Intent
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import cn.b4qaq.simplefetchdroid.device.DeviceLogArchive
import cn.b4qaq.simplefetchdroid.device.DeviceLogPull
import cn.b4qaq.simplefetchdroid.ui.compose.NextBackButton
import cn.b4qaq.simplefetchdroid.ui.compose.NextLinkManager
import cn.b4qaq.simplefetchdroid.ui.compose.NextNav
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.theme.darkColorScheme
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 拉取过的设备日志归档读写与分享。 */
private object DeviceLogStorage {
    fun dir(context: Context): File = File(context.filesDir, "device_logs").apply { mkdirs() }

    fun list(context: Context): List<File> =
        dir(context).listFiles { f -> f.isFile }?.sortedByDescending { it.lastModified() } ?: emptyList()

    fun save(context: Context, archive: ByteArray, deviceName: String): List<File> {
        val ts = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val safeName = deviceName.replace(Regex("[\\\\/:*?\"<>|\\x00-\\x1f]"), "_").take(60)
        val base = "device-$ts" + (if (safeName.isNotEmpty()) "-$safeName" else "")
        val hasExt = safeName.endsWith(".tar.gz") || safeName.endsWith(".tgz")
                || safeName.endsWith(".zip") || safeName.endsWith(".gz")
        val file = File(dir(context), if (hasExt) base else "$base.tar.gz")
        FileOutputStream(file).use { it.write(archive) }
        val out = mutableListOf(file)
        DeviceLogArchive.extractCurrentDeviceLog(archive)?.let { tmp ->
            val f = File(dir(context), "${file.nameWithoutExtension}-tmp.log")
            FileOutputStream(f).use { it.write(tmp) }
            out.add(f)
        }
        return out
    }

    fun uri(context: Context, file: File) =
        androidx.core.content.FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", file,
        )

    fun mime(name: String): String = when {
        name.endsWith(".tar.gz", true) || name.endsWith(".tgz", true) || name.endsWith(".gz", true) -> "application/gzip"
        name.endsWith(".zip", true) -> "application/zip"
        name.endsWith(".log", true) || name.endsWith(".txt", true) -> "text/plain"
        else -> "application/octet-stream"
    }

    /** 复制到系统 Download 目录（API 29+ 走 MediaStore，低版本直写公共目录），原文件保留在列表中。 */
    fun copyToDownloads(context: Context, file: File): Boolean {
        return try {
            val uri: android.net.Uri
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                val cv = android.content.ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, file.name)
                    put(MediaStore.Downloads.MIME_TYPE, mime(file.name))
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv)
                    ?: return false
            } else {
                val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (!dir.exists() && !dir.mkdirs()) return false
                val target = File(dir, file.name)
                FileOutputStream(target).use { out -> FileInputStream(file).use { it.copyTo(out) } }
                return true
            }
            context.contentResolver.openOutputStream(uri)?.use { out ->
                FileInputStream(file).use { it.copyTo(out) }
            } ?: return false
            true
        } catch (e: Exception) {
            android.util.Log.w("DeviceLogStorage", "复制到 Download 失败: ${e.message}")
            false
        }
    }
}

@Composable
fun DeviceLogPullPage() {
    val context = LocalContext.current
    val scheme = NextNav.themeController?.currentColorScheme() ?: darkColorScheme(Color(0xFF3D7DFE))
    var status by remember { mutableStateOf("尚未拉取") }
    var progress by remember { mutableDoubleStateOf(0.0) }
    var pulling by remember { mutableStateOf(false) }
    var rev by remember { mutableIntStateOf(0) }
    val files = remember(rev) { DeviceLogStorage.list(context) }

    fun toast(s: String) = Toast.makeText(context, s, Toast.LENGTH_SHORT).show()

    fun startPull() {
        val session = NextLinkManager.activeSession()
        if (session == null || !session.isAuthed()) {
            toast("请先连接手环后再拉取设备日志")
            return
        }
        if (DeviceLogPull.isActive()) return
        pulling = true
        progress = 0.0
        status = "已发送导出请求，等待手环应答…（未应答将自动重发）"
        DeviceLogPull.start(session, object : DeviceLogPull.Callback {
            override fun onStage(stage: String) {
                status = stage
            }

            override fun onProgress(p: Double, fileName: String, currentPart: Int, totalParts: Int) {
                progress = p
                status = "传输中 $currentPart/$totalParts · $fileName"
            }

            override fun onComplete(archive: ByteArray, fileName: String) {
                pulling = false
                progress = 1.0
                val saved = DeviceLogStorage.save(context, archive, fileName)
                rev++
                status = "已完成：${saved.joinToString("、") { it.name }}"
                toast("设备日志已保存（${saved.size} 个文件）")
            }

            override fun onError(message: String) {
                pulling = false
                status = "失败：$message"
                toast(message)
            }
        })
    }

    fun share(file: File) {
        try {
            val uri = DeviceLogStorage.uri(context, file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = DeviceLogStorage.mime(file.name)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "分享设备日志"))
        } catch (e: Exception) {
            toast("分享失败：${e.message}")
        }
    }

    MochiLazyLargeTitleScaffold(
        title = "拉取设备日志",
        listState = NextNav.listStateFor("device_log_pull"),
        navigationIcon = { NextBackButton { NextNav.pop() } },
    ) {
        mochiListSection(key = "pull") {
            row("action") {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                    MochiButton(
                        onClick = { if (pulling) DeviceLogPull.cancel() else startPull() },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (pulling) "取消拉取" else "拉取设备日志") }
                    Spacer(Modifier.height(10.dp))
                    Text(status, style = TextStyle(fontSize = 13.sp), color = scheme.onSurfaceVariant)
                    if (pulling) {
                        Spacer(Modifier.height(8.dp))
                        Box(
                            Modifier.fillMaxWidth().height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(scheme.surfaceContainerHigh),
                        ) {
                            Box(
                                Modifier.fillMaxWidth(progress.coerceIn(0.0, 1.0).toFloat())
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(scheme.primary),
                            )
                        }
                    }
                }
            }
        }
        mochiListSection(key = "files") {
            if (files.isEmpty()) {
                row("empty") {
                    MochiListRow(title = "暂无拉取记录", subtitle = "拉取成功后归档与当前运行日志会显示在这里")
                }
            } else {
                files.forEach { file ->
                    row(file.name) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                            Text(file.name, style = TextStyle(fontSize = 15.sp), color = scheme.onSurface)
                            val sizeText = if (file.length() >= 1024 * 1024)
                                "%.1f MB".format(file.length() / (1024.0 * 1024.0))
                            else "%.1f KB".format(file.length() / 1024.0)
                            val timeText = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(file.lastModified()))
                            Text("$sizeText · $timeText", style = TextStyle(fontSize = 12.sp), color = scheme.onSurfaceVariant)
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("分享", style = TextStyle(fontSize = 13.sp), color = scheme.primary,
                                    modifier = Modifier.clickable { share(file) })
                                Spacer(Modifier.width(18.dp))
                                Text("复制到下载", style = TextStyle(fontSize = 13.sp), color = scheme.primary,
                                    modifier = Modifier.clickable {
                                        if (DeviceLogStorage.copyToDownloads(context, file)) {
                                            toast("已复制到 Download：${file.name}")
                                        } else toast("复制失败，请重试")
                                    })
                                Spacer(Modifier.width(18.dp))
                                Text("删除", style = TextStyle(fontSize = 13.sp), color = scheme.error,
                                    modifier = Modifier.clickable {
                                        if (file.delete()) {
                                            rev++
                                            toast("已删除：${file.name}")
                                        }
                                    })
                            }
                        }
                    }
                }
            }
        }
    }
}
