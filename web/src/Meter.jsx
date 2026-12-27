import { useEffect, useState } from 'react'
import { fmt } from './api'

/** Compteur à rouleaux, comme sur un compteur électrique : le dernier chiffre rouge est la décimale. */
export default function Meter({ value, label }) {
  const [rolled, setRolled] = useState(false)
  useEffect(() => {
    const id = requestAnimationFrame(() => setRolled(true))
    return () => cancelAnimationFrame(id)
  }, [])
  const digits = String(Math.round(Number(value || 0) * 10)).padStart(7, '0').split('')
  return (
    <div className="meter" role="img" aria-label={`${label} : ${fmt(value, 1)} kWh`}>
      {digits.map((d, i) => (
        <span key={digits.length - i} className={i === digits.length - 1 ? 'drum decimal' : 'drum'} aria-hidden="true">
          <span style={{ transform: `translateY(-${rolled ? d : 0}em)` }}>
            {[0, 1, 2, 3, 4, 5, 6, 7, 8, 9].map((n) => <i key={n}>{n}</i>)}
          </span>
        </span>
      ))}
      <em aria-hidden="true">kWh</em>
    </div>
  )
}
