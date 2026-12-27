package com.chiyin.carmusic.playback

import android.view.KeyEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 方向盘按键只适配切歌两个动作，其余媒体键保持系统默认行为。 */
enum class SteeringKeyAction(val id: String, val label: String) {
    PREVIOUS("previous", "上一曲"),
    NEXT("next", "下一曲"),
}

data class SteeringKeyCapture(
    val id: Long,
    val action: SteeringKeyAction,
    val keyCode: Int,
)

/**
 * Activity 与 PlaybackService 在同一进程内共享的按键学习/映射状态。
 *
 * 车机方向盘键既可能以普通 KeyEvent 送到 Activity，也可能以 MEDIA_BUTTON 送到 MediaSession。
 * 两条路径都先交给这里；学习阶段拦截按键完成采集，非学习阶段把用户映射的键解析成上一曲/下一曲。
 */
object SteeringWheelKeyAdapter {
    const val UNBOUND = -1

    private val _learning = MutableStateFlow<SteeringKeyAction?>(null)
    val learning: StateFlow<SteeringKeyAction?> = _learning.asStateFlow()

    private val _capture = MutableStateFlow<SteeringKeyCapture?>(null)
    val capture: StateFlow<SteeringKeyCapture?> = _capture.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    @Volatile
    var previousKeyCode: Int = UNBOUND
        private set

    @Volatile
    var nextKeyCode: Int = UNBOUND
        private set

    @Volatile
    var commandHandler: ((SteeringKeyAction) -> Unit)? = null

    private var nextCaptureId = 1L
    private var capturedAtMs = 0L

    fun updateMappings(previous: Int, next: Int) {
        previousKeyCode = previous.takeIf { it > 0 } ?: UNBOUND
        nextKeyCode = next.takeIf { it > 0 } ?: UNBOUND
    }

    fun startLearning(action: SteeringKeyAction) {
        _capture.value = null
        _notice.value = null
        _learning.value = action
    }

    fun cancelLearning() {
        _learning.value = null
    }

    fun consumeCapture() {
        _capture.value = null
    }

    fun showNotice(message: String) {
        _notice.value = message
    }

    fun clearNotice() {
        _notice.value = null
    }

    /** 处理一个按键事件；返回 true 表示该事件已被学习流程吃掉，不能再触发播放操作。 */
    fun captureKey(keyCode: Int): Boolean {
        val action = _learning.value ?: return false
        if (!isBindableKey(keyCode)) {
            _notice.value = "这个按键不能用于切歌，请按方向盘上的上一曲 / 下一曲键"
            return true
        }
        val event = SteeringKeyCapture(id = nextCaptureId++, action = action, keyCode = keyCode)
        capturedAtMs = System.currentTimeMillis()
        _learning.value = null
        _capture.value = event
        _notice.value = null
        return true
    }

    /** 学习时按下的同一按键，其 ACTION_UP 也要吞掉，避免松开时误触发上一曲/下一曲。 */
    fun shouldSwallowRelease(keyCode: Int): Boolean =
        keyCode == _capture.value?.keyCode && System.currentTimeMillis() - capturedAtMs < 1200L

    fun resolve(keyCode: Int): SteeringKeyAction? = when (keyCode) {
        UNBOUND -> null
        nextKeyCode -> SteeringKeyAction.NEXT
        previousKeyCode -> SteeringKeyAction.PREVIOUS
        else -> null
    }

    fun isBindableKey(keyCode: Int): Boolean {
        if (keyCode <= 0) return false
        return keyCode != KeyEvent.KEYCODE_BACK &&
            keyCode != KeyEvent.KEYCODE_HOME &&
            keyCode != KeyEvent.KEYCODE_APP_SWITCH &&
            keyCode != KeyEvent.KEYCODE_POWER &&
            keyCode != KeyEvent.KEYCODE_MENU &&
            keyCode != KeyEvent.KEYCODE_VOLUME_UP &&
            keyCode != KeyEvent.KEYCODE_VOLUME_DOWN &&
            keyCode != KeyEvent.KEYCODE_VOLUME_MUTE
    }

    fun keyLabel(keyCode: Int): String = when (keyCode) {
        UNBOUND -> "未适配"
        KeyEvent.KEYCODE_MEDIA_PREVIOUS -> "媒体上一曲键"
        KeyEvent.KEYCODE_MEDIA_NEXT -> "媒体下一曲键"
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> "媒体播放/暂停键"
        KeyEvent.KEYCODE_MEDIA_PLAY -> "媒体播放键"
        KeyEvent.KEYCODE_MEDIA_PAUSE -> "媒体暂停键"
        KeyEvent.KEYCODE_DPAD_LEFT -> "左方向键"
        KeyEvent.KEYCODE_DPAD_RIGHT -> "右方向键"
        KeyEvent.KEYCODE_DPAD_UP -> "上方向键"
        KeyEvent.KEYCODE_DPAD_DOWN -> "下方向键"
        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> "确认键"
        KeyEvent.KEYCODE_HEADSETHOOK -> "耳机接听键"
        else -> "按键代码 $keyCode"
    }
}