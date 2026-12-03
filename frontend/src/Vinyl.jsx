import { useEffect, useRef } from 'react'
import { useReducedMotion } from 'motion/react'

const RECORD = 100 // degrees a second: half of a real 33⅓ rpm, which looked rushed on a disc this big
const MOTOR = 1.4 // seconds the turntable takes to pull the record back to speed after a fling
const MAX_FLING = 2400 // degrees a second
const SAMPLE = 100 // ms of pointer history used for the release speed

/** Angle of a pointer around the disc's centre, in degrees. */
function angleOf(event, el) {
  const box = el.getBoundingClientRect()
  return Math.atan2(event.clientY - (box.top + box.height / 2), event.clientX - (box.left + box.width / 2)) * 180 / Math.PI
}

/**
 * The record on the home page. It turns slowly, at half a real record's speed; grab it to stop or scratch it,
 * fling it to spin it faster, and the turntable brings it back to speed. Under reduced motion it
 * stays still until you turn it, and then slows to a stop.
 */
export function Vinyl() {
  const disc = useRef(null)
  const platter = useRef(null)
  const reduced = useReducedMotion()

  useEffect(() => {
    const el = disc.current
    const target = reduced ? 0 : RECORD
    const state = { angle: 0, speed: target, held: null, last: 0, history: [] }
    let frame = 0
    let before = performance.now()

    const tick = (now) => {
      const dt = Math.min((now - before) / 1000, 0.05) // a long pause (hidden tab) doesn't jump
      before = now
      if (state.held === null) {
        state.speed += (target - state.speed) * (1 - Math.exp(-dt / MOTOR))
        state.angle += state.speed * dt
      }
      platter.current.style.transform = `rotate(${state.angle % 360}deg)`
      frame = requestAnimationFrame(tick)
    }
    frame = requestAnimationFrame(tick)

    const down = (event) => {
      if (state.held !== null) return // a second finger doesn't take over
      el.setPointerCapture(event.pointerId)
      state.held = event.pointerId
      state.last = angleOf(event, el) // keeps the grab offset: the record moves from where it is
      state.history = [{ t: event.timeStamp, angle: state.angle }]
      el.classList.add('held')
    }
    const move = (event) => {
      if (event.pointerId !== state.held) return
      const now = angleOf(event, el)
      let delta = now - state.last
      if (delta > 180) delta -= 360 // crossing the left edge, where atan2 wraps
      if (delta < -180) delta += 360
      state.last = now
      state.angle += delta
      state.history.push({ t: event.timeStamp, angle: state.angle })
      while (state.history.length > 2 && event.timeStamp - state.history[0].t > SAMPLE) state.history.shift()
    }
    const up = (event) => {
      if (event.pointerId !== state.held) return
      state.held = null
      el.classList.remove('held')
      const first = state.history[0]
      const span = event.timeStamp - first.t
      // held still before letting go: no fling, the motor starts it from rest
      const speed = span > 0 && span <= SAMPLE * 1.5 ? (state.angle - first.angle) / span * 1000 : 0
      state.speed = Math.max(-MAX_FLING, Math.min(MAX_FLING, speed))
    }

    el.addEventListener('pointerdown', down)
    el.addEventListener('pointermove', move)
    el.addEventListener('pointerup', up)
    el.addEventListener('pointercancel', up)
    return () => {
      cancelAnimationFrame(frame)
      el.removeEventListener('pointerdown', down)
      el.removeEventListener('pointermove', move)
      el.removeEventListener('pointerup', up)
      el.removeEventListener('pointercancel', up)
    }
  }, [reduced])

  return (
    <div className="disc vinyl" ref={disc} aria-hidden="true">
      <div className="platter" ref={platter} />
    </div>
  )
}
