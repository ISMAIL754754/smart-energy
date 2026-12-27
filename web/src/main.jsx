import { useEffect, useState } from 'react'
import { createRoot } from 'react-dom/client'
import Admin from './Admin'
import { Home, Profile } from './Auth'
import Dashboard from './Dashboard'
import Datasets from './Datasets'
import Readings from './Readings'
import { session } from './api'
import '@fontsource/barlow/latin-400.css'
import '@fontsource/barlow/latin-500.css'
import '@fontsource/barlow/latin-600.css'
import '@fontsource/barlow-semi-condensed/latin-600.css'
import './style.css'

const PAGES = [
  { path: 'dashboard', label: 'Tableau de bord', page: Dashboard },
  { path: 'releves', label: 'Relevés', page: Readings },
  { path: 'datasets', label: 'Datasets', page: Datasets, roles: ['ANALYSTE', 'ADMIN'] },
  { path: 'admin', label: 'Administration', page: Admin, roles: ['ADMIN'] },
  { path: 'profil', label: 'Profil', page: Profile },
]

function App() {
  const [user, setUser] = useState(session.get())
  const [hash, setHash] = useState(window.location.hash)
  useEffect(() => {
    const change = () => setHash(window.location.hash)
    window.addEventListener('hashchange', change)
    return () => window.removeEventListener('hashchange', change)
  }, [])

  if (!user) return <Home onLogin={setUser} />
  // Routes protégées : le menu filtre par rôle, l'API contrôle de toute façon les droits.
  const allowed = PAGES.filter((p) => !p.roles || p.roles.includes(user.role))
  const current = allowed.find((p) => `#/${p.path}` === hash) ?? allowed[0]
  const Page = current.page

  return (
    <>
      <div className="masthead">
        <span className="brand">Smart Energy</span>
        <nav>
          {allowed.map((p) => (
            <a key={p.path} href={`#/${p.path}`} aria-current={p === current ? 'page' : undefined}>{p.label}</a>
          ))}
        </nav>
        <button onClick={() => { session.clear(); window.location.hash = ''; setUser(null) }}>Déconnexion</button>
      </div>
      <main><Page /></main>
    </>
  )
}

createRoot(document.getElementById('root')).render(<App />)
