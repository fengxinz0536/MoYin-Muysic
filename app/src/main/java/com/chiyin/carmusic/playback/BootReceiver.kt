package com.chiyin.carmusic.playback

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * 车机开机后提前建立 MediaSession，让氢桌面等第三方桌面能立即发现并绑定梦音；
 * 这里只启动服务、不自动播放，避免违背“启动后保持暂停”的使用习惯。
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        runCatching {
            context.startService(
                Intent(context, PlaybackService::class.java).setAction(PlaybackService.ACTION_PREPARE_SESSION)
            )
        }
    }
}