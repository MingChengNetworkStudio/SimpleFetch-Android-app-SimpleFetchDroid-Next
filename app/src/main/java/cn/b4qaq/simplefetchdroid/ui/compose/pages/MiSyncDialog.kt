package cn.b4qaq.simplefetchdroid.ui.compose.pages

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cn.b4qaq.simplefetchdroid.misync.MiAccountSync
import cn.b4qaq.simplefetchdroid.misync.MiTwoFactorActivity
import cn.b4qaq.simplefetchdroid.ui.compose.NextLinkManager
import cn.b4qaq.simplefetchdroid.ui.compose.NextNav
import ui.feice.mochi.basic.MochiDialogTextField
import ui.feice.mochi.basic.Text

/**
 * 小米账号同步 AuthKey（借鉴 OronBox）：登录小米账号 → 拉取账号下绑定设备列表
 * （MAC / authKey / 固件版本）→ 按 MAC 匹配写入本地保存的设备，免去手动抓日志提取。
 * 弹窗为自绘 Dialog：不依赖 MochiDialog 的 IME insets 偏移逻辑，输入框弹窗随键盘缩放。
 * 二次验证由独立全屏 Activity [MiTwoFactorActivity] 承载，避免 Dialog 内 WebView 黑屏。
 */
@Composable
fun MiSyncDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scheme = NextNav.themeController?.currentColorScheme()
        ?: ui.feice.mochi.theme.darkColorScheme(Color(0xFF3D7DFE))
    val p = NextLinkManager.prefs()

    var token by remember { mutableStateOf(MiAccountSync.loadToken(context)) }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var region by remember { mutableStateOf(MiAccountSync.Region.CN) }
    var regionPicker by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var devices by remember { mutableStateOf<List<MiAccountSync.CloudDevice>?>(null) }
    var appliedHint by remember { mutableStateOf("") }
    // 两步验证上下文：登录返回 notificationUrl 时打开独立全屏验证页
    var twoFactorDeviceId by remember { mutableStateOf("") }
    var twoFactorRegion by remember { mutableStateOf(MiAccountSync.Region.CN) }
    val mainHandler = remember { android.os.Handler(android.os.Looper.getMainLooper()) }
    val scrimTap: () -> Unit = { if (!busy) onDismiss() }

    fun runBg(body: () -> Unit) {
        busy = true; error = ""
        Thread {
            var resultError = ""
            try { body() } catch (e: Exception) { resultError = e.message ?: e.toString() }
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                busy = false
                if (resultError.isNotEmpty()) error = resultError
            }
        }.start()
    }

    // 全屏二次验证完成回传 Cookie 后自动续登（与 OronBox 一致）
    val twoFactorLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val cookie = result.data?.getStringExtra(MiTwoFactorActivity.EXTRA_COOKIE) ?: ""
        val map = cookie.split(";").mapNotNull { pair ->
            val i = pair.indexOf('=')
            if (i <= 0) null else pair.substring(0, i).trim() to pair.substring(i + 1).trim()
        }.toMap()
        runBg {
            val t = MiAccountSync.loginAfterTwoFactor(
                map["userId"] ?: "", map["passToken"] ?: "", map["cUserId"] ?: "",
                twoFactorDeviceId, twoFactorRegion,
            )
            MiAccountSync.saveToken(context, t)
            mainHandler.post {
                token = t
                devices = null
                error = ""
            }
        }
    }

    Dialog(
        onDismissRequest = scrimTap,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val view = androidx.compose.ui.platform.LocalView.current
        androidx.compose.runtime.SideEffect {
            try {
                (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window?.setSoftInputMode(
                    android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE or
                        android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE,
                )
            } catch (_: Exception) { }
        }
        Box(
            Modifier.fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { scrimTap() },
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier
                    .padding(horizontal = 28.dp)
                    .widthIn(max = 460.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(scheme.surface)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { },
            ) {
                Text(
                    "小米账号同步 AuthKey",
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = scheme.onSurface,
                    ),
                    modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 4.dp),
                )
                Column(
                    Modifier
                        .heightIn(max = 430.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 22.dp)
                        .weight(1f, fill = false),
                ) {
                    if (error.isNotEmpty()) {
                        Text(error, color = Color(0xFFE5484D), modifier = Modifier.padding(top = 6.dp))
                    }
                    if (token == null) {
                        Text(
                            "使用小米账号（米家 / 运动健康）登录，自动拉取账号下手表的 AuthKey 并按 MAC 匹配写入，无需手动提取。",
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                        Text(
                            "小米账号", color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 14.dp),
                        )
                        MochiDialogTextField(value = user, onValueChange = { user = it }, placeholder = "账号 / 手机号 / 邮箱")
                        Text(
                            "密码", color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                        MochiDialogTextField(
                            value = pass,
                            onValueChange = { pass = it },
                            placeholder = "密码",
                            secure = true,
                        )
                        Text(
                            "区域：${region.label} ▾（点击选择）",
                            color = scheme.primary,
                            modifier = Modifier
                                .padding(top = 12.dp)
                                .clickable { regionPicker = true },
                        )
                    } else {
                        Text(
                            "已登录：${token!!.userId.ifEmpty { "用户" }} · ${token!!.region.label}",
                            color = scheme.primary,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                        if (appliedHint.isNotEmpty()) {
                            Text(appliedHint, color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                        }
                        val list = devices
                        if (list == null) {
                            Text(
                                if (busy) "正在拉取设备列表…" else "尚未拉取设备列表",
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        } else if (list.isEmpty()) {
                            Text("账号下没有绑定设备", color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                        } else {
                            for (d in list) {
                                val savedKey = if (d.isCompleteMac && d.hasAuthKey) {
                                    p.getAuthKey(d.mac.trim().uppercase())
                                } else ""
                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(scheme.surfaceContainerHigh)
                                        .clickable(enabled = d.hasAuthKey) {
                                            val mac = if (d.isCompleteMac) d.mac.trim().uppercase() else ""
                                            if (mac.isEmpty()) {
                                                Toast.makeText(context, "该设备 MAC 被打码，无法按地址写入", Toast.LENGTH_LONG).show()
                                            } else {
                                                p.saveAuthKey(mac, d.authKey.trim())
                                                Toast.makeText(context, "已写入 ${d.name}（$mac）", Toast.LENGTH_SHORT).show()
                                                appliedHint = "最近写入：${d.name} · $mac"
                                            }
                                        }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                ) {
                                    Text(d.name.ifEmpty { d.model.ifEmpty { "未知设备" } }, color = scheme.onSurface)
                                    Text(
                                        listOf(d.model, d.mac, d.firmwareVersion).filter { it.isNotEmpty() }
                                            .joinToString(" · ") + when {
                                            !d.hasAuthKey -> " · 无 AuthKey"
                                            savedKey.isNotEmpty() -> " · 已保存"
                                            else -> " · 点击写入 AuthKey"
                                        },
                                        color = scheme.onSurfaceVariant,
                                        style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                    )
                                }
                            }
                        }
                    }
                }
                Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 16.dp)) {
                    if (token == null) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            dialogTextButton2("取消", scheme.onSurfaceVariant) { onDismiss() }
                            Spacer(Modifier.width(20.dp))
                            dialogTextButton2("登录", scheme.primary, bold = true, enabled = !busy && user.isNotBlank() && pass.isNotBlank()) {
                                runBg {
                                    try {
                                        val t = MiAccountSync.login(user.trim(), pass, region)
                                        MiAccountSync.saveToken(context, t)
                                        mainHandler.post {
                                            token = t
                                            devices = null
                                        }
                                    } catch (e: MiAccountSync.TwoFactorRequired) {
                                        // 进入独立全屏二次验证页（不作为错误显示）
                                        mainHandler.post {
                                            twoFactorDeviceId = e.deviceId
                                            twoFactorRegion = e.region
                                            twoFactorLauncher.launch(
                                                MiTwoFactorActivity.createIntent(context, e.url),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            dialogTextButton2("退出登录", scheme.onSurfaceVariant, enabled = !busy) {
                                MiAccountSync.clearToken(context)
                                token = null; devices = null; error = ""
                            }
                            Spacer(Modifier.width(20.dp))
                            dialogTextButton2("关闭", scheme.onSurfaceVariant) { onDismiss() }
                            Spacer(Modifier.width(20.dp))
                            dialogTextButton2(
                                if (busy) "拉取中…" else "拉取设备列表",
                                scheme.primary, bold = true, enabled = !busy,
                            ) {
                                runBg {
                                    val list = try {
                                        MiAccountSync.fetchBoundDevices(token!!)
                                    } catch (e: MiAccountSync.SessionExpired) {
                                        MiAccountSync.clearToken(context)
                                        android.os.Handler(android.os.Looper.getMainLooper()).post { token = null }
                                        throw e
                                    }
                                    android.os.Handler(android.os.Looper.getMainLooper()).post { devices = list }
                                }
                            }
                        }
                    }
                }
            }
            // 区域选择弹出层：覆盖在当前自绘 Dialog 之上，不额外开窗口，避免输入法 insets 偏移
            if (regionPicker) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { regionPicker = false },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        Modifier
                            .padding(horizontal = 48.dp)
                            .widthIn(max = 320.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(scheme.surface)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { }
                            .padding(vertical = 8.dp),
                    ) {
                        Text(
                            "选择登录区域",
                            color = scheme.onSurfaceVariant,
                            style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp),
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        )
                        for (r in MiAccountSync.Region.entries) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        region = r
                                        regionPicker = false
                                    }
                                    .padding(horizontal = 20.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    r.label,
                                    color = if (r == region) scheme.primary else scheme.onSurface,
                                    style = androidx.compose.ui.text.TextStyle(
                                        fontSize = 15.sp,
                                        fontWeight = if (r == region) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                    modifier = Modifier.weight(1f),
                                )
                                if (r == region) {
                                    Text(
                                        "✓",
                                        color = scheme.primary,
                                        style = androidx.compose.ui.text.TextStyle(fontSize = 16.sp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** MiSyncDialog 的文字按钮（与 BindDialog 自绘弹窗风格一致）。 */
@Composable
private fun dialogTextButton2(
    label: String,
    color: Color,
    bold: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Text(
        label,
        color = if (enabled) color else color.copy(alpha = 0.45f),
        style = androidx.compose.ui.text.TextStyle(
            fontSize = 15.sp,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
        ),
        modifier = Modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(vertical = 8.dp, horizontal = 4.dp),
    )
}
