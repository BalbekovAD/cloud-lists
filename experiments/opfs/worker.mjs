import init from './sqlite/index.mjs'

const poolMode = new URL(location.href).searchParams.has('pool')
let pool, db
const connection = (async () => {
  const capabilities = {isolated:crossOriginIsolated, root:!!navigator.storage?.getDirectory,
    handles:!!globalThis.FileSystemFileHandle?.prototype.createSyncAccessHandle}
  if ((!poolMode && !crossOriginIsolated) || !capabilities.root)
    throw Error('OPFS or cross-origin isolation unavailable '+JSON.stringify(capabilities))
  const sqlite = await init()
  if (poolMode) {
    pool = await sqlite.installOpfsSAHPoolVfs({directory:'.probe-sahpool',preserveOnInitFailure:true})
    pool.pauseVfs()
    return 'opfs-sahpool'
  }
  if (!sqlite.oo1.OpfsDb) throw Error('SQLite OPFS VFS unavailable')
  db = new sqlite.oo1.OpfsDb('/probe.sqlite3', 'c')
  configure('opfs')
  return db.dbVfsName()
})()
function configure(expected) {
  if (db.dbVfsName() !== expected) throw Error('Unexpected VFS')
  db.exec('PRAGMA foreign_keys=ON; PRAGMA synchronous=FULL; PRAGMA cache_size=8')
}
connection.then(ready => postMessage({ready}),err => postMessage({failed:String(err)}))

// A page serializes commands across tabs. SQLite owns transaction durability.
const actions = {begin_transaction:'BEGIN IMMEDIATE',end_transaction:'COMMIT',rollback_transaction:'ROLLBACK'}
self.onmessage = async ({data:{id,action,sql,params}}) => {
  try {
    await connection
    if (action === 'close') {
      db?.close()
      db = null
      pool.pauseVfs()
      postMessage({closed:true})
      return
    }
    if (pool && !db) {
      await pool.unpauseVfs()
      db = new pool.OpfsSAHPoolDb('/probe.sqlite3', 'c')
      configure('opfs-sahpool')
    }
    const statement = action === 'exec' ? sql : actions[action]
    if (!statement) throw Error('Unknown action')
    const rows = db.exec({sql:statement, bind:params || [], rowMode:'array',returnValue:'resultRows'})
    postMessage({id, results:{values:rows.map(row=>row.map(String))}})
  } catch (e) {
    postMessage({id,error:{message:String(e)}})
  }
}
