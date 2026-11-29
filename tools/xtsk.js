// Minimal .xtsks (zip of .xtsk JSON) reader/writer + checksum verifier.
// Usage:
//   node xtsk.js dump <file>
//   node xtsk.js verify <file>
const fs = require('fs')
const zlib = require('zlib')

function readZip(p) {
    const b = fs.readFileSync(p)
    let off = 0
    const out = []
    while (off < b.length - 4) {
        const sig = b.readUInt32LE(off)
        if (sig !== 0x04034b50) break
        const method = b.readUInt16LE(off + 8)
        const crc = b.readUInt32LE(off + 14)
        const csize = b.readUInt32LE(off + 18)
        const usize = b.readUInt32LE(off + 22)
        const nlen = b.readUInt16LE(off + 26)
        const elen = b.readUInt16LE(off + 28)
        const name = b.slice(off + 30, off + 30 + nlen).toString('utf8')
        const ds = off + 30 + nlen + elen
        const data = b.slice(ds, ds + csize)
        let content
        try { content = method === 8 ? zlib.inflateRawSync(data) : data } catch (e) { content = Buffer.alloc(0) }
        out.push({ name, method, crc, usize, content })
        off = ds + csize
    }
    return out
}

function writeZip(entries, p) {
    const parts = []
    const central = []
    let offset = 0
    for (const e of entries) {
        const nameBuf = Buffer.from(e.name, 'utf8')
        const deflated = zlib.deflateRawSync(e.content, { level: 9 })
        const useDeflate = deflated.length < e.content.length
        const data = useDeflate ? deflated : e.content
        const method = useDeflate ? 8 : 0
        const crc = zlib.crc32 ? zlib.crc32(e.content) : crc32(e.content)
        const lh = Buffer.alloc(30)
        lh.writeUInt32LE(0x04034b50, 0)
        lh.writeUInt16LE(20, 4)          // version needed
        lh.writeUInt16LE(0, 6)           // flags
        lh.writeUInt16LE(method, 8)
        lh.writeUInt16LE(0, 10)          // time
        lh.writeUInt16LE(0x21, 12)       // date (1980-01-01)
        lh.writeUInt32LE(crc >>> 0, 14)
        lh.writeUInt32LE(data.length, 18)
        lh.writeUInt32LE(e.content.length, 22)
        lh.writeUInt16LE(nameBuf.length, 26)
        lh.writeUInt16LE(0, 28)
        parts.push(lh, nameBuf, data)

        const ch = Buffer.alloc(46)
        ch.writeUInt32LE(0x02014b50, 0)
        ch.writeUInt16LE(20, 4)
        ch.writeUInt16LE(20, 6)
        ch.writeUInt16LE(0, 8)
        ch.writeUInt16LE(method, 10)
        ch.writeUInt16LE(0, 12)
        ch.writeUInt16LE(0x21, 14)
        ch.writeUInt32LE(crc >>> 0, 16)
        ch.writeUInt32LE(data.length, 20)
        ch.writeUInt32LE(e.content.length, 24)
        ch.writeUInt16LE(nameBuf.length, 28)
        ch.writeUInt16LE(0, 30)
        ch.writeUInt16LE(0, 32)
        ch.writeUInt16LE(0, 34)
        ch.writeUInt16LE(0, 36)
        ch.writeUInt32LE(0, 38)
        ch.writeUInt32LE(offset, 42)
        central.push(ch, nameBuf)
        offset += lh.length + nameBuf.length + data.length
    }
    const cdStart = offset
    const cdBuf = Buffer.concat(central)
    const eocd = Buffer.alloc(22)
    eocd.writeUInt32LE(0x06054b50, 0)
    eocd.writeUInt16LE(0, 4)
    eocd.writeUInt16LE(0, 6)
    eocd.writeUInt16LE(entries.length, 8)
    eocd.writeUInt16LE(entries.length, 10)
    eocd.writeUInt32LE(cdBuf.length, 12)
    eocd.writeUInt32LE(cdStart, 16)
    eocd.writeUInt16LE(0, 20)
    fs.writeFileSync(p, Buffer.concat([...parts, cdBuf, eocd]))
}

function crc32(buf) {
    let c, crc = 0xFFFFFFFF
    for (let i = 0; i < buf.length; i++) {
        c = (crc ^ buf[i]) & 0xFF
        for (let k = 0; k < 8; k++) c = c & 1 ? (c >>> 1) ^ 0xEDB88320 : c >>> 1
        crc = (crc >>> 8) ^ c
    }
    return (crc ^ 0xFFFFFFFF) >>> 0
}

// ---- checksum, mirrors AppletChecksum.calculateChecksum ----
// java.util.zip.CRC32.update(int b) feeds ONLY the low 8 bits.
function u32(crc, v) {
    return crc32Update(crc, Buffer.from([v & 0xFF]))
}
function crc32Update(crc, buf) {
    let c
    for (let i = 0; i < buf.length; i++) {
        c = (crc ^ buf[i]) & 0xFF
        for (let k = 0; k < 8; k++) c = c & 1 ? (c >>> 1) ^ 0xEDB88320 : c >>> 1
        crc = (crc >>> 8) ^ c
    }
    return crc >>> 0
}
function strBytes(s) { return Buffer.from(s, 'utf8') }

function appletChecksum(crc, a, prev) {
    crc = u32(crc, a.id)
    crc = u32(crc, a.r === undefined ? 0 : a.r)
    crc = u32(crc, a.en === false ? 0 : 1)
    crc = u32(crc, a.i === true ? 1 : 0)
    if (prev) {
        if (a.v) crc = crc32Update(crc, strBytes(a.v))
    } else if (a.vs) {
        for (const k of Object.keys(a.vs)) { crc = u32(crc, parseInt(k, 10)); crc = crc32Update(crc, strBytes(a.vs[k])) }
    }
    for (const f of ['rft', 'rfc']) {
        if (a[f]) for (const k of Object.keys(a[f])) { crc = u32(crc, parseInt(k, 10)); crc = crc32Update(crc, strBytes(a[f][k])) }
    }
    if (a.c) crc = crc32Update(crc, strBytes(a.c))
    if (a.e) for (const el of a.e) crc = appletChecksum(crc, el, prev)
    return crc
}

function taskChecksum(dto) {
    const m = dto.m
    let crc = 0xFFFFFFFF
    crc = appletChecksum(crc, dto.f, (m.v || 0) < 16)
    crc = crc32Update(crc, strBytes(m.ti))
    if (m.d) crc = crc32Update(crc, strBytes(m.d))
    crc = u32(crc, m.ty === undefined ? 0 : m.ty)
    return (crc ^ 0xFFFFFFFF) >>> 0
}

module.exports = { readZip, writeZip, taskChecksum, crc32 }

if (require.main === module) {
    const [cmd, file] = process.argv.slice(2)
    const entries = readZip(file)
    if (cmd === 'dump') {
        for (const e of entries) { console.log('=== ' + e.name); console.log(e.content.toString('utf8')) }
    } else if (cmd === 'verify') {
        for (const e of entries) {
            const dto = JSON.parse(e.content.toString('utf8'))
            const calc = taskChecksum(dto)
            console.log(`${e.name}  stored=${dto.m.s}  calc=${calc}  ${dto.m.s === calc ? 'OK' : 'MISMATCH'}`)
        }
    }
}
