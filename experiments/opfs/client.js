const channel = new BroadcastChannel('probe')
globalThis.notifications = 0
globalThis.changed = () => notifications++
globalThis.publish = () => channel.postMessage('item')
let send, complete
globalThis.receive = callback => { send = callback }
globalThis.reply = result => complete(result)
function dispatch(command) {
  return new Promise(resolve => {
    complete = resolve
    const next = send
    send = null
    next(command)
  })
}
globalThis.call = (command, terminateAfter = false) => navigator.locks.request('probe-sql', async () => {
  const result = await dispatch(command)
  if (result === 'pending' || terminateAfter) dbWorker.terminate()
  else if (vfs === 'opfs-sahpool') await new Promise((resolve,reject) => {
    dbWorker.onmessage = ({data}) => {
      dbWorker.onmessage = null
      if (data.closed) resolve()
      else reject(Error(data.error?.message || "Unexpected close response"))
    }
    dbWorker.postMessage({action:'close'})
  })
  return result
})
channel.onmessage = async () => {
  await call('notify')
  globalThis.observed = await call('check')
}
globalThis.openProbe = async () => {
  await navigator.locks.request('probe-sql', () => new Promise((resolve,reject) => {
    const worker = globalThis.dbWorker = new Worker('/worker.mjs'+location.search,{type:'module'})
    worker.onerror = e => reject(Error(e.message))
    worker.onmessage = ({data}) => {
      if (data.failed) reject(Error(data.failed))
      if (data.ready) {
        globalThis.vfs = data.ready
        resolve()
      }
    }
  }))
  const script = document.createElement('script')
  script.src = '/probe.js'
  document.head.append(script)
}
globalThis.available = () => !!send
