import assert from 'node:assert/strict'
import {randomUUID} from 'node:crypto'
const host = 'http://127.0.0.1:9099'
async function call(path, data, expected = 200) {
  const res = await fetch(host + path + '?key=demo', {
    method:'POST', redirect:'error', headers:{'Content-Type':'application/json'},
    body:JSON.stringify(data)
  })
  assert.equal(res.status, expected)
  return res.json()
}
async function account() {
  const credentials = {email: randomUUID()+'@example.invalid', password:randomUUID(), returnSecureToken:true}
  const create = await call('/identitytoolkit.googleapis.com/v1/accounts:signUp',credentials)
  try {
    const login = '/identitytoolkit.googleapis.com/v1/accounts:signInWithPassword'
    await call(login,{...credentials,password:randomUUID()},400)
    const session = await call(login,credentials)
    assert.ok(session.idToken && session.localId === create.localId)
    const refresh = await call('/securetoken.googleapis.com/v1/token',{
      grant_type:'refresh_token',refresh_token:session.refreshToken
    })
    assert.ok(refresh.id_token && refresh.user_id === create.localId)
    return session.localId
  } finally {
    await call('/identitytoolkit.googleapis.com/v1/accounts:delete',{idToken:create.idToken})
  }
}
const clients = await Promise.allSettled([account(),account()])
for (const client of clients) if (client.status === 'rejected') throw client.reason
assert.notEqual(clients[0].value, clients[1].value)
console.log('PASS Auth x2, wrong password, refresh and delete')
