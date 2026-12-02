/** Every call to the backend. Errors arrive as problem+json; the message is written for people. */
export async function api(path, { method = 'GET', body } = {}) {
  let response
  try {
    response = await fetch(path, {
      method,
      headers: body ? { 'Content-Type': 'application/json' } : undefined,
      body: body ? JSON.stringify(body) : undefined,
    })
  } catch {
    throw Object.assign(new Error("Can't reach the server. Check your connection and try again."), { status: 0 })
  }
  if (response.status === 204) return null
  const data = await response.json().catch(() => null)
  if (!response.ok) {
    throw Object.assign(new Error(data?.detail ?? 'Something went wrong. Please try again.'), { status: response.status })
  }
  return data
}

/** Opens Spotify's own search for a song; needs no login with us. */
export const spotifySearch = (track) =>
  'https://open.spotify.com/search/' + encodeURIComponent(`${track.title} ${track.artist}`)

const LANGUAGES = 'vp_languages'

/** The languages picked last time, in this browser. An empty list means any. */
export function savedLanguages() {
  try {
    const saved = JSON.parse(localStorage.getItem(LANGUAGES))
    return Array.isArray(saved) ? saved.filter((l) => l === 'HINDI' || l === 'ENGLISH') : []
  } catch {
    return []
  }
}

export function saveLanguages(languages) {
  try {
    localStorage.setItem(LANGUAGES, JSON.stringify(languages))
  } catch {
    // private window: the choice just isn't remembered
  }
}
