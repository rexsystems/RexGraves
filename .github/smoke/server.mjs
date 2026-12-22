// Runs the Paper server in ../../server and talks to its console.
import { spawn } from 'node:child_process'
import { createInterface } from 'node:readline'

export const sleep = ms => new Promise(resolve => setTimeout(resolve, ms))

export async function until (what, check, ms = 15000) {
  for (const end = Date.now() + ms; Date.now() < end; await sleep(50)) {
    const value = check()
    if (value) return value
  }
  throw new Error('Timed out waiting for: ' + what)
}

export function check (condition, what) {
  if (!condition) throw new Error('FAILED: ' + what)
  console.log('ok - ' + what)
}

export async function start () {
  const child = spawn('java', ['-Xmx1500M', '-jar', 'paper.jar', '--nogui'], { cwd: 'server' })
  const log = []
  createInterface({ input: child.stdout }).on('line', line => { log.push(line); console.log(line) })
  child.stderr.pipe(process.stderr)
  const server = {
    log,
    run: command => child.stdin.write(command + '\n'),
    // Sends a command and waits for a new log line that matches
    async ask (command, pattern) {
      const from = log.length
      server.run(command)
      return until(`${pattern} after /${command}`, () => log.slice(from).map(l => pattern.exec(l)).find(Boolean))
    },
    async stop () {
      const gone = new Promise(resolve => child.once('exit', resolve))
      server.run('stop')
      await Promise.race([gone, sleep(40000)])
      child.kill('SIGKILL')
    },
    noErrors () {
      const bad = log.filter(l => /RexGraves.*(Exception|Error|SEVERE)|Could not pass event.*RexGraves|\[RexGraves\].*(ERROR|Failed)|at .*rexGraves\./.test(l))
      check(bad.length === 0, 'no RexGraves errors in the log ' + bad.slice(0, 3).join(' | '))
    }
  }
  await until('server start', () => log.some(l => l.includes('Done (')), 300000)
  check(log.some(l => l.includes('RexGraves has been enabled successfully')), 'plugin enables')
  return server
}
