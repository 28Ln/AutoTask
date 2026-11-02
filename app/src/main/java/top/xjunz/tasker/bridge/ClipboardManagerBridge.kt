/*
 * Copyright (c) 2022 xjunz. All rights reserved.
 */

package top.xjunz.tasker.bridge

import android.content.ClipData
import android.content.ClipboardManager

/**
 * @author xjunz 2022/11/16
 */
object ClipboardManagerBridge {

    fun copyToClipboard(text: CharSequence) {
        ContextBridge.getContext().getSystemService(ClipboardManager::class.java)
            .setPrimaryClip(ClipData.newPlainText(null, text))
    }

    /**
     * fusion 新增：读取当前剪贴板首项文本，剪贴板为空或内容不可转为文本时返回 `null`。
     *
     * 与 [top.xjunz.tasker.task.event.ClipboardEventDispatcher] 的事件取值方式保持一致，
     * 使用 [ClipData.Item.coerceToText] 以兼容 URI/Intent 型剪贴内容。
     */
    fun readPrimaryClipText(): String? {
        val clipboard = ContextBridge.getContext().getSystemService(ClipboardManager::class.java)
        val item = clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)
            ?: return null
        return item.coerceToText(ContextBridge.getContext())?.toString()
    }
}