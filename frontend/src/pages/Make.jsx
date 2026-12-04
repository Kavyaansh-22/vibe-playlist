import { useState } from 'react'
import { Link, useNavigate, useOutletContext } from 'react-router'
import { api, savedLanguages } from '../api.js'
import { Languages, Problem, resetsAt, useTitle } from '../ui.jsx'

const IDEAS = ['Pune monsoon, chai, nostalgic Bollywood', 'Exam ke pehle wali raat', 'Goa road trip, windows down', '2am coding, no lyrics']

export function Make() {
  useTitle('Make a playlist')
  const navigate = useNavigate()
  const { quota, refresh } = useOutletContext()
  const [mood, setMood] = useState('')
  const [languages, setLanguages] = useState(savedLanguages)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)

  const submit = async (event) => {
    event.preventDefault()
    if (busy || !mood.trim()) return
    setBusy(true)
    setError(null)
    try {
      const playlist = await api('/api/playlists', { method: 'POST', body: { mood, languages } })
      refresh()
      navigate('/p/' + playlist.slug)
    } catch (e) {
      setError(e)
      setBusy(false)
    }
  }

  return (
    <section className="page narrow">
      <h1>What's the mood?</h1>
      <form onSubmit={submit} className="stack">
        <label htmlFor="mood" className="muted">Hindi, English or Hinglish, however you'd say it</label>
        <textarea id="mood" name="mood" autoComplete="off" value={mood} onChange={(e) => setMood(e.target.value)} maxLength={200} rows={3} required
          placeholder="Rainy evening, missing home…" />
        <div className="row wrap">
          {IDEAS.map((idea) => <button key={idea} type="button" className="pill quiet" onClick={() => setMood(idea)}>{idea}</button>)}
        </div>
        <Languages value={languages} onChange={setLanguages} />
        <p className="muted small">Your mood goes to Google Gemini to make the playlist, so leave out anything private. <Link to="/privacy">Privacy</Link></p>
        <Problem error={error} />
        <button className="button big" disabled={busy}>{busy ? 'Mixing your playlist…' : 'Make my playlist'}</button>
        {quota && <p className="muted">{quota.remaining} of {quota.limit} left today, {resetsAt(quota)}</p>}
      </form>
    </section>
  )
}
