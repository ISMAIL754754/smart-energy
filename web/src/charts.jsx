import { useState } from 'react'
import { fmt } from './api'

// Graphiques SVG sans dépendance.
const W = 720, H = 240, L = 56, R = 12, T = 12, B = 26
const day = (d) => Date.parse(d) / 86400000
const niceMax = (v) => {
  const p = 10 ** Math.floor(Math.log10(v || 1))
  return [1, 2, 2.5, 5, 10].map((m) => m * p).find((m) => m >= v)
}

function Grid({ max }) {
  return [0, 0.25, 0.5, 0.75, 1].map((f) => {
    const y = H - B - f * (H - T - B)
    return (
      <g key={f}>
        <line className="grid" x1={L} x2={W - R} y1={y} y2={y} />
        <text x={L - 8} y={y + 4} textAnchor="end">{fmt(f * max)}</text>
      </g>
    )
  })
}

/** Courbe temporelle : réel, prévision (pointillés) et anomalies (points). */
export function LineChart({ points, forecast = [], anomalies = [] }) {
  const [hover, setHover] = useState(null)
  const all = [...points, ...forecast]
  if (!all.length) return <p className="muted">Aucun relevé sur la période.</p>
  const x0 = day(all[0].date), x1 = day(all[all.length - 1].date)
  const max = niceMax(Math.max(...all.map((p) => p.kwh)))
  const x = (d) => L + (x1 === x0 ? 0.5 : (day(d) - x0) / (x1 - x0)) * (W - L - R)
  const y = (v) => H - B - (v / max) * (H - T - B)
  const path = (list) => list.map((p, i) => `${i ? 'L' : 'M'}${x(p.date)},${y(p.kwh)}`).join('')
  const marked = new Set(anomalies)
  const move = (e) => {
    const box = e.currentTarget.getBoundingClientRect()
    const px = ((e.clientX - box.left) / box.width) * W
    setHover(all.reduce((best, p) => (Math.abs(x(p.date) - px) < Math.abs(x(best.date) - px) ? p : best)))
  }

  return (
    <>
      <div className="legend">
        <span><i style={{ background: 'var(--s1)' }} />Relevés</span>
        {forecast.length > 0 && <span><i style={{ background: 'var(--s2)' }} />Prévision</span>}
        {anomalies.length > 0 && <span><i className="dot" style={{ background: 'var(--critical)' }} />Anomalie</span>}
      </div>
      <svg viewBox={`0 0 ${W} ${H}`} role="img" aria-label="Évolution de la consommation en kWh"
        onPointerMove={move} onPointerLeave={() => setHover(null)}>
        <Grid max={max} />
        {[all[0], all[Math.floor(all.length / 2)], all[all.length - 1]].map((p, i) => (
          <text key={i} x={x(p.date)} y={H - 6} textAnchor={['start', 'middle', 'end'][i]}>{p.date}</text>
        ))}
        <path className="line" d={path(points)} style={{ stroke: 'var(--s1)' }} />
        {forecast.length > 0 && (
          <path className="line" d={path([...points.slice(-1), ...forecast])} strokeDasharray="5 4" style={{ stroke: 'var(--s2)' }} />
        )}
        {points.filter((p) => marked.has(p.date)).map((p) => (
          <circle key={p.date} cx={x(p.date)} cy={y(p.kwh)} r="4.5" className="anomaly" />
        ))}
        {hover && <line className="cross" x1={x(hover.date)} x2={x(hover.date)} y1={T} y2={H - B} />}
      </svg>
      <p className="readout">
        {hover ? `${hover.date} · ${fmt(hover.kwh, 1)} kWh${marked.has(hover.date) ? ' · ⚠ anomalie' : ''}` : 'Survolez la courbe pour lire une valeur.'}
      </p>
    </>
  )
}

/** Histogramme : nombre de jours par tranche de consommation. */
export function Histogram({ values, bins = 12 }) {
  if (!values.length) return <p className="muted">Aucune donnée.</p>
  const min = Math.min(...values), max = Math.max(...values)
  const step = (max - min) / bins || 1
  const counts = Array(bins).fill(0)
  values.forEach((v) => counts[Math.min(bins - 1, Math.floor((v - min) / step))]++)
  const top = niceMax(Math.max(...counts))
  const bw = (W - L - R) / bins
  return (
    <svg viewBox={`0 0 ${W} ${H}`} role="img" aria-label="Histogramme des consommations journalières">
      <Grid max={top} />
      {counts.map((c, i) => {
        const h = (c / top) * (H - T - B)
        return (
          <rect key={i} x={L + i * bw + 1} y={H - B - h} width={bw - 2} height={h} style={{ fill: 'var(--s1)' }}>
            <title>{`${fmt(min + i * step)} – ${fmt(min + (i + 1) * step)} kWh : ${c} jour(s)`}</title>
          </rect>
        )
      })}
      <text x={L} y={H - 6}>{fmt(min)} kWh</text>
      <text x={W - R} y={H - 6} textAnchor="end">{fmt(max)} kWh</text>
    </svg>
  )
}

/** Circulaire : part de chaque bâtiment. La couleur suit le bâtiment, pas son rang. */
export function PieChart({ slices }) {
  const total = slices.reduce((s, x) => s + x.value, 0)
  if (!total) return <p className="muted">Aucune donnée.</p>
  let angle = -Math.PI / 2
  const at = (a) => `${100 + 92 * Math.cos(a)},${100 + 92 * Math.sin(a)}`
  return (
    <div className="pie">
      <svg viewBox="0 0 200 200" role="img" aria-label="Répartition par bâtiment">
        {slices.map((s) => {
          const start = angle
          angle += (s.value / total) * 2 * Math.PI
          const title = <title>{`${s.label} : ${fmt(s.value)} kWh (${fmt((s.value / total) * 100, 1)} %)`}</title>
          return s.value === total
            ? <circle key={s.label} cx="100" cy="100" r="92" style={{ fill: s.color }}>{title}</circle>
            : <path key={s.label} className="slice" style={{ fill: s.color }}
                d={`M100,100L${at(start)}A92,92 0 ${angle - start > Math.PI ? 1 : 0} 1 ${at(angle)}Z`}>{title}</path>
        })}
      </svg>
      <ul>
        {slices.map((s) => (
          <li key={s.label}><i style={{ background: s.color }} />{s.label}<b>{fmt((s.value / total) * 100, 1)} %</b></li>
        ))}
      </ul>
    </div>
  )
}
