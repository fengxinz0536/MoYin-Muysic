package com.chiyin.carmusic.data

import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration

/** 首次启动选择的设备形态；决定主界面布局、方向策略和设置项显示。 */
enum class DeviceMode(val id: String, val label: String, val subtitle: String) {
    PHONE("phone", "手机", "竖屏优先，底部导航，单手操作更顺手"),
    TABLET("tablet", "平板", "横竖屏自适应，宽屏侧边导航与双栏播放"),
    CAR("car", "车机", "固定横屏，大按钮与完整车机专属设置");

    companion object {
        fun fromId(value: String?): DeviceMode? = entries.firstOrNull { it.id == value }
    }
}

/** 设备模式加载状态；selected 为 null 表示尚未完成首次选择。 */
data class DeviceModeState(
    val loaded: Boolean = false,
    val selected: DeviceMode? = null,
)

/** 根据系统特性与屏幕尺寸给出首次选择时的推荐项，用户仍可手动改选。 */
fun recommendDeviceMode(context: Context): DeviceMode {
    val pm = context.packageManager
    val config = context.resources.configuration
    val isCarUi = (config.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_CAR
    val isAutomotive = runCatching {
        pm.hasSystemFeature("android.hardware.type.automotive")
    }.getOrDefault(false)
    if (isCarUi || isAutomotive) return DeviceMode.CAR
    if (config.smallestScreenWidthDp >= 600) return DeviceMode.TABLET
    return DeviceMode.PHONE
}
