/*
 * Copyright (c) 2026. Fusion project - Hardware action registry.
 */

package top.xjunz.tasker.task.applet.option.registry

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import kotlinx.coroutines.suspendCancellableCoroutine
import top.xjunz.tasker.Preferences
import top.xjunz.tasker.R
import top.xjunz.tasker.app
import top.xjunz.tasker.engine.applet.action.emptyArgOptimisticAction
import top.xjunz.tasker.engine.applet.action.singleArgAction
import top.xjunz.tasker.engine.applet.base.AppletResult
import top.xjunz.tasker.task.applet.anno.AppletOrdinal
import top.xjunz.tasker.task.applet.value.VariantArgType
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * 硬件/媒体动作注册表：
 * - [toggleFlashlight]：手电筒开关（直接取反，状态保存在 Preferences）
 * - [turnVolumeUp]：媒体音量+
 * - [turnVolumeDown]：媒体音量-
 * - [playSound]：播放用户选择的音频文件（播完自动 release）
 * - [playRingtone]：播放系统铃声
 *
 * @author fusion 2026/11/2
 */
class HardwareActionRegistry(id: Int) : AppletOptionRegistry(id) {

    @AppletOrdinal(0x0000)
    val toggleFlashlight = appletOption(R.string.toggle_flashlight) {
        emptyArgOptimisticAction {
            val cameraManager = app.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            // 审计 P1-11：API 30+ 的 getCameraIdList()/getCameraCharacteristics() 需要
            // CAMERA 运行时权限，而 setTorchMode() 不需要。任务动作没有 Activity 可以弹权限框，
            // 所以这里不能因为「查不到闪光灯」就整个失败——退化为直接用后置摄像头 id "0"。
            val cameraIds = runCatching { cameraManager.cameraIdList.toList() }.getOrNull()
            if (cameraIds != null) {
                // 权限可用：正常探测是否有闪光灯，不支持则快速失败
                val hasFlash = cameraIds.any { id ->
                    runCatching {
                        cameraManager.getCameraCharacteristics(id)
                            .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                    }.getOrDefault(false)
                }
                require(hasFlash) { "No camera flash available" }
            }
            // getTorchMode 需要 CAMERA 权限，这里直接取反保存的状态即可
            val target = !Preferences.flashlightOn
            val torchId = cameraIds?.firstOrNull() ?: "0"
            cameraManager.setTorchMode(torchId, target)
            Preferences.flashlightOn = target
        }
    }.withHelperText(R.string.tip_toggle_flashlight)

    @AppletOrdinal(0x0001)
    val turnVolumeUp = appletOption(R.string.turn_volume_up) {
        emptyArgOptimisticAction {
            val audioManager = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            audioManager.adjustStreamVolume(
                AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI
            )
        }
    }

    @AppletOrdinal(0x0002)
    val turnVolumeDown = appletOption(R.string.turn_volume_down) {
        emptyArgOptimisticAction {
            val audioManager = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            audioManager.adjustStreamVolume(
                AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI
            )
        }
    }

    @AppletOrdinal(0x0003)
    val playSound = appletOption(R.string.play_sound) {
        singleArgAction<String> { path ->
            val file = requireNotNull(path) { "play_sound requires audio file path" }
            try {
                val player = MediaPlayer()
                player.setDataSource(file)
                player.prepare()
                // 挂起直到播放完成，播完释放资源
                suspendCancellableCoroutine { cont ->
                    player.setOnCompletionListener {
                        cont.resume(Unit)
                    }
                    player.start()
                    cont.invokeOnCancellation {
                        runCatching {
                            player.stop()
                            player.release()
                        }
                    }
                }
                runCatching {
                    player.release()
                }
                AppletResult.succeeded(file)
            } catch (t: Throwable) {
                AppletResult.error(t)
            }
        }
    }.withValueArgument<String>(R.string.audio_file_path, VariantArgType.TEXT_FILE_PATH)
        .withHelperText(R.string.tip_play_sound)

    @AppletOrdinal(0x0004)
    val playRingtone = appletOption(R.string.play_ringtone) {
        emptyArgOptimisticAction {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val ringtone = RingtoneManager.getRingtone(app, uri)
            requireNotNull(ringtone) { "Default ringtone not found" }
            ringtone.play()
        }
    }.withHelperText(R.string.tip_play_ringtone)
}
