#!/usr/bin/env node
// 仓库卫生检查 —— 开源前的自动化守门。
//
// 用法：node tools/check_repo.js
// 退出码非 0 表示存在阻断性问题。
//
// 检查项：
//   A. 源码/资源中不存在硬编码密钥、令牌、绝对本地路径
//   B. SignalCore.kt 不 import 任何 android.*（它是 JVM 单测的前提，见 CONTRIBUTING）
//   C. 预置任务目录不含 .xtsk（只应有生成的 .xtsks）
//   D. .gitignore 覆盖敏感与产物文件
//   E. 根目录不含构建日志
//   F. README 引用的文件真实存在
const fs = require('fs')
const path = require('path')

const ROOT = path.resolve(__dirname, '..')
let failures = 0

function fail(msg) {
    failures++
    console.log(`  ✗ ${msg}`)
}

function ok(msg) {
    console.log(`  ✓ ${msg}`)
}

/** 递归收集源码文件，跳过构建产物与依赖目录 */
function walk(dir, out = []) {
    let entries
    try {
        entries = fs.readdirSync(dir, { withFileTypes: true })
    } catch {
        return out
    }
    for (const e of entries) {
        if (e.name === 'build' || e.name === '.gradle' || e.name === '.git'
            || e.name === 'node_modules' || e.name === '.kotlin' || e.name === '.idea') continue
        const p = path.join(dir, e.name)
        if (e.isDirectory()) walk(p, out)
        else out.push(p)
    }
    return out
}

// ---------------------------------------------------------------- A. 密钥与本地路径
console.log('A. 密钥 / 本地路径扫描')
const SCAN_EXT = new Set(['.kt', '.java', '.xml', '.gradle', '.properties', '.md', '.js'])
// 本文件自身含有用于说明的示例串，扫描时跳过
const SELF = path.resolve(__filename)
const SECRET_PATTERNS = [
    // 形如 apiKey = "abcdef123456" 的字面量；排除明显的占位符与资源引用
    { re: /(?:api[_-]?key|secret|password|passwd)\s*[=:]\s*"([^"]{8,})"/i, name: '疑似硬编码凭据' },
    { re: /(?:token)\s*[=:]\s*"([A-Za-z0-9_\-]{16,})"/i, name: '疑似硬编码 token' },
    { re: /C:\\\\Users\\\\|C:\/Users\/|\/Users\/Administrator|Desktop[\/\\]automation/, name: '绝对本地路径' },
]
const PLACEHOLDER = /^(xxx+|dummy|test|example|your[_-]?|changeme|\*+)$/i

const scanRoots = ['app/src', 'tasker-engine/src', 'shared-library/src', 'tools', 'docs']
const scanFiles = []
for (const r of scanRoots) {
    const p = path.join(ROOT, r)
    if (fs.existsSync(p)) walk(p, scanFiles)
}
// 根目录的构建脚本与文档
for (const f of ['build.gradle', 'settings.gradle', 'gradle.properties', 'README.md',
    'CONTRIBUTING.md', 'CHANGELOG.md']) {
    const p = path.join(ROOT, f)
    if (fs.existsSync(p)) scanFiles.push(p)
}

let secretHits = 0
for (const f of scanFiles) {
    if (!SCAN_EXT.has(path.extname(f))) continue
    if (path.resolve(f) === SELF) continue
    let text
    try {
        text = fs.readFileSync(f, 'utf8')
    } catch {
        continue
    }
    const rel = path.relative(ROOT, f)
    for (const { re, name } of SECRET_PATTERNS) {
        const global = new RegExp(re.source, re.flags.includes('g') ? re.flags : re.flags + 'g')
        let m
        while ((m = global.exec(text)) !== null) {
            const captured = m[1]
            if (captured && PLACEHOLDER.test(captured)) continue
            const line = text.slice(0, m.index).split('\n').length
            fail(`${rel}:${line} ${name}: ${m[0].slice(0, 60)}`)
            secretHits++
        }
    }
}
if (secretHits === 0) ok('未发现硬编码凭据或本地绝对路径')

// ---------------------------------------------------------------- B. SignalCore 纯度
console.log('\nB. SignalCore 可测性')
const corePath = path.join(ROOT, 'app/src/main/java/top/xjunz/tasker/task/signal/SignalCore.kt')
if (!fs.existsSync(corePath)) {
    fail('SignalCore.kt 不存在')
} else {
    const src = fs.readFileSync(corePath, 'utf8')
    const androidImports = src.split('\n').filter(l => /^\s*import\s+android\./.test(l))
    if (androidImports.length > 0) {
        androidImports.forEach(l => fail(`SignalCore.kt 引入了 Android 依赖，将无法在 JVM 单测中运行: ${l.trim()}`))
    } else {
        ok('SignalCore.kt 无 android.* 依赖')
    }
}

// ---------------------------------------------------------------- C. assets 目录卫生
console.log('\nC. 预置任务目录')
const assetsDir = path.join(ROOT, 'app/src/main/assets')
if (!fs.existsSync(assetsDir)) {
    fail('app/src/main/assets 不存在')
} else {
    const files = fs.readdirSync(assetsDir)
    const strayXt = files.filter(f => f.endsWith('.xtsk'))
    if (strayXt.length > 0) {
        fail(`assets 下存在未打包的 .xtsk（应只保留 .xtsks）: ${strayXt.join(', ')}`)
    } else {
        ok('assets 目录无散落的 .xtsk')
    }
    if (!files.includes('presets.xtsks')) {
        fail('缺少 presets.xtsks')
    } else {
        ok('presets.xtsks 存在')
    }
}

// ---------------------------------------------------------------- D. .gitignore 覆盖
console.log('\nD. .gitignore')
const giPath = path.join(ROOT, '.gitignore')
if (!fs.existsSync(giPath)) {
    fail('.gitignore 不存在')
} else {
    const gi = fs.readFileSync(giPath, 'utf8')
    const required = [
        { pattern: /local\.properties/, name: 'local.properties' },
        { pattern: /\*\.jks|\*\.keystore/, name: '签名文件' },
        { pattern: /\/build\//, name: 'build 目录' },
        { pattern: /\.gradle/, name: '.gradle 目录' },
    ]
    for (const { pattern, name } of required) {
        if (pattern.test(gi)) ok(`${name} 已被忽略`)
        else fail(`.gitignore 未忽略 ${name}`)
    }
}

// ---------------------------------------------------------------- E. 根目录日志
console.log('\nE. 根目录产物')
const strayLogs = fs.readdirSync(ROOT).filter(f => /^build_.*\.log$/.test(f) || /^screen.*\.png$/.test(f))
if (strayLogs.length > 0) {
    fail(`根目录残留构建日志/截图: ${strayLogs.join(', ')}`)
} else {
    ok('根目录无残留日志')
}

// ---------------------------------------------------------------- F. README 引用
console.log('\nF. README 引用完整性')
const readmePath = path.join(ROOT, 'README.md')
if (!fs.existsSync(readmePath)) {
    fail('README.md 不存在')
} else {
    const readme = fs.readFileSync(readmePath, 'utf8')
    // 只校验仓库内相对路径（不以 http/ 开头的 src 属性）
    const refs = [...readme.matchAll(/src="([^"]+)"/g)]
        .map(m => m[1])
        .filter(p => !p.startsWith('http'))
    let missing = 0
    for (const ref of refs) {
        const target = path.join(ROOT, ref)
        if (!fs.existsSync(target)) {
            fail(`README 引用的文件不存在: ${ref}`)
            missing++
        }
    }
    if (missing === 0) ok(`README 引用的 ${refs.length} 个本地文件均存在`)
}

// ---------------------------------------------------------------- G. 根目录白名单
console.log('\nG. 根目录白名单')
const { checkRootWhitelist } = require('./check_root_whitelist')
const extraRoot = checkRootWhitelist()
if (extraRoot.length > 0) {
    for (const entry of extraRoot) {
        fail(`根目录存在未跟踪/未忽略项: ${entry}`)
    }
} else {
    ok('根目录只有受控入口与本地忽略项')
}

console.log(failures === 0 ? '\nALL CHECKS PASS' : `\n${failures} FAILURE(S)`)
process.exit(failures === 0 ? 0 : 1)
