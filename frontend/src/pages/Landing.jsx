import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { api, saveLanguages, savedLanguages } from '../api.js'
import { Arrow, useTitle } from '../ui.jsx'
import { Vinyl } from '../Vinyl.jsx'

const CARDS = [
  ['Describe your mood and get a playlist', 'Make one', '/make', 'a'],
  ['Blend the whole group into one mix', 'Open a room', '/rooms', 'b'],
  ['Every playlist becomes a story card', 'See yours', '/me', 'c'],
]
const RAIL = [['/make', 'Make a playlist', 'M5 3v10l8-5z'], ['/rooms', 'Group rooms', 'M3 12a3 3 0 0 1 6 0M6 4.5a2 2 0 1 0 0 4 2 2 0 0 0 0-4M10 9.5a3 3 0 0 1 3 2.5M10.5 5a1.8 1.8 0 1 1 0 3.5'],
  ['/me', 'My playlists', 'M3 4h10M3 8h10M3 12h6']]
const TONGUES = [[['HINDI'], 'अ', 'Hindi songs'], [['ENGLISH'], 'A', 'English songs'], [[], '∗', 'Songs in any language']]

export function Landing() {
  useTitle()
  const navigate = useNavigate()
  const [code, setCode] = useState('')
  const [languages, setLanguages] = useState(savedLanguages)
  const join = (event) => {
    event.preventDefault()
    if (code.trim()) navigate('/room/' + encodeURIComponent(code.trim().toUpperCase()))
  }
  const pick = (value) => { saveLanguages(value); setLanguages(value) }
  const [made, setMade] = useState(null)
  useEffect(() => { api('/api/stats').then((s) => setMade(s.playlists)).catch(() => {}) }, []) // no number beats a wrong one

  return (
    <div className="landing">
      <section className="hero">
        <div className="ghost" aria-hidden="true">Playlist</div>
        <ul className="rail left">
          {RAIL.map(([to, label, path]) => (
            <li key={to}><Link to={to} aria-label={label} title={label}>
              <svg viewBox="0 0 16 16" aria-hidden="true"><path d={path} fill="none" stroke="currentColor" strokeWidth="1.4" /></svg>
            </Link></li>
          ))}
        </ul>
        <div className="circles">
          <div className="disc solid"><Arrow /><p>Your mood, your people, your songs, in one playlist</p></div>
          <Vinyl />
          <div className="disc wave" aria-hidden="true">
            {[38, 62, 90, 54, 100, 70, 44, 82, 58, 30].map((h, i) => <i key={i} style={{ height: h + '%' }} />)}
          </div>
        </div>
        <h1 className="wordmark">Vibe Playlist</h1>
        <Link className="button white cta" to="/make">Make a playlist <span className="dot"><Arrow /></span></Link>
        <ul className="rail right">
          {TONGUES.map(([value, sign, label]) => (
            <li key={label}><button type="button" aria-label={label} title={label}
              aria-pressed={String(languages) === String(value)} onClick={() => pick(value)}>{sign}</button></li>
          ))}
        </ul>
      </section>
      <section className="cards" aria-label="What you can do">
        {CARDS.map(([text, action, to, art]) => (
          <Link key={to} className={'card ' + art} to={to}>
            <span className="art" aria-hidden="true" />
            <Arrow />
            <strong>{text}</strong>
            <span className="button outline small">{action}</span>
          </Link>
        ))}
      </section>
      <form className="dock" onSubmit={join}>
        <label htmlFor="code">Got a room code?</label>
        <input id="code" name="code" value={code} onChange={(e) => setCode(e.target.value)} maxLength={6} placeholder="ABC234…"
          autoCapitalize="characters" autoComplete="off" spellCheck={false} />
        <button className="button small">Join</button>
      </form>
      {made > 0 && <p className="made"><strong>{new Intl.NumberFormat('en-IN').format(made)}</strong> {made === 1 ? 'playlist' : 'playlists'} made so far</p>}
    </div>
  )
}
