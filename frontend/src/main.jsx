import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter, Route, Routes } from 'react-router'
import { Shell } from './Shell.jsx'
import { Landing } from './pages/Landing.jsx'
import { Make } from './pages/Make.jsx'
import { Playlist } from './pages/Playlist.jsx'
import { Artists } from './pages/Artists.jsx'
import { Room } from './pages/Room.jsx'
import { Rooms } from './pages/Rooms.jsx'
import { Mine } from './pages/Mine.jsx'
import { Privacy, Terms } from './pages/Legal.jsx'
import { Notice } from './ui.jsx'
import './styles.css'

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <BrowserRouter>
      <Routes>
        <Route element={<Shell />}>
          <Route index element={<Landing />} />
          <Route path="make" element={<Make />} />
          <Route path="rooms" element={<Rooms />} />
          <Route path="room/:code" element={<Room />} />
          <Route path="p/:slug" element={<Playlist />} />
          <Route path="p/:slug/artists" element={<Artists />} />
          <Route path="me" element={<Mine />} />
          <Route path="privacy" element={<Privacy />} />
          <Route path="terms" element={<Terms />} />
          <Route path="*" element={<Notice title="Nothing here" text="This page doesn't exist." />} />
        </Route>
      </Routes>
    </BrowserRouter>
  </StrictMode>,
)
