import { useState } from 'react'
import Meter from './Meter'
import { api, session } from './api'
import { Field, Message, PageTitle, useLoad } from './ui'

export function Home({ onLogin }) {
  const [register, setRegister] = useState(false)
  const [error, setError] = useState(null)

  const submit = async (e) => {
    e.preventDefault()
    setError(null)
    const body = Object.fromEntries(new FormData(e.currentTarget))
    try {
      if (register) await api('/auth/register', { method: 'POST', body })
      const s = await api('/auth/login', { method: 'POST', body: { email: body.email, motDePasse: body.motDePasse } })
      session.set(s)
      onLogin(s)
    } catch (err) {
      setError(err.message)
    }
  }

  return (
    <main className="home">
      <section className="intro">
        <span className="brand">Smart Energy</span>
        <Meter value={0} label="Index de départ" />
        <h1>Le registre électrique de vos bâtiments</h1>
        <p>Chaque jour, un relevé. La plateforme compare, prévoit les 7 jours suivants et signale les consommations anormales.</p>
        <dl>
          <div><dt>Relever</dt><dd>Depuis le téléphone ou par import CSV</dd></div>
          <div><dt>Comparer</dt><dd>Bâtiment par bâtiment, période par période</dd></div>
          <div><dt>Anticiper</dt><dd>Prévision, anomalies et qualité des données</dd></div>
        </dl>
      </section>
      <div className="login">
      <form className="card" onSubmit={submit}>
        <h2>{register ? 'Créer un compte' : 'Connexion'}</h2>
        {register && <Field label="Nom" name="nom" maxLength="100" required />}
        <Field label="Email" name="email" type="email" required />
        <Field label="Mot de passe" name="motDePasse" type="password" minLength={register ? 8 : undefined} required />
        <Message error={error} />
        <button>{register ? 'S’inscrire' : 'Se connecter'}</button>
        <button type="button" className="ghost" onClick={() => { setRegister(!register); setError(null) }}>
          {register ? 'J’ai déjà un compte' : 'Créer un compte'}
        </button>
      </form>
      </div>
    </main>
  )
}

export function Profile() {
  const { data, error } = useLoad(() => api('/users/me'))
  const [status, setStatus] = useState({})
  const submit = async (e) => {
    e.preventDefault()
    try {
      await api('/users/me', { method: 'PUT', body: Object.fromEntries(new FormData(e.currentTarget)) })
      setStatus({ ok: 'Profil mis à jour.' })
    } catch (err) {
      setStatus({ error: err.message })
    }
  }
  return (
    <>
      <PageTitle title="Profil" subtitle="Vos informations personnelles" />
      <Message error={status.error || error} ok={status.ok} />
      {data && (
        <form className="card row" onSubmit={submit}>
          <Field label="Nom" name="nom" defaultValue={data.nom} required />
          <Field label="Email" name="email" type="email" defaultValue={data.email} required />
          <p>Rôle : {data.role}</p>
          <button>Enregistrer</button>
        </form>
      )}
    </>
  )
}
