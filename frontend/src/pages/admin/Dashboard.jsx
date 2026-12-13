import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { getDashboard } from '../../api/admin.js'
import { apiErrorMessage } from '../../utils/apiError.js'
import { formatDateTime, statusInfo } from '../../utils/orderStatus.js'

const currency = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' })
const shortDate = new Intl.DateTimeFormat('pt-BR', { day: '2-digit', month: '2-digit' })
const PERIODS = [7, 30, 90]

export default function Dashboard() {
  const [days, setDays] = useState(30)
  const [reloadKey, setReloadKey] = useState(0)
  const [result, setResult] = useState({ key: null, data: null, error: null })

  const requestKey = `${days}|${reloadKey}`
  const loading = result.key !== requestKey

  useEffect(() => {
    let active = true
    const key = `${days}|${reloadKey}`

    getDashboard(days)
      .then((data) => {
        if (active) {
          setResult({ key, data, error: null })
        }
      })
      .catch((error) => {
        if (active) {
          setResult({
            key,
            data: null,
            error: apiErrorMessage(error, 'Não foi possível carregar os indicadores.'),
          })
        }
      })

    return () => {
      active = false
    }
  }, [days, reloadKey])

  const data = result.data
  const maxRevenue = data
    ? Math.max(...data.revenueByDay.map((day) => Number(day.revenue)), 1)
    : 1

  return (
    <div className="admin__section">
      <div className="admin__toolbar">
        <div>
          <h2>Visão geral</h2>
          <p className="admin__muted">Receita considera pedidos pagos, enviados e entregues.</p>
        </div>
        <div className="admin__periods" role="group" aria-label="Período do dashboard">
          {PERIODS.map((period) => (
            <button
              key={period}
              type="button"
              className={days === period ? 'is-active' : ''}
              onClick={() => setDays(period)}
            >
              {period} dias
            </button>
          ))}
        </div>
      </div>

      {loading ? (
        <p className="admin__feedback">Carregando indicadores…</p>
      ) : result.error ? (
        <div className="admin__feedback">
          <p className="admin__error">{result.error}</p>
          <button type="button" onClick={() => setReloadKey((key) => key + 1)}>
            Tentar novamente
          </button>
        </div>
      ) : (
        <>
          <div className="admin__kpis">
            <article className="admin__kpi">
              <span>Receita</span>
              <strong>{currency.format(data.totalRevenue)}</strong>
              <small>{data.periodDays} dias</small>
            </article>
            <article className="admin__kpi">
              <span>Pedidos</span>
              <strong>{data.totalOrders}</strong>
              <small>{data.paidOrders} pagos</small>
            </article>
            <article className="admin__kpi">
              <span>Ticket médio</span>
              <strong>{currency.format(data.averageTicket)}</strong>
              <small>por pedido pago</small>
            </article>
          </div>

          <div className="admin__grid">
            <section className="admin__card">
              <h3>Receita por dia</h3>
              {data.revenueByDay.length === 0 ? (
                <p className="admin__muted">Nenhum pedido pago no período.</p>
              ) : (
                <div className="admin__chart" role="img" aria-label="Gráfico de receita diária">
                  {data.revenueByDay.map((day) => (
                    <div key={day.day} className="admin__chart-bar">
                      <div className="admin__chart-track">
                        <div
                          className="admin__chart-fill"
                          style={{ height: `${(Number(day.revenue) / maxRevenue) * 100}%` }}
                          title={`${shortDate.format(new Date(`${day.day}T00:00:00`))}: ${currency.format(day.revenue)}`}
                        />
                      </div>
                      <small>{shortDate.format(new Date(`${day.day}T00:00:00`))}</small>
                    </div>
                  ))}
                </div>
              )}
            </section>

            <section className="admin__card">
              <h3>Pedidos por status</h3>
              <ul className="admin__status-list">
                {data.ordersByStatus.map((entry) => (
                  <li key={entry.status}>
                    <span className={`admin__badge admin__badge--${statusInfo(entry.status).tone}`}>
                      {statusInfo(entry.status).label}
                    </span>
                    <strong>{entry.count}</strong>
                  </li>
                ))}
              </ul>
            </section>
          </div>

          <div className="admin__grid">
            <section className="admin__card">
              <h3>Produtos mais vendidos</h3>
              {data.topProducts.length === 0 ? (
                <p className="admin__muted">Nenhuma venda no período.</p>
              ) : (
                <table className="admin__table">
                  <thead>
                    <tr>
                      <th>Produto</th>
                      <th>Qtd.</th>
                      <th>Receita</th>
                    </tr>
                  </thead>
                  <tbody>
                    {data.topProducts.map((product) => (
                      <tr key={product.productName}>
                        <td>{product.productName}</td>
                        <td>{product.quantity}</td>
                        <td>{currency.format(product.revenue)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              )}
            </section>

            <section className="admin__card">
              <h3>Pedidos recentes</h3>
              {data.recentOrders.length === 0 ? (
                <p className="admin__muted">Nenhum pedido registrado.</p>
              ) : (
                <table className="admin__table">
                  <thead>
                    <tr>
                      <th>Pedido</th>
                      <th>Cliente</th>
                      <th>Status</th>
                      <th>Data</th>
                    </tr>
                  </thead>
                  <tbody>
                    {data.recentOrders.map((order) => (
                      <tr key={order.id}>
                        <td>
                          <Link to="/admin/pedidos">{order.orderNumber}</Link>
                        </td>
                        <td>{order.customerName}</td>
                        <td>
                          <span className={`admin__badge admin__badge--${statusInfo(order.status).tone}`}>
                            {statusInfo(order.status).label}
                          </span>
                        </td>
                        <td>{formatDateTime(order.createdAt)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              )}
            </section>
          </div>
        </>
      )}
    </div>
  )
}
