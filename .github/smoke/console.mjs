// For versions the bot cannot join: import a grave from the console and check that it really exists.
import { mkdirSync, writeFileSync } from 'node:fs'
import { check, sleep, start } from './server.mjs'

let failed = false
let server
try {
  mkdirSync('server/plugins/AxGraves', { recursive: true })
  writeFileSync('server/plugins/AxGraves/data.json', JSON.stringify([
    { location: 'world;0.5;101;0.5;0;0', owner: '11111111-2222-3333-4444-555555555555', items: '', xp: 40, date: 0 }
  ]))
  server = await start()
  await server.ask('forceload add 0 0', /to be force loaded|force loaded/)
  await sleep(1000)
  await server.ask('rexgraves admin convert axgraves', /Imported 1 grave/)
  await sleep(1500)
  for (const type of ['armor_stand', 'interaction', 'text_display']) {
    await server.ask(`execute if entity @e[type=${type}]`, /Test passed[,.] count: 1\b/i)
    check(true, `the grave has one ${type}`)
  }
  let id = (await server.ask('rexgraves admin list', /\(([0-9a-f]{8})\)/))[1]
  await server.stop()
  server.noErrors()

  server = await start()
  await sleep(3000)
  check((await server.ask('rexgraves admin list', /\(([0-9a-f]{8})\)/))[1] === id, 'the grave survives a restart')
  await server.ask('execute if entity @e[type=text_display]', /Test passed[,.] count: 1\b/i)
  check(true, 'and its hologram is not doubled')
  await server.ask(`rexgraves admin remove ${id}`, /Removed grave/)
  await sleep(1000)
  await server.ask('execute if entity @e[type=interaction]', /Test failed/)
  check(true, 'removing it leaves nothing behind')
  server.noErrors()
} catch (error) {
  failed = true
  console.error(error)
} finally {
  await server?.stop()
  process.exit(failed ? 1 : 0)
}
