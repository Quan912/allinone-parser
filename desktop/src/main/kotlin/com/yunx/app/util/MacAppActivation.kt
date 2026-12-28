package com.yunx.app.util

import com.sun.jna.NativeLibrary
import com.sun.jna.Pointer
import java.awt.Desktop

/** 将应用显示、隐藏和激活的操作交给 macOS 主线程。 */
object MacAppActivation {

    private const val TAG = "YunX-MacActivate"

    private val objcLib: NativeLibrary? by lazy {
        if (!System.getProperty("os.name", "").lowercase().contains("mac")) null
        else runCatching { NativeLibrary.getInstance("objc") }.getOrNull()
    }

    fun requestForeground() {
        runCatching {
            val desktop = Desktop.getDesktop()
            if (desktop.isSupported(Desktop.Action.APP_REQUEST_FOREGROUND)) {
                desktop.requestForeground(false)
            }
        }.onFailure { Log.w(TAG, "无法激活应用: ${it.message}") }
    }

    /**
     * 取消「隐藏应用」并激活（与 [hideApp] 配对）。
     * 托盘菜单「显示主窗口」、剪贴板弹窗「打开」等唤回路径先调它，再置前窗口。
     */
    fun unhideAndActivate() {
        scheduleVisibilityChange("unhide:")
        requestForeground()
    }

    /**
     * 隐藏整个应用（等价 Cmd+H）。macOS 的系统级行为保证：点击 Dock 图标即可恢复显示。
     *
     * 用它替代「隐藏主窗口」实现最小化到托盘——AWT 的 isVisible=false 会被 Compose
     * 状态同步回滚，而且点 Dock 图标不会恢复；NSApp hide 由系统托管，恢复路径可靠。
     */
    fun hideApp(): Boolean = scheduleVisibilityChange("hide:")

    private fun scheduleVisibilityChange(action: String): Boolean {
        val l = objcLib ?: return false
        return runCatching {
            val getClassFn = l.getFunction("objc_getClass")
            val selFn = l.getFunction("sel_registerName")
            val msgSendFn = l.getFunction("objc_msgSend")

            val cls = getClassFn.invokePointer(arrayOf<Any>("NSApplication"))
                ?: return false
            val shared = msgSendFn.invokePointer(
                arrayOf<Any>(cls, selFn.invokePointer(arrayOf<Any>("sharedApplication")))
            ) ?: return false
            val selector = selFn.invokePointer(arrayOf<Any>(action))
            val runOnMain = selFn.invokePointer(
                arrayOf<Any>("performSelectorOnMainThread:withObject:waitUntilDone:")
            )
            // AppKit handles visibility on the macOS main thread without blocking AWT.
            msgSendFn.invoke(Void.TYPE, arrayOf<Any>(shared, runOnMain, selector, Pointer.NULL, 0))
            true
        }.onFailure {
            Log.w(TAG, "无法切换应用可见状态 ($action): ${it.message}")
        }.getOrDefault(false)
    }
}
