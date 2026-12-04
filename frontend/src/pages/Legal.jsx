import { Link } from 'react-router'
import { useTitle } from '../ui.jsx'

const UPDATED = '4 December 2026'
const CONTACT = '' // an email address for privacy requests; the Contact sections show it once it's set

function Contact() {
  return CONTACT
    ? <p>Write to <a href={`mailto:${CONTACT}`}>{CONTACT}</a>. We'll answer within 30 days.</p>
    : <p>A contact address for these requests is coming soon.</p>
}

export function Privacy() {
  useTitle('Privacy')
  return (
    <article className="page narrow legal">
      <h1>Privacy</h1>
      <p className="muted">Last updated {UPDATED}</p>
      <p>
        Vibe Playlist is a free student project by <span translate="no">Kavyaansh Kundu</span> in Pune, India. There are no
        accounts and no ads. This page says what the site keeps, who else sees it, and for how long.
      </p>

      <h2>What we keep</h2>
      <ul>
        <li><strong>The moods you type</strong>, saved with the playlist they make.</li>
        <li><strong>Names you type in a room.</strong> They become the group playlist's label, like “Group vibe: Asha, Rohan”.</li>
        <li><strong>A random guest ID</strong> in a cookie, so we can count your 5 playlists a day and show you your own playlists.</li>
        <li><strong>Phone or computer</strong>, recorded with each playlist for site-wide counts. Nothing else about your device.</li>
        <li><strong>Your IP address</strong>, held in memory for a few minutes to stop floods of requests. It isn't written to our database.</li>
        <li><strong>Your Spotify account ID and display name</strong>, only if you connect Spotify to export a playlist.</li>
      </ul>

      <h2>Who else sees it</h2>
      <ul>
        <li>
          <strong>Google Gemini</strong> receives your mood (never your name) to write the playlist. We use Gemini's free tier, where
          Google may use what it receives to improve its products, and human reviewers may read it. So please leave anything
          private out of your mood.
        </li>
        <li><strong>Apple's iTunes Search</strong> receives song titles and artists, to check the songs are real. Not your mood.</li>
        <li><strong>Vercel</strong> hosts the site and keeps short-lived request logs, which include IP addresses. Its analytics count visits without cookies.</li>
        <li><strong>Neon</strong> hosts our database. Vercel and Neon both run in the United States, so your data is stored there.</li>
        <li><strong>Spotify</strong>, only when you choose to export a playlist to it.</li>
        <li><strong>Anyone with the link</strong> can open a playlist, including its mood and, for group playlists, the names. Playlists aren't listed or searchable on the site.</li>
      </ul>
      <p>We don't sell data and don't share it with anyone else.</p>

      <h2>How long</h2>
      <ul>
        <li>Playlists: until you ask us to delete them.</li>
        <li>Rooms and the moods in them: 24 hours.</li>
        <li>Saved Gemini answers (so the same mood doesn't ask twice): 7 days.</li>
        <li>The guest cookie: 1 year. IP addresses: a few minutes.</li>
      </ul>

      <h2>Cookies</h2>
      <p>The site sets only the cookies it needs to work, so there's no cookie banner:</p>
      <ul>
        <li><code>vp_guest</code>: your random guest ID, for your daily count and your playlists. Lasts a year.</li>
        <li><code>JSESSIONID</code>: only while you're connected to Spotify. Lasts up to 12 hours.</li>
      </ul>
      <p>No advertising or tracking cookies. Clearing your cookies starts you over as a new guest.</p>

      <h2>Your choices</h2>
      <p>
        You can ask to see or delete the playlists made with your guest ID, or to correct anything. India's Digital Personal
        Data Protection Act and, in the EU and UK, the GDPR give you these rights.
      </p>
      <Contact />

      <h2>Age</h2>
      <p>The site is for people aged 18 and over. See the <Link to="/terms">terms</Link>.</p>

      <h2>Changes</h2>
      <p>If this page changes, the date at the top changes with it.</p>
    </article>
  )
}

export function Terms() {
  useTitle('Terms')
  return (
    <article className="page narrow legal">
      <h1>Terms</h1>
      <p className="muted">Last updated {UPDATED}</p>
      <p>By using Vibe Playlist you agree to these terms. They're short, so please read them.</p>

      <h2>Using the site</h2>
      <ul>
        <li>You must be 18 or older. The AI service behind the site requires it.</li>
        <li>It's free, with no account. You can make 5 playlists a day; limits stop any one person from using it all up.</li>
        <li>Don't try to break, overload or misuse the site, or get around its limits.</li>
      </ul>

      <h2>What you type</h2>
      <ul>
        <li>Moods and room names must not be abusive, hateful, sexual, illegal, or about someone else without their consent.</li>
        <li>Leave out private things like phone numbers, addresses or health details. See <Link to="/privacy">privacy</Link> for why.</li>
        <li>We may delete playlists or rooms that break these rules.</li>
      </ul>

      <h2>Playlists</h2>
      <ul>
        <li>An AI picks the songs and writes the names. It can be wrong, odd or off-mood; we check songs exist but can't promise it.</li>
        <li>Anyone with a playlist's link can open it.</li>
        <li>Songs, artist names and artwork belong to their owners. Spotify and Apple are their owners' trademarks; we only link to them.</li>
      </ul>

      <h2>No guarantees</h2>
      <p>
        The site is offered as it is, free and without warranty. It may change, slow down or stop at any time. To the extent the
        law allows, we aren't liable for losses from using it.
      </p>

      <h2>Law</h2>
      <p>These terms follow the laws of India.</p>

      <h2>Contact</h2>
      <Contact />
    </article>
  )
}
