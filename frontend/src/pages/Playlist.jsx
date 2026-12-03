import { useState } from 'react'
import { Link, useOutletContext, useParams } from 'react-router'
import { api, spotifySearch } from '../api.js'
import { Arrow, CopyButton, Loading, Notice, Problem, StoryCard, useLoad, useTitle } from '../ui.jsx'

export function Playlist() {
  const { slug } = useParams()
  const { me, refresh } = useOutletContext()
  const { data: playlist, error } = useLoad(() => api('/api/playlists/' + encodeURIComponent(slug)), slug)
  useTitle(playlist?.name)
  if (error) return <Notice title="No playlist here" text={error.message} />
  if (!playlist) return <Loading />

  const text = () => [playlist.name, '', ...playlist.tracks.map((t, i) => `${i + 1}. ${t.title} - ${t.artist}`)].join('\n')
  return (
    <section className="page">
      <div className="split">
        <div className="stack">
          <p className="muted">{playlist.mood}</p>
          <h1>{playlist.name}</h1>
          <p>{playlist.description}</p>
          {playlist.source === 'FALLBACK' && <p className="note">Our AI was busy, so this is a hand-picked mix. It didn't use up one of your playlists.</p>}
          <div className="row wrap">
            <Link className="button" to="artists">Meet the artists <Arrow /></Link>
            <CopyButton getText={() => window.location.href.split('?')[0]}>Copy link</CopyButton>
            <CopyButton getText={text}>Copy as text</CopyButton>
          </div>
          <Export slug={slug} me={me} refresh={refresh} />
          <div className="stack share">
            <h2>Share it on Instagram</h2>
            <p className="muted">Save the story card, post it to your Instagram story, and add a link sticker with your playlist link so friends can open it.</p>
          </div>
          <a className="cardlink" href={`/api/playlists/${slug}/card.png`} download={`vibe-${slug}.png`}>
            <StoryCard slug={slug} alt={`Story card for ${playlist.name}`} />
            <span className="pill">Save story card</span>
          </a>
        </div>
        <ol className="songs">
          {playlist.tracks.map((track, i) => (
            <li key={i}>
              <a href={spotifySearch(track)} target="_blank" rel="noopener noreferrer">
                <span className="number">{i + 1}</span>
                <span><strong>{track.title}</strong><span className="muted">{track.artist}</span></span>
                <span className="open">Open in Spotify <Arrow /></span>
              </a>
            </li>
          ))}
        </ol>
      </div>
    </section>
  )
}

function Export({ slug, me, refresh }) {
  const [state, setState] = useState({})
  if (!me) return null
  if (!me.spotifyExport) return <p className="muted">Spotify export is in limited beta.</p>
  if (!me.loggedIn) {
    const remember = () => { try { sessionStorage.setItem('vp_return', '/p/' + slug) } catch { /* they land on Mine instead */ } }
    return <a className="button outline" href="/auth/spotify/login" onClick={remember}>Connect Spotify to export</a>
  }
  const run = async () => {
    setState({ busy: true })
    try {
      setState({ done: await api(`/api/playlists/${slug}/export/spotify`, { method: 'POST' }) })
    } catch (error) {
      setState({ error })
      if (error.status === 401) refresh() // Spotify no longer accepts the login
    }
  }
  if (state.done) {
    return (
      <div className="note" role="status">
        <p>Added {state.done.added} songs. <a href={state.done.url} target="_blank" rel="noopener noreferrer">Open it in Spotify</a></p>
        {state.done.notFound.length > 0 && <p className="muted">Not on Spotify: {state.done.notFound.map((t) => t.title).join(', ')}</p>}
      </div>
    )
  }
  return (
    <>
      <button type="button" className="button outline" disabled={state.busy} onClick={run}>{state.busy ? 'Exporting…' : 'Export to Spotify'}</button>
      <Problem error={state.error} />
    </>
  )
}
