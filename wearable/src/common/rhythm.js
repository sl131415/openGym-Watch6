// Top 2 offline-first rhythm & protocol engine for Redmi Watch 6.
// Includes: 26/22m N2 nap, 4h Minoxidil guard, E27 Calcium-Iron 2h conflict blocker,
// 14:00 caffeine cutoff, R7 bedtime 6-step wind-down, 60s physiological sigh, and 5m Kegel blind drill.

const HOUR_MS = 3600 * 1000
const MIN_MS = 60 * 1000
const IRON_CALCIUM_GAP_MS = 2 * HOUR_MS
const MINOXIDIL_MS = 4 * HOUR_MS
const SUNLIGHT_SEC = 600

const SUPPLEMENTS = [
  { id: 'am', name: '早 · 肌酸5g+钙+D3', tag: 'calcium', short: '肌酸钙D3' },
  { id: 'noon', name: '午 · 复合维(含铁)', tag: 'iron', short: '复合维铁' },
  { id: 'pm', name: '晚 · 钙+鱼油3粒', tag: 'calcium', short: '钙+鱼油' },
  { id: 'bed', name: '睡 · 甘氨酸5g+镁', tag: 'sleep', short: '甘氨+镁' },
]

const BEDTIME_STEPS = [
  { id: 'prep', label: '收拾明日衣物/水杯/补剂' },
  { id: 'shower', label: '40-42℃ 热水澡 10 分钟' },
  { id: 'mino', label: '吹干头皮涂米诺地尔' },
  { id: 'skin', label: '晚间护肤流程' },
  { id: 'supp', label: '甘氨酸 + 甘氨酸镁' },
  { id: 'paper', label: '纸质待办 / 单词 / 锁手机' },
]

const ANCHOR_QUOTES = [
  '察觉 → 命名 → 前额叶抢方向盘',
  '问题不是折磨你，是逼你升级系统',
  '一次暴食或熬夜后，守住下一顿即可',
  '只踩油门不挂空挡，是耗竭的根源',
  '不困不上床，今晚 26 分钟午睡就够',
  '讨好消耗自己，清晰边界保护精力',
]

const MOOD_OPTIONS = ['平静', '愉悦', '焦虑', '内耗', '疲惫']

function emptyRhythm(day) {
  return {
    day: day || '',
    napDoneMin: 0,
    minoxidilEndAt: 0,
    supps: {},       // { id: timestampMs }
    bedSteps: {},    // { id: true }
    sunlightDone: false,
    breathCount: 0,
    kegelCount: 0,
  }
}

/** Toggle a supplement and enforce E27 Calcium vs Iron >= 2h anti-competition rule. */
function toggleSupplement(rhythm, id, nowMs) {
  const cur = Object.assign({}, rhythm, { supps: Object.assign({}, rhythm.supps || {}) })
  const meta = SUPPLEMENTS.find(s => s.id === id)
  if (!meta) return { rhythm: cur, warning: '' }

  if (cur.supps[id]) {
    delete cur.supps[id]
    return { rhythm: cur, warning: '' }
  }
  const now = typeof nowMs === 'number' ? nowMs : Date.now()
  let warning = ''
  if (meta.tag === 'calcium') {
    const ironAt = cur.supps.noon
    if (ironAt && Math.abs(now - ironAt) < IRON_CALCIUM_GAP_MS) {
      const leftMin = Math.ceil((IRON_CALCIUM_GAP_MS - Math.abs(now - ironAt)) / MIN_MS)
      warning = 'E27 钙铁冲突：距含铁仅差 ' + leftMin + 'm，建议错峰'
    }
  } else if (meta.tag === 'iron') {
    const amAt = cur.supps.am
    const pmAt = cur.supps.pm
    const conflict = [amAt, pmAt].find(ts => ts && Math.abs(now - ts) < IRON_CALCIUM_GAP_MS)
    if (conflict) {
      const leftMin = Math.ceil((IRON_CALCIUM_GAP_MS - Math.abs(now - conflict)) / MIN_MS)
      warning = 'E27 铁钙冲突：距钙片仅差 ' + leftMin + 'm，建议错峰'
    }
  }
  cur.supps[id] = now
  return { rhythm: cur, warning }
}

/** Caffeine 14:00 hard cutoff helper (E11). */
function caffeineStatus(dateObj) {
  const d = dateObj || new Date()
  const mins = d.getHours() * 60 + d.getMinutes()
  const cutoff = 14 * 60
  if (mins < cutoff) {
    const left = cutoff - mins
    const h = Math.floor(left / 60), m = left % 60
    return { allowed: true, label: '距 14:00 咖啡因线 ' + (h > 0 ? h + 'h' : '') + m + 'm' }
  }
  return { allowed: false, label: '已过 14:00 硬线 · 禁咖啡因' }
}

/** 60-second Physiological Sigh timeline (6 cycles x 10s: double inhale + long exhale). */
function sighStepAt(elapsedSec) {
  if (elapsedSec >= 60) return { done: true, phase: '完成', cue: '前额叶已复位', vibe: 'long', round: 6, totalRounds: 6 }
  const round = Math.floor(elapsedSec / 10) + 1
  const t = elapsedSec % 10
  if (t < 2.5) return { done: false, phase: '吸气', cue: '鼻子深吸 1 口', vibe: t < 0.2 ? 'short' : '', round, totalRounds: 6 }
  if (t < 4.0) return { done: false, phase: '补吸', cue: '顶部再轻吸 1 小口', vibe: t >= 2.5 && t < 2.7 ? 'short' : '', round, totalRounds: 6 }
  return { done: false, phase: '长呼', cue: '嘴巴慢长吐气放空', vibe: t >= 4.0 && t < 4.2 ? 'long' : '', round, totalRounds: 6 }
}

/** 5-minute (300s) Pelvic Floor / Kegel blind vibration drill (slow 5/5 x15 + fast 1/1 x30 + relax). */
function kegelStepAt(elapsedSec) {
  if (elapsedSec >= 300) return { done: true, phase: '完成', cue: '今日盆底肌打卡 +1', vibe: 'long', pct: 100 }
  const pct = Math.min(99, Math.round((elapsedSec / 300) * 100))
  // Phase 1: 0-150s slow hold 5s / relax 5s (15 rounds)
  if (elapsedSec < 150) {
    const r = Math.floor(elapsedSec / 10) + 1
    const t = elapsedSec % 10
    if (t < 5) return { done: false, phase: '慢收 ' + r + '/15', cue: '收紧保持 5 秒', vibe: t === 0 ? 'long' : '', pct }
    return { done: false, phase: '放松 ' + r + '/15', cue: '完全松开 5 秒', vibe: t === 5 ? 'short' : '', pct }
  }
  // Phase 2: 150-240s quick pulses 1.5s contract / 1.5s relax (30 rounds)
  if (elapsedSec < 240) {
    const s = elapsedSec - 150
    const r = Math.floor(s / 3) + 1
    const t = s % 3
    if (t < 1.5) return { done: false, phase: '快收 ' + r + '/30', cue: '干脆收紧', vibe: t < 0.2 ? 'short' : '', pct }
    return { done: false, phase: '快放 ' + r + '/30', cue: '立刻松开', vibe: '', pct }
  }
  // Phase 3: 240-300s cool-down breathing
  return { done: false, phase: '收尾放松', cue: '自然深呼吸松弛盆底', vibe: elapsedSec === 240 ? 'short' : '', pct }
}

function formatCountdown(sec) {
  const s = Math.max(0, Math.floor(sec))
  const h = Math.floor(s / 3600)
  const m = Math.floor((s % 3600) / 60)
  const r = s % 60
  const p = n => ('0' + n).slice(-2)
  return h > 0 ? (h + ':' + p(m) + ':' + p(r)) : (p(m) + ':' + p(r))
}

function sunlightStatus(rhythm) {
  const done = !!(rhythm && rhythm.sunlightDone)
  return {
    done,
    targetSec: SUNLIGHT_SEC,
    label: done ? '已完成 ✓' : '待晒 10m',
    sub: done ? '今日昼夜节律锚点已锁定' : '户外自然光 10 分钟 · 抑制褪黑素',
  }
}

module.exports = {
  SUPPLEMENTS, BEDTIME_STEPS, ANCHOR_QUOTES, MOOD_OPTIONS,
  MINOXIDIL_MS, IRON_CALCIUM_GAP_MS, SUNLIGHT_SEC, emptyRhythm, toggleSupplement,
  caffeineStatus, sunlightStatus, sighStepAt, kegelStepAt, formatCountdown,
}
