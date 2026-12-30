import assert from 'node:assert/strict'

// This control never serves as a substitute for the SQLite checks.
export async function control(launch, stop) {
  async function snapshot(page, create) {
    return page.evaluate(create => new Promise((resolve,reject) => {
      const open = indexedDB.open('control',1)
      open.onupgradeneeded = () => {
        open.result.createObjectStore('items')
        open.result.createObjectStore('outbox')
      }
      open.onerror = () => reject(open.error)
      open.onsuccess = () => {
        const db = open.result
        const tx = db.transaction(['items','outbox'],create?'readwrite':'readonly')
        const requests = ['items','outbox'].map(table=>{
          const store = tx.objectStore(table)
          if (create) store.add(1,1)
          return store.getAll()
        })
        tx.oncomplete = () => {
          db.close()
          resolve(requests.map(request=>request.result))
        }
        tx.onabort = () => reject(tx.error)
      }
    }),create)
  }
  let page = await launch()
  assert.deepEqual(await snapshot(page,true),[[1],[1]])
  await page.reload()
  assert.deepEqual(await snapshot(page,false),[[1],[1]])
  console.log('PASS IndexedDB reload')
  await stop()
  page = await launch()
  assert.deepEqual(await snapshot(page,false),[[1],[1]])
  console.log('PASS IndexedDB browser restart')
}
