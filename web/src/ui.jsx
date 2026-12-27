import { useEffect, useMemo, useState } from 'react'
import { fmt } from './api'

/** Charge des données ; reload() relance la requête. */
export function useLoad(fn, deps = []) {
  const [state, setState] = useState({ data: null, error: null, loading: true })
  const [version, setVersion] = useState(0)
  useEffect(() => {
    let active = true
    setState((s) => ({ ...s, loading: true })) // les données précédentes restent affichées
    fn().then((data) => active && setState({ data, error: null, loading: false }))
      .catch((e) => active && setState({ data: null, error: e.message, loading: false }))
    return () => { active = false }
  }, [...deps, version])
  return { ...state, reload: () => setVersion((v) => v + 1) }
}

export const Message = ({ error, ok }) => (
  <>
    {error && <p className="msg error" role="alert">{error}</p>}
    {ok && <p className="msg ok" role="status">{ok}</p>}
  </>
)

export const Loading = () => <div className="loading" role="status"><i />Chargement…</div>

export const PageTitle = ({ title, subtitle, children }) => (
  <header className="page-title">
    <div><h1>{title}</h1>{subtitle && <p>{subtitle}</p>}</div>
    {children}
  </header>
)

export const Field = ({ label, ...props }) => (
  <label className="field">{label}<input {...props} /></label>
)

/** Tableau avec recherche, tri par colonne et pagination. */
export function Table({ columns, rows, search = true, actions, pageSize = 25 }) {
  const [text, setText] = useState('')
  const [sort, setSort] = useState(null)
  const [page, setPage] = useState(0)
  const shown = useMemo(() => {
    const q = text.toLowerCase()
    const list = rows.filter((r) => !q || columns.some((c) => String(r[c.key] ?? '').toLowerCase().includes(q)))
    if (sort) {
      const num = columns.find((c) => c.key === sort.key)?.num
      list.sort((a, b) => sort.dir * (num
        ? Number(a[sort.key] ?? -Infinity) - Number(b[sort.key] ?? -Infinity)
        : String(a[sort.key] ?? '').localeCompare(String(b[sort.key] ?? ''), 'fr')))
    }
    return list
  }, [rows, columns, text, sort])
  const pages = Math.max(1, Math.ceil(shown.length / pageSize))
  const current = Math.min(page, pages - 1)

  return (
    <>
      {search && <input className="search" placeholder="Rechercher…" aria-label="Rechercher" value={text}
        onChange={(e) => { setText(e.target.value); setPage(0) }} />}
      <div className="scroll">
        <table>
          <thead>
            <tr>
              {columns.map((c) => (
                <th key={c.key} className={c.num ? 'num' : ''}>
                  <button className="th" onClick={() => setSort({ key: c.key, dir: sort?.key === c.key ? -sort.dir : 1 })}>
                    {c.label}{sort?.key === c.key ? (sort.dir > 0 ? ' ▲' : ' ▼') : ''}
                  </button>
                </th>
              ))}
              {actions && <th />}
            </tr>
          </thead>
          <tbody>
            {shown.slice(current * pageSize, (current + 1) * pageSize).map((r, i) => (
              <tr key={r.id ?? i}>
                {columns.map((c) => <td key={c.key} className={c.num ? 'num' : ''}>{c.num ? fmt(r[c.key], 2) : r[c.key]}</td>)}
                {actions && <td className="num">{actions(r)}</td>}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {!shown.length && <p className="muted">Aucune donnée.</p>}
      {pages > 1 && (
        <div className="pager">
          <button className="ghost" disabled={current === 0} onClick={() => setPage(current - 1)}>Précédent</button>
          <span>Page {current + 1} / {pages} · {shown.length} lignes</span>
          <button className="ghost" disabled={current === pages - 1} onClick={() => setPage(current + 1)}>Suivant</button>
        </div>
      )}
    </>
  )
}
