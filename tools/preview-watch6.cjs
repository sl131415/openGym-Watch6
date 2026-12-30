// 5-Screen interactive browser preview generator for openGym-Watch6 v0.2.0-rw6 (SLZ Edition).
const fs = require('node:fs')
const path = require('node:path')
const root = path.resolve(__dirname, '..')
const source = fs.readFileSync(path.join(root, 'wearable/src/pages/index/index.ux'), 'utf8')
const bundle = {
  template: source.match(/<template>([\s\S]*?)<\/template>/)[1],
  script: source.match(/<script>([\s\S]*?)<\/script>/)[1].replace('export default', 'module.exports ='),
  modules: {}, images: {},
}
for (const name of ['session', 'imu-vbt', 'rhythm', 'protocol', 'defaults']) {
  bundle.modules['../../common/' + name] = fs.readFileSync(path.join(root, 'wearable/src/common', name + '.js'), 'utf8')
}
function scanImgs(dir) {
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    const f = path.join(dir, e.name)
    if (e.isDirectory()) scanImgs(f)
    else if (e.name.endsWith('.png')) {
      bundle.images['/' + path.relative(path.join(root, 'wearable/src'), f).replace(/\\/g, '/')] =
        'data:image/png;base64,' + fs.readFileSync(f).toString('base64')
    }
  }
}
scanImgs(path.join(root, 'wearable/src/common'))
const styles = source.match(/<style>([\s\S]*?)<\/style>/)[1]
const runtime = fs.readFileSync(path.join(__dirname, 'preview-runtime.js'), 'utf8')
const html = `<!doctype html><html lang="zh-CN"><meta charset="utf-8"><title>openGym-Watch6 v0.2.0 · 432×514 五屏预览</title><style>
*{box-sizing:border-box}body{margin:0;background:#090c12;color:#f5f5f7;font-family:"Microsoft YaHei",sans-serif;padding:28px 32px}
h1{font-size:26px;margin:0 0 8px}.sub{font-size:13px;color:#98a0ad;margin:0 0 22px}
main{display:flex;gap:22px;flex-wrap:nowrap}.watch{width:448px;height:530px;padding:8px;border-radius:64px;background:#1b1f26;box-shadow:0 20px 50px #000000aa;overflow:hidden;flex-shrink:0}
.page{border-radius:56px;overflow:hidden;display:flex}.page :where(div){display:flex;position:relative}
.page :where(p){margin:0;white-space:pre-wrap;overflow:hidden}.page img{display:block}
.page [data-type=list]{display:block;overflow-y:auto;scrollbar-width:none}.page [data-type=list-item]{display:block}
.cap{font-size:14px;margin:14px 4px 0;color:#d0d8e4}
${styles}
</style><h1>openGym-Watch6 v0.2.0-rw6（SLZ 满血旗舰版 · 432×514 原生 1:1）</h1>
<p class="sub">屏0 力量训练+50Hz IMU掉速条&回填 / 屏1 科学准备度 / 屏2 算法透明详情页 / 屏3 节律规程(含晨光10m) / 屏4 3秒状态+呼吸急救/盆底盲练</p>
<main>
<section><div class="watch" id="w-0"></div><p class="cap">力量训练 · IMU 掉速条与回填</p></section>
<section><div class="watch" id="w-1"></div><p class="cap">科学准备度 · 能量条与分级</p></section>
<section><div class="watch" id="w-2"></div><p class="cap">算法透明详情 · 置信明细</p></section>
<section><div class="watch" id="w-3"></div><p class="cap">节律规程 · 晨光10m与防冲突</p></section>
<section><div class="watch" id="w-4"></div><p class="cap">3秒状态 · 呼吸急救与盲练</p></section>
</main>
<script>const bundle=${JSON.stringify(bundle).replace(/</g, '\\u003c')};\n${runtime}</script></html>`
const out = path.join(root, 'outputs/previews/watch6-5tabs.html')
fs.mkdirSync(path.dirname(out), { recursive: true })
fs.writeFileSync(out, html)
console.log(out)
