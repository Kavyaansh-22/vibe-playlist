import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { saveLanguages } from './api.js'

/** Loads something when the page opens; reload() fetches it again. */
export function useLoad(load, key) {
  const [state, setState] = useState({ loading: true })
  const [round, setRound] = useState(0)
  useEffect(() => {
    let current = true // ignore an answer that arrives after we moved on
    setState((s) => ({ ...s, loading: true }))
    load().then(
      (data) => current && setState({ data }),
      (error) => current && setState({ error }),
    )
    return () => { current = false }
  }, [key, round])
  return { ...state, reload: () => setRound((r) => r + 1) }
}

export function useTitle(title) {
  useEffect(() => { document.title = title ? `${title} · Vibe Playlist` : 'Vibe Playlist' }, [title])
}

export function Arrow() {
  return (
    <svg className="arrow" viewBox="0 0 16 16" aria-hidden="true">
      <path d="M4 12 12 4M5.5 4H12v6.5" fill="none" stroke="currentColor" strokeWidth="1.6" />
    </svg>
  )
}

export function Languages({ value, onChange }) {
  const toggle = (language) => {
    const next = value.includes(language) ? value.filter((l) => l !== language) : [...value, language]
    saveLanguages(next)
    onChange(next)
  }
  return (
    <fieldset className="languages">
      <legend>Song language</legend>
      <div className="row">
        {[['HINDI', 'Hindi'], ['ENGLISH', 'English']].map(([id, label]) => (
          <button key={id} type="button" className="pill" aria-pressed={value.includes(id)} onClick={() => toggle(id)}>
            {label}
          </button>
        ))}
        <span className="muted" aria-live="polite">
          {value.length === 0 ? 'None picked: any language' : value.length === 2 ? 'A mix of both' : 'Only this one'}
        </span>
      </div>
    </fieldset>
  )
}

export const Problem = ({ error }) => (error ? <p className="problem" role="alert">{error.message}</p> : null)

/** The story card picture. If it can't load, the dark box stays and the text around it still works. */
export function StoryCard({ slug, alt }) {
  return <img className="storycard" src={`/api/playlists/${encodeURIComponent(slug)}/card.png`} alt={alt} width="1080" height="1920" loading="lazy" />
}

export function Notice({ title, text }) {
  useTitle(title)
  return (
    <section className="page narrow">
      <h1>{title}</h1>
      <p className="muted">{text}</p>
      <Link className="button" to="/">Back to start</Link>
    </section>
  )
}

export const Loading = ({ text = 'Loading…' }) => <p className="page muted" role="status">{text}</p>

/** Copies text and says so for a moment. */
export function CopyButton({ getText, children, className = 'pill' }) {
  const [label, setLabel] = useState(null)
  useEffect(() => {
    if (!label) return
    const timer = setTimeout(() => setLabel(null), 2000)
    return () => clearTimeout(timer)
  }, [label])
  const copy = async () => {
    try {
      await navigator.clipboard.writeText(await getText())
      setLabel('Copied')
    } catch {
      setLabel("Couldn't copy")
    }
  }
  return <button type="button" className={className} onClick={copy}><span aria-live="polite">{label ?? children}</span></button>
}

/** "resets at midnight", or the visitor's local time when they aren't on India time. */
export function resetsAt(quota) {
  const at = new Date(quota.resetsAt)
  if (at.getHours() === 0 && at.getMinutes() === 0) return 'resets at midnight'
  return 'resets at ' + new Intl.DateTimeFormat(undefined, { hour: 'numeric', minute: '2-digit' }).format(at)
}
