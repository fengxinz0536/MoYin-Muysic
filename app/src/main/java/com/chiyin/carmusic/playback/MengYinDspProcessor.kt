package com.chiyin.carmusic.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * 梦音软件 DSP 音频处理器，直接挂在 Media3 AudioSink 的 PCM 管线里。
 *
 * 模块化插件链：预放大 → 10 段图形均衡（每段独立 peaking biquad）→ 低音增强（low-shelf）
 * → 立体声声场扩展（M/S 宽度）→ 软件限幅。所有计算在 Float 中完成，输入输出保持
 * 16-bit PCM，兼容 Android 5.0+ 老车机；关闭总开关时只做零改动直通。
 *
 * 配置通过 [DspConfig] 不可变快照在线更新，切换预设 / 拖滑块不会重建播放器或中断歌曲。
 */
@OptIn(UnstableApi::class)
class MengYinDspProcessor : BaseAudioProcessor() {

    @Volatile
    private var config: DspConfig = DspConfig()

    private var sampleRate: Int = 44100
    private var channelCount: Int = 2
    private var inputEncoding: Int = C.ENCODING_PCM_16BIT
    private var localVersion: Long = -1L
    private var processingNeeded: Boolean = false

    private val eqGains = FloatArray(BAND_COUNT)
    private val eqB0 = FloatArray(BAND_COUNT)
    private val eqB1 = FloatArray(BAND_COUNT)
    private val eqB2 = FloatArray(BAND_COUNT)
    private val eqA1 = FloatArray(BAND_COUNT)
    private val eqA2 = FloatArray(BAND_COUNT)
    private val activeBands = IntArray(BAND_COUNT)
    private var activeBandCount = 0

    private val eqStateL1 = FloatArray(BAND_COUNT)
    private val eqStateL2 = FloatArray(BAND_COUNT)
    private val eqStateR1 = FloatArray(BAND_COUNT)
    private val eqStateR2 = FloatArray(BAND_COUNT)

    private var bassB0 = 1f
    private var bassB1 = 0f
    private var bassB2 = 0f
    private var bassA1 = 0f
    private var bassA2 = 0f
    private var bassActive = false
    private var bassStateL1 = 0f
    private var bassStateL2 = 0f
    private var bassStateR1 = 0f
    private var bassStateR2 = 0f

    private var preampGain = 1f
    private var surroundWidth = 1f
    private var limiterEnabled = true

    /** 在线更新参数；在下一次 [queueInput] 自动重算滤波器系数，不打断当前播放。 */
    fun update(newConfig: DspConfig) {
        config = newConfig
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        // 播放管线始终请求 16-bit PCM；万一平台解码器直接给出 24-bit / float，则无损直通，
        // 不在 DSP 层抛错导致整首歌无法播放。
        inputEncoding = inputAudioFormat.encoding
        sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        channelCount = inputAudioFormat.channelCount.coerceAtLeast(1)
        localVersion = -1L
        clearFilterStates()
        return inputAudioFormat
    }

    override fun onFlush() {
        localVersion = -1L
        clearFilterStates()
    }

    override fun onReset() {
        localVersion = -1L
        clearFilterStates()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return
        val snapshot = config
        if (snapshot.version != localVersion) {
            rebuild(snapshot)
        }
        inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
        val frameBytes = channelCount * 2
        val bytes = inputBuffer.remaining()
        val process = processingNeeded &&
            inputEncoding == C.ENCODING_PCM_16BIT &&
            channelCount in 1..2 &&
            sampleRate > 0 &&
            bytes >= frameBytes
        if (!process) {
            val output = replaceOutputBuffer(bytes)
            output.order(ByteOrder.LITTLE_ENDIAN)
            output.put(inputBuffer)
            output.flip()
            return
        }

        val frames = bytes / frameBytes
        val output = replaceOutputBuffer(frames * frameBytes)
        output.order(ByteOrder.LITTLE_ENDIAN)
        if (channelCount == 2) {
            processStereo(inputBuffer, output, frames)
        } else {
            processMono(inputBuffer, output, frames)
        }
        output.flip()
        inputBuffer.position(inputBuffer.limit())
    }

    /** 立体声专用快路径：避免逐样本逐频段判断声道，减少老车机音频线程的分支与装箱开销。 */
    private fun processStereo(input: ByteBuffer, output: ByteBuffer, frames: Int) {
        val bands = activeBands
        val bandCount = activeBandCount
        val b0 = eqB0
        val b1 = eqB1
        val b2 = eqB2
        val a1 = eqA1
        val a2 = eqA2
        val l1 = eqStateL1
        val l2 = eqStateL2
        val r1 = eqStateR1
        val r2 = eqStateR2
        val preamp = preampGain
        val hasEq = bandCount > 0
        val hasBass = bassActive
        val bb0 = bassB0
        val bb1 = bassB1
        val bb2 = bassB2
        val ba1 = bassA1
        val ba2 = bassA2
        val widen = surroundWidth > 1.001f
        val width = surroundWidth
        val limiter = limiterEnabled
        var bsL1 = bassStateL1
        var bsL2 = bassStateL2
        var bsR1 = bassStateR1
        var bsR2 = bassStateR2

        for (i in 0 until frames) {
            var left = input.short * INV_PCM16
            var right = input.short * INV_PCM16

            if (preamp != 1f) {
                left *= preamp
                right *= preamp
            }

            if (hasEq) {
                for (k in 0 until bandCount) {
                    val band = bands[k]
                    val xl = left
                    val yl = b0[band] * xl + l1[band]
                    l1[band] = b1[band] * xl - a1[band] * yl + l2[band]
                    l2[band] = b2[band] * xl - a2[band] * yl
                    left = yl

                    val xr = right
                    val yr = b0[band] * xr + r1[band]
                    r1[band] = b1[band] * xr - a1[band] * yr + r2[band]
                    r2[band] = b2[band] * xr - a2[band] * yr
                    right = yr
                }
            }

            if (hasBass) {
                val xl = left
                val yl = bb0 * xl + bsL1
                bsL1 = bb1 * xl - ba1 * yl + bsL2
                bsL2 = bb2 * xl - ba2 * yl
                left = yl

                val xr = right
                val yr = bb0 * xr + bsR1
                bsR1 = bb1 * xr - ba1 * yr + bsR2
                bsR2 = bb2 * xr - ba2 * yr
                right = yr
            }

            if (widen) {
                val mid = (left + right) * 0.5f
                val side = (left - right) * 0.5f * width
                left = mid + side
                right = mid - side
            }

            if (limiter) {
                left = limitFast(left)
                right = limitFast(right)
            } else {
                if (left > 1f) left = 1f else if (left < -1f) left = -1f
                if (right > 1f) right = 1f else if (right < -1f) right = -1f
            }

            output.putShort(toPcm16Fast(left))
            output.putShort(toPcm16Fast(right))
        }

        bassStateL1 = bsL1
        bassStateL2 = bsL2
        bassStateR1 = bsR1
        bassStateR2 = bsR2
    }

    private fun processMono(input: ByteBuffer, output: ByteBuffer, frames: Int) {
        val bands = activeBands
        val bandCount = activeBandCount
        val b0 = eqB0
        val b1 = eqB1
        val b2 = eqB2
        val a1 = eqA1
        val a2 = eqA2
        val l1 = eqStateL1
        val l2 = eqStateL2
        val preamp = preampGain
        val hasEq = bandCount > 0
        val hasBass = bassActive
        val limiter = limiterEnabled
        var bsL1 = bassStateL1
        var bsL2 = bassStateL2

        for (i in 0 until frames) {
            var left = input.short * INV_PCM16
            if (preamp != 1f) left *= preamp
            if (hasEq) {
                for (k in 0 until bandCount) {
                    val band = bands[k]
                    val x = left
                    val y = b0[band] * x + l1[band]
                    l1[band] = b1[band] * x - a1[band] * y + l2[band]
                    l2[band] = b2[band] * x - a2[band] * y
                    left = y
                }
            }
            if (hasBass) {
                val x = left
                val y = bassB0 * x + bsL1
                bsL1 = bassB1 * x - bassA1 * y + bsL2
                bsL2 = bassB2 * x - bassA2 * y
                left = y
            }
            if (limiter) {
                left = limitFast(left)
            } else {
                if (left > 1f) left = 1f else if (left < -1f) left = -1f
            }
            output.putShort(toPcm16Fast(left))
        }
        bassStateL1 = bsL1
        bassStateL2 = bsL2
    }

    private fun rebuild(snapshot: DspConfig) {
        localVersion = snapshot.version
        val fs = sampleRate.toFloat()
        val nyquistGuard = fs * 0.45f

        activeBandCount = 0
        val eq = snapshot.eqEnabled
        for (band in 0 until BAND_COUNT) {
            eqGains[band] = snapshot.bandGainsDb.getOrElse(band) { 0f }.coerceIn(-12f, 12f)
            if (eq && abs(eqGains[band]) >= 0.05f) {
                val freq = min(AudioSettings.BAND_FREQUENCIES_HZ[band], nyquistGuard)
                setPeakingCoefficients(band, freq, 1.41f, eqGains[band], fs)
                activeBands[activeBandCount++] = band
            }
        }

        val bassDb = if (snapshot.enabled) snapshot.bassBoost.coerceIn(0, 100) / 100f * 9f else 0f
        bassActive = bassDb >= 0.05f
        if (bassActive) {
            setLowShelfCoefficients(min(105f, nyquistGuard), 0.7f, bassDb, fs)
        }

        val userSurround = if (snapshot.enabled) snapshot.surround.coerceIn(0, 100) / 100f * 1.1f else 0f
        surroundWidth = 1f + userSurround
        preampGain = if (snapshot.enabled) {
            10f.pow(snapshot.preampDb.coerceIn(AudioSettings.MIN_PREAMP_DB, AudioSettings.MAX_PREAMP_DB) / 20f)
        } else {
            1f
        }
        limiterEnabled = snapshot.limiterEnabled

        processingNeeded = snapshot.enabled && (
            activeBandCount > 0 ||
                bassActive ||
                surroundWidth > 1.001f ||
                abs(preampGain - 1f) > 0.001f
            )
    }

    private fun setPeakingCoefficients(band: Int, freq: Float, q: Float, gainDb: Float, fs: Float) {
        val a = 10f.pow(gainDb / 40f)
        val w0 = 2.0 * PI * freq / fs
        val cosW0 = cos(w0).toFloat()
        val alpha = (sin(w0) / (2.0 * q)).toFloat()
        val b0 = 1f + alpha * a
        val b1 = -2f * cosW0
        val b2 = 1f - alpha * a
        val a0 = 1f + alpha / a
        val a1 = -2f * cosW0
        val a2 = 1f - alpha / a
        val invA0 = 1f / a0
        eqB0[band] = b0 * invA0
        eqB1[band] = b1 * invA0
        eqB2[band] = b2 * invA0
        eqA1[band] = a1 * invA0
        eqA2[band] = a2 * invA0
    }

    private fun setLowShelfCoefficients(freq: Float, slope: Float, gainDb: Float, fs: Float) {
        val a = 10f.pow(gainDb / 40f)
        val w0 = 2.0 * PI * freq / fs
        val cosW0 = cos(w0).toFloat()
        val sinW0 = sin(w0).toFloat()
        val alpha = sinW0 / 2f * sqrt((a + 1f / a) * (1f / slope - 1f) + 2f)
        val twoSqrtAAlpha = 2f * sqrt(a) * alpha
        val b0 = a * ((a + 1f) - (a - 1f) * cosW0 + twoSqrtAAlpha)
        val b1 = 2f * a * ((a - 1f) - (a + 1f) * cosW0)
        val b2 = a * ((a + 1f) - (a - 1f) * cosW0 - twoSqrtAAlpha)
        val a0 = (a + 1f) + (a - 1f) * cosW0 + twoSqrtAAlpha
        val a1 = -2f * ((a - 1f) + (a + 1f) * cosW0)
        val a2 = (a + 1f) + (a - 1f) * cosW0 - twoSqrtAAlpha
        val invA0 = 1f / a0
        bassB0 = b0 * invA0
        bassB1 = b1 * invA0
        bassB2 = b2 * invA0
        bassA1 = a1 * invA0
        bassA2 = a2 * invA0
    }

    /** 软限幅：0.85 以下原样通过，超出部分用 tanh 平滑压到 1.0，避免增益叠加后硬削波。 */
    private fun limitFast(value: Float): Float {
        val magnitude = if (value < 0f) -value else value
        if (magnitude <= 0.85f) return value
        val compressed = 0.85f + 0.15f * tanh(((magnitude - 0.85f) / 0.15f).toDouble()).toFloat()
        return if (value < 0f) -compressed else compressed
    }

    /** 2 的幂缩放可直接按位精确还原 16-bit PCM，避免每样本调用 round() 带来的额外开销。 */
    private fun toPcm16Fast(value: Float): Short {
        val scaled = (value * 32768f).toInt()
        return when {
            scaled > 32767 -> Short.MAX_VALUE
            scaled < -32768 -> Short.MIN_VALUE
            else -> scaled.toShort()
        }
    }

    private fun clearFilterStates() {
        eqStateL1.fill(0f)
        eqStateL2.fill(0f)
        eqStateR1.fill(0f)
        eqStateR2.fill(0f)
        bassStateL1 = 0f
        bassStateL2 = 0f
        bassStateR1 = 0f
        bassStateR2 = 0f
    }

    private companion object {
        const val BAND_COUNT = AudioSettings.EQ_BAND_COUNT
        const val INV_PCM16 = 1f / 32768f
    }
}