import { useEffect, useState } from 'react'
import * as adminApi from '../../api/admin.js'
import { apiErrorMessage } from '../../utils/apiError.js'
import { formatDateTime, statusInfo } from '../../utils/orderStatus.js'
import './Admin.css'

const currency = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' })
const PAGE_SIZE = 15

const STATUS_OPTIONS = [
  'PENDING_PAYMENT',
  'PAID',
  'SHIPPED',
  'DELIVERED',
  'PAYMENT_FAILED',
  'CANCELLED',
]

const EMPTY_FILTERS = { q: '', status: '', from: '', to: '' }

function listKey(filters, page, reloadKey) {
  return `${filters.q}|${filters.status}|${filters.from}|${filters.to}|${page}|${reloadKey}`
}

/** Próxima ação disponível na máquina de estados, ou null quando não há. */
function nextAction(status) {
  if (status === 'PAID') {
    return { status: 'SHIPPED', label: 'Marcar como enviado' }
  }
  if (status === 'SHIPPED') {
    return { status: 'DELIVERED', label: 'Marcar como entregue' }
  }
  return null
}

function canCancel(status) {
  return status === 'PENDING_PAYMENT' || status === 'PAID'
}

export default function Orders() {
  const [filters, setFilters] = useState(EMPTY_FILTERS)
  const [page, setPage] = useState(0)
  const [reloadKey, setReloadKey] = useState(0)
  const [result, setResult] = useState({ key: null, data: null, error: null })
  const [selectedId, setSelectedId] = useState(null)
  const [detail, setDetail] = useState({ key: null, data: null, error: null })
  const [detailKey, setDetailKey] = useState(0)
  const [busy, setBusy] = useState(false)
  const [actionError, setActionError] = useState(null)
  const [notice, setNotice] = useState(null)

  const requestKey = listKey(filters, page, reloadKey)
  const loading = result.key !== requestKey

  useEffect(() => {
    let active = true
    const key = listKey(filters, page, reloadKey)

    adminApi
      .listOrders({
        q: filters.q || undefined,
        status: filters.status || undefined,
        from: filters.from || undefined,
        to: filters.to || undefined,
        page,
        size: PAGE_SIZE,
      })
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
            error: apiErrorMessage(error, 'Não foi possível carregar os pedidos.'),
          })
        }
      })

    return () => {
      active = false
    }
  }, [filters, page, reloadKey])

  const detailRequestKey = selectedId ? `${selectedId}#${detailKey}` : null

  useEffect(() => {
    if (!selectedId) {
      return undefined
    }
    let active = true
    const key = `${selectedId}#${detailKey}`

    adminApi
      .getOrder(selectedId)
      .then((data) => {
        if (active) {
          setDetail({ key, data, error: null })
        }
      })
      .catch((error) => {
        if (active) {
          setDetail({
            key,
            data: null,
            error: apiErrorMessage(error, 'Não foi possível carregar o pedido.'),
          })
        }
      })

    return () => {
      active = false
    }
  }, [selectedId, detailKey])

  const detailLoading = selectedId
    ? detail.key !== detailRequestKey
    : false

  function updateFilter(name, value) {
    setFilters((current) => ({ ...current, [name]: value }))
    setPage(0)
  }

  function handleSearch(event) {
    event.preventDefault()
    const value = new FormData(event.currentTarget).get('q')
    updateFilter('q', typeof value === 'string' ? value.trim() : '')
  }

  async function runAction(status, label, reason) {
    if (!selectedId) {
      return
    }
    if (!window.confirm(`${label}?`)) {
      return
    }
    setBusy(true)
    setActionError(null)
    setNotice(null)
    try {
      const updated = await adminApi.updateOrderStatus(selectedId, status, reason)
      setDetail((current) => ({ ...current, data: updated, error: null }))
      setNotice(`${label}: concluído.`)
      setReloadKey((key) => key + 1)
    } catch (error) {
      setActionError(apiErrorMessage(error, 'Não foi possível alterar o pedido.'))
    } finally {
      setBusy(false)
    }
  }

  function handleCancel() {
    const reason = window.prompt('Motivo do cancelamento (opcional):') ?? ''
    runAction('CANCELLED', 'Cancelar pedido', reason || undefined)
  }

  const selectedSummary = result.data?.content.find((order) => order.id === selectedId)

  return (
    <div className="admin__section">
      <div className="admin__toolbar">
        <div>
          <h2>Pedidos</h2>
          <p className="admin__muted">Filtre, acompanhe e avance o status de qualquer pedido.</p>
        </div>
      </div>

      <div className="admin__filters">
        <form className="admin__search" onSubmit={handleSearch} role="search">
          <input
            key={filters.q}
            name="q"
            type="search"
            placeholder="Número, cliente ou e-mail"
            defaultValue={filters.q}
          />
          <button type="submit">Buscar</button>
        </form>

        <select
          value={filters.status}
          onChange={(event) => updateFilter('status', event.target.value)}
          aria-label="Filtrar por status"
        >
          <option value="">Todos os status</option>
          {STATUS_OPTIONS.map((status) => (
            <option key={status} value={status}>
              {statusInfo(status).label}
            </option>
          ))}
        </select>

        <label className="admin__date">
          De
          <input
            type="date"
            value={filters.from}
            onChange={(event) => updateFilter('from', event.target.value)}
          />
        </label>
        <label className="admin__date">
          Até
          <input
            type="date"
            value={filters.to}
            onChange={(event) => updateFilter('to', event.target.value)}
          />
        </label>
      </div>

      {notice && <p className="admin__success">{notice}</p>}
      {actionError && <p className="admin__error">{actionError}</p>}

      <div className={`admin__split${selectedId ? ' admin__split--editor' : ''}`}>
        <div className="admin__card">
          {loading ? (
            <p className="admin__feedback">Carregando pedidos…</p>
          ) : result.error ? (
            <div className="admin__feedback">
              <p className="admin__error">{result.error}</p>
              <button type="button" onClick={() => setReloadKey((key) => key + 1)}>
                Tentar novamente
              </button>
            </div>
          ) : result.data.content.length === 0 ? (
            <p className="admin__feedback">Nenhum pedido encontrado.</p>
          ) : (
            <>
              <table className="admin__table">
                <thead>
                  <tr>
                    <th>Pedido</th>
                    <th>Cliente</th>
                    <th>Status</th>
                    <th>Total</th>
                    <th>Data</th>
                    <th />
                  </tr>
                </thead>
                <tbody>
                  {result.data.content.map((order) => (
                    <tr key={order.id} className={order.id === selectedId ? 'is-selected' : ''}>
                      <td>
                        <strong>{order.orderNumber}</strong>
                        <small className="admin__block">{order.totalItems} item(ns)</small>
                      </td>
                      <td>
                        <strong>{order.customerName}</strong>
                        <small className="admin__block">{order.customerEmail}</small>
                      </td>
                      <td>
                        <span className={`admin__badge admin__badge--${statusInfo(order.status).tone}`}>
                          {statusInfo(order.status).label}
                        </span>
                      </td>
                      <td>{currency.format(order.total)}</td>
                      <td>{formatDateTime(order.createdAt)}</td>
                      <td className="admin__actions">
                        <button type="button" onClick={() => setSelectedId(order.id)}>
                          Detalhes
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>

              {result.data.totalPages > 1 && (
                <nav className="admin__pagination" aria-label="Paginação de pedidos">
                  <button type="button" disabled={result.data.first} onClick={() => setPage((p) => p - 1)}>
                    Anterior
                  </button>
                  <span>
                    Página {result.data.page + 1} de {result.data.totalPages}
                  </span>
                  <button type="button" disabled={result.data.last} onClick={() => setPage((p) => p + 1)}>
                    Próxima
                  </button>
                </nav>
              )}
            </>
          )}
        </div>

        {selectedId && (
          <aside className="admin__card admin__editor">
            <div className="admin__editor-header">
              <h3>{selectedSummary ? `Pedido ${selectedSummary.orderNumber}` : 'Pedido'}</h3>
              <button type="button" className="admin__link" onClick={() => setSelectedId(null)}>
                Fechar
              </button>
            </div>

            {detailLoading ? (
              <p className="admin__feedback">Carregando detalhes…</p>
            ) : detail.error ? (
              <div className="admin__feedback">
                <p className="admin__error">{detail.error}</p>
                <button type="button" onClick={() => setDetailKey((key) => key + 1)}>
                  Tentar novamente
                </button>
              </div>
            ) : (
              detail.data && (
                <>
                  <p className="admin__customer">
                    <strong>{detail.data.customerName}</strong>
                    <span>{detail.data.customerEmail}</span>
                  </p>

                  <p>
                    <span className={`admin__badge admin__badge--${statusInfo(detail.data.order.status).tone}`}>
                      {statusInfo(detail.data.order.status).label}
                    </span>{' '}
                    <small className="admin__muted">
                      criado em {formatDateTime(detail.data.order.createdAt)}
                    </small>
                  </p>

                  <ul className="admin__order-items">
                    {detail.data.order.items.map((item, index) => (
                      <li key={`${item.productId ?? 'removido'}-${index}`}>
                        <span>
                          <strong>{item.productName}</strong>
                          <small>
                            {item.quantity} × {currency.format(item.unitPrice)}
                          </small>
                        </span>
                        <span>{currency.format(item.lineTotal)}</span>
                      </li>
                    ))}
                  </ul>

                  <dl className="admin__totals">
                    <div>
                      <dt>Subtotal</dt>
                      <dd>{currency.format(detail.data.order.subtotal)}</dd>
                    </div>
                    <div>
                      <dt>Frete</dt>
                      <dd>
                        {Number(detail.data.order.shippingCost) === 0
                          ? 'Grátis'
                          : currency.format(detail.data.order.shippingCost)}
                      </dd>
                    </div>
                    <div>
                      <dt>Total</dt>
                      <dd>
                        <strong>{currency.format(detail.data.order.total)}</strong>
                      </dd>
                    </div>
                  </dl>

                  <section className="admin__address">
                    <h4>Entrega</h4>
                    <address>
                      {detail.data.order.shippingAddress.street},{' '}
                      {detail.data.order.shippingAddress.number}
                      {detail.data.order.shippingAddress.complement
                        ? ` — ${detail.data.order.shippingAddress.complement}`
                        : ''}
                      <br />
                      {detail.data.order.shippingAddress.district} ·{' '}
                      {detail.data.order.shippingAddress.city}/
                      {detail.data.order.shippingAddress.state}
                      <br />
                      CEP {detail.data.order.shippingAddress.zipCode}
                    </address>
                  </section>

                  <section className="admin__history">
                    <h4>Histórico</h4>
                    <ol className="admin__timeline">
                      {detail.data.order.statusHistory.map((entry, index) => (
                        <li key={`${entry.toStatus}-${index}`}>
                          <strong>{statusInfo(entry.toStatus).label}</strong>
                          <small>{formatDateTime(entry.changedAt)}</small>
                          {entry.reason && <p>{entry.reason}</p>}
                        </li>
                      ))}
                    </ol>
                  </section>

                  <div className="admin__order-actions">
                    {nextAction(detail.data.order.status) && (
                      <button
                        type="button"
                        className="admin__primary"
                        disabled={busy}
                        onClick={() => {
                          const action = nextAction(detail.data.order.status)
                          runAction(action.status, action.label)
                        }}
                      >
                        {busy ? 'Aguarde…' : nextAction(detail.data.order.status).label}
                      </button>
                    )}
                    {canCancel(detail.data.order.status) && (
                      <button type="button" className="danger" disabled={busy} onClick={handleCancel}>
                        Cancelar pedido
                      </button>
                    )}
                  </div>
                </>
              )
            )}
          </aside>
        )}
      </div>
    </div>
  )
}
