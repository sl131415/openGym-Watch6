// Honest default offline data shown before the phone companion bridge syncs with openGym server.
// Contains zero fake physiological claims — clearly marks "待同步" until live server responds.

const DEFAULT_SESSIONS = [
  {
    routineIds: ['d1-pull'], name: '拉日（D1/D4）',
    entries: [
      { id: 'pullup', name: '引体向上', mode: 'reps', restSec: 120, bodyweight: true, sets: [
        { w: 0, r: 8, done: false, warmup: false }, { w: 0, r: 8, done: false, warmup: false },
        { w: 0, r: 8, done: false, warmup: false }, { w: 0, r: 8, done: false, warmup: false },
      ]},
      { id: 'row', name: '俯身划船', mode: 'reps', restSec: 120, sets: [
        { w: 40, r: 10, done: false, warmup: false }, { w: 40, r: 10, done: false, warmup: false },
        { w: 40, r: 10, done: false, warmup: false },
      ]},
      { id: 'facepull', name: '绳索面拉（永不力竭）', mode: 'reps', restSec: 90, sets: [
        { w: 15, r: 15, done: false, warmup: false }, { w: 15, r: 15, done: false, warmup: false },
        { w: 15, r: 15, done: false, warmup: false },
      ]},
      { id: 'scap-push', name: '肩胛俯卧撑（不屈肘）', mode: 'reps', restSec: 60, bodyweight: true, sets: [
        { w: 0, r: 12, done: false, warmup: false }, { w: 0, r: 12, done: false, warmup: false },
        { w: 0, r: 12, done: false, warmup: false },
      ]},
    ],
  },
  {
    routineIds: ['d2-glute'], name: '臀 + 核心（D2/D5）',
    entries: [
      { id: 'rdl', name: '罗马尼亚硬拉', mode: 'reps', restSec: 120, sets: [
        { w: 60, r: 8, done: false, warmup: false }, { w: 60, r: 8, done: false, warmup: false },
        { w: 60, r: 8, done: false, warmup: false }, { w: 60, r: 8, done: false, warmup: false },
      ]},
      { id: 'hip-thrust', name: '杠铃臀推', mode: 'reps', restSec: 120, sets: [
        { w: 70, r: 10, done: false, warmup: false }, { w: 70, r: 10, done: false, warmup: false },
        { w: 70, r: 10, done: false, warmup: false },
      ]},
      { id: 'plank', name: '平板支撑', mode: 'time', restSec: 60, bodyweight: true, sets: [
        { sec: 60, done: false, warmup: false }, { sec: 60, done: false, warmup: false },
      ]},
    ],
  },
  {
    routineIds: ['d3-squat'], name: '深蹲 + 活动度（D3）',
    entries: [
      { id: 'squat', name: '杠铃深蹲', mode: 'reps', restSec: 120, sets: [
        { w: 70, r: 8, done: false, warmup: false }, { w: 70, r: 8, done: false, warmup: false },
        { w: 70, r: 8, done: false, warmup: false }, { w: 70, r: 8, done: false, warmup: false },
      ]},
    ],
  },
  {
    routineIds: ['d6-bench'], name: '卧推 + 松解（D6）',
    entries: [
      { id: 'bench', name: '杠铃卧推', mode: 'reps', restSec: 120, sets: [
        { w: 60, r: 8, done: false, warmup: false }, { w: 60, r: 8, done: false, warmup: false },
        { w: 60, r: 8, done: false, warmup: false }, { w: 60, r: 8, done: false, warmup: false },
      ]},
    ],
  },
]

const EMPTY_BIOMETRICS = {
  dataDate: '',
  weightKg: null,
  waistCm: null,
  readiness: {
    score: null, zone: 'amber', advice: '连手机桥同步真实数据',
    grade: 'A', confidence: '高置信·待同步', confidencePct: 0,
    rhrNow: null, rhrBase: null, sleepAvgH: null, acwr: null,
    basis: ['等待连接手机伴侣桥拉取'],
  },
  battery: {
    level: null, charge: 0, drain: 0, label: '待同步',
    grade: 'B+', confidence: '中高·待同步', confidencePct: 0,
    basis: ['睡眠充 - 压力/活动/训练消耗'],
  },
  fitnessAge: {
    age: null, chronoAge: 20, delta: 0, vo2max: null, waistMissing: true,
    grade: 'B', confidence: '中·体能代理', confidencePct: 0,
    basis: ['NTNU HUNT 公开公式 · 非血管年龄'],
  },
  moodArousal: {
    arousalState: '待同步', arousalLevel: 'low', emaMood: null, emaEnergy: null,
    grade: 'B·EMA', confidence: '需3秒自评', confidencePct: 0,
    note: '传感器仅测唤醒度，正负靠3秒自评',
  },
  imuSpec: {
    grade: 'B+', confidence: '中高·50Hz', confidencePct: 74,
    note: '训练页可开启加速度计辅助计数/掉速',
  },
  flags: [],
}

module.exports = { DEFAULT_SESSIONS, EMPTY_BIOMETRICS }
