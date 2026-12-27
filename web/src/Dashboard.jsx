import { useEffect, useState } from 'react'
import Meter from './Meter'
import { api, cachedApi, clearCache, fmt } from './api'
import { Histogram, LineChart, PieChart } from './charts'
import { Loading, Message, PageTitle, Table, useLoad } from './ui'

const color = (buildings, id) => {
  const i = [...buildings].sort((a, b) => a.id - b.id).findIndex((b) => b.id === id)
  return i < 8 ? `var(--s${i + 1})` : 'var(--muted)'
}

const sumByDate = (rows) => {
  const map = new Map()
  rows.forEach((r) => map.set(r.date, (map.get(r.date) || 0) + Number(r.kwh)))
  return [...map].sort(([a], [b]) => a.localeCompare(b)).map(([date, kwh]) => ({ date, kwh }))
}

export default function Dashboard() {
  const buildings = useLoad(() => api('/buildings'))
  const [filter, setFilter] = useState(null)
  const [version, setVersion] = useState(0)

  // Par défaut : premier bâtiment, 90 derniers jours disponibles.
  useEffect(() => {
    if (!buildings.data?.length) return
    const id = buildings.data[0].id
    api('/readings', { params: { buildingId: id } }).then((rows) => {
      const to = rows.at(-1)?.date ?? new Date().toISOString().slice(0, 10)
      const from = new Date(Date.parse(to) - 89 * 86400000).toISOString().slice(0, 10)
      setFilter({ buildingId: String(id), from, to })
    }).catch(() => setFilter({ buildingId: String(id), from: '', to: '' }))
  }, [buildings.data])

  if (buildings.error) return <Message error={buildings.error} />
  if (buildings.data && !buildings.data.length) {
    return <p className="card">Aucun bâtiment ne vous est attribué. Contactez un administrateur.</p>
  }
  if (!filter) return <Loading />
  const change = (e) => setFilter({ ...filter, [e.target.name]: e.target.value })

  return (
    <>
      <PageTitle title="Tableau de bord" subtitle="Consommation électrique, prévisions et anomalies">
        <button className="ghost" onClick={() => { clearCache(); setVersion(version + 1) }}>Actualiser</button>
      </PageTitle>
      <div className="filters card">
        <label>Bâtiment
          <select name="buildingId" value={filter.buildingId} onChange={change}>
            <option value="">Tous les bâtiments</option>
            {buildings.data.map((b) => <option key={b.id} value={b.id}>{b.nom}</option>)}
          </select>
        </label>
        <label>Du<input type="date" name="from" value={filter.from} onChange={change} /></label>
        <label>Au<input type="date" name="to" value={filter.to} onChange={change} /></label>
      </div>
      <Content filter={filter} buildings={buildings.data} version={version} />
    </>
  )
}

/** Prévisions, anomalies et qualité des bâtiments sélectionnés (service ML). */
async function analyse(selected) {
  const errors = new Set()
  const safe = (path, b) => cachedApi(path, { buildingId: b.id })
    .catch((e) => { errors.add(`${b.nom} : ${e.message}`); return null })
  const per = await Promise.all(selected.map(async (b) => {
    const [p, a, q] = await Promise.all([safe('/predictions', b), safe('/anomalies', b), safe('/quality', b)])
    return { b, p, a, q }
  }))
  return { per, errors: [...errors] }
}

function Content({ filter, buildings, version }) {
  const { data, error, loading } = useLoad(async () => {
    const selected = buildings.filter((b) => !filter.buildingId || String(b.id) === filter.buildingId)
    const ml = await analyse(selected) // avant les KPI : il enregistre les anomalies comptées ensuite
    const period = { from: filter.from, to: filter.to }
    const [kpis, readings, byBuilding, correlations] = await Promise.all([
      api('/analytics/kpis', { params: filter }),
      api('/readings', { params: filter }),
      api('/analytics/buildings', { params: period }),
      api('/analytics/correlations', { params: period }),
    ])
    return { ...ml, kpis, readings, byBuilding, correlations, filter }
  }, [JSON.stringify(filter), version])
  if (error) return <Message error={error} />
  if (!data) return <Loading />

  // `applied` : le filtre des données affichées, pendant qu'un nouveau filtre se charge.
  const { kpis, readings, byBuilding, correlations, per, errors, filter: applied } = data
  const points = sumByDate(readings)
  const inPeriod = (d) => (!applied.from || d >= applied.from) && (!applied.to || d <= applied.to)
  const anomalies = per.flatMap(({ b, a }) => (a?.anomalies ?? []).filter((x) => inPeriod(x.date))
    .map((x) => ({ ...x, building: b.nom })))
  // La prévision n'est tracée que si la période va jusqu'au dernier relevé.
  const lastPoint = points.at(-1)?.date
  const forecast = per.every(({ p }) => p)
    ? sumByDate(per.flatMap(({ p }) => p.predictions)).filter((p) => p.date > lastPoint)
    : []
  const horizon = per.every(({ p }) => p) ? sumByDate(per.flatMap(({ p }) => p.predictions)) : []
  const continues = forecast.length && (Date.parse(forecast[0].date) - Date.parse(lastPoint)) === 86400000

  return (
    <div className={loading ? 'stale' : ''} aria-busy={loading}>
      <section className="summary">
        <div>
          <h2>Consommation sur la période</h2>
          <Meter value={kpis.total} label="Consommation totale" />
          <p className="muted">
            {points.length ? `Du ${points[0].date} au ${points.at(-1).date}, ${points.length} jour(s) relevé(s)` : 'Aucun relevé sur la période'}
          </p>
        </div>
        <dl>
          {[
            ['Moyenne par jour', fmt(kpis.moyenneJour), 'kWh'],
            ['Pic journalier', fmt(kpis.pic), 'kWh'],
            ['Variation mensuelle', kpis.variationMois == null ? '—' : `${kpis.variationMois > 0 ? '+' : ''}${fmt(kpis.variationMois, 1)}`, '%'],
            ['Anomalies', fmt(kpis.nbAnomalies), ''],
          ].map(([label, value, unit]) => (
            <div key={label}><dt>{label}</dt><dd>{value} <small>{unit}</small></dd></div>
          ))}
        </dl>
      </section>
      {errors.map((e) => <Message key={e} error={e} />)}
      <section className="card">
        <h2>Évolution (kWh par jour)</h2>
        <LineChart points={points} forecast={continues ? forecast : []} anomalies={anomalies.map((a) => a.date)} />
      </section>
      <div className="columns">
        <section className="card">
          <h2>Distribution des jours</h2>
          <Histogram values={points.map((p) => p.kwh)} />
        </section>
        <section className="card">
          <h2>Répartition par bâtiment</h2>
          <PieChart slices={[...byBuilding].sort((a, b) => a.buildingId - b.buildingId)
            .map((b) => ({ label: b.nom, value: Number(b.total), color: color(buildings, b.buildingId) }))} />
        </section>
      </div>
      <section className="card">
        <h2>Classement et comparaison</h2>
        <Table search={false} rows={byBuilding} columns={[
          { key: 'nom', label: 'Bâtiment' }, { key: 'total', label: 'Total', num: true },
          { key: 'moyenne', label: 'Moyenne', num: true }, { key: 'minimum', label: 'Min', num: true },
          { key: 'maximum', label: 'Max', num: true },
        ]} />
      </section>
      <div className="columns">
        <section className="card">
          <h2>Anomalies détectées</h2>
          <Table search={false} pageSize={8} rows={anomalies} columns={[
            { key: 'date', label: 'Date' }, { key: 'building', label: 'Bâtiment' }, { key: 'kwh', label: 'kWh', num: true },
          ]} />
        </section>
        <section className="card">
          <h2>Prévision (7 jours suivant le dernier relevé)</h2>
          <Table search={false} rows={horizon} columns={[
            { key: 'date', label: 'Date' }, { key: 'kwh', label: 'kWh prévus', num: true },
          ]} />
        </section>
      </div>
      <div className="columns">
        <section className="card">
          <h2>Qualité des données</h2>
          <Table search={false} rows={per.filter((x) => x.q).map(({ b, q }) => ({
            nom: b.nom, score: q.score, origine: q.origine === 'import' ? 'Fichier importé' : 'Relevés en base',
          }))} columns={[
            { key: 'nom', label: 'Bâtiment' }, { key: 'score', label: 'Score / 100', num: true }, { key: 'origine', label: 'Source' },
          ]} />
        </section>
        <section className="card">
          <h2>Corrélations entre bâtiments</h2>
          <Table search={false} pageSize={10} rows={correlations} columns={[
            { key: 'a', label: 'Bâtiment A' }, { key: 'b', label: 'Bâtiment B' }, { key: 'correlation', label: 'r', num: true },
          ]} />
        </section>
      </div>
    </div>
  )
}
