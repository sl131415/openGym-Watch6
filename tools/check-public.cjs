// Public repository safety policy check for openGym-Watch6.
// Generic rules only — zero personal identifiers or encoded secrets inside this file.
const fs = require('node:fs')
const path = require('node:path')
const { execFileSync } = require('node:child_process')

function git(root, args) {
  return execFileSync('git', args, { cwd: root, maxBuffer: 128 * 1024 * 1024, stdio: ['pipe', 'pipe', 'pipe'] })
}
function blocked(file) {
  const n = file.replaceAll('\\', '/').toLowerCase()
  return /(^|\/)(\.local|\.git|signing|sign|outputs|node_modules|build|dist|\.gradle|__pycache__|\.temp_wearable)(\/|$)/.test(n)
    || /\.(p12|pfx|jks|keystore|pem|key|apk|rpk|aar|log|pyc|zip|7z)$/.test(n)
    || /(^|\/)local\.properties$/.test(n)
}
const rules = [
  ['private-key', /-----BEGIN (?:RSA |EC |DSA |OPENSSH |ENCRYPTED )?PRIVATE KEY-----/g],
  ['github-token', /\b(?:gh[pousr]_[A-Za-z0-9]{30,}|github_pat_[A-Za-z0-9_]{40,})\b/g],
  ['win-drive-path', /[A-Za-z]:[\\/]+(?:Users|Watch6|AndroidDev|AILocal|Projects|Tools|AgentHub)/gi],
  ['raw-ip-non-example', /\b(?!127\.0\.0\.1\b)(?!0\.0\.0\.0\b)(?!192\.0\.2\.)(?!198\.51\.100\.)(?!203\.0\.113\.)(?:(?:25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)\.){3}(?:25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)\b/g],
]

const root = path.resolve(__dirname, '..')
const files = [...new Set(git(root, ['ls-files', '--cached', '--others', '--exclude-standard', '-z']).toString('utf8').split('\0').filter(Boolean))]
const findings = []
for (const f of files) {
  if (blocked(f)) findings.push({ file: f, rule: 'blocked-path' })
  const full = path.join(root, f)
  if (!fs.existsSync(full)) continue
  const buf = fs.readFileSync(full)
  if (buf.includes(0)) continue
  const txt = buf.toString('utf8')
  for (const [rule, rx] of rules) {
    rx.lastIndex = 0
    if (rx.test(txt)) findings.push({ file: f, rule })
  }
}
console.log(`Checked ${files.length} files.`)
if (findings.length) {
  for (const x of findings) console.error('FAIL:', JSON.stringify(x))
  process.exit(1)
}
console.log('Public policy check PASSED (0 sensitive findings).')
