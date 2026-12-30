// openGym session state machine (CommonJS port for Xiaomi Vela 4.0).
// Derived from openGym watch-zepp/lib/session.js (MIT) — preserves full per-side L/R semantics,
// warm-up flags, supersets, offline outbox queue, PR detection and weigh-in events.
const num = v => (typeof v === 'number' && isFinite(v) ? v : null)
const str = v => (typeof v === 'string' ? v : v == null ? null : String(v))

function sideRow(v) { return { w: num(v && v.w), r: num(v && v.r), done: !!(v && v.done === true) } }
function setRow(v) {
  const o = v && typeof v === 'object' ? v : {}
  const row = { w: num(o.w), r: num(o.r), sec: num(o.sec), done: o.done === true, warmup: o.warmup === true }
  if (num(o.at) != null) row.at = num(o.at)
  if (o.sides && typeof o.sides === 'object') row.sides = { L: sideRow(o.sides.L), R: sideRow(o.sides.R) }
  return row
}
function entry(v) {
  if (!v || typeof v !== 'object' || v.id == null) return null
  const e = {
    id: String(v.id), name: str(v.name) || String(v.id),
    mode: v.mode === 'time' || v.mode === 'cardio' ? v.mode : 'reps',
    restSec: num(v.restSec), last: str(v.last),
    sets: Array.isArray(v.sets) ? v.sets.map(setRow) : [],
  }
  if (v.bodyweight === true) e.bodyweight = true
  if (v.perSide === true) e.perSide = true
  if (v.group != null) e.group = String(v.group)
  if (v.best && typeof v.best === 'object') e.best = { w: num(v.best.w), r: num(v.best.r), sec: num(v.best.sec) }
  if (v.assisted === true) e.assisted = true
  if (num(v.step) != null) e.step = num(v.step)
  if (v.unit === 'kg' || v.unit === 'lb') e.unit = v.unit
  return e
}
const entries = v => (Array.isArray(v) ? v.map(entry).filter(Boolean) : [])
function readySession(v) {
  if (!v || typeof v !== 'object') return null
  return {
    routineIds: Array.isArray(v.routineIds) ? v.routineIds.map(String) : [],
    name: str(v.name) || '',
    entries: entries(v.entries),
  }
}
function active(v, unit) {
  if (!v || typeof v !== 'object') return null
  const es = entries(v.entries)
  return {
    id: str(v.id), name: str(v.name) || '', unit: v.unit === 'lb' ? 'lb' : v.unit === 'kg' ? 'kg' : unit,
    cur: Math.max(0, Math.min(Math.max(0, es.length - 1), Math.floor(num(v.cur) || 0))),
    restSec: num(v.restSec) || 0,
    rest: v.rest && num(v.rest.endsAt) ? { endsAt: num(v.rest.endsAt) } : null,
    entries: es,
    start: num(v.start),
    activeAt: num(v.activeAt),
  }
}

function parseSnapshot(json) {
  let o = json
  if (typeof json === 'string') { try { o = JSON.parse(json) } catch (e) { return null } }
  if (!o || typeof o !== 'object' || Array.isArray(o)) return null
  const unit = o.unit === 'lb' ? 'lb' : 'kg'
  const ready = o.ready && typeof o.ready === 'object'
    ? { today: readySession(o.ready.today), others: Array.isArray(o.ready.others) ? o.ready.others.map(readySession).filter(Boolean) : [] }
    : null
  return {
    v: num(o.v) || 1,
    unit,
    restSec: num(o.restSec) || 90,
    active: active(o.active, unit),
    ready,
    discarded: Array.isArray(o.discarded) ? o.discarded.map(String) : [],
    streak: o.streak && typeof o.streak === 'object'
      ? { weeks: Math.max(0, Math.floor(num(o.streak.weeks) || 0)), thisWeekDone: o.streak.thisWeekDone === true }
      : null,
  }
}

const isTimed = e => e.mode === 'time'
const isCardio = e => e.mode === 'cardio'
const weightUnit = (e, workoutUnit) => e.unit || workoutUnit
const stepOf = (e, workoutUnit) => (e && e.step > 0 ? e.step : weightUnit(e || {}, workoutUnit) === 'lb' ? 5 : 2.5)
const sideUp = row => (row && row.sides ? (!row.sides.L.done ? 'L' : !row.sides.R.done ? 'R' : null) : null)

function emptyState() {
  return {
    workout: null, ready: null, unit: 'kg', restSec: 90,
    startedHere: null, finishedHere: [], pending: {}, entryIndex: 0, skipped: [],
    streak: null, synced: false, syncedAt: 0,
  }
}
function stateOf(raw) {
  const base = emptyState()
  if (!raw || typeof raw !== 'object') return base
  return Object.assign({}, base, raw, {
    pending: raw.pending && typeof raw.pending === 'object' ? raw.pending : {},
    finishedHere: Array.isArray(raw.finishedHere) ? raw.finishedHere : [],
    skipped: Array.isArray(raw.skipped) ? raw.skipped : [],
  })
}
const key = (exId, si, side) => (side ? exId + '#' + si + '#' + side : exId + '#' + si)
const placeKey = (exId, nth, si, side) => 'n' + nth + ':' + key(exId, si, side)
function nthOf(es, ei) {
  const id = es[ei] && es[ei].id
  if (id == null) return 0
  let n = 0
  for (let i = 0; i < ei; i++) if (es[i].id === id) n++
  return n
}
const copyRow = r => Object.assign({}, r, r.sides ? { sides: { L: Object.assign({}, r.sides.L), R: Object.assign({}, r.sides.R) } } : {})

function markSide(row0, side, w, r, at) {
  if (!row0.sides) return row0
  const one = Object.assign({}, row0.sides[side], { done: true })
  if (w != null) one.w = w
  if (r != null) one.r = r
  const sides = Object.assign({}, row0.sides, { [side]: one })
  return Object.assign({}, row0, {
    sides,
    done: sides.L.done && sides.R.done,
    r: (sides.L.r || 0) + (sides.R.r || 0),
    w: Math.max(sides.L.w || 0, sides.R.w || 0),
    at: Math.max(row0.at || 0, at),
  })
}

function applySnapshot(s0, snap, now) {
  let s = Object.assign({}, s0, { ready: snap.ready, synced: true, syncedAt: now || s0.syncedAt })
  if (snap.unit) s.unit = snap.unit
  if (snap.restSec > 0) s.restSec = snap.restSec
  if (snap.streak) s.streak = snap.streak

  const wid = s.workout && s.workout.id
  const droppedThere = wid != null && (snap.discarded || []).indexOf(wid) >= 0
  if (droppedThere && wid === s.startedHere) s.startedHere = null
  const unconfirmed = wid != null && wid === s.startedHere
  const next0 = snap.active
  if (!next0 || (next0.id != null && s.finishedHere.indexOf(next0.id) >= 0)) {
    if (unconfirmed) return s
    return Object.assign({}, s, { workout: null, pending: {} })
  }
  const same = next0.id != null && next0.id === wid
  if (next0.id != null && next0.id === s.startedHere) s.startedHere = null
  if (!same && unconfirmed) return s
  if (!same) s = Object.assign({}, s, { pending: {}, skipped: [], entryIndex: next0.cur })

  const pending = Object.assign({}, s.pending)
  const es = next0.entries.map((e, ei) => {
    const nth = nthOf(next0.entries, ei)
    return Object.assign({}, e, {
      sets: e.sets.map((row0, si) => {
        let row = copyRow(row0)
        const pk = placeKey(e.id, nth, si)
        const lk = nth === 0 ? key(e.id, si) : null
        const k = pending[pk] ? pk : (lk && pending[lk] ? lk : null)
        const p = k && pending[k]
        if (p) {
          if (row0.done && (row0.at == null ? Infinity : row0.at) >= p.at) delete pending[k]
          else row = Object.assign({}, row, { done: true, w: p.w != null ? p.w : row.w, r: p.r != null ? p.r : row.r, sec: p.sec != null ? p.sec : row.sec, at: p.at })
        }
        const sideList = ['L', 'R']
        for (let idx = 0; idx < sideList.length; idx++) {
          const side = sideList[idx]
          const pks = placeKey(e.id, nth, si, side)
          const lks = nth === 0 ? key(e.id, si, side) : null
          const ks = pending[pks] ? pks : (lks && pending[lks] ? lks : null)
          const ps = ks && pending[ks]
          if (!ps) continue
          if (row.sides && row.sides[side].done && (row0.at == null ? Infinity : row0.at) >= ps.at) delete pending[ks]
          else if (row.sides) row = markSide(row, side, ps.w, ps.r, ps.at)
          else delete pending[ks]
        }
        return row
      }),
    })
  })
  return Object.assign({}, s, {
    workout: Object.assign({}, next0, { entries: es }),
    pending,
    entryIndex: Math.max(0, Math.min(es.length, s.entryIndex)),
  })
}

function withRow(s0, ei, si, row) {
  const es = s0.workout.entries.slice()
  const sets = es[ei].sets.slice()
  sets[si] = row
  es[ei] = Object.assign({}, es[ei], { sets })
  return Object.assign({}, s0.workout, { entries: es })
}

function tick(s0, opts) {
  const ei = opts.ei, si = opts.si, side = opts.side || null
  const w = opts.w != null ? opts.w : null
  const r = opts.r != null ? opts.r : null
  const sec = opts.sec != null ? opts.sec : null
  const at = opts.at, id = opts.id, hr = opts.hr || null
  const workout = s0.workout
  const e = workout && workout.entries[ei]
  const row = e && e.sets[si]
  if (!row) return [s0, null]
  const oneSide = side && row.sides ? side : null
  const newRow = oneSide ? markSide(row, oneSide, w, r, at)
    : Object.assign({}, row, { done: true, w: w != null ? w : row.w, r: r != null ? r : row.r, sec: sec != null ? sec : row.sec, at })
  const pending = Object.assign({}, s0.pending)
  pending[placeKey(e.id, nthOf(workout.entries, ei), si, oneSide)] = { w, r, at, sec }
  const s = Object.assign({}, s0, { workout: withRow(s0, ei, si, newRow), pending })
  const ev = { id, type: 'setDone', wid: workout.id || '', exId: e.id, entryIdx: ei, setIdx: si, at: Math.round(at) }
  if (w != null) ev.w = w
  if (r != null) ev.r = r
  if (sec != null) ev.sec = sec
  if (oneSide) ev.side = oneSide
  if (hr && hr.avg > 0 && hr.max > 0) ev.hr = { avg: Math.round(hr.avg), max: Math.round(hr.max) }
  return [s, ev]
}

function isSkipped(s, ei, si) {
  const es = s.workout && s.workout.entries
  const e = es && es[ei]
  if (!e || !e.sets[si]) return false
  const nth = nthOf(es, ei)
  return s.skipped.indexOf(placeKey(e.id, nth, si)) >= 0 || (nth === 0 && s.skipped.indexOf(key(e.id, si)) >= 0)
}
function skip(s0, ei, si) {
  const es = s0.workout && s0.workout.entries
  const e = es && es[ei]
  if (!e || !e.sets[si]) return s0
  const k = placeKey(e.id, nthOf(es, ei), si)
  const skipped = s0.skipped.indexOf(k) >= 0 ? s0.skipped : s0.skipped.concat(k).sort()
  return Object.assign({}, s0, { skipped })
}
function setIndex(s, ei, picked) {
  const e = s.workout && s.workout.entries[ei]
  if (!e) return null
  if (picked != null && e.sets[picked] && !e.sets[picked].done) return picked
  for (let i = 0; i < e.sets.length; i++) if (!e.sets[i].done && !isSkipped(s, ei, i)) return i
  return null
}
function next(s, ei, si) {
  const w = s.workout
  const e = w && w.entries[ei]
  if (!e) return [s.entryIndex, false]
  const count = w.entries.length
  if (sideUp(e.sets[si]) != null) return [ei, false]
  const open = i => setIndex(s, i, null) != null
  const firstOpen = (from, to) => { for (let i = from; i < to; i++) if (open(i)) return i; return null }
  if (open(ei)) return [ei, true]
  const o1 = firstOpen(ei + 1, count)
  if (o1 != null) return [o1, true]
  const o2 = firstOpen(0, ei)
  if (o2 != null) return [o2, true]
  return [count, true]
}
function start(s0, session, opts) {
  const cloned = session.entries.map(e => Object.assign({}, e, { sets: e.sets.map(copyRow) }))
  const workout = { id: opts.wid, name: session.name, unit: s0.unit, cur: 0, restSec: s0.restSec, rest: null, entries: cloned, start: opts.at, activeAt: null }
  return [
    Object.assign({}, s0, { workout, startedHere: opts.wid, pending: {}, skipped: [], entryIndex: 0 }),
    { id: opts.id, type: 'start', routineIds: session.routineIds.slice(), wid: opts.wid, at: Math.round(opts.at) },
  ]
}
function finish(s0, opts) {
  const w = s0.workout
  if (!w) return [s0, null]
  const s = Object.assign({}, s0, {
    workout: null, pending: {}, skipped: [], startedHere: null,
    finishedHere: w.id != null ? s0.finishedHere.concat(w.id).slice(-5) : s0.finishedHere,
  })
  return [s, { id: opts.id, type: opts.discard ? 'discard' : 'finish', wid: w.id || '', at: Math.round(opts.at) }]
}
function progress(s) {
  if (!s.workout) return [0, 0]
  let done = 0, all = 0
  for (let i = 0; i < s.workout.entries.length; i++) {
    const sets = s.workout.entries[i].sets
    for (let j = 0; j < sets.length; j++) if (!sets[j].warmup) { all++; if (sets[j].done) done++ }
  }
  return [done, all]
}
function summary(w, end) {
  let sets = 0, volume = 0
  for (let i = 0; i < w.entries.length; i++) {
    const e = w.entries[i]
    for (let j = 0; j < e.sets.length; j++) {
      const row = e.sets[j]
      if (row.warmup) continue
      if (row.sides) {
        if (row.sides.L.done) volume += (row.sides.L.w || 0) * (row.sides.L.r || 0)
        if (row.sides.R.done) volume += (row.sides.R.w || 0) * (row.sides.R.r || 0)
        if (row.done) sets++
      } else if (row.done) {
        sets++
        if (!isTimed(e) && !isCardio(e)) volume += (row.w || 0) * (row.r || 0)
      }
    }
  }
  return {
    name: w.name, unit: w.unit || 'kg',
    duration: w.start ? Math.max(0, Math.round((end - w.start) / 1000)) : 0,
    sets, volume: Math.round(volume),
  }
}
function stepWeight(w, step, steps) {
  const base = w || 0
  if (steps === 0 || !(step > 0)) return base
  const k = base / step
  const idx = steps > 0 ? Math.floor(k + 1e-9) + steps : Math.ceil(k - 1e-9) + steps
  return Math.max(0, Math.round(idx * step * 100) / 100)
}
const stepReps = (r, steps) => Math.min(999, Math.max(0, (r || 0) + steps))
const OUTBOX_MAX = 300
const enqueue = (outbox, ev) => (ev ? outbox.concat(ev).slice(-OUTBOX_MAX) : outbox)
const settle = (outbox, accepted) => {
  const gone = new Set(accepted || [])
  return outbox.filter(e => !gone.has(e.id))
}
const makeId = (prefix, now, rand) => prefix + '-' + Math.round(now).toString(36) + '-' + Math.floor((rand || Math.random)() * 2176782336).toString(36)

module.exports = {
  parseSnapshot, emptyState, stateOf, applySnapshot, markSide, tick, skip, isSkipped,
  setIndex, next, start, finish, progress, summary, stepWeight, stepReps,
  isTimed, isCardio, stepOf, sideUp, enqueue, settle, makeId, OUTBOX_MAX,
}
