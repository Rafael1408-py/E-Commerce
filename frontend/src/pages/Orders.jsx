import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import * as orderApi from '../api/orders.js'
import { formatDateTime, statusInfo } from '../utils/orderStatus.js'
import './Orders.css'

const currency = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' })
const PAGE_SIZE = 10

export default function Orders() {
  const [page, setPage] = useState(0)
  const [result, setResult] = useState({ page: null, data: null, error: null })
  const [reloadKey, setReloadKey] = useState(0)

  useEffect(() => {
    let active = true
    orderApi
      .listOrders(page, PAGE_SIZE)
      .then((data) => {
        if (active) {
          setResult({ page, data, error: null })
        }
      })
      .catch(() => {
        if (active) {
          setResult({ page, data: null, error: 'Não foi possível carregar seus pedidos.' })
        }
      })
    return () => {
      active = false
    }
  }, [page, reloadKey])

  const loading = result.page !== page

  if (loading) {
    return (
      <div className="orders-page" aria-busy="true">
        <div className="orders-page__heading-skeleton" />
        <div className="orders-page__body-skeleton" />
      </div>
    )
  }

  if (result.error) {
    return (
      <div className="orders-page__feedback">
        <h1>Não foi possível abrir seus pedidos</h1>
        <p>{result.error}</p>
        <button type="button" onClick={() => setReloadKey((key) => key + 1)}>
          Tentar novamente
        </button>
      </div>
    )
  }

  const orders = result.data.content

  return (
    <div className="orders-page">
      <header className="orders-page__header">
        <div>
          <h1>Meus pedidos</h1>
          <p>
            {result.data.totalElements === 0
              ? 'Nenhum pedido realizado ainda.'
              : `${result.data.totalElements} ${
                  result.data.totalElements === 1 ? 'pedido' : 'pedidos'
                } encontrados`}
          </p>
        </div>
        <Link to="/catalogo" className="orders-page__link">
          Continuar comprando
        </Link>
      </header>

      {orders.length === 0 ? (
        <div className="orders-page__empty">
          <h2>Você ainda não fez nenhum pedido</h2>
          <p>Escolha produtos no catálogo para começar.</p>
          <Link to="/catalogo">Explorar catálogo</Link>
        </div>
      ) : (
        <>
          <ul className="order-list">
            {orders.map((order) => {
              const status = statusInfo(order.status)
              return (
                <li key={order.id}>
                  <Link to={`/pedidos/${order.id}`} className="order-card">
                    <div className="order-card__main">
                      <strong className="order-card__number">{order.orderNumber}</strong>
                      <span className="order-card__date">{formatDateTime(order.createdAt)}</span>
                    </div>
                    <div className="order-card__meta">
                      <span className={`order-status order-status--${status.tone}`}>
                        {status.label}
                      </span>
                      <span className="order-card__items">
                        {order.totalItems} {order.totalItems === 1 ? 'item' : 'itens'}
                      </span>
                      <strong className="order-card__total">{currency.format(order.total)}</strong>
                    </div>
                  </Link>
                </li>
              )
            })}
          </ul>

          <nav className="orders-pagination" aria-label="Paginação de pedidos">
            <button
              type="button"
              disabled={result.data.first}
              onClick={() => setPage((current) => Math.max(current - 1, 0))}
            >
              Anterior
            </button>
            <span>
              Página {result.data.page + 1} de {Math.max(result.data.totalPages, 1)}
            </span>
            <button
              type="button"
              disabled={result.data.last}
              onClick={() => setPage((current) => current + 1)}
            >
              Próxima
            </button>
          </nav>
        </>
      )}
    </div>
  )
}
