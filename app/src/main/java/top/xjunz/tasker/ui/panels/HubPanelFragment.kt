/*
 * Copyright (c) 2026 fusion project - 智能中心合并页（LLM + 交易）。
 */

package top.xjunz.tasker.ui.panels

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.google.android.material.tabs.TabLayoutMediator
import top.xjunz.tasker.R
import top.xjunz.tasker.databinding.FragmentHubPanelBinding
import top.xjunz.tasker.ktx.str
import top.xjunz.tasker.ui.base.BaseFragment
import top.xjunz.tasker.ui.main.ScrollTarget

/**
 * 智能中心（fusion 新增）：合并 LLM 面板与交易面板为一个底部入口。
 * BottomNavigationView 硬限制最多 5 个 tab，故二者以内部 TabLayout 切换。
 *
 * @author fusion 2026/11/2
 */
class HubPanelFragment : BaseFragment<FragmentHubPanelBinding>(), ScrollTarget {

    override fun getScrollTarget(): RecyclerView? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.innerPager.adapter = object : FragmentStateAdapter(this) {
            override fun getItemCount(): Int = 2
            override fun createFragment(position: Int): Fragment =
                if (position == 0) LlmPanelFragment() else TradingPanelFragment()
        }
        TabLayoutMediator(binding.tabLayout, binding.innerPager) { tab, position ->
            tab.text = if (position == 0) R.string.llm_panel.str else R.string.trading_panel.str
        }.attach()
    }
}
