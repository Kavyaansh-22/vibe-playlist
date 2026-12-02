/** Splits "Pritam, Arijit Singh feat. KK" into people, but keeps "Tyler, The Creator" whole. "&" stays: it is often a band. */
const names = (credit) =>
  credit
    .split(/,\s+(?!the\b)|\s+\(?(?:feat|ft)\.?\s+/i)
    .map((name) => name.replace(/\)$/, '').trim())
    .filter(Boolean)

/** The artists in a playlist with their songs, most songs first. */
export function artistsOf(tracks) {
  const artists = new Map()
  for (const track of tracks) {
    for (const name of new Set(names(track.artist))) {
      const key = name.toLowerCase()
      if (!artists.has(key)) artists.set(key, { key, name, songs: [] })
      artists.get(key).songs.push(track)
    }
  }
  return [...artists.values()].sort((a, b) => b.songs.length - a.songs.length)
}

export const initials = (name) =>
  name
    .split(/\s+/)
    .map((word) => [...word][0])
    .slice(0, 2)
    .join('')
    .toUpperCase()
