/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.tasks

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.paging.LoadState
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingDataAdapter
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.paging.cachedIn
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.materialswitch.MaterialSwitch
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import top.xjunz.tasker.R
import top.xjunz.tasker.core.logging.AppLogger
import top.xjunz.tasker.engine.task.XTask
import top.xjunz.tasker.task.runtime.LocalTaskManager.isEnabled
import top.xjunz.tasker.task.storage.TaskStorage
import top.xjunz.tasker.ui.motion.Motion
import top.xjunz.tasker.ui.platform.pages.PlatformFilterRow
import top.xjunz.tasker.ui.platform.pages.PlatformPageKit
import top.xjunz.tasker.ui.platform.PlatformSubpageActivity
import top.xjunz.tasker.ui.platform.PlatformUiState
import top.xjunz.tasker.ui.platform.TaskCommandController
import top.xjunz.tasker.ui.platform.data.RunItem
import top.xjunz.tasker.ui.platform.data.TaskItem
import top.xjunz.tasker.ui.platform.data.TaskType
import top.xjunz.tasker.ui.platform.navigation.PlatformRoute
import top.xjunz.tasker.ui.platform.sheet.PlatformSheet
import java.util.Locale

/**
 * AT-UI-005 任务库：真实任务分组、搜索防抖、筛选、分页、快速启停与批量管理。
 *
 * 列表只读 [PlatformUiState]；启停/删除仍走 [TaskCommandController]，
 * UI 层不复制 TaskStorage 的写入语义。
 */
class PlatformTaskListSection(
    private val fragment: Fragment,
    private val onChanged: () -> Unit,
    private val onBrowseTemplates: () -> Unit,
    private val onScrollReport: (Int) -> Unit = {}
) : LinearLayout(fragment.requireContext()) {

    private enum class FilterKey(val labelRes: Int) {
        ALL(R.string.autotask_tasks_filter_all),
        RESIDENT(R.string.autotask_tasks_filter_resident),
        ONESHOT(R.string.autotask_tasks_filter_oneshot),
        ABNORMAL(R.string.autotask_tasks_filter_abnormal),
        OFF(R.string.autotask_tasks_filter_off)
    }

    private val ctx get() = fragment.requireContext()
    private val density get() = resources.displayMetrics.density
    private val accent get() = color(R.color.autotask_accent)
    private val textPrimary get() = color(R.color.autotask_text)
    private val textSecondary get() = color(R.color.autotask_text_2)
    private val textTertiary get() = color(R.color.autotask_text_3)
    private val green get() = color(R.color.autotask_green)
    private val red get() = color(R.color.autotask_red)
    private val amber get() = color(R.color.autotask_amber)
    private val line get() = color(R.color.autotask_line)
    private val surface get() = color(R.color.autotask_surface)

    private val handler = Handler(Looper.getMainLooper())
    private var searchDebounce: Runnable? = null

    private lateinit var headCount: TextView
    private lateinit var manageButton: MaterialButton
    private lateinit var searchInput: EditText
    private lateinit var clearSearch: ImageButton
    private lateinit var metaText: TextView
    private lateinit var content: LinearLayout
    private lateinit var listHost: android.widget.FrameLayout
    private lateinit var legacyScroll: ScrollView
    private lateinit var pagedList: RecyclerView
    private val pagingAdapter = TaskPagingAdapter()
    private var pagingJob: Job? = null
    private var pagedMode = false
    private lateinit var filterRow: PlatformFilterRow

    private var allTasks: List<TaskItem> = emptyList()
    private var allRuns: List<RunItem> = emptyList()
    private var taskCache: Map<String, XTask> = emptyMap()
    private var query = ""
    private var filter = FilterKey.ALL
    private var visibleCount = PAGE_SIZE
    private var filteredSizeSnapshot = 0
    private var manageMode = false
    private val selected = linkedSetOf<String>()
    private val collapsedGroups = linkedSetOf<String>()

    init {
        orientation = VERTICAL
        setPadding(0, 0, 0, 10.dp())
        buildHeader()
        buildSearch()
        buildFilterRow()
        addView(TextView(ctx).apply {
            setTextAppearance(R.style.AutoTask_Text_Micro)
            setPadding(0, 12.dp(), 0, 4.dp())
            id = R.id.autotask_tasks_meta
        }.also { metaText = it })
        content = LinearLayout(ctx).apply {
            orientation = VERTICAL
        }
        legacyScroll = ScrollView(ctx).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            id = R.id.autotask_tasks_list_legacy
            addView(content)
            setOnScrollChangeListener { _, _, scrollY, _, _ -> onScrollReport(scrollY) }
        }
        pagedList = RecyclerView(ctx).apply {
            layoutManager = LinearLayoutManager(ctx)
            adapter = pagingAdapter
            setHasFixedSize(false)
            itemAnimator = androidx.recyclerview.widget.DefaultItemAnimator()
            clipToPadding = false
            setPadding(0, 0, 0, 24.dp())
            visibility = GONE
            addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                    onScrollReport(rv.computeVerticalScrollOffset())
                }
            })
        }
        pagingAdapter.addLoadStateListener { state ->
            if (!pagedMode) return@addLoadStateListener
            val loaded = pagingAdapter.itemCount
            when (val refresh = state.refresh) {
                is LoadState.Loading -> metaText.text =
                    ctx.getString(R.string.autotask_tasks_paging_loading, loaded)
                is LoadState.NotLoading ->
                    metaText.text = ctx.getString(
                        R.string.autotask_tasks_paging_meta,
                        filteredSizeSnapshot,
                        loaded,
                        PAGE_SIZE
                    )
                is LoadState.Error -> metaText.text = ctx.getString(R.string.autotask_tasks_error)
            }
        }
        listHost = android.widget.FrameLayout(ctx).apply {
            id = R.id.autotask_tasks_list
            addView(
                legacyScroll,
                android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
            addView(
                pagedList,
                android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        }
        addView(
            listHost,
            LayoutParams(LayoutParams.MATCH_PARENT, 0).apply { weight = 1f }
        )
        renderLoading()
    }

    fun render(state: PlatformUiState) {
        allTasks = state.tasks
        allRuns = state.runs
        taskCache = TaskStorage.getAllTasks().associateBy { it.metadata.identifier }
        selected.retainAll(allTasks.map { it.id }.toSet())
        rebuild()
    }

    fun renderLoading() {
        useLegacy()
        headCount.text = ctx.getString(R.string.autotask_shell_state_loading)
        metaText.text = ""
        content.removeAllViews()
        // AT-UI-030: 用骨架行代替单行文字，首屏不再空背景（PlatformPageKit.skeleton）。
        content.addView(PlatformPageKit(ctx).skeleton(56, 56, 56, 56, 56))
    }

    fun renderError() {
        useLegacy()
        content.removeAllViews()
        metaText.text = ""
        content.addView(message(R.string.autotask_tasks_error))
        content.addView(outlineButton(R.string.autotask_action_retry) { onChanged() })
    }

    private fun buildHeader() {
        val header = LinearLayout(ctx).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            id = R.id.autotask_tasks_head
        }
        val titleBlock = LinearLayout(ctx).apply {
            orientation = VERTICAL
            layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
        }
        titleBlock.addView(TextView(ctx).apply {
            setTextAppearance(R.style.AutoTask_Text_H1)
            text = ctx.getString(R.string.autotask_tasks_title)
            id = R.id.autotask_tasks_title
        })
        headCount = TextView(ctx).apply {
            setTextAppearance(R.style.AutoTask_Text_Micro)
            setPadding(0, 4.dp(), 0, 0)
            id = R.id.autotask_tasks_count
        }
        titleBlock.addView(headCount)
        header.addView(titleBlock)
        manageButton = outlineButton(R.string.autotask_tasks_manage) { toggleManage() }
        manageButton.id = R.id.autotask_tasks_manage
        manageButton.layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, 48.dp()).apply {
            marginEnd = 4.dp()
        }
        header.addView(manageButton)
        val newButton = ImageButton(ctx).apply {
            setImageResource(R.drawable.ic_autotask_plus)
            imageTintList = ColorStateList.valueOf(accent)
            backgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
            contentDescription = ctx.getString(R.string.autotask_action_new_task)
            id = R.id.autotask_tasks_new
            setOnClickListener {
                PlatformSubpageActivity.start(ctx, PlatformRoute.EDITOR)
            }
        }
        header.addView(newButton, LayoutParams(48.dp(), 48.dp()))
        addView(header)
    }

    private fun buildSearch() {
        val searchCard = MaterialCardView(ctx).apply {
            id = R.id.autotask_tasks_search
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, 48.dp()).apply {
                topMargin = 8.dp()
            }
            setCardBackgroundColor(surface)
            setStrokeColor(line)
            strokeWidth = 1.dp()
            radius = 14f * density
            cardElevation = 0f
            setContentPadding(12.dp(), 0, 4.dp(), 0)
        }
        val searchRow = LinearLayout(ctx).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        searchRow.addView(ImageView(ctx).apply {
            setImageResource(R.drawable.ic_autotask_search)
            imageTintList = ColorStateList.valueOf(textSecondary)
            contentDescription = ctx.getString(R.string.autotask_tasks_search_hint)
        }, LayoutParams(20.dp(), 20.dp()).apply {
            marginEnd = 8.dp()
        })
        searchInput = EditText(ctx).apply {
            id = R.id.autotask_tasks_search_input
            background = null
            hint = ctx.getString(R.string.autotask_tasks_search_hint)
            setHintTextColor(textTertiary)
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT
            setPadding(0, 0, 0, 0)
            doAfterTextChanged { editable ->
                clearSearch.visibility = if (editable.isNullOrEmpty()) GONE else VISIBLE
                searchDebounce?.let(handler::removeCallbacks)
                searchDebounce = Runnable {
                    query = editable?.toString().orEmpty().trim()
                    visibleCount = PAGE_SIZE
                    rebuild()
                }.also { handler.postDelayed(it, SEARCH_DEBOUNCE_MS) }
            }
        }
        searchRow.addView(searchInput, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        clearSearch = ImageButton(ctx).apply {
            setImageResource(R.drawable.ic_autotask_close)
            imageTintList = ColorStateList.valueOf(textTertiary)
            backgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
            contentDescription = ctx.getString(R.string.autotask_tasks_clear_filter)
            visibility = GONE
            id = R.id.autotask_tasks_search_clear
            setOnClickListener {
                searchInput.setText("")
                searchInput.requestFocus()
            }
        }
        searchRow.addView(clearSearch, LayoutParams(36.dp(), LayoutParams.MATCH_PARENT))
        searchCard.addView(searchRow, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(searchCard)
    }

    private fun buildFilterRow() {
        filterRow = PlatformFilterRow(ctx) { key ->
            filter = runCatching { FilterKey.valueOf(key) }.getOrDefault(FilterKey.ALL)
            visibleCount = PAGE_SIZE
            rebuild()
        }.apply {
            id = R.id.autotask_tasks_filters
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = 10.dp()
            }
        }
        addView(filterRow)
    }

    private fun rebuild() {
        if (!::metaText.isInitialized) return
        headCount.text = ctx.getString(
            R.string.autotask_tasks_head_count,
            allTasks.size,
            allTasks.map(::groupOf).distinct().size
        )
        manageButton.text = ctx.getString(
            if (manageMode) R.string.autotask_tasks_exit_manage else R.string.autotask_tasks_manage
        )
        updateChips()
        if (allTasks.isEmpty()) {
            useLegacy()
            content.removeAllViews()
            metaText.text = ctx.getString(R.string.autotask_tasks_shown, 0, 0)
            addEmpty(false)
            return
        }
        val filtered = filteredTasks()
        if (filtered.isEmpty()) {
            useLegacy()
            content.removeAllViews()
            metaText.text = ctx.getString(R.string.autotask_tasks_shown, 0, 0)
            addEmpty(true)
            return
        }
        filteredSizeSnapshot = filtered.size
        val groups = filtered.groupBy(::groupOf).entries.sortedBy { groupRank(it.key) }
        // 超过阈值走 Paging3：RecyclerView 自己滚动，按页追加，不重建整张表。
        if (filtered.size > PAGING_THRESHOLD) {
            renderPaged(groups)
        } else {
            renderLegacy(groups, filtered)
        }
    }

    private fun renderLegacy(
        groups: List<Map.Entry<String, List<TaskItem>>>,
        filtered: List<TaskItem>
    ) {
        useLegacy()
        content.removeAllViews()
        val visibleTotal = filtered.count { groupOf(it) !in collapsedGroups }
        if (manageMode) content.addView(buildBulkBar())
        var rendered = 0
        for ((group, items) in groups) {
            content.addView(buildGroupHeader(group, items.size))
            if (group in collapsedGroups) continue
            for (item in items) {
                if (rendered >= visibleCount) break
                content.addView(inflateTaskRow(item))
                rendered++
            }
            if (rendered >= visibleCount) break
        }
        metaText.text = ctx.getString(
            R.string.autotask_tasks_shown,
            filtered.size,
            rendered
        )
        if (visibleTotal > rendered) {
            val remaining = visibleTotal - rendered
            content.addView(outlineButton(R.string.autotask_tasks_load_more, remaining) {
                visibleCount += PAGE_SIZE
                rebuild()
            }.apply { id = R.id.autotask_tasks_footer })
        }
    }

    private fun renderPaged(groups: List<Map.Entry<String, List<TaskItem>>>) {
        pagedMode = true
        legacyScroll.visibility = GONE
        pagedList.visibility = VISIBLE
        metaText.text = ctx.getString(R.string.autotask_tasks_paging_loading, 0)
        val rows = buildRows(groups)
        pagingJob?.cancel()
        val flow = Pager(
            PagingConfig(
                pageSize = PAGE_SIZE,
                initialLoadSize = PAGE_SIZE,
                prefetchDistance = PAGE_SIZE,
                enablePlaceholders = false
            )
        ) { TaskPagingSource(rows) }
            .flow
            .cachedIn(fragment.viewLifecycleOwner.lifecycleScope)
        pagingJob = fragment.viewLifecycleOwner.lifecycleScope.launch {
            flow.collectLatest { data -> pagingAdapter.submitData(data) }
        }
    }

    private fun useLegacy() {
        pagedMode = false
        pagingJob?.cancel()
        pagingJob = null
        pagedList.visibility = GONE
        legacyScroll.visibility = VISIBLE
    }

    private fun buildRows(groups: List<Map.Entry<String, List<TaskItem>>>): List<TaskRow> {
        val rows = ArrayList<TaskRow>(filteredSizeSnapshot)
        if (manageMode) rows.add(TaskRow.Bulk)
        for ((group, items) in groups) {
            rows.add(TaskRow.Header(group, items.size))
            if (group in collapsedGroups) continue
            items.forEach { rows.add(TaskRow.Item(it)) }
        }
        return rows
    }

    private fun updateChips() {
        val base = queryFilteredTasks()
        val counts = mapOf(
            FilterKey.ALL to base.size,
            FilterKey.RESIDENT to base.count { it.type == TaskType.RESIDENT },
            FilterKey.ONESHOT to base.count { it.type == TaskType.ONESHOT },
            FilterKey.ABNORMAL to base.count { isAbnormal(it) },
            FilterKey.OFF to base.count { it.type == TaskType.RESIDENT && !it.enabled }
        )
        filterRow.render(
            FilterKey.values().map { key ->
                PlatformFilterRow.Option(
                    key = key.name,
                    label = ctx.getString(key.labelRes, counts[key] ?: 0).substringBefore(' '),
                    count = counts[key] ?: 0
                )
            },
            filter.name
        )
    }

    private fun queryFilteredTasks(): List<TaskItem> {
        val q = query.lowercase(Locale.getDefault())
        if (q.isBlank()) return allTasks.sortedWith(taskComparator())
        return allTasks.filter { item ->
            item.title.lowercase(Locale.getDefault()).contains(q) ||
                groupOf(item).lowercase(Locale.getDefault()).contains(q) ||
                item.description?.lowercase(Locale.getDefault())?.contains(q) == true
        }.sortedWith(taskComparator())
    }

    private fun filteredTasks(): List<TaskItem> {
        return queryFilteredTasks().filter { item ->
            when (filter) {
                FilterKey.ALL -> true
                FilterKey.RESIDENT -> item.type == TaskType.RESIDENT
                FilterKey.ONESHOT -> item.type == TaskType.ONESHOT
                FilterKey.ABNORMAL -> isAbnormal(item)
                FilterKey.OFF -> item.type == TaskType.RESIDENT && !item.enabled
            }
        }
    }

    private fun taskComparator(): Comparator<TaskItem> {
        return compareBy<TaskItem> { groupRank(groupOf(it)) }
            .thenBy { groupOf(it) }
            .thenBy { it.title }
    }

    private fun groupRank(group: String): Int = when (group) {
        "日常" -> 0
        "内容" -> 1
        "系统" -> 2
        "工具" -> 3
        "事件合约" -> 4
        "归档" -> 5
        else -> 10
    }

    private fun groupOf(item: TaskItem): String =
        item.group?.takeIf { it.isNotBlank() } ?: ctx.getString(R.string.autotask_task_group_unknown)

    private fun isAbnormal(item: TaskItem): Boolean {
        return lastCompletedRun(item)?.successful == false
    }

    private fun lastCompletedRun(item: TaskItem): RunItem? {
        return allRuns.filter { it.taskId == item.id && !it.running && it.endedAt > 0 }
            .maxByOrNull { it.startedAt }
    }

    private fun buildGroupHeader(group: String, total: Int): View {
        val block = LinearLayout(ctx).apply {
            orientation = VERTICAL
            minimumHeight = 48.dp()
            setPadding(0, 12.dp(), 0, 6.dp())
            isClickable = true
            setOnClickListener {
                if (!collapsedGroups.add(group)) collapsedGroups.remove(group)
                rebuild()
            }
        }
        val row = LinearLayout(ctx).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = 48.dp()
        }
        val title = TextView(ctx).apply {
            setTextAppearance(R.style.AutoTask_Text_H3)
            text = ctx.getString(R.string.autotask_tasks_group_label, group, total)
            layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
        }
        row.addView(title)
        val groupTasks = allTasks.filter { groupOf(it) == group }
        val residentTasks = groupTasks.filter { it.type == TaskType.RESIDENT }
        val hasResident = residentTasks.isNotEmpty()
        val allEnabled = hasResident && residentTasks.all { it.enabled }
        val state = TextView(ctx).apply {
            setTextAppearance(R.style.AutoTask_Text_Micro)
            text = ctx.getString(
                when {
                    !hasResident -> R.string.autotask_tasks_group_no_toggle
                    allEnabled -> R.string.autotask_tasks_group_toggle_on
                    else -> R.string.autotask_tasks_group_toggle_off
                }
            )
            setTextColor(if (allEnabled) green else textTertiary)
            setPadding(0, 0, 8.dp(), 0)
        }
        row.addView(state)
        if (hasResident) {
            val toggle = MaterialSwitch(ctx).apply {
                isChecked = allEnabled
                contentDescription = ctx.getString(R.string.autotask_tasks_group_label, group, total)
                setOnCheckedChangeListener { button, checked ->
                    if (checked == allEnabled) return@setOnCheckedChangeListener
                    val message = ctx.getString(
                        if (checked) R.string.autotask_tasks_group_confirm_on
                        else R.string.autotask_tasks_group_confirm_off,
                        group
                    )
                    PlatformSheet.show(
                        ctx,
                        ctx.getString(R.string.autotask_tasks_group_label, group, total),
                        message,
                        primaryLabel = ctx.getString(R.string.autotask_action_confirm),
                        onPrimary = {
                            residentTasks.forEach { item ->
                                taskCache[item.id]?.let {
                                    if (it.isEnabled != checked) TaskCommandController.toggleTask(it)
                                }
                            }
                            onChanged()
                        },
                        secondaryLabel = ctx.getString(R.string.autotask_action_cancel),
                        onDismiss = { button.isChecked = allEnabled }
                    )
                }
            }
            row.addView(toggle, LayoutParams(56.dp(), 48.dp()))
        }
        block.addView(row)
        if (group == "事件合约") {
            block.addView(TextView(ctx).apply {
                setTextAppearance(R.style.AutoTask_Text_Micro)
                text = ctx.getString(R.string.autotask_tasks_group_risk)
                setTextColor(amber)
                setPadding(0, 2.dp(), 0, 4.dp())
            })
        }
        return block
    }

    private fun inflateTaskRow(item: TaskItem): View {
        val view = LayoutInflater.from(ctx).inflate(R.layout.item_task_row, content, false)
        bindTaskRow(view, item)
        return view
    }

    private fun bindTaskRow(view: View, item: TaskItem) {
        val card = view as MaterialCardView
        val task = taskCache[item.id]
        card.contentDescription = item.title
        card.isClickable = true
        card.isFocusable = true
        card.setOnClickListener {
            if (manageMode) {
                toggleSelection(item.id)
            } else {
                PlatformSubpageActivity.start(ctx, PlatformRoute.DETAIL, item.id)
            }
        }
        card.setOnLongClickListener {
            if (!manageMode) {
                manageMode = true
                toggleSelection(item.id)
            }
            true
        }
        Motion.press(card)

        val select = card.findViewById<CheckBox>(R.id.task_select)
        select.visibility = if (manageMode) View.VISIBLE else View.GONE
        select.isChecked = item.id in selected

        val avatar = card.findViewById<TextView>(R.id.task_avatar)
        avatar.text = item.title.trim().take(1).uppercase(Locale.getDefault())

        card.findViewById<TextView>(R.id.task_title).text = item.title
        card.findViewById<TextView>(R.id.task_meta).text = meta(item)
        card.findViewById<TextView>(R.id.task_health).apply {
            text = health(item)
            setTextColor(if (isAbnormal(item)) red else textTertiary)
        }

        card.findViewById<TextView>(R.id.task_status).apply {
            text = status(item)
            setTextColor(statusColor(item))
        }

        val toggle = card.findViewById<MaterialSwitch>(R.id.task_switch)
        toggle.setOnCheckedChangeListener(null)
        val showToggle = !manageMode && item.type == TaskType.RESIDENT
        toggle.visibility = if (showToggle) View.VISIBLE else View.GONE
        if (showToggle) {
            toggle.isChecked = item.enabled
            toggle.isEnabled = task != null
            toggle.contentDescription = item.title
            toggle.setOnCheckedChangeListener { _, checked ->
                val target = task ?: return@setOnCheckedChangeListener
                if (checked != item.enabled) {
                    TaskCommandController.toggleTask(target)
                    Toast.makeText(
                        ctx,
                        ctx.getString(
                            R.string.autotask_tasks_toggle_result,
                            item.title,
                            ctx.getString(
                                if (checked) R.string.autotask_task_enabled
                                else R.string.autotask_task_disabled
                            )
                        ),
                        Toast.LENGTH_SHORT
                    ).show()
                    onChanged()
                }
            }
        }

        val more = card.findViewById<ImageButton>(R.id.task_more)
        more.visibility = if (manageMode) View.GONE else View.VISIBLE
        more.contentDescription = ctx.getString(R.string.autotask_tasks_more)
        more.setOnClickListener { openTaskActions(item, task) }
    }
    /**
     * AT-1TO1-004：任务“更多”入口统一走 PlatformSheet，不再弹居中 Material 对话框。
     */
    private fun openTaskActions(item: TaskItem, task: XTask?) {
        val actions = mutableListOf<PlatformSheet.Action>()
        actions += PlatformSheet.Action(
            ctx.getString(R.string.autotask_action_detail),
            primary = true
        ) {
            PlatformSubpageActivity.start(ctx, PlatformRoute.DETAIL, item.id)
        }
        if (task != null && item.type == TaskType.RESIDENT) {
            actions += PlatformSheet.Action(
                ctx.getString(if (item.enabled) R.string.autotask_tasks_bulk_disable else R.string.autotask_tasks_bulk_enable)
            ) {
                TaskCommandController.toggleTask(task)
                onChanged()
            }
        }
        if (task != null) {
            actions += PlatformSheet.Action(
                ctx.getString(R.string.autotask_action_delete),
                risk = true
            ) {
                confirmDeleteOne(item, task)
            }
        }
        PlatformSheet.showActions(
            ctx,
            item.title,
            ctx.getString(R.string.autotask_tasks_actions_body, item.title),
            actions
        )
    }

    private fun confirmDeleteOne(item: TaskItem, task: XTask) {
        PlatformSheet.show(
            ctx,
            ctx.getString(R.string.autotask_action_delete),
            ctx.getString(R.string.autotask_tasks_delete_one, item.title),
            primaryLabel = ctx.getString(R.string.autotask_action_delete),
            onPrimary = {
                TaskCommandController.deleteTask(task)
                Toast.makeText(
                    ctx,
                    ctx.getString(R.string.autotask_tasks_delete_result, 1),
                    Toast.LENGTH_SHORT
                ).show()
                onChanged()
            },
            secondaryLabel = ctx.getString(R.string.autotask_action_cancel),
            risk = true
        )
    }

    private fun meta(item: TaskItem): String {
        val type = when (item.type) {
            TaskType.RESIDENT -> ctx.getString(R.string.autotask_tasks_type_resident)
            TaskType.ONESHOT -> ctx.getString(R.string.autotask_tasks_type_oneshot)
            TaskType.UNKNOWN -> ctx.getString(R.string.autotask_tasks_type_unknown)
        }
        return "$type · ${groupOf(item)}"
    }

    private fun health(item: TaskItem): String {
        val completed = allRuns.filter { it.taskId == item.id && !it.running && it.endedAt > 0 }
        if (completed.isEmpty()) return ctx.getString(R.string.autotask_tasks_never_run)
        val percent = completed.count { it.successful } * 100 / completed.size
        return ctx.getString(R.string.autotask_tasks_health, percent)
    }

    private fun status(item: TaskItem): String = when {
        allRuns.any { it.taskId == item.id && it.running } -> R.string.autotask_tasks_status_run
        item.type == TaskType.ONESHOT -> R.string.autotask_tasks_status_ready
        !item.enabled -> R.string.autotask_tasks_status_off
        else -> R.string.autotask_tasks_status_idle
    }.let { ctx.getString(it) }

    private fun statusColor(item: TaskItem): Int = when {
        allRuns.any { it.taskId == item.id && it.running } -> accent
        item.type == TaskType.ONESHOT -> textSecondary
        !item.enabled -> textTertiary
        isAbnormal(item) -> red
        else -> green
    }

    private fun addEmpty(filtered: Boolean) {
        val title = if (filtered) R.string.autotask_tasks_empty_filter else R.string.autotask_tasks_empty_title
        val body = if (filtered) 0 else R.string.autotask_tasks_empty_body
        val block = LinearLayout(ctx).apply {
            orientation = VERTICAL
            id = R.id.autotask_tasks_empty
        }
        block.addView(message(title))
        if (body != 0) block.addView(message(body))
        if (filtered) {
            block.addView(outlineButton(R.string.autotask_tasks_clear_filter) {
                query = ""
                filter = FilterKey.ALL
                searchInput.setText("")
                visibleCount = PAGE_SIZE
                rebuild()
            })
        } else {
            block.addView(outlineButton(R.string.autotask_action_new_task) {
                PlatformSubpageActivity.start(ctx, PlatformRoute.EDITOR)
            })
            block.addView(outlineButton(R.string.autotask_templates) {
                onBrowseTemplates()
            })
        }
        content.addView(block)
    }

    private fun addLoadMore(remaining: Int) {
        content.addView(outlineButton(R.string.autotask_tasks_load_more, remaining) {
            visibleCount += PAGE_SIZE
            rebuild()
        })
    }

    private fun buildBulkBar(): View {
        val bar = MaterialCardView(ctx).apply {
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = 12.dp()
            }
            setCardBackgroundColor(surface)
            setStrokeColor(accent)
            strokeWidth = 1.dp()
            radius = 16f * density
            cardElevation = 0f
            setContentPadding(14.dp(), 10.dp(), 14.dp(), 10.dp())
        }
        val inner = LinearLayout(ctx).apply {
            orientation = VERTICAL
        }
        val top = LinearLayout(ctx).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        top.addView(TextView(ctx).apply {
            setTextAppearance(R.style.AutoTask_Text_H3)
            text = ctx.getString(R.string.autotask_tasks_selected, selected.size)
            layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
        })
        top.addView(outlineButton(R.string.autotask_tasks_exit_manage) { toggleManage() })
        inner.addView(top)
        val actions = LinearLayout(ctx).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 8.dp(), 0, 0)
        }
        actions.addView(outlineButton(R.string.autotask_tasks_bulk_enable) { batchSetEnabled(true) })
        actions.addView(outlineButton(R.string.autotask_tasks_bulk_disable) { batchSetEnabled(false) })
        actions.addView(outlineButton(R.string.autotask_tasks_bulk_delete) { batchDelete() })
        inner.addView(actions)
        bar.addView(inner)
        return bar
    }

    private fun toggleSelection(id: String) {
        if (!selected.add(id)) selected.remove(id)
        rebuild()
    }

    private fun toggleManage() {
        manageMode = !manageMode
        if (!manageMode) selected.clear()
        rebuild()
    }

    private fun batchSetEnabled(enable: Boolean) {
        var changed = 0
        selected.forEach { id ->
            val item = allTasks.firstOrNull { it.id == id }
            if (item?.type != TaskType.RESIDENT) return@forEach
            taskCache[id]?.let { task ->
                if (task.isEnabled != enable) {
                    TaskCommandController.toggleTask(task)
                    changed++
                }
            }
        }
        Toast.makeText(
            ctx,
            ctx.getString(R.string.autotask_tasks_bulk_result, changed),
            Toast.LENGTH_SHORT
        ).show()
        selected.clear()
        onChanged()
    }

    private fun batchDelete() {
        if (selected.isEmpty()) return
        val count = selected.size
        PlatformSheet.show(
            ctx,
            ctx.getString(R.string.autotask_tasks_bulk_delete),
            ctx.getString(R.string.autotask_tasks_delete_confirm, count),
            primaryLabel = ctx.getString(R.string.autotask_action_delete),
            onPrimary = {
                selected.forEach { id -> taskCache[id]?.let { TaskCommandController.deleteTask(it) } }
                Toast.makeText(
                    ctx,
                    ctx.getString(R.string.autotask_tasks_delete_result, count),
                    Toast.LENGTH_SHORT
                ).show()
                selected.clear()
                onChanged()
            },
            secondaryLabel = ctx.getString(R.string.autotask_action_cancel),
            risk = true
        )
    }

    private fun message(textRes: Int): TextView {
        return TextView(ctx).apply {
            setTextAppearance(R.style.AutoTask_Text_Body)
            text = ctx.getString(textRes)
            setTextColor(textSecondary)
            setPadding(0, 20.dp(), 0, 12.dp())
        }
    }

    private fun outlineButton(textRes: Int, onClick: () -> Unit): MaterialButton {
        return MaterialButton(ctx).apply {
            isAllCaps = false
            text = ctx.getString(textRes)
            setTextColor(accent)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            backgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
            strokeColor = ColorStateList.valueOf(line)
            strokeWidth = 1.dp()
            cornerRadius = 12.dp()
            minWidth = 0
            minHeight = 48.dp()
            insetTop = 0
            insetBottom = 0
            setPadding(14.dp(), 0, 14.dp(), 0)
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, 48.dp()).apply {
                topMargin = 4.dp()
            }
            setOnClickListener { onClick() }
        }
    }

    private fun outlineButton(textRes: Int, count: Int, onClick: () -> Unit): MaterialButton {
        return outlineButton(textRes, onClick).apply {
            text = ctx.getString(textRes, count)
        }
    }

    private fun color(res: Int): Int = ContextCompat.getColor(ctx, res)

    fun currentScrollY(): Int =
        if (pagedMode) pagedList.computeVerticalScrollOffset() else legacyScroll.scrollY

    fun scrollToY(target: Int) {
        if (target <= 0) return
        if (pagedMode) pagedList.scrollBy(0, target) else legacyScroll.scrollTo(0, target)
    }

    /** Paging3 的行模型：分组头 / 任务行 / 批量栏。 */
    private sealed interface TaskRow {
        data class Header(val group: String, val total: Int) : TaskRow
        data class Item(val task: TaskItem) : TaskRow
        object Bulk : TaskRow
    }

    /**
     * 直接对内存快照分页：任务数据来自 PlatformUiState，不在生产路径引入假数据源。
     * 每页 [PAGE_SIZE] 条，滚动触发下一页，已加载的页不会因滚动被丢弃。
     */
    private inner class TaskPagingSource(
        private val rows: List<TaskRow>
    ) : PagingSource<Int, TaskRow>() {

        override fun getRefreshKey(state: PagingState<Int, TaskRow>): Int? {
            val anchor = state.anchorPosition ?: return null
            val page = state.closestPageToPosition(anchor) ?: return null
            return page.prevKey?.plus(1) ?: page.nextKey?.minus(1)
        }

        override suspend fun load(params: LoadParams<Int>): LoadResult<Int, TaskRow> {
            return runCatching {
                val page = params.key ?: 0
                val start = page * PAGE_SIZE
                if (start >= rows.size) {
                    LoadResult.Page<Int, TaskRow>(
                        data = emptyList<TaskRow>(),
                        prevKey = if (page == 0) null else page - 1,
                        nextKey = null
                    )
                } else {
                    val end = minOf(start + PAGE_SIZE, rows.size)
                    AppLogger.d(
                        "PlatformTasksPaging",
                        "load page=$page rows=$start..$end of ${rows.size}"
                    )
                    LoadResult.Page<Int, TaskRow>(
                        data = rows.subList(start, end),
                        prevKey = if (page == 0) null else page - 1,
                        nextKey = if (end >= rows.size) null else page + 1
                    )
                }
            }.getOrElse { LoadResult.Error(it) }
        }
    }

    private inner class TaskPagingAdapter :
        PagingDataAdapter<TaskRow, RecyclerView.ViewHolder>(TASK_ROW_DIFF) {

        override fun getItemViewType(position: Int): Int = when (getItem(position)) {
            is TaskRow.Header -> TYPE_HEADER
            TaskRow.Bulk -> TYPE_BULK
            else -> TYPE_ITEM
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            if (viewType == TYPE_ITEM) {
                val row = LayoutInflater.from(parent.context)
                    .inflate(R.layout.item_task_row, parent, false)
                return RowHolder(row)
            }
            val host = android.widget.FrameLayout(ctx).apply {
                layoutParams = RecyclerView.LayoutParams(
                    RecyclerView.LayoutParams.MATCH_PARENT,
                    RecyclerView.LayoutParams.WRAP_CONTENT
                )
            }
            return RowHolder(host)
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            when (val row = getItem(position)) {
                is TaskRow.Header -> {
                    val host = holder.itemView as? android.widget.FrameLayout ?: return
                    host.removeAllViews()
                    host.addView(buildGroupHeader(row.group, row.total))
                }
                is TaskRow.Item -> {
                    if (holder.itemView is MaterialCardView) {
                        bindTaskRow(holder.itemView, row.task)
                    }
                }
                TaskRow.Bulk -> {
                    val host = holder.itemView as? android.widget.FrameLayout ?: return
                    host.removeAllViews()
                    host.addView(buildBulkBar())
                }
                null -> return
            }
            Motion.rowIn(holder.itemView, position)
        }
    }
    private class RowHolder(view: View) : RecyclerView.ViewHolder(view)

    override fun onDetachedFromWindow() {
        searchDebounce?.let(handler::removeCallbacks)
        pagingJob?.cancel()
        super.onDetachedFromWindow()
    }

    private fun Int.dp(): Int = (this * density).toInt()

    private companion object {
        const val PAGE_SIZE = 14
        const val PAGING_THRESHOLD = 200
        const val SEARCH_DEBOUNCE_MS = 200L
        const val TYPE_HEADER = 0
        const val TYPE_ITEM = 1
        const val TYPE_BULK = 2

        val TASK_ROW_DIFF = object : DiffUtil.ItemCallback<TaskRow>() {
            override fun areItemsTheSame(oldItem: TaskRow, newItem: TaskRow): Boolean = when {
                oldItem is TaskRow.Header && newItem is TaskRow.Header -> oldItem.group == newItem.group
                oldItem is TaskRow.Item && newItem is TaskRow.Item -> oldItem.task.id == newItem.task.id
                oldItem is TaskRow.Bulk && newItem is TaskRow.Bulk -> true
                else -> false
            }

            override fun areContentsTheSame(oldItem: TaskRow, newItem: TaskRow): Boolean =
                oldItem == newItem
        }
    }
}
