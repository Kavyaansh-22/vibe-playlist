import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useParams } from 'react-router'
import { api } from '../api.js'
import { CopyButton, Loading, Notice, Problem, useTitle } from '../ui.jsx'

const POLL_MS = 3000

export function Room() {
  const code = encodeURIComponent(useParams().code)
  const [room, setRoom] = useState(null)
  const [gone, setGone] = useState(null)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const [form, setForm] = useState({ name: '', mood: '' })
  const latest = useRef(0) // numbers the answers, so a slow old poll can't undo a newer one
  useTitle(room && `Room ${room.code}`)

  const load = useCallback(async () => {
    const turn = ++latest.current
    try {
      const data = await api('/api/rooms/' + code)
      if (turn === latest.current) setRoom(data)
    } catch (e) {
      if (turn === latest.current && e.status === 404) setGone(e) // anything else: the next poll tries again
    }
  }, [code])

  useEffect(() => {
    setRoom(null)
    setGone(null)
    load()
    const timer = setInterval(() => { if (!document.hidden) load() }, POLL_MS)
    return () => { clearInterval(timer); latest.current++ }
  }, [load])

  const send = async (path, body) => {
    setBusy(true)
    setError(null)
    const turn = ++latest.current
    try {
      const data = await api(`/api/rooms/${code}/${path}`, { method: 'POST', body })
      if (turn === latest.current) setRoom(data)
    } catch (e) {
      setError(e)
    } finally {
      setBusy(false)
      load()
    }
  }

  if (gone) return <Notice title="Room closed" text={gone.message} />
  if (!room) return <Loading />

  const mine = room.members.find((m) => m.you)
  const open = room.status === 'OPEN'
  const submit = (event) => {
    event.preventDefault()
    send('moods', form)
  }
  return (
    <section className="page">
      <div className="split">
        <div className="stack">
          <p className="muted">Room code</p>
          <h1 className="code">{room.code}</h1>
          <div className="row wrap">
            <CopyButton getText={() => window.location.href}>Copy invite link</CopyButton>
            <span className="muted">Open until {new Date(room.expiresAt).toLocaleString([], { weekday: 'short', hour: 'numeric', minute: '2-digit' })}</span>
          </div>
          {room.status === 'GENERATING' && <p className="note" role="status">Blending everyone's moods…</p>}
          {room.playlistSlug && <Link className="button big" to={'/p/' + room.playlistSlug}>Open the playlist</Link>}
          {open && (
            <form className="stack" onSubmit={submit}>
              <label htmlFor="name">Your name</label>
              <input id="name" name="name" value={form.name} maxLength={20} required autoComplete="given-name"
                onChange={(e) => setForm({ ...form, name: e.target.value })} />
              <label htmlFor="room-mood">Your mood</label>
              <textarea id="room-mood" name="mood" autoComplete="off" rows={2} value={form.mood} maxLength={200} required
                onChange={(e) => setForm({ ...form, mood: e.target.value })} />
              <button className="button outline" disabled={busy}>{mine ? 'Change my mood' : 'Add my mood'}</button>
            </form>
          )}
          <Problem error={error} />
          {room.host && room.status !== 'GENERATING' && (
            <button type="button" className="button big" disabled={busy || room.members.length < 2 || room.generationsLeft < 1} onClick={() => send('generate')}>
              {busy ? 'Working…' : room.playlistSlug ? `Blend again (${room.generationsLeft} left)` : 'Lock the room and blend'}
            </button>
          )}
          {room.host && open && room.members.length < 2 && <p className="muted">A blend needs at least two moods.</p>}
          {!room.host && open && <p className="muted">The person who opened this room starts the blend.</p>}
        </div>
        <div>
          <h2>{room.members.length === 0 ? 'Nobody yet' : `In the room (${room.members.length})`}</h2>
          <ul className="members" aria-live="polite">
            {room.members.map((m, i) => (
              <li key={i}><strong>{m.name}{m.you && ' (you)'}</strong><span className="muted">{m.mood}</span></li>
            ))}
          </ul>
        </div>
      </div>
    </section>
  )
}
