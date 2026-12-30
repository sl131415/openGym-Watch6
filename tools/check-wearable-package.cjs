// Package integrity, manifest, resource and Vela 4.0 CSS safety checker for openGym-Watch6.
const assert = require('node:assert/strict')
const fs = require('node:fs')
const path = require('node:path')
const Zip = require('../wearable/node_modules/adm-zip')

const root = path.resolve(__dirname, '..')
const sourceManifest = JSON.parse(fs.readFileSync(path.join(root, 'wearable/src/manifest.json'), 'utf8'))
const rpkPath = path.resolve(
  process.argv[2] || path.join(root, 'wearable/dist', `${sourceManifest.package}.debug.${sourceManifest.versionName}.rpk`)
)

assert.ok(fs.existsSync(rpkPath), `RPK not found: ${rpkPath}`)
const archive = new Zip(rpkPath)
const entries = archive.getEntries()
for (const entry of entries) {
  if (!entry.isDirectory) entry.getData()
}

const manifest = JSON.parse(archive.readAsText('manifest.json'))
assert.equal(manifest.package, sourceManifest.package, 'package mismatch')
assert.equal(manifest.versionName, sourceManifest.versionName, 'versionName mismatch')
assert.equal(manifest.versionCode, sourceManifest.versionCode, 'versionCode mismatch')
for (const feat of ['system.interconnect', 'system.sensor', 'system.brightness', 'system.storage', 'system.vibrator']) {
  assert.ok(manifest.features.some(f => f.name === feat), `missing feature: ${feat}`)
}
assert.ok(archive.getEntry('app.js'), 'missing app.js')
assert.ok(archive.getEntry('pages/index/index.js'), 'missing pages/index/index.js')

// Verify static assets referenced in index.ux exist inside the RPK.
const ux = fs.readFileSync(path.join(root, 'wearable/src/pages/index/index.ux'), 'utf8')
const styleBlock = (ux.match(/<style>([\s\S]*?)<\/style>/) || ['', ''])[1]

const forbiddenCss = [
  ['linear-gradient', /linear-gradient\s*\(/i],
  ['radial-gradient', /radial-gradient\s*\(/i],
  ['box-shadow', /box-shadow\s*:/i],
  ['backdrop-filter', /backdrop-filter\s*:/i],
  ['rgba()', /rgba\s*\(/i],
  ['gap:', /(?:^|[;{\s])gap\s*:/im],
]
for (const [label, rx] of forbiddenCss) {
  assert.ok(!rx.test(styleBlock), `Forbidden Vela 4.0 CSS found: ${label}`)
}

// Verify static image src references exist in RPK.
const imgMatches = [...ux.matchAll(/src="(\/common\/[^"{}]+)"/g)].map(m => m[1].replace(/^\//, ''))
for (const imgPath of new Set(imgMatches)) {
  assert.ok(archive.getEntry(imgPath), `Missing image asset in RPK: ${imgPath}`)
}

// Verify all card/icon PNGs bundled under common/.
for (const reqImg of [
  'common/icon.png',
  'common/brand_badge.png',
  'common/icons/imu_on.png',
  'common/icons/imu_off.png',
  'common/icons/sun_10m.png',
  'common/cards/card_train.png',
  'common/cards/card_rest.png',
  'common/cards/card_ready_green.png',
  'common/cards/card_detail.png',
]) {
  assert.ok(archive.getEntry(reqImg), `Missing required asset: ${reqImg}`)
}

// Verify <list> and <list-item> classes have explicit width and height in <style>.
function extractRule(className) {
  const rx = new RegExp(`\\.${className}\\s*\\{([^}]*)\\}`)
  const m = styleBlock.match(rx)
  return m ? m[1] : ''
}
const templateBlock = (ux.match(/<template>([\s\S]*?)<\/template>/) || ['', ''])[1]
const listTags = [...templateBlock.matchAll(/<(list(?:-item)?)\b[^>]*class="([^"]+)"/g)]
assert.ok(listTags.length > 0, 'Expected at least one <list>/<list-item>')
for (const [, tag, classes] of listTags) {
  const combined = classes.split(/\s+/).map(extractRule).join(';')
  assert.ok(/width\s*:\s*[1-9]\d*px/.test(combined), `<${tag} class="${classes}"> missing explicit px width`)
  assert.ok(/height\s*:\s*[1-9]\d*px/.test(combined), `<${tag} class="${classes}"> missing explicit px height`)
}

const sizeBytes = fs.statSync(rpkPath).size
console.log(`RPK ${manifest.package} ${manifest.versionName}: ZIP(${entries.length} entries, ${sizeBytes} B), manifest, assets, Vela CSS and <list> dimensions PASSED.`)
