import { useState } from 'react'
import { useNavigate } from 'react-router'
import { api, savedLanguages } from '../api.js'
import { Languages, Problem, useTitle } from '../ui.jsx'

export function Rooms() {
  useTitle('Rooms')
  const navigate = useNavigate()
  const [languages, setLanguages] = useState(savedLanguages)
  const [code, setCode] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)

  const create = async () => {
    setBusy(true)
    setError(null)
    try {
      navigate('/room/' + (await api('/api/rooms', { method: 'POST', body: { languages } })).code)
    } catch (e) {
      setError(e)
      setBusy(false)
    }
  }
  const join = (event) => {
    event.preventDefault()
    if (code.trim()) navigate('/room/' + encodeURIComponent(code.trim().toUpperCase()))
  }

  return (
    <section className="page narrow stack">
      <h1>One playlist for everyone</h1>
      <p className="muted">Open a room, share the code, and everyone adds a mood. No login needed.</p>
      <Languages value={languages} onChange={setLanguages} />
      <Problem error={error} />
      <button type="button" className="button big" disabled={busy} onClick={create}>{busy ? 'Opening…' : 'Open a room'}</button>
      <form className="row join" onSubmit={join}>
        <label htmlFor="room-code">Or join with a code</label>
        <input id="room-code" value={code} onChange={(e) => setCode(e.target.value)} maxLength={6} placeholder="ABC234"
          autoCapitalize="characters" autoComplete="off" spellCheck={false} />
        <button className="button outline">Join</button>
      </form>
    </section>
  )
}
