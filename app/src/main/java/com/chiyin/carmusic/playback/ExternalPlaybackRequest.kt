package com.chiyin.carmusic.playback

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 外部入口（氢桌面插件 / 媒体键）要求播放，但队列需要界面里的完整在线解析或软件解码时，
 * 通过这个进程内事件让 MainActivity 恢复现场后立刻开始播放。
 */
object ExternalPlaybackRequest {
    private val _requests = MutableStateFlow(0L)
    val requests: StateFlow<Long> = _requests.asStateFlow()

    fun requestPlay() {
        _requests.value = _requests.value + 1L
    }
}