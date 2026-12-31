import {readFileSync} from 'node:fs'
import assert from 'node:assert/strict'
const config = JSON.parse(readFileSync('firebase.json','utf8'))
assert.deepEqual(config.emulators.auth,{host:'127.0.0.1',port:9099})
assert.deepEqual(config.emulators.firestore,{host:'127.0.0.1',port:8188,websocketPort:9151})
assert.equal(config.firestore.rules,'firestore.rules')
assert.equal(config.firestore.indexes,'firestore.indexes.json')
