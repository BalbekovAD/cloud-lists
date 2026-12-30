import {chromium, webkit} from 'playwright'
import assert from 'node:assert/strict'
import {createServer} from 'node:http'
import {readFile} from 'node:fs/promises'
import {once} from 'node:events'
import {resolve, sep} from 'node:path'

const integration = process.argv.includes('--app')
const authOnly = process.argv.includes('--wasm-auth')
const app = integration || authOnly || process.argv.includes('--ui')
const server = createServer(async (req,res) => {
  const root = resolve('build/dist/wasmJs/productionExecutable')
  const name = resolve(root,req.url.split('?')[0].slice(1) || 'index.html')
  if (!name.startsWith(root+sep)) return res.writeHead(403).end()
  const type = name.endsWith('.wasm') ? 'application/wasm' :
    name.endsWith('.js') ? 'text/javascript' : 'text/html'
  try {
    const body = app ? await readFile(name) : '<title>Storage</title>'
    res.writeHead(200,{'Content-Type':type}).end(body)
  } catch { res.writeHead(404).end() }
})
server.listen(0,'127.0.0.1')
await once(server,'listening')
const origin = 'http://127.0.0.1:'+server.address().port
async function storage(page) {
  console.log(await page.evaluate(async () => {
    const open = version => new Promise((resolve,reject) => {
      const r = indexedDB.open('probe',version)
      r.onupgradeneeded = () => r.result.createObjectStore(version === 1 ? 'item' : 'outbox')
      r.onsuccess = () => resolve(r.result)
      r.onerror = () => reject(r.error)
    })
    const old = await open(1)
    old.close()
    const db = await open(2)
    for (const id of [1,2]) {
      await new Promise((resolve,reject) => {
        const tx = db.transaction(['item','outbox'],'readwrite')
        tx.oncomplete = () => id === 1 ? resolve() : reject(Error('missing rollback'))
        tx.onabort = () => id === 2 && tx.error.name === 'ConstraintError' ? resolve() : reject(tx.error)
        tx.objectStore('item').add(id,id)
        tx.objectStore('outbox').add(id,1)
      })
    }
    db.close()
    return {persist:await navigator.storage.persist(), persisted:await navigator.storage.persisted(),
      quota:(await navigator.storage.estimate()).quota}
  }))
  await page.reload()
  const rows = await page.evaluate(() => new Promise((resolve,reject) => {
    const r = indexedDB.open('probe',2)
    r.onerror = () => reject(r.error)
    r.onsuccess = () => {
      const tx = r.result.transaction(['item','outbox'])
      const requests = ['item','outbox'].map(table=>tx.objectStore(table).getAll())
      tx.oncomplete = () => resolve(requests.map(r=>r.result))
      tx.onabort = () => reject(tx.error)
    }
  }))
  assert.deepEqual(rows,[[1],[1]])
}
try {
  for (const engine of process.argv.includes('--system') ? [chromium] : [chromium,webkit]) {
    const browser = await engine.launch(process.argv.includes('--system') ? {executablePath:'/usr/bin/chromium'} : {})
    try {
      const context = await browser.newContext()
      let external = false
      await context.route('**/*',route=>{
        const target = new URL(route.request().url())
        if ([origin,'http://127.0.0.1:9099','http://127.0.0.1:8188'].includes(target.origin)) {
          return route.continue()
        }
        external = true
        return route.abort()
      })
      const page = await context.newPage()
      page.on('pageerror', e=>console.error(e.name))
      await page.goto(integration ? origin+'/?integration' : authOnly ? origin+'/?auth' : origin)
      if (process.argv.includes('--auth')) {
        const status = await page.evaluate(async () => {
          const endpoint = 'http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1/accounts:'
          const call = (action,body) => fetch(endpoint+action+'?key=demo',{
            method:'POST',redirect:'error',headers:{'Content-Type':'application/json'},body:JSON.stringify(body)
          })
          const response = await call('signUp',{email:crypto.randomUUID()+'@example.invalid',
            password:crypto.randomUUID(),returnSecureToken:true})
          if (!response.ok) return response.status
          return (await call('delete',{idToken:(await response.json()).idToken})).status
        })
        assert.equal(status,200)
        console.log('PASS Auth CORS')
      }
      await storage(page)
      if (app) {
        await page.locator('canvas').first().waitFor()
        await page.waitForFunction(()=>document.title === 'Ready')
        await page.mouse.click(40,25)
        await page.waitForFunction(()=>document.title === 'Probe 1')
        if (integration || authOnly) await page.waitForFunction(()=>document.body.dataset.rest === 'pass')
      }
      await context.setOffline(true)
      const connected = () => page.evaluate(()=>fetch('/',{cache:'no-store'}).then(()=>true,()=>false))
      assert.equal(await connected(),false)
      await context.setOffline(false)
      assert.equal(await connected(),true)
      assert.equal(external,false,'External request blocked')
      console.log('PASS',engine.name(),browser.version(),'IndexedDB migration, rollback, reload, offline',integration?'UI + REST':authOnly?'UI + Auth':app?'UI':'')
    } finally { await browser.close() }
  }
} finally { server.close() }
