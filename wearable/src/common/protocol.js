// Safe Vela 4.0 interconnect payload codec.
// Always sends plain JS Objects (String triggers code 202 on Vela 4.0).
function decodePacket(input) {
  let obj = input
  try {
    if (typeof ArrayBuffer !== 'undefined' && input instanceof ArrayBuffer) {
      if (input.byteLength > 32768) return null
      const bytes = new Uint8Array(input)
      let esc = ''
      for (let i = 0; i < bytes.length; i++) esc += '%' + ('0' + bytes[i].toString(16)).slice(-2)
      input = decodeURIComponent(esc)
    }
    if (typeof input === 'string') {
      if (input.length > 32768) return null
      obj = JSON.parse(input)
    } else if (input && typeof input === 'object' && !Array.isArray(input)) {
      obj = Object.assign({}, input)
    } else {
      return null
    }
  } catch (e) {
    return null
  }
  if (!obj || typeof obj !== 'object' || obj.v !== 1 || typeof obj.type !== 'string') return null
  return obj
}

module.exports = { decodePacket }
