// A bot dies, walks through everything a player would do with the grave, and the server restarts in between.
import { existsSync, readFileSync, writeFileSync } from 'node:fs'
import mineflayer from 'mineflayer'
import { check, sleep, start, until } from './server.mjs'

const CONFIG = 'server/plugins/RexGraves/config.yml'
let failed = false
let server

async function join (username) {
  const bot = mineflayer.createBot({ host: '127.0.0.1', username, version: process.env.BOT_VERSION, auth: 'offline' })
  bot.on('error', e => console.error(username, 'error', e))
  bot.on('kicked', reason => console.error(username, 'kicked', JSON.stringify(reason)))
  bot.said = []
  bot.bar = []
  bot.on('message', m => bot.said.push(m.toString()))
  // Paper sends action bars in their own packet, which mineflayer does not turn into an event
  bot._client.on('action_bar', packet => bot.bar.push(JSON.stringify(packet.text)))
  await new Promise((resolve, reject) => {
    bot.once('spawn', resolve)
    setTimeout(() => reject(new Error(username + ' did not spawn')), 60000).unref()
  })
  await sleep(1000)
  return bot
}

const heard = (bot, text) => until(`${bot.username} to read "${text}"`, () => bot.said.some(m => m.includes(text)))

// Slot numbers in the player's own window: 5-8 armor, 9-35 inventory, 36-44 hotbar, 45 offhand
const carried = bot => Object.fromEntries(bot.inventory.slots.map((item, slot) => [slot, item])
  .filter(([, item]) => item).map(([slot, item]) => [slot, `${item.name}x${item.count}`]))

const give = (slot, item) => server.run(`item replace entity Tester ${slot} with minecraft:${item}`)

async function die (bot) {
  bot.said.length = 0
  bot.bar.length = 0
  const respawned = new Promise(resolve => bot.once('spawn', resolve))
  server.run('kill Tester')
  await Promise.race([respawned, sleep(15000).then(() => { throw new Error('no respawn') })])
  await heard(bot, 'A grave was created')
  await heard(bot, 'Your items wait at')
  const [, x, y, z] = /created at (-?\d+), (-?\d+), (-?\d+)/.exec(bot.said.find(m => m.includes('A grave was created')))
  const id = (await server.ask('rexgraves admin list Tester', /\(([0-9a-f]{8})\)/))[1]
  await sleep(500)
  return { id, x: +x, y: +y, z: +z }
}

async function goTo (bot, grave) {
  server.run(`tp ${bot.username} ${grave.x + 0.5} ${grave.y} ${grave.z - 1.5} 0 20`)
  await sleep(2000)
}

function clickBox (bot) {
  const found = Object.values(bot.entities).filter(e => e.name === 'interaction')
  check(found.length === 1, 'exactly one grave to click, found ' + found.length)
  return found[0]
}

async function open (bot) {
  const opened = new Promise(resolve => bot.once('windowOpen', resolve))
  const target = clickBox(bot)
  // What a real client sends for one right click
  bot._client.write('arm_animation', { hand: 0 })
  bot.activateEntity(target)
  bot.activateEntity(target)
  const window = await Promise.race([opened, sleep(10000).then(() => { throw new Error('grave did not open') })])
  await sleep(500)
  return window
}

const content = window => window.slots.slice(0, 45).map((item, slot) => item && `${slot}:${item.name}x${item.count}`).filter(Boolean)

try {
  server = await start()
  let bot = await join('Tester')
  server.run('gamerule doImmediateRespawn true')
  server.run('forceload add -32 -32 32 32')
  server.run('tp Tester 8.5 -60 8.5')
  await sleep(1500)

  // ---- death and the way back
  give('hotbar.0', 'diamond_sword')
  give('hotbar.1', 'cobblestone 64')
  give('inventory.4', 'dirt 32')
  give('armor.head', 'diamond_helmet')
  give('weapon.offhand', 'shield')
  server.run('experience set Tester 30 levels')
  await sleep(1000)
  const before = carried(bot)
  check(Object.keys(before).length === 5, 'the bot carries five things: ' + JSON.stringify(before))
  let grave = await die(bot)
  check(Object.keys(carried(bot)).length === 0, 'nothing is left after dying')
  await heard(bot, 'Follow the arrow')
  await until('distance in the action bar', () => bot.bar.some(m => /[↑↗→↘↓↙←↖]/.test(m) && /\d+m/.test(m)))
  check(true, 'the action bar points to the grave')

  // ---- somebody else
  const other = await join('Other')
  await goTo(other, grave)
  other.activateEntity(clickBox(other))
  await heard(other, 'That grave belongs to Tester')
  check(!other.currentWindow, 'another player cannot open it')

  // ---- looting through the window
  await goTo(bot, grave)
  let window = await open(bot)
  check(content(window).join() === '0:diamond_swordx1,1:cobblestonex64,13:dirtx32,39:diamond_helmetx1,40:shieldx1',
    'the window shows every item in its slot: ' + content(window))
  check(!bot.said.some(m => m.includes('belongs to') || m.includes('already looting')), 'one click gives no error message')
  check(bot.experience.level === 30, 'XP is back: level ' + bot.experience.level)
  await bot.clickWindow(13, 0, 1).catch(() => {})
  await sleep(700)
  check(bot.inventory.slots.some(i => i?.name === 'dirt') || window.slots.slice(54).some(i => i?.name === 'dirt'), 'shift click takes the dirt')

  // Putting something in must not work
  const dirt = window.slots.findIndex((item, slot) => slot >= 54 && item?.name === 'dirt')
  await bot.clickWindow(dirt, 0, 1).catch(() => {})
  await sleep(700)
  bot.closeWindow(window)
  await sleep(700)
  window = await open(bot)
  check(!content(window).some(i => i.includes('dirt')), 'items cannot be put into a grave: ' + content(window))

  await bot.clickWindow(50, 0, 0).catch(() => {})
  await heard(bot, 'You recovered your grave')
  await sleep(1000)
  const after = carried(bot)
  check([5, 36, 37, 45].every(slot => after[slot] === before[slot]), 'the button puts items back in place: ' + JSON.stringify(after))
  check(Object.values(bot.entities).filter(e => ['interaction', 'text_display', 'armor_stand'].includes(e.name)).length === 0, 'the grave is gone')

  // ---- a taken slot must not push the others around
  server.run('clear Tester')
  give('hotbar.0', 'diamond_sword')
  give('hotbar.1', 'cobblestone 64')
  await sleep(700)
  grave = await die(bot)
  give('hotbar.0', 'stick')
  await goTo(bot, grave)
  await open(bot)
  await bot.clickWindow(50, 0, 0).catch(() => {})
  await heard(bot, 'You recovered your grave')
  await sleep(1000)
  let now = carried(bot)
  check(now[36] === 'stickx1' && now[37] === 'cobblestonex64' && Object.values(now).includes('diamond_swordx1'),
    'only the item without a free slot moves: ' + JSON.stringify(now))

  // ---- removing a grave while it is open
  grave = await die(bot)
  await goTo(bot, grave)
  await open(bot)
  await server.ask(`rexgraves admin remove ${grave.id}`, /Removed grave/)
  await sleep(1000)
  check(!bot.currentWindow, 'the window closes when the grave is removed')
  check(Object.keys(carried(bot)).length === 0, 'and nothing is duplicated')

  // ---- admin return
  give('hotbar.3', 'golden_apple 3')
  await sleep(700)
  grave = await die(bot)
  await server.ask(`rexgraves admin return ${grave.id}`, /Gave grave/)
  await sleep(700)
  check(carried(bot)[39] === 'golden_applex3', 'an admin can return a grave: ' + JSON.stringify(carried(bot)))

  // ---- YAML to SQLite, restart, and no second import
  grave = await die(bot)
  other.end()
  bot.end()
  await server.stop()
  server.noErrors()
  writeFileSync(CONFIG, readFileSync(CONFIG, 'utf8').replace(/^  type: yaml/m, '  type: sqlite'))
  server = await start()
  check(server.log.some(l => l.includes('Imported 1 grave(s) from graves.yml')), 'YAML graves move to SQLite')
  check(existsSync('server/plugins/RexGraves/graves.yml.imported'), 'the YAML file is put away')
  bot = await join('Tester')
  await goTo(bot, grave)
  await open(bot)
  await bot.clickWindow(50, 0, 0).catch(() => {})
  await heard(bot, 'You recovered your grave')
  await sleep(1000)
  check(carried(bot)[39] === 'golden_applex3', 'the grave still has its items after a restart')
  bot.end()
  await server.stop()
  server.noErrors()
  server = await start()
  await server.ask('rexgraves admin list', /No graves on the server/)
  check(true, 'a looted grave does not come back')
  server.noErrors()
} catch (error) {
  failed = true
  console.error(error)
} finally {
  await server?.stop()
  process.exit(failed ? 1 : 0)
}
