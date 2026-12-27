package cn.b4qaq.simplefetchdroid.ui.compose.pages

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import cn.b4qaq.simplefetchdroid.R
import cn.b4qaq.simplefetchdroid.service.KeepAliveService
import cn.b4qaq.simplefetchdroid.store.Prefs
import cn.b4qaq.simplefetchdroid.ui.MainActivity
import cn.b4qaq.simplefetchdroid.ui.compose.NextBackButton
import cn.b4qaq.simplefetchdroid.ui.compose.NextLinkManager
import cn.b4qaq.simplefetchdroid.ui.compose.NextNav
import cn.b4qaq.simplefetchdroid.ui.compose.NextTheme
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiDialogScrollContent
import ui.feice.mochi.basic.MochiSlider
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.theme.ColorSchemeMode
import ui.feice.mochi.theme.PaletteStyle

private fun androidx.compose.foundation.lazy.LazyListScope.toggleRow(
    key: String, title: String, subtitle: String? = null, checked: Boolean, onChange: (Boolean) -> Unit,
) {
    mochiListSection(key = key) {
        row(key) {
            MochiListRow(
                title = title,
                subtitle = subtitle,
                trailing = { MochiSwitch(checked = checked, onCheckedChange = onChange) },
            )
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.valueRow(
    key: String, title: String, value: String, onClick: () -> Unit,
) {
    mochiListSection(key = key) {
        row(key) {
            MochiListRow(title = title, value = value, onClick = onClick)
        }
    }
}

private data class ChoiceOption(
    val label: String,
    val selected: Boolean,
    val subtitle: String? = null,
    val swatch: Long? = null,
    val dismissOnClick: Boolean = true,
    val onClick: () -> Unit,
)

private data class ChoiceSheet(
    val title: String,
    val options: List<ChoiceOption>,
)

/** 通用单选弹出层：替代点击循环切换，避免误点并直观展示当前选项。 */
@Composable
private fun ChoiceSheetDialog(sheet: ChoiceSheet, onDismiss: () -> Unit) {
    val scheme = NextNav.themeController?.currentColorScheme()
        ?: ui.feice.mochi.theme.darkColorScheme(Color(0xFF3D7DFE))
    MochiDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = sheet.title,
        actions = kotlinx.collections.immutable.persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel) { onDismiss() },
        ),
        content = {
            MochiDialogScrollContent {
                Column(Modifier.fillMaxWidth()) {
                    for (opt in sheet.options) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    opt.onClick()
                                    if (opt.dismissOnClick) onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (opt.swatch != null) {
                                Canvas(Modifier.width(20.dp).height(20.dp)) {
                                    drawCircle(Color(opt.swatch))
                                }
                                Spacer(Modifier.width(10.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    opt.label,
                                    color = if (opt.selected) scheme.primary else scheme.onSurface,
                                    style = TextStyle(
                                        fontSize = 15.sp,
                                        fontWeight = if (opt.selected) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                )
                                if (opt.subtitle != null) {
                                    Text(
                                        opt.subtitle,
                                        color = scheme.onSurfaceVariant,
                                        style = TextStyle(fontSize = 12.sp),
                                    )
                                }
                            }
                            if (opt.selected) {
                                Text(
                                    "✓",
                                    color = scheme.primary,
                                    style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                                )
                            }
                        }
                    }
                }
            }
        },
    )
}

/** HSV(h:0..360, s:0..1, v:0..1) → ARGB Long（供 Mochi ThemeController 作种子色）。 */
private fun hsvToArgb(h: Float, s: Float, v: Float): Long {
    val hh = (((h % 360f) + 360f) % 360f) / 60f
    val ss = s.coerceIn(0f, 1f)
    val vv = v.coerceIn(0f, 1f)
    val c = vv * ss
    val x = c * (1f - kotlin.math.abs(hh % 2f - 1f))
    val m = vv - c
    val (r, g, b) = when (hh.toInt()) {
        0 -> Triple(c, x, 0f)
        1 -> Triple(x, c, 0f)
        2 -> Triple(0f, c, x)
        3 -> Triple(0f, x, c)
        4 -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    val ri = ((r + m) * 255f + 0.5f).toInt().coerceIn(0, 255)
    val gi = ((g + m) * 255f + 0.5f).toInt().coerceIn(0, 255)
    val bi = ((b + m) * 255f + 0.5f).toInt().coerceIn(0, 255)
    return 0xFF000000L or (ri.toLong() shl 16) or (gi.toLong() shl 8) or bi.toLong()
}

/** ARGB Long → HSV(h:0..360, s:0..1, v:0..1)。 */
private fun argbToHsv(argb: Long): FloatArray {
    val r = ((argb shr 16) and 0xFF) / 255f
    val g = ((argb shr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val d = max - min
    val h = when {
        d == 0f -> 0f
        max == r -> ((g - b) / d) % 6f
        max == g -> (b - r) / d + 2f
        else -> (r - g) / d + 4f
    } * 60f
    val s = if (max == 0f) 0f else d / max
    return floatArrayOf((h + 360f) % 360f, s, max)
}

/** 自定义主题色弹出层：色板选色相/明度 + 彩度滑块，改动实时驱动 ThemeController。 */
@Composable
private fun CustomColorDialog(
    initialColor: Long,
    initialChroma: Float,
    onApply: (Long, Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = NextNav.themeController?.currentColorScheme()
        ?: ui.feice.mochi.theme.darkColorScheme(Color(0xFF3D7DFE))
    val initHsv = remember(initialColor) { argbToHsv(initialColor) }
    var hue by remember { mutableFloatStateOf(initHsv[0]) }
    var chroma by remember { mutableFloatStateOf(initialChroma.coerceIn(0f, 1f)) }
    var value by remember { mutableFloatStateOf(initHsv[2].coerceIn(0.05f, 1f)) }
    val currentArgb = hsvToArgb(hue, chroma, value)

    fun apply(h: Float, c: Float, v: Float) = onApply(hsvToArgb(h, c, v), c)

    fun pick(x: Float, y: Float, w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        val nh = (x / w).coerceIn(0f, 1f) * 360f
        val nv = (1f - (y / h).coerceIn(0f, 1f)).coerceIn(0.05f, 1f)
        hue = nh
        value = nv
        apply(nh, chroma, nv)
    }

    MochiDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = "自定义主题色",
        actions = kotlinx.collections.immutable.persistentListOf(
            MochiDialogAction("完成", MochiDialogActionRole.Primary) { onDismiss() },
        ),
        content = {
            MochiDialogScrollContent {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .pointerInput(chroma) {
                                detectTapGestures { pick(it.x, it.y, size.width, size.height) }
                            }
                            .pointerInput(chroma) {
                                detectDragGestures { change, _ ->
                                    change.consume()
                                    pick(change.position.x, change.position.y, size.width, size.height)
                                }
                            },
                    ) {
                        Canvas(Modifier.fillMaxWidth().height(160.dp)) {
                            val cols = 30
                            val rows = 14
                            val cw = size.width / cols
                            val ch = size.height / rows
                            for (r in 0 until rows) {
                                val v = 1f - (r + 0.5f) / rows
                                for (c in 0 until cols) {
                                    val h = (c + 0.5f) / cols * 360f
                                    drawRect(
                                        color = Color(hsvToArgb(h, chroma, v).toInt()),
                                        topLeft = androidx.compose.ui.geometry.Offset(c * cw, r * ch),
                                        size = androidx.compose.ui.geometry.Size(cw + 0.6f, ch + 0.6f),
                                    )
                                }
                            }
                            val px = (hue / 360f) * size.width
                            val py = (1f - value) * size.height
                            val center = androidx.compose.ui.geometry.Offset(px, py)
                            drawCircle(Color.White, radius = 11.dp.toPx(), center = center)
                            drawCircle(Color(currentArgb.toInt()), radius = 8.dp.toPx(), center = center)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Canvas(Modifier.width(24.dp).height(24.dp)) {
                            drawCircle(Color(currentArgb))
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "自定义 · #${(currentArgb and 0xFFFFFFL).toString(16).padStart(6, '0').uppercase()}",
                            color = scheme.onSurface,
                            style = TextStyle(fontSize = 14.sp),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("彩度 ${(chroma * 100).toInt()}%", color = scheme.onSurfaceVariant,
                        style = TextStyle(fontSize = 13.sp))
                    MochiSlider(
                        value = chroma,
                        onValueChange = { chroma = it; apply(hue, it, value) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("明度 ${(value * 100).toInt()}%", color = scheme.onSurfaceVariant,
                        style = TextStyle(fontSize = 13.sp))
                    MochiSlider(
                        value = value,
                        onValueChange = { value = it; apply(hue, chroma, it) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("拖动色板选择色相与明度，滑动彩度调节鲜艳程度，改动实时生效",
                        color = scheme.onSurfaceVariant, style = TextStyle(fontSize = 12.sp))
                }
            }
        },
    )
}

// ==================== 设置页 ====================

@Composable
fun SettingsNextPage() {
    val context = LocalContext.current
    val p = NextLinkManager.prefs()
    var transport by remember { mutableStateOf(p.transportMode) }
    var concurrent by remember { mutableStateOf(MainActivity.isConcurrent()) }
    var autoReconnect by remember { mutableStateOf(p.isAutoReconnectEnabled) }
    var autoConnectOnStart by remember { mutableStateOf(p.isAutoConnectOnStartEnabled) }
    var reconnectDelayText by remember { mutableStateOf(p.reconnectDelaySeconds.toString()) }
    var reconnectMaxText by remember { mutableStateOf(p.reconnectMax.toString()) }
    var autoBridge by remember { mutableStateOf(p.isAutoBridgeRecentEnabled) }
    var sendDelayText by remember { mutableStateOf(p.installSendDelayMs.toString()) }
    var reconnectDelay by remember { mutableStateOf(p.reconnectDelaySeconds) }
    var reconnectMax by remember { mutableStateOf(p.reconnectMax) }
    var sendDelay by remember { mutableStateOf(p.installSendDelayMs) }
    var scheme by remember { mutableStateOf(NextTheme.schemeMode(context)) }
    var keyColor by remember { mutableLongStateOf(NextTheme.keyColor(context)) }
    var palette by remember { mutableStateOf(NextTheme.paletteStyle(context)) }
    var pureBlack by remember { mutableStateOf(NextTheme.pureBlackDark(context)) }
    var choice by remember { mutableStateOf<ChoiceSheet?>(null) }
    var customColorSheet by remember { mutableStateOf(false) }

    /** 更新 ThemeController 并持久化，立即生效（420ms Oklab 过渡）。 */
    fun updateTheme(
        mode: ColorSchemeMode = scheme,
        color: Long = keyColor,
        style: PaletteStyle = palette,
        black: Boolean = pureBlack,
    ) {
        scheme = mode; keyColor = color; palette = style; pureBlack = black
        NextTheme.setSchemeMode(context, mode)
        NextTheme.setKeyColor(context, color)
        NextTheme.setPaletteStyle(context, style)
        NextTheme.setPureBlackDark(context, black)
        NextNav.applyTheme(mode, color, style, NextTheme.contrastLevel(context), black)
        (context as? cn.b4qaq.simplefetchdroid.ui.compose.NextMainActivity)?.syncWindowBackground()
    }

    fun schemeLabel(m: ColorSchemeMode) = when (m) {
        ColorSchemeMode.Light -> "浅色"
        ColorSchemeMode.Dark -> "深色"
        ColorSchemeMode.MonetSystem -> "壁纸取色"
        ColorSchemeMode.MonetLight -> "壁纸浅色"
        ColorSchemeMode.MonetDark -> "壁纸深色"
        else -> "跟随系统"
    }

    fun paletteLabel(s: PaletteStyle) = when (s) {
        PaletteStyle.TonalSpot -> "柔和"
        PaletteStyle.Expressive -> "表现力"
        PaletteStyle.Vibrant -> "鲜艳"
        PaletteStyle.Content -> "内容"
        PaletteStyle.Fidelity -> "保真"
        PaletteStyle.Neutral -> "中性"
    }

    fun transportLabel(t: String) = when (t) {
        "spp" -> "优先 SPP"
        "ble" -> "仅 BLE"
        else -> "自动"
    }

    fun toast(s: String) = Toast.makeText(context, s, Toast.LENGTH_SHORT).show()

    /** 与 SF SettingsPage.saveReconnectParams 一致：失焦时夹紧并保存。 */
    fun saveReconnectParams() {
        fun clamp(s: String, min: Int, max: Int, fallback: Int): Int =
            (s.trim().toIntOrNull() ?: fallback).coerceIn(min, max)
        reconnectDelay = clamp(reconnectDelayText, 1, 600, p.reconnectDelaySeconds)
        reconnectMax = clamp(reconnectMaxText, 1, 50, p.reconnectMax)
        sendDelay = clamp(sendDelayText, 0, 500, p.installSendDelayMs)
        p.reconnectDelaySeconds = reconnectDelay
        p.reconnectMax = reconnectMax
        p.installSendDelayMs = sendDelay
        reconnectDelayText = reconnectDelay.toString()
        reconnectMaxText = reconnectMax.toString()
        sendDelayText = sendDelay.toString()
    }

    val stats = p.stats
    val statsText = "总请求 ${stats[0]} · 成功 ${stats[1]} · 失败 ${stats[2]}"
    val bottomInset = with(LocalDensity.current) { WindowInsets.systemBars.getBottom(this).toDp() }

    MochiLazyLargeTitleScaffold(title = "设置", listState = NextNav.listStateFor("settings")) {
        valueRow(
            key = "scheme", title = "外观模式",
            value = schemeLabel(scheme),
            onClick = {
                val modes = listOf(
                    ColorSchemeMode.System, ColorSchemeMode.Light, ColorSchemeMode.Dark,
                    ColorSchemeMode.MonetSystem, ColorSchemeMode.MonetLight, ColorSchemeMode.MonetDark,
                )
                choice = ChoiceSheet(
                    title = "外观模式",
                    options = modes.map { m ->
                        ChoiceOption(
                            label = schemeLabel(m),
                            selected = m == scheme,
                            onClick = { updateTheme(mode = m) },
                        )
                    },
                )
            },
        )
        mochiListSection(key = "theme_color") {
            row("key_color") {
                val colorName = NextTheme.PRESET_COLORS.firstOrNull { it.second == keyColor }?.first
                    ?: "自定义 #${(keyColor and 0xFFFFFFL).toString(16).padStart(6, '0').uppercase()}"
                MochiListRow(
                    title = "主题色",
                    subtitle = "选择预设种子色，或自定义调色板与彩度",
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Canvas(Modifier.width(18.dp).height(18.dp)) {
                                drawCircle(Color(keyColor))
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(colorName, style = TextStyle(fontSize = 13.sp))
                        }
                    },
                    onClick = {
                        choice = ChoiceSheet(
                            title = "主题色",
                            options = NextTheme.PRESET_COLORS.map { (name, value) ->
                                ChoiceOption(
                                    label = name,
                                    selected = value == keyColor,
                                    subtitle = "#${(value and 0xFFFFFFL).toString(16).padStart(6, '0').uppercase()}",
                                    swatch = value,
                                    onClick = { updateTheme(color = value) },
                                )
                            } + ChoiceOption(
                                label = "自定义…",
                                selected = NextTheme.PRESET_COLORS.none { it.second == keyColor },
                                subtitle = "调色板选色 + 彩度调节",
                                swatch = NextTheme.customColor(context),
                                dismissOnClick = false,
                                onClick = { choice = null; customColorSheet = true },
                            ),
                        )
                    },
                )
            }
            row("palette") {
                MochiListRow(
                    title = "色板风格",
                    subtitle = "取色算法（PaletteStyle）",
                    trailing = { Text(paletteLabel(palette), style = TextStyle(fontSize = 13.sp)) },
                    onClick = {
                        choice = ChoiceSheet(
                            title = "色板风格",
                            options = PaletteStyle.entries.map { s ->
                                ChoiceOption(
                                    label = paletteLabel(s),
                                    selected = s == palette,
                                    onClick = { updateTheme(style = s) },
                                )
                            },
                        )
                    },
                )
            }
            row("pure_black") {
                MochiListRow(
                    title = "纯黑深色",
                    subtitle = "深色模式下使用纯黑画布",
                    trailing = { MochiSwitch(checked = pureBlack, onCheckedChange = { updateTheme(black = it) }) },
                )
            }
        }
        valueRow(
            key = "transport", title = "连接传输方式",
            value = transportLabel(transport),
            onClick = {
                choice = ChoiceSheet(
                    title = "连接传输方式",
                    options = listOf("auto", "spp", "ble").map { t ->
                        ChoiceOption(
                            label = transportLabel(t),
                            selected = t == transport,
                            onClick = { transport = t; p.transportMode = t },
                        )
                    },
                )
            },
        )
        toggleRow(
            key = "concurrent", title = "多设备同时连接",
            subtitle = "开启后可同时连接多台手环",
            checked = concurrent,
            onChange = { concurrent = it; MainActivity.setConcurrent(it) },
        )
        toggleRow(
            key = "autoreconn", title = "意外断开后自动重连",
            checked = autoReconnect,
            onChange = { autoReconnect = it; p.isAutoReconnectEnabled = it },
        )
        toggleRow(
            key = "autostart", title = "启动后自动连接上次设备",
            subtitle = "每次打开应用时自动尝试连接上一次连接的设备",
            checked = autoConnectOnStart,
            onChange = { autoConnectOnStart = it; p.isAutoConnectOnStartEnabled = it },
        )
        mochiListSection(key = "reconn_params") {
            row("reconn_delay") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    Text("重连间隔（秒）", modifier = Modifier.weight(1f))
                    MochiTextField(
                        value = reconnectDelayText,
                        onValueChange = { reconnectDelayText = it },
                        placeholder = "1-600",
                        modifier = Modifier.width(96.dp).onFocusChanged { if (!it.isFocused) saveReconnectParams() },
                    )
                }
            }
            row("reconn_max") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    Text("重连次数上限", modifier = Modifier.weight(1f))
                    MochiTextField(
                        value = reconnectMaxText,
                        onValueChange = { reconnectMaxText = it },
                        placeholder = "1-50",
                        modifier = Modifier.width(96.dp).onFocusChanged { if (!it.isFocused) saveReconnectParams() },
                    )
                }
            }
        }
        toggleRow(
            key = "autobridge", title = "自动桥接最近应用",
            subtitle = "快应用上线后自动重新握手",
            checked = autoBridge,
            onChange = { autoBridge = it; p.isAutoBridgeRecentEnabled = it },
        )
        mochiListSection(key = "senddelay") {
            row("senddelay") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    Text("安装分片发送延迟（毫秒）", modifier = Modifier.weight(1f))
                    MochiTextField(
                        value = sendDelayText,
                        onValueChange = { sendDelayText = it },
                        placeholder = "0-500",
                        modifier = Modifier.width(96.dp).onFocusChanged { if (!it.isFocused) saveReconnectParams() },
                    )
                }
            }
        }
        mochiListSection(key = "bind") {
            row("bind") {
                MochiListRow(
                    title = context.getString(R.string.set_bind_entry_title),
                    subtitle = context.getString(R.string.set_bind_entry_desc),
                    chevron = true,
                    onClick = {
                        cn.b4qaq.simplefetchdroid.ui.compose.NextIme.hide(context)
                        NextNav.bindDialogRequest++
                    },
                )
            }
        }
        mochiListSection(key = "about") {
            row("stats") { MochiListRow(title = "历史统计", value = statsText) }
            row("reset_stats") {
                MochiListRow(title = "重置统计", onClick = {
                    NextLinkManager.appendLocalLog("统计已重置")
                    toast("本次会话统计将随下次断开重新累计")
                })
            }
            row("about_page") {
                MochiListRow(
                    title = "关于",
                    subtitle = "开源项目 / 作者 / 开发者模式",
                    chevron = true,
                    onClick = { NextNav.push(cn.b4qaq.simplefetchdroid.ui.compose.Screen.About) },
                )
            }
        }
        item(key = "bottom_pad") { Spacer(Modifier.height(112.dp + bottomInset)) }
    }
    val activeChoice = choice
    if (activeChoice != null) {
        ChoiceSheetDialog(activeChoice) { choice = null }
    }
    if (customColorSheet) {
        CustomColorDialog(
            initialColor = NextTheme.customColor(context),
            initialChroma = NextTheme.customChroma(context),
            onApply = { argb, chroma ->
                NextTheme.setCustomColor(context, argb)
                NextTheme.setCustomChroma(context, chroma)
                updateTheme(color = argb)
            },
            onDismiss = { customColorSheet = false },
        )
    }
}

// ==================== 关于页（设置底部进入，含开源项目、作者署名与开发者模式） ====================

private const val NEXT_APP_REPO = "https://github.com/xizoia/SimpleFetch-Android-app-SimpleFetchDroid-Next"

/** 所有使用的开源项目：{名称, 说明, 网址}（与主线 SettingsPage.PROJECTS 一致）。 */
private val OPEN_SOURCE_PROJECTS = arrayOf(
    arrayOf("SimpleFetch（B4QAQ）", "小米手环/手表互联协议，本应用桥接逻辑来源",
        "https://github.com/B4QAQ/SimpleFetch-AstroBoxV2-Plugins"),
    arrayOf("AstroBox V2", "SimpleFetch 原 Rust 宿主，本应用移植来源", ""),
    arrayOf("Gadgetbridge", "V2 帧协议（SppPacketV2）参考实现",
        "https://github.com/Freeyourgadget/Gadgetbridge"),
    arrayOf("Android Open Source Project", "Android 平台基础（AOSP）",
        "https://source.android.com"),
    arrayOf("AuthKey 提取器", "提取器由该站点提供",
        "https://ikun-cxkpro.top/miwear-auth/"),
    arrayOf("Mochi Compose", "本应用界面组件库（iOS 风格动效与毛玻璃）",
        "https://github.com/feice11/mochi-compose"),
    arrayOf("SimpleFetchDroid", "本应用主线实现（SF Next 功能对齐来源）",
        "https://github.com/xizoia/SimpleFetch-Android-app-SimpleFetchDroid"),
)

@Composable
fun AboutPage() {
    val context = LocalContext.current
    val p = NextLinkManager.prefs()
    var devUnlocked by remember { mutableStateOf(p.isDeveloperModeUnlocked) }
    var devEnabled by remember { mutableStateOf(p.isDeveloperModeEnabled) }
    var tapCount by remember { mutableIntStateOf(0) }
    var lastTap by remember { mutableLongStateOf(0L) }
    var tapsRemaining by remember { mutableIntStateOf(0) }

    fun openUrl(url: String) {
        try {
            context.startActivity(android.content.Intent(
                android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)
            ))
        } catch (_: Exception) { }
    }

    MochiLazyLargeTitleScaffold(
        title = "关于",
        listState = NextNav.listStateFor("about"),
        navigationIcon = { NextBackButton { NextNav.pop() } },
    ) {
        mochiListSection(key = "app") {
            row("version") {
                MochiListRow(
                    title = context.getString(R.string.about_title),
                    value = "v${cn.b4qaq.simplefetchdroid.BuildConfig.VERSION_NAME}" +
                        " (${cn.b4qaq.simplefetchdroid.BuildConfig.VERSION_CODE})",
                )
            }
            row("author") {
                // 与主线一致：连续点击作者署名 7 次（2 秒内）解锁开发者模式
                MochiListRow(
                    title = context.getString(R.string.about_developer),
                    subtitle = if (tapsRemaining > 0) "再点击 $tapsRemaining 次解锁开发者模式" else null,
                    onClick = {
                        val now = System.currentTimeMillis()
                        tapCount = if (now - lastTap > 2000L) 1 else tapCount + 1
                        lastTap = now
                        if (!p.isDeveloperModeUnlocked) {
                            tapsRemaining = 7 - tapCount
                            if (tapCount >= 7) {
                                tapCount = 0
                                tapsRemaining = 0
                                devUnlocked = true
                                p.isDeveloperModeUnlocked = true
                                Toast.makeText(context, R.string.dev_mode_unlocked, Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                )
            }
            row("repo") {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    MochiButton(onClick = { openUrl(NEXT_APP_REPO) }, modifier = Modifier.fillMaxWidth()) {
                        Text(context.getString(R.string.about_open_source))
                    }
                }
            }
        }
        if (devUnlocked) {
            mochiListSection(key = "dev") {
                row("dev_mode") {
                    MochiListRow(
                        title = "开发者模式",
                        subtitle = "显示文件投送 / WS 上屏等高级功能",
                        trailing = {
                            MochiSwitch(checked = devEnabled, onCheckedChange = {
                                devEnabled = it; p.isDeveloperModeEnabled = it
                            })
                        },
                    )
                }
            }
        }
        mochiListSection(key = "projects") {
            row("projects_label") {
                Text(
                    context.getString(R.string.about_projects),
                    color = NextNav.themeController?.currentColorScheme()?.onSurfaceVariant
                        ?: androidx.compose.ui.graphics.Color(0xFF9AA0A6),
                    style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            for ((name, desc, url) in OPEN_SOURCE_PROJECTS) {
                row("proj_$name") {
                    MochiListRow(
                        title = name,
                        subtitle = if (url.isEmpty()) desc else "$desc\n$url",
                        chevron = url.isNotEmpty(),
                        onClick = { if (url.isNotEmpty()) openUrl(url) },
                    )
                }
            }
        }
        mochiListSection(key = "desc") {
            row("desc") {
                Text(
                    context.getString(R.string.about_desc),
                    color = NextNav.themeController?.currentColorScheme()?.onSurfaceVariant
                        ?: androidx.compose.ui.graphics.Color(0xFF9AA0A6),
                    style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }
}

// ==================== 通知同步页 ====================

@Composable
fun NotificationSyncPage() {
    val context = LocalContext.current
    val p = NextLinkManager.prefs()
    var enabled by remember { mutableStateOf(p.isNotificationSyncEnabled) }
    var showSystem by remember { mutableStateOf(p.isNotificationShowSystemApps) }
    var listenerEnabled by remember { mutableStateOf(false) }
    var pkgList by remember { mutableStateOf(listOf<Pair<String, String>>()) }
    var filter by remember { mutableStateOf("") }
    var allowedRev by remember { mutableIntStateOf(0) }
    val allowedSet = remember(allowedRev) { p.notificationApps.toSet() }

    fun refreshListenerState() {
        val raw = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: ""
        listenerEnabled = raw.split(":").any {
            it.equals(context.packageName, ignoreCase = true) || it.endsWith("/" + context.packageName) || it.contains(context.packageName)
        }
    }

    // 从系统通知使用权页返回时同步 Prefs 与授权状态，避免开关显示与实际状态不一致
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        enabled = p.isNotificationSyncEnabled
        refreshListenerState()
    }

    LaunchedEffect(Unit) {
        refreshListenerState()
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val out = ArrayList<Pair<String, String>>()
        for (ri in pm.queryIntentActivities(intent, 0)) {
            val pkg = ri.activityInfo.packageName
            if (pkg == context.packageName) continue
            val label = ri.loadLabel(pm)?.toString() ?: pkg
            out.add(pkg to label)
        }
        pkgList = out.sortedBy { it.second }
    }

    fun allowed(): MutableSet<String> = p.notificationApps.toMutableSet()

    MochiLazyLargeTitleScaffold(
        title = "通知同步",
        listState = NextNav.listStateFor("notifsync"),
        navigationIcon = { NextBackButton { NextNav.pop() } },
    ) {
        toggleRow(
            key = "notif_on", title = context.getString(R.string.notif_enable),
            subtitle = if (enabled && !listenerEnabled)
                context.getString(R.string.notif_permission_hint)
            else context.getString(R.string.notif_intro),
            checked = enabled,
            onChange = {
                enabled = it
                p.isNotificationSyncEnabled = it
                // 与主线一致：仅提示授权，不自动跳转系统设置页（避免页面重建导致开关显示回弹）
                if (it && !listenerEnabled) {
                    Toast.makeText(context, R.string.notif_permission_hint, Toast.LENGTH_LONG).show()
                }
            },
        )
        mochiListSection(key = "listener") {
            row("grant") {
                MochiListRow(
                    title = context.getString(R.string.notif_permission),
                    trailing = {
                        Text(context.getString(
                            if (listenerEnabled) R.string.notif_permission_granted
                            else R.string.notif_permission_denied
                        ))
                    },
                    onClick = {
                        try {
                            context.startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))
                        } catch (_: Exception) { }
                    },
                )
            }
            row("session") {
                MochiListRow(
                    title = "设备会话",
                    trailing = { Text(if (NextLinkManager.activeSession()?.isAuthed() == true) "已连接" else "未连接") },
                )
            }
        }
        toggleRow(
            key = "showsys", title = context.getString(R.string.notif_show_system),
            checked = showSystem,
            onChange = { showSystem = it; p.isNotificationShowSystemApps = it },
        )
        mochiListSection(key = "apps") {
            row("search") {
                MochiTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    placeholder = "搜索应用",
                )
            }
            row("select_all") {
                MochiListRow(
                    title = context.getString(R.string.notif_select_all),
                    subtitle = "按当前显示的系统应用开关与搜索条件全选",
                    onClick = {
                        val set = allowed()
                        var n = 0
                        for ((pkg, label) in pkgList) {
                            if (!showSystem && isSystemApp(context, pkg)) continue
                            if (filter.isNotEmpty() && !label.contains(filter, true) && !pkg.contains(filter, true)) continue
                            set.add(pkg)
                            n++
                        }
                        p.notificationApps = set
                        allowedRev++
                        Toast.makeText(context, context.getString(R.string.notif_select_all_done, n), Toast.LENGTH_SHORT).show()
                    },
                )
            }
            row("remove_all") {
                MochiListRow(
                    title = context.getString(R.string.notif_remove_all),
                    onClick = {
                        p.notificationApps = emptySet()
                        allowedRev++
                        Toast.makeText(context, R.string.notif_remove_all_done, Toast.LENGTH_SHORT).show()
                    },
                )
            }
            for ((pkg, label) in pkgList) {
                if (!showSystem && isSystemApp(context, pkg)) continue
                if (filter.isNotEmpty() && !label.contains(filter, true) && !pkg.contains(filter, true)) continue
                row("a_$pkg") {
                    MochiListRow(
                        title = label,
                        subtitle = pkg,
                        trailing = {
                            MochiSwitch(checked = allowedSet.contains(pkg), onCheckedChange = { on ->
                                val set = allowed()
                                if (on) set.add(pkg) else set.remove(pkg)
                                p.notificationApps = set
                                // 立即触发重组，避免 MochiSwitch 显示状态回弹（重进才更新）
                                allowedRev++
                            })
                        },
                    )
                }
            }
        }
    }
}

private fun isSystemApp(context: android.content.Context, pkg: String): Boolean = try {
    val ai = context.packageManager.getApplicationInfo(pkg, 0)
    (ai.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
} catch (_: Exception) { false }
