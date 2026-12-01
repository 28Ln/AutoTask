// 重建币安事件合约预置任务。
//
// 依据（全部来自静态逆向，非猜测）：
//   1. 事件合约页是原生 View（com.finance.events.*），不是 Flutter，无障碍树可达。
//   2. 页面标题「事件合约」= string/events_page_bar_title；底部入口 = string/events_name，
//      两者同为「事件合约」，资源表里出现 2 次，不能靠文本唯一性区分。
//   3. 「上涨」/「下跌」各出现 2 次：events_trade_trade_direction_higher/lower（下单按钮）
//      与 events_payout_ratio_h/l（表格列头 H/L）。clickUiObjectWithText 是「精确文本 + 取第一个
//      命中」，存在点到列头的风险。故改为：containsUiObject + 文本且可点击 双条件选中 → 注册 referent
//      → click 定向点击。这是唯一能在树结构未知时消歧的写法。
//   4. 金额输入是自定义数字键盘（id/kitNumKeyboard），ACTION_SET_TEXT 未必生效——这条无法静态消除，
//      必须靠真机 dump 校准，故提供独立的「导出控件树」任务。
//   5. relation 语义（与官方预置逐字对照得出）：
//      - root / preload / when / if：r=2（ControlFlow 强制 ANYWAY）
//      - then / do：r 必须为 0。If.staticCheckMyself 在「后继兄弟 relation==ANYWAY」时
//        返回 ERR_IF_NOT_FOLLOWED_BY_DO，导入即报错。
//      - else：r=1。Else.shouldBeSkipped 是 ifSuccessful!=false，而 Flow.applyFlow 的跳过规则是
//        (index!=0 && !isAnyway && isAnd != isSuccessful)；默认 REL_AND 时 If 失败 → else 恰好被跳过。
//
// 用法：node build_presets.js <output.xtsks>
const { writeZip, taskChecksum } = require('./xtsk.js')

function jhash(s) {
    let h = 0
    for (let i = 0; i < s.length; i++) h = (Math.imul(31, h) + s.charCodeAt(i)) | 0
    return h
}
// applet id = (registryId << 16) | (字段名 hashCode & 0xFFFF)
const aid = (registryId, field) => (registryId << 16) | (jhash(field) & 0xFFFF)

const ID = {
    root: aid(0x00, 'rootFlow'),
    preload: aid(0x00, 'preloadFlow'),
    when: aid(0x00, 'whenFlow'),
    ifFlow: aid(0x00, 'ifFlow'),
    doFlow: aid(0x00, 'doFlow'),
    thenFlow: aid(0x00, 'thenFlow'),
    elseFlow: aid(0x00, 'elseFlow'),

    contains: aid(0x60, 'containsUiObject'),
    textEquals: aid(0x16, 'textEquals'),
    textContains: aid(0x16, 'textContains'),
    contentDesc: aid(0x16, 'contentDesc'),
    isClickable: aid(0x16, 'isClickable'),
    isEditable: aid(0x16, 'isEditable'),

    click: aid(0x51, 'click'),
    setText: aid(0x51, 'setText'),
    suspension: aid(0x52, 'suspension'),
    toast: aid(0x54, 'makeToast'),
    logcat: aid(0x54, 'logcatText'),
    dumpTree: aid(0x54, 'dumpUiTree'),
    signal: aid(0x5B, 'signalReceived'),
}

const REF_WINDOW = '当前窗口'

// ---- relation ----
const REL_AND = 0
const REL_OR = 1
const REL_ANYWAY = 2

// ---- 构造小工具 ----
const rootFlow = (e) => ({ id: ID.root, r: REL_ANYWAY, e })
const ifFlow = (e) => ({ id: ID.ifFlow, r: REL_ANYWAY, e })
// then/do 必须是 REL_AND，见文件头第 5 条
const doFlow = (e) => ({ id: ID.doFlow, e })
const thenFlow = (e) => ({ id: ID.thenFlow, e })
// else 必须是 REL_OR，见文件头第 5 条
const elseFlow = (e) => ({ id: ID.elseFlow, r: REL_OR, e })

const preload = () => ({ id: ID.preload, r: REL_ANYWAY, rft: { '3': REF_WINDOW } })
const clickRef = (ref) => ({ id: ID.click, rfc: { '0': ref } })
const setTextRef = (ref, text) => ({ id: ID.setText, rfc: { '0': ref }, vs: { '1': text } })
const pause = (ms) => ({ id: ID.suspension, vs: { '0': String(ms) } })
const toast = (text) => ({ id: ID.toast, vs: { '0': text } })
const logcat = (text) => ({ id: ID.logcat, vs: { '0': text } })

/**
 * 在当前窗口里找满足全部子条件的控件，并注册为 referent。
 * 子条件之间是 AND（ScopeFlow 顺序 applyFlow）。invert=true 时「找不到才算成功」。
 */
function contains(name, children, { invert = false } = {}) {
    const node = {
        id: ID.contains,
        e: children,
        rft: { '0': name },
        rfc: { '0': REF_WINDOW },
    }
    if (invert) node.i = true
    return node
}

/** 页面判据：标题「事件合约」（= string/events_page_bar_title）。 */
const onEventsPage = (refName) =>
    contains(refName, [{ id: ID.textEquals, vs: { '0': '事件合约' } }])

/** 金额输入框：可编辑。币安下单区只有一个金额输入框。 */
const amountField = (refName) => contains(refName, [{ id: ID.isEditable }])

/**
 * 涨/跌按钮：文本精确匹配 **且** 可点击。
 * 表格列头同样是「上涨/下跌」文案但不可点击，用 isClickable 把两者分开。
 */
const directionButton = (refName, text) =>
    contains(refName, [
        { id: ID.textEquals, vs: { '0': text } },
        { id: ID.isClickable },
    ])

function meta(title, desc, extra = {}) {
    return {
        ti: title,
        d: desc,
        c: 1793713907241,
        m: 1794067200000,
        v: 19,
        ...extra,
    }
}

function makeTask(root, m) {
    const dto = { f: root, m }
    m.s = taskChecksum(dto)
    return dto
}

const tasks = []
const names = []

// ---------------------------------------------------------------- 1. 导出控件树
// 所有锚点校准的前提：静态逆向只能证明「字符串存在于资源表」，
// 不能证明「它挂在哪个控件上」，也不能证明 setText 对自定义键盘有效。
//
// 注意结构：这里**不能**用 doFlow → thenFlow。Do.shouldBeSkipped 要求
// runtime.ifSuccessful == true，而 ifSuccessful 只由 If / When 置位；
// 在 preloadFlow 之后直接挂 doFlow，任务会静默变成 "doFlow -> skipped"，
// 运行记录却仍显示「成功」。（已实测复现。）
// 顶层动作直接作为 rootFlow 的子节点即可，它们之间按 REL_AND 串联。
tasks.push(makeTask(
    rootFlow([
        preload(),
        toast('正在导出当前页面控件树…'),
        { id: ID.dumpTree, vs: { '0': '' } },
        toast('✅ 控件树已导出'),
        logcat('BN_DUMP_DONE'),
    ]),
    meta(
        'BN-导出控件树(手动)',
        '手动运行：把当前界面的完整控件树导出为文本文件，用于校准其它任务的选择器。' +
        '文件默认写入 Android/data/top.xjunz.tasker/files/probe/ui-tree.txt，可用 adb pull 取回。' +
        '导出内容含文本、类名、contentDescription、viewId、可点击态与屏幕坐标。' +
        '操作步骤：打开币安 → 进入事件合约页 → 回到任务助手运行本任务。',
        { ty: 1 }
    )
))
names.push('bn_0_dump.xtsk')

// ---------------------------------------------------------------- 2. 页面临测
tasks.push(makeTask(
    rootFlow([
        preload(),
        ifFlow([onEventsPage('事件合约标题')]),
        thenFlow([
            toast('✅ 当前就在事件合约页，可以下单'),
            logcat('BN_PROBE_OK'),
        ]),
        elseFlow([
            toast('❌ 当前不在事件合约页'),
            logcat('BN_PROBE_FAIL'),
        ]),
    ]),
    meta(
        'BN-页面临测(手动)',
        '手动运行：检查当前界面是否为事件合约下单页。判据是页面标题「事件合约」' +
        '（对应 string/events_page_bar_title）。' +
        '结果写入 logcat：命中打 BN_PROBE_OK，未命中打 BN_PROBE_FAIL。',
        { ty: 1 }
    )
))
names.push('bn_1_probe.xtsk')

// ---------------------------------------------------------------- 3. 导航到事件合约
tasks.push(makeTask(
    rootFlow([
        preload(),
        ifFlow([onEventsPage('事件合约标题')]),
        thenFlow([
            toast('✅ 已在事件合约页'),
            logcat('BN_NAV_ALREADY_THERE'),
        ]),
        elseFlow([
            // 底部 tab 与页面内入口都可能叫「合约 / 事件合约」，逐个尝试，
            // 找不到时 containsUiObject 失败不会中断后续动作（各自独立成步）。
            contains('底部合约入口', [
                { id: ID.textEquals, vs: { '0': '合约' } },
                { id: ID.isClickable },
            ]),
            clickRef('底部合约入口'),
            pause(1500),
            contains('事件合约入口', [
                { id: ID.textEquals, vs: { '0': '事件合约' } },
                { id: ID.isClickable },
            ]),
            clickRef('事件合约入口'),
            pause(1500),
            ifFlow([onEventsPage('事件合约标题')]),
            thenFlow([
                toast('✅ 已导航到事件合约页'),
                logcat('BN_NAV_OK'),
            ]),
            elseFlow([
                toast('❌ 导航失败，请手动检查页面'),
                logcat('BN_NAV_FAIL'),
            ]),
        ]),
    ]),
    meta(
        'BN-导航到事件合约(手动)',
        '手动运行：如果当前不在事件合约页，则点底部「合约」入口，再点页面内的「事件合约」入口，最后校验到达。' +
        '已在该页时直接返回，不会重复点击。首次校准用。',
        { ty: 1 }
    )
))
names.push('bn_2_navigate.xtsk')

// ---------------------------------------------------------------- 4/5. 信号下单
function tradeTask(direction, signal, refName, amount) {
    return makeTask(
        rootFlow([
            preload(),
            // When：只处理该信号；未命中时 When.onPostApply 置 shouldStop，整任务结束
            {
                id: ID.when,
                r: REL_ANYWAY,
                e: [{ id: ID.signal, vs: { '0': signal }, rft: { '0': '信号参数' } }],
            },
            doFlow([
                ifFlow([onEventsPage('事件合约标题')]),
                thenFlow([
                    amountField('金额输入框'),
                    setTextRef('金额输入框', amount),
                    pause(600),
                    // D02：setText 对自定义数字键盘未必生效；必须先回读金额与目标完全一致，
                    // 不一致时后续 REL_AND 点击不会执行，避免用旧金额/空金额下单。
                    contains('金额回读校验', [
                        { id: ID.textEquals, vs: { '0': amount } },
                        { id: ID.isEditable },
                    ]),
                    logcat(`BN_AMOUNT_VERIFIED_${amount}`),
                    directionButton(refName, direction),
                    clickRef(refName),
                    // 成功提示放在最后：任一前置步骤失败，后续 REL_AND 兄弟会被跳过，
                    // 因此不会出现「没点成功却报成功」。
                    toast(`已点击「${direction}」${amount}U`),
                    logcat(`BN_${direction}_EXECUTED`),
                ]),
                elseFlow([
                    toast(`⚠ 不在事件合约页，已忽略${direction}信号`),
                    logcat(`BN_${direction}_SKIPPED_NOT_ON_PAGE`),
                ]),
            ]),
        ]),
        meta(
            `BN-${signal}信号下单(${amount}U)`,
            `真实点击任务。收到 ${signal} 信号时：校验在事件合约页 → 向金额输入框填 ${amount} → ` +
            `回读金额必须完全一致 → 定位并点击「${direction}」。不在该页面或回读不一致时只告警，绝不点击。` +
            `执行前提：币安已登录、语言为中文、当前停留在事件合约页。` +
            `首次使用请先运行「BN-导出控件树」确认金额输入框能否被 setText 写入（币安金额键盘为自定义键盘）。`,
            { ty: 0, g: 'binance', sig: [signal] }
        )
    )
}

tasks.push(tradeTask('上涨', 'UP', '上涨按钮', '5'))
names.push('bn_3_up.xtsk')
tasks.push(tradeTask('下跌', 'DOWN', '下跌按钮', '5'))
names.push('bn_4_down.xtsk')

// ---------------------------------------------------------------- 输出
const entries = tasks.map((t, i) => ({
    name: names[i],
    content: Buffer.from(JSON.stringify(t), 'utf8'),
}))
const out = process.argv[2] || 'presets.xtsks'
writeZip(entries, out)
console.log(`written ${entries.length} tasks -> ${out}`)
for (const e of entries) {
    const dto = JSON.parse(e.content.toString('utf8'))
    console.log(`  ${e.name}  ty=${dto.m.ty}  checksum=${dto.m.s}`)
}
