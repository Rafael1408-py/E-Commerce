import { useEffect, useState } from 'react'
import { Link, useLocation, useParams } from 'react-router-dom'
import * as orderApi from '../api/orders.js'
import { formatDateTime, isCancellable, statusInfo } from '../utils/orderStatus.js'
import './Orders.css'

const currency = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' })

export default function OrderDetail() {
  const { id } = useParams()
  return <OrderDetailView key={id} orderId={id} />
}

function OrderDetailView({ orderId }) {
  const location = useLocation()
  const [reloadKey, setReloadKey] = useState(0)
  const [result, setResult] = useState({ key: null, order: null, error: null, notFound: false })
  const [cancelling, setCancelling] = useState(false)
  const [cancelError, setCancelError] = useState(null)
  const [cancelMessage, setCancelMessage] = useState(null)

  const requestKey = `${orderId}#${reloadKey}`
  const loading = result.key !== requestKey

  useEffect(() => {
    let active = true
    orderApi
      .getOrder(orderId)
      .then((order) => {
        if (active) {
          setResult({ key: requestKey, order, error: null, notFound: false })
        }
      })
      .catch((err) => {
        if (!active) {
          return
        }
        if (err.response?.status === 404) {
          setResult({ key: requestKey, order: null, error: null, notFound: true })
        } else {
          setResult({
            key: requestKey,
            order: null,
            error: 'Não foi possível carregar o pedido.',
            notFound: false,
          })
        }
      })
    return () => {
      active = false
    }
  }, [orderId, requestKey])

  // O pagamento é assíncrono: enquanto o pedido aguarda, consulta o status periodicamente.
  useEffect(() => {
    if (result.order?.status !== 'PENDING_PAYMENT') {
      return undefined
    }
    let active = true
    const timer = window.setInterval(() => {
      orderApi
        .getOrder(orderId)
        .then((order) => {
          if (!active) {
            return
          }
          setResult((current) => {
            if (!current.order || current.order.status === order.status) {
              return current
            }
            return { ...current, order }
          })
        })
        .catch(() => {
          // Mantém o último estado conhecido; a próxima consulta tenta novamente.
        })
    }, 4000)
    return () => {
      active = false
      window.clearInterval(timer)
    }
  }, [orderId, result.order?.status])

  async function handleCancel() {
    if (!window.confirm('Cancelar este pedido? O estoque reservado será liberado.')) {
      return
    }
    setCancelling(true)
    setCancelError(null)
    setCancelMessage(null)
    try {
      const order = await orderApi.cancelOrder(orderId)
      setResult((current) => ({ ...current, order }))
      setCancelMessage('Pedido cancelado e estoque liberado.')
    } catch (err) {
      setCancelError(err.response?.data?.detail ?? 'Não foi possível cancelar o pedido.')
    } finally {
      setCancelling(false)
    }
  }

  if (loading) {
    return (
      <div className="orders-page" aria-busy="true">
        <div className="orders-page__heading-skeleton" />
        <div className="orders-page__body-skeleton" />
      </div>
    )
  }

  if (result.notFound) {
    return (
      <div className="orders-page__empty">
        <h1>Pedido não encontrado</h1>
        <p>Este pedido não existe ou não pertence à sua conta.</p>
        <Link to="/pedidos">Ver meus pedidos</Link>
      </div>
    )
  }

  if (result.error) {
    return (
      <div className="orders-page__feedback">
        <h1>Não foi possível abrir o pedido</h1>
        <p>{result.error}</p>
        <button type="button" onClick={() => setReloadKey((key) => key + 1)}>
          Tentar novamente
        </button>
      </div>
    )
  }

  const order = result.order
  const status = statusInfo(order.status)
  const justCreated = location.state?.justCreated === true

  return (
    <div className="orders-page">
      {justCreated && (
        <p className="order-detail__banner" role="status">
          {justCreatedMessage(order.status)}
        </p>
      )}

      <header className="orders-page__header">
        <div>
          <p className="order-detail__eyebrow">Pedido {order.orderNumber}</p>
          <h1>
            <span className={`order-status order-status--${status.tone}`}>{status.label}</span>
          </h1>
          <p>Realizado em {formatDateTime(order.createdAt)}</p>
          {order.status === 'PENDING_PAYMENT' && (
            <p className="checkout__hint" role="status">
              Processando pagamento… o status é atualizado automaticamente.
            </p>
          )}
        </div>
        <Link to="/pedidos" className="orders-page__link">
          Voltar aos pedidos
        </Link>
      </header>

      {cancelError && (
        <p className="orders-page__error" role="alert">
          {cancelError}
        </p>
      )}
      {cancelMessage && (
        <p className="orders-page__success" role="status">
          {cancelMessage}
        </p>
      )}

      <div className="order-detail__layout">
        <div className="order-detail__main">
          <section className="order-detail__panel" aria-labelledby="order-items-title">
            <h2 id="order-items-title">Itens</h2>
            <ul className="order-detail__items">
              {order.items.map((item, index) => (
                <li key={`${item.productId ?? 'removido'}-${index}`} className="order-detail__item">
                  <span>
                    <strong>{item.productName}</strong>
                    <small>
                      {item.quantity} × {currency.format(item.unitPrice)}
                    </small>
                  </span>
                  <strong>{currency.format(item.lineTotal)}</strong>
                </li>
              ))}
            </ul>
          </section>

          <section className="order-detail__panel" aria-labelledby="order-history-title">
            <h2 id="order-history-title">Histórico</h2>
            <ol className="order-timeline">
              {order.statusHistory.map((entry, index) => {
                const to = statusInfo(entry.toStatus)
                return (
                  <li key={`${entry.toStatus}-${index}`} className="order-timeline__entry">
                    <span className={`order-timeline__dot order-timeline__dot--${to.tone}`} />
                    <div>
                      <strong>{to.label}</strong>
                      <span className="order-timeline__date">{formatDateTime(entry.changedAt)}</span>
                      {entry.reason && <p>{entry.reason}</p>}
                    </div>
                  </li>
                )
              })}
            </ol>
          </section>
        </div>

        <aside className="order-detail__side">
          <section className="order-detail__panel" aria-labelledby="order-summary-title">
            <h2 id="order-summary-title">Resumo</h2>
            <dl className="order-detail__totals">
              <div>
                <dt>Subtotal</dt>
                <dd>{currency.format(order.subtotal)}</dd>
              </div>
              <div>
                <dt>Frete</dt>
                <dd>{order.shippingCost === 0 ? 'Frete grátis' : currency.format(order.shippingCost)}</dd>
              </div>
              <div className="order-detail__totals-row--total">
                <dt>Total</dt>
                <dd>{currency.format(order.total)}</dd>
              </div>
            </dl>
          </section>

          <section className="order-detail__panel" aria-labelledby="order-address-title">
            <h2 id="order-address-title">Entrega</h2>
            <address className="order-detail__address">
              <strong>{order.shippingAddress.label}</strong>
              {order.shippingAddress.street}, {order.shippingAddress.number}
              {order.shippingAddress.complement ? ` — ${order.shippingAddress.complement}` : ''}
              <br />
              {order.shippingAddress.district} · {order.shippingAddress.city}/
              {order.shippingAddress.state}
              <br />
              CEP {order.shippingAddress.zipCode}
            </address>
          </section>

          {isCancellable(order.status) && (
            <button
              type="button"
              className="order-detail__cancel"
              disabled={cancelling}
              onClick={handleCancel}
            >
              {cancelling ? 'Cancelando…' : 'Cancelar pedido'}
            </button>
          )}

          {order.status === 'PAYMENT_FAILED' && (
            <Link to="/catalogo" className="orders-page__link">
              Fazer novo pedido
            </Link>
          )}
        </aside>
      </div>
    </div>
  )
}

function justCreatedMessage(status) {
  switch (status) {
    case 'PAID':
      return 'Pagamento aprovado! Seu pedido foi confirmado.'
    case 'PAYMENT_FAILED':
      return 'Pagamento recusado. O estoque reservado foi liberado.'
    case 'PENDING_PAYMENT':
      return 'Pedido realizado! Estamos processando o pagamento…'
    default:
      return 'Pedido realizado!'
  }
}
