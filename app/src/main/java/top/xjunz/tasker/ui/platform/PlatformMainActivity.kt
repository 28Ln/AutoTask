/*
 * Copyright (c) 2022 xjunz. All rights reserved.
 */

package top.xjunz.tasker.ui.platform

import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.bottomnavigation.BottomNavigationView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.xjunz.tasker.Preferences
import top.xjunz.tasker.R
import top.xjunz.tasker.app
import top.xjunz.tasker.core.logging.AppLogger
import top.xjunz.tasker.ktx.show
import top.xjunz.tasker.service.A11yAutomatorService
import top.xjunz.tasker.service.serviceController
import top.xjunz.tasker.ui.main.PrivacyPolicyDialog
import top.xjunz.tasker.ui.motion.Motion
import top.xjunz.tasker.ui.platform.navigation.PlatformDeepLinks
import top.xjunz.tasker.ui.platform.navigation.PlatformRoute

/**
 * G1 平台壳：4 个一级入口 + 真实状态条；Live Bar 可直接进入权限/Signal/收件箱子页。
 *
 * 旧 5 tab MainActivity 保留为回滚路径。深链通过 [PlatformDeepLinks] 进入
 * 对应一级 tab 后再叠加子页，因此返回会回到平台壳而不是直接退出。
 */
class PlatformMainActivity : AppCompatActivity() {

    private lateinit var pager: ViewPager2
    private lateinit var bottomNav: BottomNavigationView
    private val pageScrollY = android.util.SparseIntArray()

    fun onPageScrollChanged(position: Int, scrollY: Int) {
        pageScrollY.put(position, scrollY)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        app.setAppTheme(theme)
        installShell()
        // TASK-0005: 服务从设置页返回后不会触发 Activity.onResume 的状态刷新，
        // 直接观察 RUNNING_STATE，保证 livebar 与服务真实状态同源。
        A11yAutomatorService.RUNNING_STATE.observe(this) { bindLiveBar() }
        handleRoute(intent)
        if (!Preferences.privacyPolicyAcknowledged) {
            PrivacyPolicyDialog().show(supportFragmentManager)
        }
    }

    /**
     * uiMode 由壳自己处理：亮/暗切换只重建 ViewPager2 的内容树，不重建 Activity。
     * tab 位置保留；旧 Fragment 先移除，避免 FragmentStateAdapter 复用失效视图。
     */
    override fun onConfigurationChanged(newConfig: Configuration) {
        val position = if (::pager.isInitialized) pager.currentItem else 0
        val scrollByPage = supportFragmentManager.fragments
            .filterIsInstance<PlatformPageFragment>()
            .associate { it.pagePosition() to it.currentScrollY() }
            .toMutableMap()
        for (i in 0 until PAGE_COUNT) {
            if (pageScrollY.indexOfKey(i) >= 0) scrollByPage[i] = pageScrollY.get(i)
        }
        super.onConfigurationChanged(newConfig)
        if (::pager.isInitialized) pager.adapter = null
        val oldFragments = supportFragmentManager.fragments.toList()
        if (oldFragments.isNotEmpty()) {
            supportFragmentManager.beginTransaction().apply {
                oldFragments.forEach { remove(it) }
            }.commitNowAllowingStateLoss()
        }
        app.setAppTheme(theme)
        installShell(position, scrollByPage)
        loadPlatformState()
    }

    private fun installShell(
        initialPosition: Int = 0,
        initialScroll: Map<Int, Int> = emptyMap()
    ) {
        setTheme(R.style.Theme_AutoTask_Platform)
        setContentView(R.layout.activity_autotask_shell)

        pager = findViewById(R.id.autotask_pager)
        bottomNav = findViewById(R.id.autotask_bottom_nav)

        pager.adapter = object : FragmentStateAdapter(this) {
            override fun getItemCount(): Int = PAGE_COUNT

            override fun createFragment(position: Int) =
                PlatformPageFragment.newInstance(position, initialScroll[position] ?: 0)
        }
        // 保留全部 4 页，切 tab 后滚动位置和页内状态不丢。
        pager.offscreenPageLimit = PAGE_COUNT - 1
        pager.setPageTransformer(Motion.tabPageTransformer(this))

        bottomNav.setOnItemSelectedListener { item ->
            val index = when (item.itemId) {
                R.id.nav_home -> 0
                R.id.nav_tasks -> 1
                R.id.nav_templates -> 2
                R.id.nav_tools -> 3
                else -> return@setOnItemSelectedListener false
            }
            // AT-1TO1-006: 动效开启时平滑切换，关闭时直接落到目标页。
            val transition = Motion.tabTransition(this)
            pager.setCurrentItem(index, transition != null)
            true
        }
        pager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                val itemId = when (position) {
                    0 -> R.id.nav_home
                    1 -> R.id.nav_tasks
                    2 -> R.id.nav_templates
                    else -> R.id.nav_tools
                }
                if (bottomNav.selectedItemId != itemId) bottomNav.selectedItemId = itemId
            }
        })
        pager.setCurrentItem(initialPosition, false)

        bindLiveBar()
        applySystemBars()
    }

    private fun applySystemBars() {
        val dark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        window.statusBarColor = ContextCompat.getColor(this, R.color.autotask_bg)
        window.navigationBarColor = ContextCompat.getColor(this, R.color.autotask_bg)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleRoute(intent)
    }

    override fun onResume() {
        super.onResume()
        bindLiveBar()
        loadPlatformState()
    }

    /**
     * 路由参数由 EntryRouter 写入；消费后移除，避免旋转/重建时重复打开子页。
     */
    private fun handleRoute(intent: Intent?) {
        val key = intent?.getStringExtra(PlatformDeepLinks.EXTRA_ROUTE) ?: return
        val route = PlatformRoute.from(key) ?: return
        val id = intent.getStringExtra(PlatformDeepLinks.EXTRA_ID)
        intent.removeExtra(PlatformDeepLinks.EXTRA_ROUTE)
        intent.removeExtra(PlatformDeepLinks.EXTRA_ID)

        pager.setCurrentItem(route.tabIndex, false)
        if (!route.isSubpage) return
        pager.post {
            if (!isFinishing && !isDestroyed) {
                PlatformSubpageActivity.start(this, route, id)
            }
        }
    }

    private fun loadPlatformState() {
        lifecycleScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) { PlatformStateRepository().load() }
            }
            result.onFailure {
                AppLogger.e("PlatformMain", "load platform state failed", it)
            }
            val state = result.getOrNull() ?: return@launch
            findViewById<TextView>(R.id.live_queue).text =
                getString(R.string.autotask_status_queue, state.inboxCount)
        }
    }

    private fun bindLiveBar() {
        val a11yRunning = A11yAutomatorService.get() != null
        findViewById<TextView>(R.id.live_a11y).apply {
            setText(if (a11yRunning) R.string.autotask_status_a11y_ok else R.string.autotask_status_a11y_off)
            isVisible = true
            setOnClickListener {
                PlatformSubpageActivity.start(this@PlatformMainActivity, PlatformRoute.PERMISSIONS)
            }
        }
        findViewById<TextView>(R.id.live_engine).apply {
            setText(
                if (serviceController.isServiceRunning) {
                    R.string.autotask_status_engine_running
                } else {
                    R.string.autotask_status_engine_stopped
                }
            )
            if (serviceController.isServiceRunning) Motion.livePulse(this) else alpha = 1f
            setOnClickListener {
                pager.setCurrentItem(3, false)
            }
        }
        findViewById<TextView>(R.id.live_signal).apply {
            text = if (Preferences.signalEnabled) {
                getString(R.string.autotask_status_signal_on, Preferences.signalPort)
            } else {
                getString(R.string.autotask_status_signal_off)
            }
            if (Preferences.signalEnabled) Motion.livePulse(this) else alpha = 1f
            setOnClickListener {
                PlatformSubpageActivity.start(this@PlatformMainActivity, PlatformRoute.SIGNAL)
            }
        }
        findViewById<TextView>(R.id.live_queue).apply {
            text = getString(R.string.autotask_status_queue_unknown)
            setOnClickListener {
                PlatformSubpageActivity.start(this@PlatformMainActivity, PlatformRoute.INBOX)
            }
        }
    }

    companion object {
        private const val PAGE_COUNT = 4
    }
}
