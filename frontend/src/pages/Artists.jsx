import { useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react'
import { Link, useParams } from 'react-router'
import { animate, motion, useReducedMotion, useScroll, useSpring, useTransform, useVelocity } from 'motion/react'
import { api, spotifySearch } from '../api.js'
import { artistsOf } from '../artists.js'
import { ArtistArt } from '../ArtistArt.jsx'
import { bandLayout } from '../bandLayout.js'
import { Loading, Notice, useLoad, useTitle } from '../ui.jsx'

const SPRING = { type: 'spring', bounce: 0, duration: 0.45 }
const DETAILS = 250

export function Artists() {
  const { slug } = useParams()
  const { data: playlist, error } = useLoad(() => api('/api/playlists/' + encodeURIComponent(slug)), slug)
  useTitle(playlist && `Artists in ${playlist.name}`)
  if (error) return <Notice title="No playlist here" text={error.message} />
  if (!playlist) return <Loading />
  return <Band key={slug} slug={slug} playlist={playlist} />
}

function Band({ slug, playlist }) {
  const artists = useMemo(() => artistsOf(playlist.tracks), [playlist])
  const [selected, setSelected] = useState(Math.min(3, artists.length - 1)) // not the first, so the band runs off both edges
  const scroller = useRef(null)
  const bubbles = useRef([])
  const size = useSize(scroller)
  const reduced = useReducedMotion()
  const mobile = size.width < 720
  const height = mobile ? Math.min(size.width * 0.62, 280) : Math.min(360, Math.max(260, window.innerHeight * 0.4))
  const side = mobile ? (size.width - height) / 2 : 48 // on a phone, the first and last can still be centred
  const { boxes, width } = useMemo(
    () => bandLayout(artists.length, selected, height, mobile, DETAILS), [artists.length, selected, height, mobile])

  // The faster the band moves, the smaller the bubbles, springing back when it stops.
  const { scrollX, scrollXProgress } = useScroll({ container: scroller })
  const speed = useVelocity(scrollX)
  const shrink = useSpring(useTransform(speed, [-1800, 0, 1800], [0.8, 1, 0.8]), { stiffness: 260, damping: 30 })
  const gesture = useGestures(scroller, reduced)

  const select = (i) => {
    if (gesture.dragged.current) return // the end of a drag, not a tap
    setSelected(i)
  }
  useEffect(() => { // bring the chosen artist to the middle
    const box = boxes[selected]
    if (!box || !size.width) return
    const extra = mobile ? 0 : DETAILS + 12
    gesture.glideTo(side + box.x + (box.size + extra) / 2 - size.width / 2)
  }, [selected, boxes, size.width])

  /** Arrow keys, Home and End move the selection; the band and the bar follow. */
  const keyStep = (event) => {
    const step = { ArrowRight: 1, ArrowLeft: -1 }[event.key]
    const next = event.key === 'Home' ? 0 : event.key === 'End' ? artists.length - 1 : selected + step
    if (!(next >= 0 && next < artists.length)) return null
    event.preventDefault()
    setSelected(next)
    return next
  }
  const onKeyDown = (event) => {
    const next = keyStep(event)
    if (next !== null) bubbles.current[next]?.focus({ preventScroll: true })
  }
  const transition = reduced ? { duration: 0 } : SPRING
  const artist = artists[selected]
  const box = boxes[selected]
  const details = (
    <motion.div key={artist.key} className="details" aria-live="polite" initial={{ opacity: 0 }} animate={{ opacity: 1 }} transition={{ duration: 0.25 }}
      style={mobile ? undefined : { left: box.x + box.size + 16, width: DETAILS - 8 }}>
      <h2>{artist.name}</h2>
      <p className="muted">{artist.songs.length === 1 ? '1 song' : `${artist.songs.length} songs`} in this playlist</p>
      <ul>
        {artist.songs.map((song, i) => (
          <li key={i}><a href={spotifySearch(song)} target="_blank" rel="noopener noreferrer">{song.title}</a></li>
        ))}
      </ul>
    </motion.div>
  )

  return (
    <section className="artists">
      <h1>Artists</h1>
      <div ref={scroller} className="band" {...gesture.handlers}>
        <div className="track" style={{ width: width + side * 2, height }}>
          <div className="stage" style={{ left: side }} role="group" aria-label="Artists in this playlist" onKeyDown={onKeyDown}>
            {artists.map((a, i) => (
              <motion.button key={a.key} type="button" ref={(node) => { bubbles.current[i] = node }}
                className="bubble" aria-pressed={i === selected} aria-label={a.name} tabIndex={i === selected ? 0 : -1}
                initial={false} animate={{ x: boxes[i].x, y: boxes[i].y, width: boxes[i].size, height: boxes[i].size, borderRadius: boxes[i].radius }}
                whileHover={reduced || i === selected ? undefined : { y: boxes[i].y - 6 }}
                transition={transition} onClick={() => select(i)}>
                <motion.span className="face" style={{ scale: reduced ? 1 : shrink, borderRadius: 'inherit' }}>
                  <ArtistArt name={a.name} poster={i === selected} reduced={reduced} />
                </motion.span>
              </motion.button>
            ))}
            {!mobile && details}
          </div>
        </div>
      </div>
      {mobile && details}
      <Scrubber progress={scrollXProgress} scroller={scroller} gesture={gesture} onKeyDown={keyStep}
        value={selected} count={artists.length} label={artist.name} />
      <p className="caption">The people behind <Link to={'/p/' + slug}>{playlist.name}</Link></p>
    </section>
  )
}

/**
 * The yellow bar is a slider for the band. Pressing anywhere glides there; grabbing the knob keeps the
 * finger where it grabbed, and dragging tracks 1:1 from the first pixel. Keys move between artists.
 */
function Scrubber({ progress, scroller, gesture, onKeyDown, value, count, label }) {
  const bar = useRef(null)
  const hold = useRef(null)
  const left = useTransform(progress, (p) => `${(p || 0) * 100}%`)
  const span = () => scroller.current.scrollWidth - scroller.current.clientWidth
  const at = (clientX) => {
    const r = bar.current.getBoundingClientRect()
    return Math.max(0, Math.min(1, (clientX - r.left) / r.width)) * span()
  }

  const down = (event) => {
    if (event.button !== 0) return
    event.preventDefault()
    bar.current.setPointerCapture(event.pointerId)
    bar.current.classList.add('held')
    const r = bar.current.getBoundingClientRect()
    const knob = r.left + (progress.get() || 0) * r.width
    const onKnob = Math.abs(event.clientX - knob) <= 16
    hold.current = { offset: onKnob ? event.clientX - knob : 0, startX: event.clientX, tracking: onKnob }
    if (!onKnob) gesture.glideTo(at(event.clientX)) // respond on press, not release
  }
  const move = (event) => {
    const h = hold.current
    if (!h) return
    if (!h.tracking && Math.abs(event.clientX - h.startX) < 3) return // a click's wobble shouldn't cut the glide
    h.tracking = true
    gesture.stop()
    scroller.current.scrollLeft = at(event.clientX - h.offset)
  }
  const up = () => {
    hold.current = null
    bar.current?.classList.remove('held')
  }

  return (
    <div ref={bar} className="progress" role="slider" tabIndex={0} aria-label="Move through the artists"
      aria-valuemin={1} aria-valuemax={count} aria-valuenow={value + 1} aria-valuetext={`${label}, ${value + 1} of ${count}`}
      onPointerDown={down} onPointerMove={move} onPointerUp={up} onPointerCancel={up} onKeyDown={onKeyDown}>
      <motion.i style={{ scaleX: progress }} />
      <motion.b style={{ left }} />
    </div>
  )
}

function useSize(ref) {
  const [width, setWidth] = useState(0)
  useLayoutEffect(() => {
    const observer = new ResizeObserver(([entry]) => setWidth(entry.contentRect.width))
    setWidth(ref.current.clientWidth)
    observer.observe(ref.current)
    return () => observer.disconnect()
  }, [])
  return { width }
}

/** Mouse drag and wheel for the band. Touch keeps the phone's own scrolling, which is already momentum-based. */
function useGestures(ref, reduced) {
  const glide = useRef(null)
  const drag = useRef(null)
  const dragged = useRef(false)
  const stop = () => glide.current?.stop()

  const glideTo = (target, velocity = 0) => {
    const el = ref.current
    const goal = Math.max(0, Math.min(target, el.scrollWidth - el.clientWidth))
    stop()
    if (reduced) { el.scrollLeft = goal; return }
    glide.current = animate(el.scrollLeft, goal, { ...SPRING, velocity, onUpdate: (x) => { el.scrollLeft = x } })
  }

  useEffect(() => {
    const el = ref.current
    const onWheel = (event) => {
      stop()
      if (Math.abs(event.deltaY) <= Math.abs(event.deltaX)) return // already sideways
      const room = event.deltaY > 0 ? el.scrollLeft < el.scrollWidth - el.clientWidth - 1 : el.scrollLeft > 0
      if (!room) return // at the end: let the page scroll
      event.preventDefault()
      el.scrollLeft += event.deltaY
    }
    el.addEventListener('wheel', onWheel, { passive: false })
    return () => { el.removeEventListener('wheel', onWheel); stop() }
  }, [])

  const handlers = {
    onPointerDown: (event) => {
      stop()
      dragged.current = false
      if (event.pointerType !== 'mouse' || event.button !== 0) return
      drag.current = { x: event.clientX, left: ref.current.scrollLeft, history: [] }
    },
    onPointerMove: (event) => {
      const d = drag.current
      if (!d) return
      const moved = event.clientX - d.x
      if (!dragged.current && Math.abs(moved) < 10) return
      if (!dragged.current) {
        dragged.current = true
        d.x = event.clientX // start from here, so nothing jumps
        ref.current.setPointerCapture(event.pointerId)
        return
      }
      ref.current.scrollLeft = d.left - (event.clientX - d.x)
      d.history = [...d.history.slice(-4), { x: event.clientX, t: event.timeStamp }]
    },
    onPointerUp: (event) => end(event),
    onPointerCancel: (event) => end(event),
  }
  const end = (event) => {
    const d = drag.current
    drag.current = null
    if (!d || !dragged.current) return
    setTimeout(() => { dragged.current = false }) // after the click that follows
    const [first, last] = [d.history[0], d.history.at(-1)]
    const fresh = last && event.timeStamp - last.t < 80 && last.t > first.t
    const velocity = fresh ? -((last.x - first.x) / (last.t - first.t)) * 1000 : 0
    glideTo(ref.current.scrollLeft + (velocity / 1000) * (0.998 / 0.002) * 0.5, velocity) // half of Apple's throw distance
  }
  return { handlers, glideTo, stop, dragged }
}
