import { useEffect } from 'react'
import { Link, NavLink, Outlet, useLocation } from 'react-router'
import { api } from './api.js'
import { resetsAt, useLoad } from './ui.jsx'

const PAGES = [['/', 'Home'], ['/make', 'Make'], ['/rooms', 'Rooms'], ['/me', 'Mine']]

/** The frame around every page. Pages get { me, quota, refresh } from useOutletContext(). */
export function Shell() {
  const { pathname } = useLocation()
  const me = useLoad(() => api('/api/me'), 'me')
  const quota = useLoad(() => api('/api/me/quota'), 'quota')
  useEffect(() => { window.scrollTo(0, 0) }, [pathname])

  const refresh = () => { me.reload(); quota.reload() }
  return (
    <div className="panel">
      <a className="skip" href="#main">Skip to content</a>
      <header className="top">
        <Link className="logo" to="/"><img src="/favicon.svg" alt="" width="26" height="26" />Vibe Playlist</Link>
        <nav className="pillnav" aria-label="Main">
          {PAGES.map(([to, label]) => <NavLink key={to} to={to} end={to === '/'}>{label}</NavLink>)}
        </nav>
        <div className="row end">
          {quota.data && <Link className="button outline" to="/me" title={'Daily limit, ' + resetsAt(quota.data)}>{quota.data.remaining} of {quota.data.limit} left</Link>}
          {me.data?.spotifyExport && !me.data.loggedIn
            ? <a className="button" href="/auth/spotify/login">Connect Spotify</a>
            : <Link className="button" to="/make">New playlist</Link>}
        </div>
      </header>
      <main id="main" tabIndex={-1}>
        <Outlet context={{ me: me.data, quota: quota.data, refresh }} />
      </main>
      <footer className="foot">© 2026 <span translate="no">Kavyaansh Kundu</span> · <Link to="/privacy">Privacy</Link> · <Link to="/terms">Terms</Link></footer>
    </div>
  )
}
