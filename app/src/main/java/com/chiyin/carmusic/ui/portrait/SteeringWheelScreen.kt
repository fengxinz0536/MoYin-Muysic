package com.chiyin.carmusic.ui.portrait

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chiyin.carmusic.R
import com.chiyin.carmusic.playback.PlayerViewModel
import com.chiyin.carmusic.playback.SteeringKeyAction
import com.chiyin.carmusic.playback.SteeringWheelKeyAdapter
import com.chiyin.carmusic.ui.theme.AppButtonShape
import com.chiyin.carmusic.ui.theme.MengYinTheme
import com.chiyin.carmusic.ui.theme.Skin
import kotlinx.coroutines.delay

/**
 * 方向盘按键适配页：只学习上一曲 / 下一曲两个动作，按提示按下实体键即可保存。
 * 学习期间同时监听 Activity KeyEvent 与 MediaSession MEDIA_BUTTON，兼容普通车机按键和系统媒体键。
 */
@Composable
fun SteeringWheelScreen(
    viewModel: PlayerViewModel,
    skin: Skin,
    onBack: () -> Unit,
) {
    val colors = MengYinTheme.colors
    val learning by SteeringWheelKeyAdapter.learning.collectAsStateWithLifecycle()
    val notice by SteeringWheelKeyAdapter.notice.collectAsStateWithLifecycle()
    val previousKey by viewModel.steeringPrevKeyCode.collectAsStateWithLifecycle()
    val nextKey by viewModel.steeringNextKeyCode.collectAsStateWithLifecycle()

    DisposableEffect(Unit) {
        onDispose { SteeringWheelKeyAdapter.cancelLearning() }
    }
    LaunchedEffect(notice) {
        if (notice != null) {
            delay(4000L)
            SteeringWheelKeyAdapter.clearNotice()
        }
    }
    LaunchedEffect(learning) {
        if (learning != null) {
            delay(10_000L)
            if (SteeringWheelKeyAdapter.learning.value == learning) {
                SteeringWheelKeyAdapter.cancelLearning()
                SteeringWheelKeyAdapter.showNotice("等待超时，请点击操作重新适配")
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxHeight < 420.dp
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 1440.dp)
                        .fillMaxWidth()
                        .padding(
                            start = 16.dp,
                            end = 20.dp,
                            top = if (compact) 4.dp else 12.dp,
                            bottom = if (compact) 5.dp else 10.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (compact) 34.dp else 40.dp)
                            .clip(CircleShape)
                            .background(colors.surface)
                            .clickable(role = Role.Button, onClick = onBack),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = "返回",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(if (compact) 19.dp else 22.dp),
                        )
                    }
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(
                            text = "方向盘按键适配",
                            color = colors.textPrimary,
                            fontSize = if (compact) 19.sp else 25.sp,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        Text(
                            text = "仅适配上一曲 / 下一曲",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.divider))
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = if (compact) 7.dp else 16.dp,
                        bottom = if (compact) 8.dp else 28.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(if (compact) 7.dp else 12.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(if (compact) 11.dp else 14.dp))
                        .background(colors.surface)
                        .padding(
                            horizontal = 14.dp,
                            vertical = if (compact) 8.dp else 14.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 6.dp),
                ) {
                    Text(
                        text = "按下方向盘上的切歌键完成学习",
                        color = colors.textPrimary,
                        fontSize = if (compact) 13.sp else 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (compact) {
                            "点击下方“上一曲 / 下一曲”，再按方向盘对应按键；10 秒未按键会自动取消。"
                        } else {
                            "点击下面“上一曲”或“下一曲”，再按下方向盘对应按键。适配后应用在前台或后台都能响应；其他方向盘按键不受影响。"
                        },
                        color = colors.textSecondary,
                        fontSize = if (compact) 11.sp else 13.sp,
                        lineHeight = if (compact) 15.sp else 19.sp,
                    )
                }

                if (notice != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.accent.copy(alpha = 0.14f))
                            .padding(horizontal = 14.dp, vertical = if (compact) 6.dp else 10.dp),
                    ) {
                        Text(
                            notice.orEmpty(),
                            color = colors.accent,
                            fontSize = if (compact) 11.sp else 13.sp,
                            lineHeight = if (compact) 15.sp else 18.sp,
                        )
                    }
                }

                if (compact) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(11.dp))
                                .background(colors.surface),
                        ) {
                            SteeringKeyRow(
                                title = "上一曲",
                                keyCode = previousKey,
                                compact = true,
                                onClick = { SteeringWheelKeyAdapter.startLearning(SteeringKeyAction.PREVIOUS) },
                            )
                        }
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(11.dp))
                                .background(colors.surface),
                        ) {
                            SteeringKeyRow(
                                title = "下一曲",
                                keyCode = nextKey,
                                compact = true,
                                onClick = { SteeringWheelKeyAdapter.startLearning(SteeringKeyAction.NEXT) },
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surface),
                    ) {
                        SteeringKeyRow(
                            title = "上一曲",
                            keyCode = previousKey,
                            onClick = { SteeringWheelKeyAdapter.startLearning(SteeringKeyAction.PREVIOUS) },
                        )
                        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.divider))
                        SteeringKeyRow(
                            title = "下一曲",
                            keyCode = nextKey,
                            onClick = { SteeringWheelKeyAdapter.startLearning(SteeringKeyAction.NEXT) },
                        )
                    }
                }

                if (previousKey != SteeringWheelKeyAdapter.UNBOUND || nextKey != SteeringWheelKeyAdapter.UNBOUND) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.End)
                            .clip(AppButtonShape)
                            .background(colors.surface)
                            .clickable(role = Role.Button) { viewModel.clearSteeringKeys() }
                            .padding(horizontal = 14.dp, vertical = if (compact) 5.dp else 8.dp),
                    ) {
                        Text("清除全部适配", color = colors.textSecondary, fontSize = if (compact) 12.sp else 13.sp)
                    }
                }
            }
        }
    }

    val currentTarget = learning
    if (currentTarget != null) {
        val focusRequester = remember { FocusRequester() }
        LaunchedEffect(currentTarget) {
            runCatching { focusRequester.requestFocus() }
        }
        Dialog(onDismissRequest = { SteeringWheelKeyAdapter.cancelLearning() }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .focusable()
                    // Dialog 是独立窗口，Activity.dispatchKeyEvent 收不到这里的按键；必须在弹窗内捕获。
                    .onPreviewKeyEvent { event ->
                        if (event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN && event.nativeKeyEvent.repeatCount == 0) {
                            if (SteeringWheelKeyAdapter.captureKey(event.nativeKeyEvent.keyCode)) return@onPreviewKeyEvent true
                        } else if (event.nativeKeyEvent.action == KeyEvent.ACTION_UP &&
                            SteeringWheelKeyAdapter.shouldSwallowRelease(event.nativeKeyEvent.keyCode)
                        ) {
                            return@onPreviewKeyEvent true
                        }
                        SteeringWheelKeyAdapter.learning.value != null
                    }
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.surface)
                    .padding(horizontal = 22.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "请按方向盘「${currentTarget.label}」键",
                    color = colors.textPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "正在等待按键… 10 秒内按下方向盘上对应的实体按键即可完成适配。",
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
                if (notice != null) {
                    Text(
                        text = notice.orEmpty(),
                        color = colors.accent,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .clip(AppButtonShape)
                        .background(colors.accent)
                        .clickable(role = Role.Button) { SteeringWheelKeyAdapter.cancelLearning() }
                        .padding(horizontal = 22.dp, vertical = 9.dp),
                ) {
                    Text("取消", color = colors.onAccent, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun SteeringKeyRow(
    title: String,
    keyCode: Int,
    compact: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = MengYinTheme.colors
    val bound = keyCode != SteeringWheelKeyAdapter.UNBOUND
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = if (compact) 9.dp else 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp)) {
            Text(
                title,
                color = colors.textPrimary,
                fontSize = if (compact) 14.sp else 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = if (bound) {
                    "已适配：${SteeringWheelKeyAdapter.keyLabel(keyCode)}（代码 $keyCode）"
                } else {
                    "未适配 · 点击后按下方向盘按键"
                },
                color = if (bound) colors.textSecondary else colors.textSecondary.copy(alpha = 0.8f),
                fontSize = if (compact) 11.sp else 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = if (bound) "重新适配" else "开始适配",
            color = colors.accent,
            fontSize = if (compact) 12.sp else 14.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}