import { useEffect, useState } from 'react'
import { getHealth } from '../api/health.js'
import './SystemStatus.css'

export default function SystemStatus() {
  const [state, setState] = useState({ loading: true, status: null })

  useEffect(() => {
    let active = true
    getHealth()
      .then((data) => active && setState({ loading: false, status: data.status }))
      .catch(() => active && setState({ loading: false, status: 'UNREACHABLE' }))
    return () => {
      active = false
    }
  }, [])

  const online = state.status === 'UP'

  return (
    <section className="status">
      <h1>Estado do sistema</h1>
      <p className="status__hint">Consulta real ao endpoint /actuator/health do backend.</p>

      {state.loading ? (
        <p>Verificando…</p>
      ) : (
        <p className={`status__badge ${online ? 'status__badge--up' : 'status__badge--down'}`}>
          {online ? 'Backend operacional' : 'Backend indisponível'}
        </p>
      )}
    </section>
  )
}
