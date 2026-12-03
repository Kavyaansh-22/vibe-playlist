import { useId, useMemo } from 'react'
import { motion } from 'motion/react'
import { initials } from './artists.js'

/** The page's colours, light to dark. Orange is the site's accent. */
const TONES = [
  ['#f3a48f', '#d9705a'], ['#ffd84d', '#e8a800'], ['#e2e2e2', '#8d8d8d'], ['#ff5a4d', '#c01c18'],
  ['#f4a6cf', '#cf5f9c'], ['#5fc4c9', '#23868f'], ['#ffb46b', '#ff7a1a'],
]
const INK = 'rgb(0 0 0 / .72)'

/** Same name, same numbers: FNV-1a picks a seed, mulberry32 turns it into a stream. */
function random(name) {
  let h = 2166136261
  for (const ch of name.toLowerCase()) h = Math.imul(h ^ ch.codePointAt(0), 16777619)
  let a = h >>> 0
  return () => {
    a = (a + 0x6d2b79f5) | 0
    let t = Math.imul(a ^ (a >>> 15), 1 | a)
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296
  }
}

/** One artist's cover, worked out once: a gradient, two bold shapes, a ring field and the type. */
function plan(name) {
  const r = random(name)
  const between = (lo, hi) => lo + r() * (hi - lo)
  const pick = (list) => list[Math.floor(r() * list.length)]
  const base = pick(TONES)
  let accent = pick(TONES)
  if (accent === base) accent = TONES[(TONES.indexOf(base) + 3) % TONES.length]
  const kinds = ['orb', 'arc', 'bands', 'half']
  const first = pick(kinds)
  const second = pick(kinds.filter((k) => k !== first))
  const shape = (kind) => ({
    kind,
    x: between(0, 100), y: between(0, 100), size: between(26, 48),
    turn: Math.round(between(0, 360)), light: r() < 0.4,
  })
  const words = name.toUpperCase().split(/\s+/).filter(Boolean).slice(0, 4)
  const longest = Math.max(...words.map((w) => [...w].length))
  const poster = Math.min(30, 88 / (longest * 0.72), 86 / (words.length * 0.9)) // wide caps: fits across and down
  return {
    base, accent, angle: Math.round(between(100, 200)),
    shapes: [shape(first), shape(second)],
    rings: { x: between(15, 85), y: between(15, 85), gap: between(4.5, 8) },
    initials: initials(name), words, poster,
  }
}

function Shape({ kind, x, y, size, turn, light, accent }) {
  const fill = light ? 'rgb(255 255 255 / .28)' : 'rgb(0 0 0 / .16)'
  if (kind === 'orb') return <circle cx={x} cy={y} r={size} fill={accent} opacity=".85" />
  if (kind === 'arc') {
    return (
      <circle cx={x} cy={y} r={size} fill="none" stroke={fill} strokeWidth={size * 0.32} pathLength="100"
        strokeDasharray="45 55" transform={`rotate(${turn} ${x} ${y})`} />
    )
  }
  if (kind === 'bands') {
    return (
      <g transform={`rotate(${turn} 50 50)`} fill={fill}>
        {[-1, 0, 1].map((i) => <rect key={i} x="-50" y={y - 50 + i * size * 0.5} width="200" height={size * 0.18} />)}
      </g>
    )
  }
  return <circle cx={x < 50 ? 0 : 100} cy={y} r={size * 1.1} fill="rgb(0 0 0 / .3)" /> // half a disc at the edge
}

/**
 * Generated artwork for an artist with no photo: album-cover shapes on a gradient, a ring field
 * centred somewhere of its own, and the type. Initials on the bubbles; the selected square becomes
 * a little gig poster with the full name. SVG, so it stays sharp while the bubble springs in size.
 */
export function ArtistArt({ name, poster, reduced }) {
  const id = useId()
  const art = useMemo(() => plan(name), [name])
  const fade = reduced ? { duration: 0 } : { duration: 0.3 }
  const fs = art.poster
  const top = 94 - (art.words.length - 1) * fs * 0.9 // last line sits near the bottom edge
  return (
    <svg className="art" viewBox="0 0 100 100" preserveAspectRatio="xMidYMid slice" aria-hidden="true">
      <defs>
        <linearGradient id={id} gradientTransform={`rotate(${art.angle - 90} .5 .5)`}>
          <stop offset="0" stopColor={art.base[0]} />
          <stop offset="1" stopColor={art.base[1]} />
        </linearGradient>
      </defs>
      <rect width="100" height="100" fill={`url(#${id})`} />
      {art.shapes.map((s, i) => <Shape key={i} {...s} accent={art.accent[i % 2]} />)}
      <g fill="none" stroke="rgb(0 0 0 / .08)" strokeWidth=".7">
        {Array.from({ length: Math.ceil(140 / art.rings.gap) }, (_, i) => (
          <circle key={i} cx={art.rings.x} cy={art.rings.y} r={(i + 1) * art.rings.gap} />
        ))}
      </g>
      <motion.text x="50" y="51" textAnchor="middle" dominantBaseline="central" className="art-type" fontSize="30"
        fill={INK} initial={false} animate={{ opacity: poster ? 0 : 1 }} transition={fade}>
        {art.initials}
      </motion.text>
      <motion.g className="art-type" fill={INK} fontSize={fs} initial={false} animate={{ opacity: poster ? 1 : 0 }} transition={fade}>
        {art.words.map((word, i) => <text key={i} x="5" y={top + i * fs * 0.9}>{word}</text>)}
      </motion.g>
    </svg>
  )
}
