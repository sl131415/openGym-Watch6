const { test } = require('node:test')
const assert = require('node:assert/strict')
const session = require('../src/common/session')
const imuMod = require('../src/common/imu-vbt')
const rhythmMod = require('../src/common/rhythm')
const protocol = require('../src/common/protocol')

test('session handles unilateral L/R sets, PR-free summary and offline outbox', () => {
  const snap = session.parseSnapshot({
    v: 1, unit: 'kg', restSec: 90,
    ready: {
      today: {
        routineIds: ['r1'], name: '拉日',
        entries: [{
          id: 'ex1', name: '单臂划船', mode: 'reps', perSide: true, restSec: 90,
          sets: [{ w: 20, r: 10, done: false, sides: { L: { w: 20, r: 10, done: false }, R: { w: 20, r: 10, done: false } } }],
        }],
      },
      others: [],
    },
  })
  let s = session.applySnapshot(session.emptyState(), snap, 1000)
  let [s1, evStart] = session.start(s, s.ready.today, { wid: 'w1', at: 2000, id: 'e0' })
  assert.equal(evStart.type, 'start')
  let [s2, evL] = session.tick(s1, { ei: 0, si: 0, side: 'L', w: 20, r: 10, at: 3000, id: 'e1' })
  assert.equal(evL.side, 'L')
  assert.equal(s2.workout.entries[0].sets[0].done, false)
  let [s3, evR] = session.tick(s2, { ei: 0, si: 0, side: 'R', w: 20, r: 10, at: 4000, id: 'e2' })
  assert.equal(evR.side, 'R')
  assert.equal(s3.workout.entries[0].sets[0].done, true)
  const sum = session.summary(s3.workout, 64000)
  assert.equal(sum.sets, 1)
  assert.equal(sum.volume, 400)
  const out = session.settle(session.enqueue([], evL), ['e1'])
  assert.equal(out.length, 0)
})

test('IMU tracker counts synthetic reps, velocity loss and alertTier thresholds', () => {
  const tracker = imuMod.createTracker()
  let ts = 0
  for (let i = 0; i < 15; i++) { tracker.push(0, 9.8, 0, ts); ts += 20 }
  const amps = [5.0, 5.0, 3.0, 2.5, 2.4]
  for (const amp of amps) {
    for (let i = 0; i < 12; i++) {
      const a = Math.sin((i / 11) * Math.PI) * amp
      tracker.push(0, 9.8 + a, 0, ts); ts += 30
    }
    for (let i = 0; i < 20; i++) { tracker.push(0, 9.8, 0, ts); ts += 35 }
  }
  const snap = tracker.snapshot()
  assert.ok(snap.reps >= 4, 'expected >=4 reps, got ' + snap.reps)
  assert.ok(snap.velLossPct >= 20, 'expected velocity loss >=20%, got ' + snap.velLossPct)
  assert.ok(snap.alertTier >= 1, 'expected alertTier >=1, got ' + snap.alertTier)
  assert.equal(snap.grade, 'B+')
})

test('IMU reset clears reps, velocity loss and alertTier cleanly', () => {
  const tracker = imuMod.createTracker()
  let ts = 0
  for (let i = 0; i < 10; i++) { tracker.push(0, 9.8, 0, ts); ts += 20 }
  for (let i = 0; i < 12; i++) { tracker.push(0, 9.8 + Math.sin((i / 11) * Math.PI) * 5.0, 0, ts); ts += 30 }
  for (let i = 0; i < 20; i++) { tracker.push(0, 9.8, 0, ts); ts += 35 }
  tracker.reset()
  const snap = tracker.snapshot()
  assert.equal(snap.reps, 0)
  assert.equal(snap.velLossPct, 0)
  assert.equal(snap.alertTier, 0)
})

test('rhythm engine blocks calcium+iron conflict within 2 hours (E27)', () => {
  const base = rhythmMod.emptyRhythm('2026-12-30')
  const t0 = 12 * 3600 * 1000
  const r1 = rhythmMod.toggleSupplement(base, 'noon', t0)
  assert.equal(r1.warning, '')
  const r2 = rhythmMod.toggleSupplement(r1.rhythm, 'pm', t0 + 30 * 60 * 1000)
  assert.match(r2.warning, /E27/)
  const r3 = rhythmMod.toggleSupplement(r1.rhythm, 'pm', t0 + 150 * 60 * 1000)
  assert.equal(r3.warning, '')
})

test('sunlight 10m protocol helper tracks pending and done states', () => {
  assert.equal(rhythmMod.SUNLIGHT_SEC, 600)
  const base = rhythmMod.emptyRhythm('2026-12-31')
  assert.equal(rhythmMod.sunlightStatus(base).done, false)
  assert.equal(rhythmMod.sunlightStatus(base).targetSec, 600)
  base.sunlightDone = true
  assert.equal(rhythmMod.sunlightStatus(base).done, true)
  assert.match(rhythmMod.sunlightStatus(base).label, /已完成/)
})

test('caffeine cutoff, sigh timeline and kegel timeline work deterministically', () => {
  assert.equal(rhythmMod.caffeineStatus(new Date('2026-12-30T10:00:00')).allowed, true)
  assert.equal(rhythmMod.caffeineStatus(new Date('2026-12-30T14:05:00')).allowed, false)
  assert.equal(rhythmMod.sighStepAt(0).phase, '吸气')
  assert.equal(rhythmMod.sighStepAt(3).phase, '补吸')
  assert.equal(rhythmMod.sighStepAt(6).phase, '长呼')
  assert.equal(rhythmMod.sighStepAt(60).done, true)
  assert.equal(rhythmMod.kegelStepAt(1).phase, '慢收 1/15')
  assert.equal(rhythmMod.kegelStepAt(151).phase, '快收 1/30')
  assert.equal(rhythmMod.kegelStepAt(300).done, true)
})

test('protocol decodes string, ArrayBuffer and plain JS object safely', () => {
  const obj = { v: 1, type: 'readiness', ok: true }
  assert.deepEqual(protocol.decodePacket(obj), obj)
  assert.deepEqual(protocol.decodePacket(JSON.stringify(obj)), obj)
  const buf = new TextEncoder().encode(JSON.stringify(obj)).buffer
  assert.deepEqual(protocol.decodePacket(buf), obj)
  assert.equal(protocol.decodePacket({ v: 2, type: 'bad' }), null)
})

test('rhythm empty state initializes all 7 cloud-synced fields safely', () => {
  const r = rhythmMod.emptyRhythm('2026-12-31')
  assert.equal(r.napDoneMin, 0)
  assert.equal(r.minoxidilEndAt, 0)
  assert.equal(r.sunlightDone, false)
  assert.equal(r.breathCount, 0)
  assert.equal(r.kegelCount, 0)
  assert.deepEqual(r.supps, {})
  assert.deepEqual(r.bedSteps, {})
})
