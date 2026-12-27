import { useState } from 'react'
import { api, fmt } from './api'
import { Field, Message, Table, PageTitle, useLoad } from './ui'

export default function Datasets() {
  const datasets = useLoad(() => api('/datasets'))
  const [report, setReport] = useState(null)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const [open, setOpen] = useState(null)

  const submit = async (e) => {
    e.preventDefault()
    const form = e.currentTarget
    setBusy(true); setError(null); setReport(null)
    try {
      setReport(await api('/datasets/import', { method: 'POST', body: new FormData(form) }))
      form.reset()
      datasets.reload()
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  const remove = async (d) => {
    if (!window.confirm(`Supprimer « ${d.titre} » et ses relevés ?`)) return
    try {
      await api(`/datasets/${d.id}`, { method: 'DELETE' })
      if (open === d.id) setOpen(null)
      datasets.reload()
    } catch (err) {
      setError(err.message)
    }
  }

  return (
    <>
      <PageTitle title="Datasets" subtitle="Import CSV et exploration des données" />
      <form className="card row" onSubmit={submit}>
        <Field label="Fichier CSV (building,date,kwh)" type="file" name="file" accept=".csv,text/csv" required />
        <Field label="Titre" name="titre" maxLength="150" required />
        <Field label="Description" name="description" />
        <Field label="Catégorie" name="categorie" maxLength="80" />
        <Field label="Source" name="source" maxLength="200" />
        <button disabled={busy}>{busy ? 'Import en cours…' : 'Importer'}</button>
      </form>
      <Message error={error || datasets.error} />
      {report && (
        <section className="card">
          <h2>Résultat de l’import</h2>
          <p>{report.importees} ligne(s) importée(s), {report.rejetees.length} rejetée(s).</p>
          {report.rejetees.length > 0 && <Table rows={report.rejetees} columns={[
            { key: 'ligne', label: 'Ligne', num: true }, { key: 'motif', label: 'Motif' },
          ]} />}
        </section>
      )}
      <section className="card">
        <h2>Datasets importés</h2>
        <Table rows={datasets.data ?? []} columns={[
          { key: 'titre', label: 'Titre' }, { key: 'categorie', label: 'Catégorie' }, { key: 'source', label: 'Source' },
          { key: 'proprietaire', label: 'Propriétaire' }, { key: 'dateImport', label: 'Importé le' },
        ]} actions={(d) => (
          <>
            <button className="ghost" onClick={() => setOpen(d.id)}>Explorer</button>{' '}
            <button className="ghost danger" onClick={() => remove(d)}>Supprimer</button>
          </>
        )} />
      </section>
      {open && <Exploration key={open} id={open} />}
    </>
  )
}

function Exploration({ id }) {
  const { data, error } = useLoad(() => api(`/datasets/${id}`), [id])
  const [building, setBuilding] = useState('')
  if (error) return <Message error={error} />
  if (!data) return <p>Chargement…</p>
  const { dataset: d, statistiques: s, colonnes, lignes } = data
  const names = [...new Set(lignes.map((l) => l.building))].sort()
  const facts = [
    ['Lignes du fichier', d.nbLignes], ['Lignes enregistrées', s.lignes], ['Colonnes', colonnes.length],
    ['kwh manquants', d.nbManquantes], ['Doublons', d.nbDoublons], ['Négatifs', d.nbNegatives],
    ['Total kWh', s.total], ['Moyenne', s.moyenne], ['Médiane', s.mediane], ['Écart-type', s.ecartType],
    ['Minimum', s.minimum], ['Maximum', s.maximum],
  ]
  return (
    <section className="card">
      <h2>Exploration : {d.titre}</h2>
      {d.description && <p>{d.description}</p>}
      <dl className="facts">
        {facts.map(([label, value]) => <div key={label}><dt>{label}</dt><dd>{fmt(value, 2)}</dd></div>)}
      </dl>
      <p className="muted">Colonnes : {colonnes.map((c) => `${c.nom} (${c.type})`).join(', ')}</p>
      <label className="field">Filtrer par bâtiment
        <select value={building} onChange={(e) => setBuilding(e.target.value)}>
          <option value="">Tous</option>
          {names.map((n) => <option key={n}>{n}</option>)}
        </select>
      </label>
      <Table rows={lignes.filter((l) => !building || l.building === building)} columns={[
        { key: 'building', label: 'Bâtiment' }, { key: 'date', label: 'Date' }, { key: 'kwh', label: 'kWh', num: true },
      ]} />
    </section>
  )
}
