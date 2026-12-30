import {control} from './control.mjs'
import {chromium, webkit} from 'playwright'
import {createServer} from 'node:http'
import {once} from 'node:events'
import {readFile,mkdtemp,rm} from 'node:fs/promises'
import {tmpdir} from 'node:os'
import {join} from 'node:path'
import assert from 'node:assert/strict'

const dist = 'build/kotlin-webpack/wasmJs/developmentExecutable/'
const server = createServer(async (req,res)=>{
  const path = new URL(req.url,'http://localhost').pathname
  try {
    let data
    if (path === '/' || path === '/unisolated') data = '<script src="/client.js"></script>'
    else if (/^\/sqlite\/[\w.-]+\.(m?js|wasm)$/.test(path))
      data = await readFile('node_modules/@sqlite.org/sqlite-wasm/dist/'+path.slice(8))
    else if (/^\/(probe.js|[\da-f]+\.wasm)$/.test(path)) data = await readFile(dist+path.slice(1))
    else if (['/worker.mjs','/client.js'].includes(path)) data = await readFile(path.slice(1))
    else return res.writeHead(404).end()
    if (path !== '/unisolated') {
      res.setHeader('Cross-Origin-Opener-Policy','same-origin')
      res.setHeader('Cross-Origin-Embedder-Policy','require-corp')
    }
    res.setHeader('Content-Type',path.endsWith('.wasm')?'application/wasm':path.endsWith('js')?'text/javascript':'text/html')
    res.end(data)
  } catch { res.writeHead(500).end() }
})
server.listen(0,'127.0.0.1')
await once(server,'listening')
const origin = 'http://127.0.0.1:'+server.address().port
let mode
const errors = []
function watch(page) {
  page.on('pageerror',err=>errors.push(err.message))
  page.on('console',msg=>{ if(msg.type()==='error') console.error(msg.text().slice(0,240)) })
}
async function start(page,reload=false) {
  if (!reload) {
    watch(page)
    await page.goto(origin+(mode==='opfs' ? '/' : '/unisolated?pool'))
  } else await page.reload()
  await page.evaluate(()=>openProbe())
  await page.waitForFunction(()=>available())
  assert.equal(await page.evaluate(()=>vfs),mode)
}
async function run(page,cmd,expected='ok') {
  const value = await page.evaluate(c=>call(c),cmd)
  assert.equal(value,expected,cmd+' returned '+value)
}
async function suite(engine) {
  const dir = await mkdtemp(join(tmpdir(),'lists-opfs-'))
  errors.length = 0
  let ctx
  async function launch() {
    ctx = await engine.launchPersistentContext(dir,{headless:engine!==webkit || process.env.WK_PORT!=='gtk',
      ...(engine===webkit ? {executablePath:process.env.WEBKIT_LOCAL || webkit.executablePath()} : {})})
    ctx.setDefaultTimeout(15000)
    const page = ctx.pages()[0] || await ctx.newPage()
    console.log(engine.name(),ctx.browser()?.version())
    return page
  }
  try {
    if (mode === 'control') {
      return await control(async () => {
        const p = await launch()
        await p.goto(origin)
        return p
      }, () => ctx.close())
    }
    let a = await launch()
    await a.goto(origin+'/unisolated')
    console.log('Page capabilities',await a.evaluate(()=>({
      secure:isSecureContext,storage:typeof navigator.storage,locks:typeof navigator.locks,
      sync:typeof FileSystemSyncAccessHandle, indexedDB:typeof indexedDB
    })))
    await assert.rejects(a.evaluate(()=>openProbe()),/isolation unavailable/)
    console.log('PASS refused unavailable standard VFS')
    await start(a)
    console.log(await a.evaluate(async()=>({isolated:crossOriginIsolated, vfs,
      persisted:await navigator.storage.persisted?.(), quota:(await navigator.storage.estimate()).quota})))
    await run(a,'seed')
    await start(a,true)
    await run(a,'version','1')
    await run(a,'migrate')
    await run(a,'check','ids=')
    await ctx.setOffline(true)
    await run(a,'write:1')
    await run(a,'rollback:2')
    await ctx.setOffline(false)
    assert.equal(await a.evaluate(()=>notifications),1)
    await run(a,'check','ids=1')
    await start(a,true)
    await run(a,'check','ids=1')
    console.log('PASS migration, rollback, notification and reload')
    await run(a,'interrupt:3','pending')
    await start(a,true)
    await run(a,'check','ids=1')
    console.log('PASS termination inside transaction')
    assert.equal(await a.evaluate(()=>call('write:4',true)),'ok')
    await start(a,true)
    await run(a,'check','ids=1,4')
    console.log('PASS termination after commit')
    await ctx.close()
    a = await launch()
    await start(a)
    await run(a,'check','ids=1,4')
    console.log('PASS browser restart with persistent profile')
    const b = await ctx.newPage()
    await start(b)
    await Promise.all([run(a,'write:5'),run(b,'write:6')])
    for(const page of [a,b]) {
      await page.waitForFunction(()=>globalThis.observed==='ids=1,4,5,6' && notifications===2)
      await run(page,'check','ids=1,4,5,6')
    }
    const before = await b.evaluate(()=>notifications)
    await b.close()
    await run(a,'write:7')
    await run(a,'check','ids=1,4,5,6,7')
    assert.equal(before,2)
    assert.deepEqual(errors,[])
    console.log('PASS two tabs, serialized commits and cross-tab notification')
  } finally {
    await ctx?.close()
    await rm(dir,{recursive:true,force:true})
  }
}
try {
  assert.ok([undefined,'webkit','chromium'].includes(process.argv[2]))
  assert.ok([undefined,'opfs','opfs-sahpool','control'].includes(process.argv[3]))
  for (const engine of [chromium,webkit]) {
    if (process.argv[2] && process.argv[2]!==engine.name()) continue
    for (mode of ['opfs','opfs-sahpool','control']) {
      if (process.argv[3] && process.argv[3]!==mode) continue
      console.log('Testing',engine.name(),mode)
      try { await suite(engine) } catch (e) { console.error(engine.name(),mode,e); process.exitCode=1 }
    }
  }
} finally {server.close()}
