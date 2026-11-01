/*
 * Copyright (c) 2026. Fusion project - screenshot provider for LLM perception.
 */

package top.xjunz.tasker.task.llm

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.os.Build
import android.util.Base64
import androidx.annotation.RequiresApi
import kotlinx.coroutines.suspendCancellableCoroutine
import top.xjunz.tasker.service.a11yAutomatorService
import top.xjunz.tasker.service.uiAutomation
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * 截图供给器：为 LLM 感知层提供当前屏幕位图。
 *
 * 统一走特权 UiAutomation.takeScreenshot()（A11yAutomatorService 实现了
 * IUiAutomationConnection AIDL 接口，onServiceConnected 时已 connect 持有真实实例；
 * Shizuku 模式下同为 UiAutomation 真实实例）。此路径无 API 级别限制，
 * 也无需 canTakeScreenshot capability。
 *
 * 输出统一为 JPEG data URL（base64），最长边压缩到 1280 以控制 token 消耗。
 *
 * @author fusion 2026/11/1
 */
object ScreenshotProvider {

    private const val MAX_EDGE = 1280
    private const val JPEG_QUALITY = 60

    suspend fun takeScreenshot(): Bitmap {
        // A11yAutomatorService.takeScreenshot(crop, rotation) 内部转发到已连接的
        // UiAutomationHidden（即真实 UiAutomation），返回整屏 Bitmap
        val service = a11yAutomatorService
        return service.takeScreenshot(Rect(0, 0, Int.MAX_VALUE, Int.MAX_VALUE), 0)
    }

    /** 截图并压缩为 JPEG data URL（可直接放进 OpenAI 兼容 image_url） */
    suspend fun takeScreenshotAsDataUrl(): String {
        val raw = takeScreenshot()
        val scaled = scaleDown(raw)
        val bitmap = if (scaled !== raw) {
            raw.recycle()
            scaled
        } else raw
        val bytes = ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            out.toByteArray()
        }
        bitmap.recycle()
        return "data:image/jpeg;base64," +
                Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    private fun scaleDown(src: Bitmap): Bitmap {
        val maxEdge = maxOf(src.width, src.height)
        if (maxEdge <= MAX_EDGE) return src
        val scale = MAX_EDGE.toFloat() / maxEdge
        return Bitmap.createScaledBitmap(
            src, (src.width * scale).toInt().coerceAtLeast(1),
            (src.height * scale).toInt().coerceAtLeast(1), true
        )
    }

    /** 从 JPEG 字节解码位图（供测试或外部使用） */
    fun decode(bytes: ByteArray): Bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
}
