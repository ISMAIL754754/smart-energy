import { useState } from 'react'
import { api } from './api'
import { Field, Message, Table, PageTitle, useLoad } from './ui'

const ROLES = ['UTILISATEUR', 'ANALYSTE', 'ADMIN']

export default function Admin() {
  const users = useLoad(() => api('/users'))
  const buildings = useLoad(() => api('/buildings'))
  const [user, setUser] = useState(null)
  const [building, setBuilding] = useState(null)
  const [error, setError] = useState(null)

  const run = async (action) => {
    setError(null)
    try {
      await action()
      users.reload()
      buildings.reload()
      return true
    } catch (err) {
      setError(err.message)
      return false
    }
  }

  const save = (path, item, clear) => async (e) => {
    e.preventDefault()
    const { id, ...body } = item
    if (await run(() => api(id ? `${path}/${id}` : path, { method: id ? 'PUT' : 'POST', body }))) clear(null)
  }

  const remove = (path, item) => {
    if (window.confirm(`Supprimer « ${item.nom} » ?`)) run(() => api(`${path}/${item.id}`, { method: 'DELETE' }))
  }

  const bind = (item, set) => (name) => ({
    name, value: item[name] ?? '', onChange: (e) => set({ ...item, [name]: e.target.value }),
  })
  const names = Object.fromEntries((users.data ?? []).map((u) => [u.id, u.nom]))
  const buttons = (path, edit) => (item) => (
    <>
      <button className="ghost" onClick={() => edit(item)}>Modifier</button>{' '}
      <button className="ghost danger" onClick={() => remove(path, item)}>Supprimer</button>
    </>
  )

  const u = user && bind(user, setUser)
  const b = building && bind(building, setBuilding)

  return (
    <>
      <PageTitle title="Administration" subtitle="Bâtiments, utilisateurs et droits" />
      <Message error={error || users.error || buildings.error} />
      <section className="card">
        <h2>Bâtiments</h2>
        <button onClick={() => setBuilding({ nom: '', type: '', ville: '', responsableId: '' })}>Nouveau bâtiment</button>
        {building && (
          <form className="row" onSubmit={save('/buildings', { ...building, responsableId: building.responsableId || null }, setBuilding)}>
            <Field label="Nom" {...b('nom')} required />
            <Field label="Type" {...b('type')} />
            <Field label="Ville" {...b('ville')} />
            <label className="field">Responsable
              <select {...b('responsableId')}>
                <option value="">Aucun</option>
                {users.data?.map((x) => <option key={x.id} value={x.id}>{x.nom} ({x.email})</option>)}
              </select>
            </label>
            <button>Enregistrer</button>
            <button type="button" className="ghost" onClick={() => setBuilding(null)}>Annuler</button>
          </form>
        )}
        <Table rows={(buildings.data ?? []).map((x) => ({ ...x, responsable: names[x.responsableId] }))} columns={[
          { key: 'nom', label: 'Nom' }, { key: 'type', label: 'Type' }, { key: 'ville', label: 'Ville' },
          { key: 'responsable', label: 'Responsable' },
        ]} actions={buttons('/buildings', ({ responsable, ...x }) => setBuilding(x))} />
      </section>
      <section className="card">
        <h2>Utilisateurs</h2>
        <button onClick={() => setUser({ nom: '', email: '', motDePasse: '', role: 'UTILISATEUR' })}>Nouvel utilisateur</button>
        {user && (
          <form className="row" onSubmit={save('/users', user, setUser)}>
            <Field label="Nom" {...u('nom')} required />
            <Field label="Email" type="email" {...u('email')} required />
            {!user.id && <Field label="Mot de passe (8 min.)" type="password" minLength="8" {...u('motDePasse')} required />}
            <label className="field">Rôle
              <select {...u('role')}>{ROLES.map((r) => <option key={r}>{r}</option>)}</select>
            </label>
            <button>Enregistrer</button>
            <button type="button" className="ghost" onClick={() => setUser(null)}>Annuler</button>
          </form>
        )}
        <Table rows={users.data ?? []} columns={[
          { key: 'nom', label: 'Nom' }, { key: 'email', label: 'Email' }, { key: 'role', label: 'Rôle' },
        ]} actions={buttons('/users', setUser)} />
      </section>
    </>
  )
}
