import { useEffect } from 'react'
import { Link, useNavigate, useOutletContext, useSearchParams } from 'react-router'
import { api } from '../api.js'
import { Loading, Problem, StoryCard, useLoad, useTitle } from '../ui.jsx'

const RESULT = {
  cancelled: 'Spotify login cancelled.',
  'limited-beta': 'Spotify export is in limited beta.',
  error: "Spotify login didn't work. Please try again.",
}

export function Mine() {
  useTitle('My playlists')
  const navigate = useNavigate()
  const { me, refresh } = useOutletContext()
  const [params] = useSearchParams()
  const result = params.get('spotify')
  const { data, error } = useLoad(() => api('/api/me/playlists'), 'mine-' + me?.loggedIn)

  useEffect(() => {
    if (!result) return
    let target = null
    try {
      target = sessionStorage.getItem('vp_return')
      sessionStorage.removeItem('vp_return')
    } catch { /* stay here */ }
    if (result === 'connected' && target?.startsWith('/p/')) navigate(target, { replace: true })
  }, [result])

  const logout = async () => { await api('/auth/logout', { method: 'POST' }).catch(() => {}); refresh() }
  return (
    <section className="page stack">
      <h1>My playlists</h1>
      {RESULT[result] && <p className="note" role="status">{RESULT[result]}</p>}
      {me?.loggedIn && (
        <p className="row wrap">Logged in with Spotify{me.displayName && ` as ${me.displayName}`}
          <button type="button" className="pill" onClick={logout}>Log out</button></p>
      )}
      <Problem error={error} />
      {!data && !error && <Loading />}
      {data?.length === 0 && <p className="muted">Nothing yet. <Link to="/make">Make your first one</Link>.</p>}
      <ul className="gallery">
        {data?.map((p) => (
          <li key={p.slug}><Link to={'/p/' + p.slug}><StoryCard slug={p.slug} alt="" /><strong>{p.name}</strong><span className="muted">{p.mood}</span></Link></li>
        ))}
      </ul>
    </section>
  )
}
