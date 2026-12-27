import { useState } from 'react'
import { api } from './api'
import { Field, Message, Table, PageTitle, useLoad } from './ui'

export default function Readings() {
  const buildings = useLoad(() => api('/buildings'))
  const readings = useLoad(() => api('/readings'))
  const [form, setForm] = useState({ buildingId: '', date: new Date().toISOString().slice(0, 10), kwh: '' })
  const [status, setStatus] = useState({})
  const names = Object.fromEntries((buildings.data ?? []).map((b) => [b.id, b.nom]))
  const change = (e) => setForm({ ...form, [e.target.name]: e.target.value })

  const submit = async (e) => {
    e.preventDefault()
    setStatus({})
    try {
      await api('/readings', { method: 'POST', body: {
        buildingId: Number(form.buildingId), date: form.date, kwh: Number(form.kwh),
      } })
      setStatus({ ok: 'Relevé enregistré.' })
      setForm({ ...form, kwh: '' })
      readings.reload()
    } catch (err) {
      setStatus({ error: err.message })
    }
  }

  return (
    <>
      <PageTitle title="Relevés" subtitle="Saisie journalière et historique" />
      <form className="card row" onSubmit={submit}>
        <label className="field">Bâtiment
          <select name="buildingId" value={form.buildingId} onChange={change} required>
            <option value="">Choisir…</option>
            {buildings.data?.map((b) => <option key={b.id} value={b.id}>{b.nom}</option>)}
          </select>
        </label>
        <Field label="Date" type="date" name="date" value={form.date} onChange={change} required />
        <Field label="kWh" type="number" step="0.01" min="0" name="kwh" value={form.kwh} onChange={change} required />
        <button>Enregistrer</button>
      </form>
      <Message error={status.error || readings.error || buildings.error} ok={status.ok} />
      <section className="card">
        <h2>Historique</h2>
        <Table rows={(readings.data ?? []).map((r) => ({ ...r, nom: names[r.buildingId] })).reverse()} columns={[
          { key: 'date', label: 'Date' }, { key: 'nom', label: 'Bâtiment' }, { key: 'kwh', label: 'kWh', num: true },
        ]} />
      </section>
    </>
  )
}
