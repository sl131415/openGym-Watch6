/* global bundle */
(() => {
  const tpl = document.createElement('template');
  tpl.innerHTML = bundle.template;

  // Real-shape sample data mirroring actual openGym 1.6.2 cloud output
  const SAMPLE_BIO = {
    dataDate: '2026-12-19',
    weightKg: 70.1,
    waistCm: null,
    readiness: {
      score: 40, zone: 'red', advice: '建议减载 · 组数砍半保强度',
      grade: 'A', confidence: '高置信', confidencePct: 67,
      basis: ['RHR -4.6bpm 恢复良好', '近7天睡5.24h 严重欠债', '红灯：连续未减载超上限'],
    },
    battery: {
      level: 31, charge: 63, drain: 32, label: '低电预警',
      grade: 'B+', confidence: '中高', confidencePct: 76,
      basis: ['睡眠充 +63', '压力 -13 · 活动 -5 · 训练 -14'],
    },
    fitnessAge: {
      age: 16, chronoAge: 20, delta: -8, vo2max: 61.4, waistMissing: true,
      grade: 'B', confidence: '中低·缺腰围', confidencePct: 48,
      basis: ['HUNT 方程 · 估 VO₂max 61.4', '缺腰围(按77cm代) · RHR 48'],
    },
    moodArousal: {
      arousalState: '偏高唤醒 / 疲劳应激', arousalLevel: 'high',
      emaMood: null, emaEnergy: 2,
      grade: 'B·EMA', confidence: '需3秒自评', confidencePct: 42,
    },
    imuSpec: { grade: 'B+', confidence: '中高·50Hz', confidencePct: 74 },
  };

  function boot(id, setup) {
    const host = document.getElementById(id);
    const cache = {};
    let connection = null;
    function req(name) {
      if (name === '@system.storage') return { get: cb => cb.success(''), set: cb => cb.success() };
      if (name === '@system.brightness') return { setKeepScreenOn: () => {} };
      if (name === '@system.vibrator') return { vibrate: () => {} };
      if (name === '@system.sensor') return { subscribeAccelerometer: () => {}, unsubscribeAccelerometer: () => {} };
      if (name === '@system.interconnect') return { instance: () => (connection = { getReadyState: cb => cb.success({ status: 1 }), send: () => {} }) };
      if (!cache[name]) {
        const m = { exports: {} };
        new Function('module', 'require', bundle.modules[name])(m, child => req(child));
        cache[name] = m.exports;
      }
      return cache[name];
    }
    const mod = { exports: {} };
    new Function('module', 'require', 'Date', 'setTimeout', 'clearTimeout', 'setInterval', 'clearInterval', bundle.script)(
      mod, req, Date, () => 1, () => {}, () => 2, () => {}
    );
    const def = mod.exports;
    let queued = false;
    const page = new Proxy(Object.assign({}, def.private, def), {
      set(t, k, v) { t[k] = v; if (!queued) { queued = true; queueMicrotask(() => { queued = false; render(); }); } return true; },
    });
    function expr(code, scope) { return new Function('s', 'with(s){return (' + code + ')}')(scope); }
    function interp(str, scope) { return str.replace(/{{\s*([\s\S]*?)\s*}}/g, (_, c) => String(expr(c, scope))); }
    function mk(src, scope, rep) {
      if (src.nodeType === 3) return document.createTextNode(interp(src.textContent, scope));
      if (src.nodeType !== 1) return document.createDocumentFragment();
      if (!rep && src.hasAttribute('for')) {
        const frag = document.createDocumentFragment();
        const arr = expr(src.getAttribute('for').replace(/{{|}}/g, ''), scope) || [];
        arr.forEach((it, i) => frag.append(mk(src, Object.assign({}, scope, { $item: it, $idx: i }), true)));
        return frag;
      }
      if (src.hasAttribute('if') && !expr(src.getAttribute('if').replace(/{{|}}/g, ''), scope)) return document.createDocumentFragment();
      const tag = src.tagName.toLowerCase();
      const el = document.createElement(tag === 'text' ? 'p' : (tag === 'image' || tag === 'img') ? 'img' : 'div');
      el.dataset.type = tag;
      for (const a of src.attributes) {
        if (a.name === 'for' || a.name === 'if') continue;
        if (a.name === 'onclick') {
          const code = a.value;
          el.addEventListener('click', () => {
            if (/^\w+$/.test(code)) page[code]();
            else new Function('p', '$item', '$idx', 'with(p){return (' + code + ')}')(page, scope.$item, scope.$idx);
            render();
          });
          el.style.cursor = 'pointer';
        } else if (a.name === 'src') {
          el.src = bundle.images[interp(a.value, scope)] || '';
        } else el.setAttribute(a.name, interp(a.value, scope));
      }
      for (const c of src.childNodes) el.append(mk(c, scope));
      return el;
    }
    function render() { host.replaceChildren(mk(tpl.content.firstElementChild, page)); }
    page.onInit(); page.onReady(); page.onShow();
    if (connection && connection.onmessage) {
      connection.onmessage({ data: { v: 1, type: 'readiness', biometrics: SAMPLE_BIO } });
    }
    setup(page);
    render();
  }

  boot('w-0', p => { p.startToday(); p.imuOn = true; p.imuText = '6次 · 1.1s / 2.3s · 掉24%'; p.curWeight = 20; p.curReps = 8; p.exName = '引体向上（负重）'; });
  boot('w-1', p => { p.switchTab(1); });
  boot('w-2', p => { p.switchTab(2); p.tapSupplement('noon'); p.tapSupplement('pm'); });
  boot('w-3', p => { p.switchTab(3); p.emaEnergy = 4; p.emaMood = '平静'; p.emaPleasure = true; });
})();
