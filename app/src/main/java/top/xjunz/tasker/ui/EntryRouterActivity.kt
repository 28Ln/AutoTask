/*
 * Copyright (c) 2022 xjunz. All rights reserved.
 */

package top.xjunz.tasker.ui

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import top.xjunz.tasker.Preferences
import top.xjunz.tasker.ui.main.MainActivity
import top.xjunz.tasker.ui.platform.PlatformMainActivity
import top.xjunz.tasker.ui.platform.navigation.PlatformDeepLinks

/**
 * 统一入口：只决定进入旧 5 tab 壳还是平台化新壳。
 *
 * 导入/分享等外部 VIEW Intent 暂时始终交给旧壳处理；`autotask://` 深链
 * 在新壳开启时交给 PlatformMainActivity 的路由参数。
 */
class EntryRouterActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        route(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        route(intent)
    }

    private fun route(intent: Intent?) {
        val target = PlatformDeepLinks.parse(intent?.dataString)
        if (Preferences.uiPlatformV2 && target != null) {
            startActivity(
                Intent(this, PlatformMainActivity::class.java)
                    .putExtra(PlatformDeepLinks.EXTRA_ROUTE, target.route.key)
                    .putExtra(PlatformDeepLinks.EXTRA_ID, target.id)
            )
            overridePendingTransition(0, 0)
            finish()
            return
        }

        val isExternalView = intent?.action == Intent.ACTION_VIEW
        val targetClass = if (Preferences.uiPlatformV2 && !isExternalView) {
            PlatformMainActivity::class.java
        } else {
            MainActivity::class.java
        }
        startActivity(Intent(intent).setClass(this, targetClass))
        overridePendingTransition(0, 0)
        finish()
    }
}
