/* global bundle */
(() => {
  const tpl = document.createElement('template');
  tpl.innerHTML = bundle.template;

  // Real-shape sample data synced from V2 biometrics engine (2026-12-30)
  const SAMPLE_BIO = {
    dataDate: '2026-12-30',
    weightKg: 70.1,
    waistCm: null,
    readiness: {
      score: 44, zone: 'red', advice: '建议减载 · 组数砍半保强度',
      grade: 'A', confidence: '高置信', confidencePct: 88,
      basis: ['RHR 48 vs 46.9 稳定', '近7天睡5.64h 欠债 · 需减载'],
      factors: [
        { k: 'RHR 基线', v: '48 vs 46.9', pct: 76, tone: 'green' },
        { k: '7天睡眠', v: '5.64h', pct: 75, tone: 'amber' },
        { k: '负荷比 ACWR', v: '0.39', pct: 58, tone: 'amber' },
        { k: '减载周期', v: '需减载', pct: 25, tone: 'red' },
      ],
      confNotes: [
        'RHR 28d 样本 28 天 (+32%)',
        '7d 睡眠样本 7 天 (+30%)',
        '缺 HRV 原始序列 (+0%)',
        '数据新鲜（2026-12-30，+6%）',
      ],
    },
    battery: {
      level: 48, charge: 81, drain: 33, label: '适中偏耗',
      grade: 'B+', confidence: '中高', confidencePct: 76,
      basis: ['睡眠充 +81', '压力 -10 · 活动 -9 · 训练 -14'],
      factors: [
        { k: '睡眠充电', v: '+81', pct: 81, tone: 'green' },
        { k: '压力消耗', v: '-10', pct: 76, tone: 'green' },
        { k: '活动与训练', v: '-23', pct: 43, tone: 'amber' },
      ],
      confNotes: ['透明线性充放电模型，参数公开可核对'],
    },
    fitnessAge: {
      age: 16, chronoAge: 20, delta: -4, vo2max: 61.6, waistMissing: true,
      grade: 'B', confidence: '中低·缺腰围', confidencePct: 48,
      basis: ['HUNT 方程 · 估 VO₂max 61.6', '缺腰围(按77cm代) · RHR 47'],
      factors: [
        { k: '估 VO₂max', v: '61.6', pct: 81, tone: 'green' },
        { k: '静息心率', v: '47 bpm', pct: 89, tone: 'green' },
        { k: '腰围输入', v: '缺(按77cm)', pct: 35, tone: 'amber' },
      ],
      confNotes: ['缺失腰围按 77cm 代算，补录即升至 68%', '非光学 PPG 动脉硬化血管年龄'],
    },
    moodArousal: {
      arousalState: '平稳基线', arousalLevel: 'low',
      emaMood: null, emaEnergy: 2,
      grade: 'B·EMA', confidence: '需3秒自评', confidencePct: 42,
      factors: [
        { k: '生理唤醒度', v: '平稳', pct: 32, tone: 'green' },
        { k: '今日 EMA 自评', v: '未自评', pct: 20, tone: 'amber' },
      ],
      confNotes: ['传感器仅能捕捉唤醒度，无法分辨兴奋与焦虑'],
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

  boot('w-0', p => {
    p.startToday(); p.imuOn = true; p.imuReps = 6; p.imuLossPct = 24;
    p.imuLossWidth = Math.round(24 * 3.32); p.imuBarColor = '#FF9F0A'; p.imuBarBorder = '#FF9F0A';
    p.imuText = '6次 · 1.1s/2.3s · 掉24%'; p.curWeight = 20; p.curReps = 8; p.exName = '引体向上（负重）';
  });
  boot('w-1', p => { p.switchTab(1); });
  boot('w-2', p => { p.switchTab(1); p.openBioDetail('readiness'); });
  boot('w-3', p => { p.switchTab(2); p.tapSupplement('noon'); p.tapSupplement('pm'); });
  boot('w-4', p => { p.switchTab(3); p.emaEnergy = 4; p.emaMood = '平静'; p.emaPleasure = true; });
})();
