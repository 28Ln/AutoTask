// 校验 presets.xtsks 的不变量（审计 P0-1 / S8 的回归测试）。
//
// 用法：node tools/check_presets.js app/src/main/assets/presets.xtsks
// 退出码非 0 表示存在结构缺陷，可作为提交前的门禁。
//
// 检查项：
//   A. checksum 与内容自洽（防止手改 JSON 后忘记重算）
//   B. 根 flow 首位是 preloadFlow，且声明 referent 3 =「当前窗口」
//   C. 每个 containsUiObject 都带 rfc[0]，且指向已声明的 referent
//   D. 每个 elseFlow 的 relation 都是 REL_OR(1)
//   E. thenFlow / doFlow 的 relation 不能是 REL_ANYWAY(2)
//      —— If.staticCheckMyself 在「后继兄弟 relation==ANYWAY」时返回
//         ERR_IF_NOT_FOLLOWED_BY_DO，任务会导入即报错。
//   F. 每个 click 若引用了 referent，该 referent 必须真的被某个 applet 声明
//      —— 否则运行时 getReferenceArgument 抛 "not referring to anything"。
//   G. doFlow / thenFlow 必须有一个能置位 ifSuccessful 的前驱（If / When）
//      —— Do.shouldBeSkipped 要求 ifSuccessful == true，而该值只由 If/When 置位。
//         缺少前驱时整个 do 会被静默跳过，而运行记录仍显示「成功」。
const { readZip, taskChecksum } = require('./xtsk.js')

const ID_PRELOAD = 46807
const ID_CONTAINS = 6335026
const ID_ELSE = 48647
const ID_THEN = 27883
const ID_DO = 17497
const ID_CLICK = 5358984
const ID_IF = 44011
const ID_WHEN = 62344
const REF_CURRENT_WINDOW = '当前窗口'

/** 能在执行后置位 runtime.ifSuccessful 的 applet。 */
const IF_SUCCESS_SETTERS = new Set([ID_IF, ID_WHEN])

/**
 * 判断某个 flow 在其父节点序列中，前面是否有能置位 ifSuccessful 的兄弟。
 * If/When 会把自身结果写入 ifSuccessful，因此它们之后的 Do/Then 可以执行。
 */
function hasSuccessSetterBefore(siblings, index) {
    for (let i = index - 1; i >= 0; i--) {
        const s = siblings[i]
        if (IF_SUCCESS_SETTERS.has(s.id)) return true
        // 遇到另一个 Do/Then 不构成阻断，继续往前找
    }
    return false
}

const file = process.argv[2]
const entries = readZip(file)
let failures = 0

function fail(name, msg) {
    failures++
    console.log(`  ✗ ${msg}`)
}

for (const e of entries) {
    const dto = JSON.parse(e.content.toString('utf8'))
    console.log(`${e.name}  (ty=${dto.m.ty})`)

    // A. checksum 自洽
    if (taskChecksum(dto) !== dto.m.s) {
        fail(e.name, `checksum 不自洽: stored=${dto.m.s} calc=${taskChecksum(dto)}`)
    }

    // B. 根 flow 首位必须是 preloadFlow，且声明「当前窗口」referent
    const root = dto.f
    const first = root.e && root.e[0]
    if (!first || first.id !== ID_PRELOAD) {
        fail(e.name, '根 flow 首位不是 preloadFlow(46807)')
    } else if (!first.rft || first.rft['3'] !== REF_CURRENT_WINDOW) {
        fail(e.name, `preloadFlow 未声明 referent 3=「${REF_CURRENT_WINDOW}」`)
    }

    // 收集全树声明的 referent 名字（rft 的值）
    const declared = new Set()
    ;(function collect(a) {
        if (a.rft) Object.values(a.rft).forEach(n => declared.add(n))
        if (a.e) a.e.forEach(collect)
    })(root)

    ;(function check(a, path) {
        if (a.id === ID_CONTAINS) {
            const ref = a.rfc && a.rfc['0']
            if (!ref) {
                fail(e.name, `${path} containsUiObject 缺 rfc[0]`)
            } else if (!declared.has(ref)) {
                fail(e.name, `${path} containsUiObject 引用「${ref}」但无人声明`)
            }
        }
        // D. elseFlow 必须是 REL_OR(1)，否则 If 失败时会被 relation 规则跳过
        if (a.id === ID_ELSE && a.r !== 1) {
            fail(e.name, `${path} elseFlow relation=${a.r}，应为 1(REL_OR)`)
        }
        // E. then/do 不能是 REL_ANYWAY，否则 If 的静态检查报 ERR_IF_NOT_FOLLOWED_BY_DO
        if ((a.id === ID_THEN || a.id === ID_DO) && a.r === 2) {
            fail(e.name, `${path} then/doFlow relation=2(REL_ANYWAY)，会触发 ERR_IF_NOT_FOLLOWED_BY_DO`)
        }
        // F. click 引用的 referent 必须存在
        if (a.id === ID_CLICK && a.rfc) {
            for (const ref of Object.values(a.rfc)) {
                if (!declared.has(ref)) {
                    fail(e.name, `${path} click 引用「${ref}」但无人声明`)
                }
            }
        }
        if (a.e) {
            // G. do/then 必须有能置位 ifSuccessful 的前驱（If/When），否则被静默跳过
            a.e.forEach((c, i) => {
                if ((c.id === ID_THEN || c.id === ID_DO) && !hasSuccessSetterBefore(a.e, i)) {
                    fail(e.name, `${path}.e[${i}] then/doFlow 前面没有 If/When，运行时会被静默跳过`)
                }
            })
            a.e.forEach((c, i) => check(c, `${path}.e[${i}]`))
        }
    })(root, 'root')
}

console.log(failures === 0 ? '\nALL INVARIANTS PASS' : `\n${failures} FAILURE(S)`)
process.exit(failures === 0 ? 0 : 1)

