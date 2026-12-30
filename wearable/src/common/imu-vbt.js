// 50Hz 3-axis Accelerometer Rep Counter, Tempo & Velocity-Loss Proxy (VBT).
// Grade: B+ · Confidence: 中高 (50Hz IMU proxy · openGym-Watch6 by SLZ)
// Rotation-invariant scalar gravity baseline prevents drift during unilateral reps.

function createTracker(opts) {
  const cfg = opts || {}
  const alphaSmooth = cfg.alphaSmooth || 0.35  // signal smoothing
  const minAmp = cfg.minAmp || 1.25            // m/s^2 dynamic threshold for a rep peak
  const minGapMs = cfg.minGapMs || 650         // minimum duration between valid reps

  let gMag = 9.8
  let initialized = false
  let filtered = 0
  let phase = 'idle' // 'idle' | 'up' | 'down'
  let peakVal = 0
  let peakAt = 0
  let cycleStartAt = 0
  let lastRepAt = 0
  let repPeaks = []
  let reps = 0
  let lastUpMs = 0
  let lastDownMs = 0

  function reset() {
    gMag = 9.8; initialized = false
    filtered = 0; phase = 'idle'; peakVal = 0; peakAt = 0
    cycleStartAt = 0; lastRepAt = 0; repPeaks = []
    reps = 0; lastUpMs = 0; lastDownMs = 0
  }

  function push(x, y, z, tsMs) {
    const now = typeof tsMs === 'number' ? tsMs : Date.now()
    const totalMag = Math.sqrt(x * x + y * y + z * z)
    if (!initialized) {
      gMag = Math.max(9.0, Math.min(10.6, totalMag || 9.8))
      initialized = true
      return snapshot()
    }
    // 1. Slowly track scalar gravity baseline only when resting (idle & quiet)
    if (phase === 'idle' && Math.abs(totalMag - gMag) < 0.75) {
      gMag = Math.max(9.0, Math.min(10.6, 0.92 * gMag + 0.08 * totalMag))
    }
    const mag = Math.abs(totalMag - gMag)
    // 2. Smooth dynamic magnitude
    filtered = alphaSmooth * mag + (1 - alphaSmooth) * filtered

    const lowThresh = minAmp * 0.38
    if (phase === 'idle') {
      if (filtered > minAmp) {
        phase = 'up'
        cycleStartAt = now
        peakVal = filtered
        peakAt = now
      }
    } else if (phase === 'up') {
      if (filtered > peakVal) {
        peakVal = filtered
        peakAt = now
      } else if (filtered < peakVal * 0.58) {
        phase = 'down'
        lastUpMs = Math.max(150, peakAt - cycleStartAt)
      }
    } else if (phase === 'down') {
      if (filtered < lowThresh) {
        if (now - lastRepAt >= minGapMs) {
          reps += 1
          lastDownMs = Math.max(150, now - peakAt)
          repPeaks.push(peakVal)
          lastRepAt = now
        }
        phase = 'idle'
        peakVal = 0
      } else if (filtered > peakVal * 1.1) {
        peakVal = filtered
        peakAt = now
      }
    }
    return snapshot()
  }

  function snapshot() {
    let velLossPct = 0
    if (repPeaks.length >= 3) {
      const base = (repPeaks[0] + repPeaks[1]) / 2
      const recentCount = Math.min(2, repPeaks.length - 1)
      let recentSum = 0
      for (let i = repPeaks.length - recentCount; i < repPeaks.length; i++) recentSum += repPeaks[i]
      const recent = recentSum / recentCount
      if (base > 0.2) velLossPct = Math.max(0, Math.min(90, Math.round(((base - recent) / base) * 100)))
    }
    let cue = '等待起动'
    if (reps === 0 && phase !== 'idle') cue = '检测到动作'
    else if (velLossPct >= 35) cue = '掉速明显 · 接近力竭'
    else if (velLossPct >= 20) cue = '掉速 20%+ · 约 2-3 RIR'
    else if (reps > 0) cue = '速度稳定 · 继续'

    const tempoText = reps > 0
      ? (lastUpMs / 1000).toFixed(1) + 's / ' + (lastDownMs / 1000).toFixed(1) + 's'
      : '-- / --'

    const alertTier = velLossPct >= 35 ? 2 : velLossPct >= 20 ? 1 : 0
    return {
      reps,
      velLossPct,
      alertTier,
      tempoText,
      cue,
      grade: 'B+',
      confidence: '中高·50Hz IMU',
    }
  }

  return { reset, push, snapshot }
}

module.exports = { createTracker }
