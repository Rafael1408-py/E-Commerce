import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useCart } from '../context/cart-context.js'
import * as orderApi from '../api/orders.js'
import * as userApi from '../api/user.js'
import './Orders.css'

const currency = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' })

// O gateway é simulado: o token escolhido define o resultado da cobrança. Nenhum dado
// de cartão é digitado ou enviado pela aplicação.
const PAYMENT_METHODS = [
  {
    token: 'sim_approve',
    label: 'Cartão de teste — aprovar',
    description: 'O pagamento é aprovado e o pedido segue para separação.',
  },
  {
    token: 'sim_decline',
    label: 'Cartão de teste — recusar',
    description: 'Simula a recusa do emissor; o estoque reservado é liberado.',
  },
  {
    token: 'sim_error',
    label: 'Cartão de teste — falha temporária',
    description: 'Simula indisponibilidade do provedor: o pedido continua aguardando.',
  },
]

function newIdempotencyKey() {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID()
  }
  return `checkout-${Date.now()}-${Math.random().toString(16).slice(2)}`
}

export default function Checkout() {
  const { cart, loading: loadingCart, error: cartError, refresh } = useCart()
  const navigate = useNavigate()

  const [addresses, setAddresses] = useState([])
  const [loadingAddresses, setLoadingAddresses] = useState(true)
  const [addressError, setAddressError] = useState(null)
  const [selectedAddressId, setSelectedAddressId] = useState('')
  const [paymentToken, setPaymentToken] = useState(PAYMENT_METHODS[0].token)
  const [submitting, setSubmitting] = useState(false)
  const [submitError, setSubmitError] = useState(null)
  // Uma chave por tentativa: reenviar após erro não duplica o pedido.
  const idempotencyKeyRef = useRef(newIdempotencyKey())

  useEffect(() => {
    let active = true
    userApi
      .listAddresses()
      .then((data) => {
        if (!active) {
          return
        }
        setAddresses(data)
        const preferred = data.find((address) => address.isDefault) ?? data[0]
        if (preferred) {
          setSelectedAddressId(preferred.id)
        }
      })
      .catch(() => {
        if (active) {
          setAddressError('Não foi possível carregar seus endereços.')
        }
      })
      .finally(() => {
        if (active) {
          setLoadingAddresses(false)
        }
      })
    return () => {
      active = false
    }
  }, [])

  async function handleSubmit(event) {
    event.preventDefault()
    setSubmitError(null)

    if (cart.items.length === 0) {
      setSubmitError('Seu carrinho está vazio.')
      return
    }
    if (!selectedAddressId) {
      setSubmitError('Selecione um endereço de entrega.')
      return
    }

    setSubmitting(true)
    try {
      const order = await orderApi.createOrder(
        selectedAddressId,
        paymentToken,
        idempotencyKeyRef.current,
      )
      refresh()
      navigate(`/pedidos/${order.id}`, { state: { justCreated: true }, replace: true })
    } catch (err) {
      setSubmitError(
        err.response?.data?.detail ?? 'Não foi possível concluir o pedido. Tente novamente.',
      )
      setSubmitting(false)
    }
  }

  if (loadingCart) {
    return (
      <div className="orders-page" aria-busy="true">
        <div className="orders-page__heading-skeleton" />
        <div className="orders-page__body-skeleton" />
      </div>
    )
  }

  if (cartError) {
    return (
      <div className="orders-page__feedback">
        <h1>Não foi possível abrir o checkout</h1>
        <p>{cartError}</p>
        <button type="button" onClick={refresh}>
          Tentar novamente
        </button>
      </div>
    )
  }

  if (cart.items.length === 0) {
    return (
      <div className="orders-page__empty">
        <h1>Seu carrinho está vazio</h1>
        <p>Adicione produtos ao carrinho antes de finalizar a compra.</p>
        <Link to="/catalogo">Explorar catálogo</Link>
      </div>
    )
  }

  const hasUnavailableItem = cart.items.some((item) => !item.active || !item.available)

  return (
    <div className="orders-page">
      <header className="orders-page__header">
        <div>
          <h1>Finalizar compra</h1>
          <p>Confirme o endereço de entrega e revise os itens do pedido.</p>
        </div>
        <Link to="/carrinho" className="orders-page__link">
          Voltar ao carrinho
        </Link>
      </header>

      <form className="checkout" onSubmit={handleSubmit}>
        <div className="checkout__main">
          <section className="checkout__panel" aria-labelledby="checkout-address-title">
            <h2 id="checkout-address-title">Endereço de entrega</h2>

            {loadingAddresses ? (
              <p className="checkout__hint">Carregando endereços…</p>
            ) : addressError ? (
              <p className="checkout__error" role="alert">
                {addressError}
              </p>
            ) : addresses.length === 0 ? (
              <div className="checkout__empty-address">
                <p>Você ainda não tem um endereço cadastrado.</p>
                <Link to="/perfil">Cadastrar endereço no perfil</Link>
              </div>
            ) : (
              <ul className="checkout__addresses">
                {addresses.map((address) => (
                  <li key={address.id}>
                    <label
                      className={`checkout__address${
                        selectedAddressId === address.id ? ' checkout__address--selected' : ''
                      }`}
                    >
                      <input
                        type="radio"
                        name="addressId"
                        value={address.id}
                        checked={selectedAddressId === address.id}
                        onChange={() => setSelectedAddressId(address.id)}
                      />
                      <span>
                        <strong>
                          {address.label}
                          {address.isDefault && (
                            <span className="checkout__badge">padrão</span>
                          )}
                        </strong>
                        <span className="checkout__address-line">
                          {address.street}, {address.number}
                          {address.complement ? ` — ${address.complement}` : ''}
                        </span>
                        <span className="checkout__address-line">
                          {address.district} · {address.city}/{address.state} · CEP{' '}
                          {address.zipCode}
                        </span>
                      </span>
                    </label>
                  </li>
                ))}
              </ul>
            )}
          </section>

          <section className="checkout__panel" aria-labelledby="checkout-payment-title">
            <h2 id="checkout-payment-title">Pagamento (simulado)</h2>
            <p className="checkout__hint">
              Este projeto usa um gateway simulado. Escolha o resultado da cobrança para testar
              o fluxo assíncrono — nenhum dado real de cartão é solicitado.
            </p>
            <ul className="checkout__payments">
              {PAYMENT_METHODS.map((method) => (
                <li key={method.token}>
                  <label
                    className={`checkout__payment${
                      paymentToken === method.token ? ' checkout__payment--selected' : ''
                    }`}
                  >
                    <input
                      type="radio"
                      name="paymentToken"
                      value={method.token}
                      checked={paymentToken === method.token}
                      onChange={() => setPaymentToken(method.token)}
                    />
                    <span>
                      <strong>{method.label}</strong>
                      <span className="checkout__payment-description">{method.description}</span>
                    </span>
                  </label>
                </li>
              ))}
            </ul>
          </section>
        </div>

        <section className="checkout__panel" aria-labelledby="checkout-items-title">
          <h2 id="checkout-items-title">Itens do pedido</h2>
          <ul className="checkout__items">
            {cart.items.map((item) => (
              <li key={item.id} className="checkout__item">
                <span className="checkout__item-name">
                  {item.productName}
                  <small>
                    {item.quantity} × {currency.format(item.unitPrice)}
                  </small>
                </span>
                <strong>{currency.format(item.lineTotal)}</strong>
              </li>
            ))}
          </ul>

          <dl className="checkout__totals">
            <div>
              <dt>Subtotal</dt>
              <dd>{currency.format(cart.subtotal)}</dd>
            </div>
            <div>
              <dt>Frete</dt>
              <dd>Frete grátis</dd>
            </div>
            <div className="checkout__totals-row--total">
              <dt>Total</dt>
              <dd>{currency.format(cart.total)}</dd>
            </div>
          </dl>

          {hasUnavailableItem && (
            <p className="checkout__error" role="alert">
              Um ou mais itens não estão disponíveis. Ajuste o carrinho antes de finalizar.
            </p>
          )}
          {submitError && (
            <p className="checkout__error" role="alert">
              {submitError}
            </p>
          )}

          <button
            type="submit"
            className="checkout__submit"
            disabled={submitting || hasUnavailableItem || !selectedAddressId}
          >
            {submitting ? 'Finalizando…' : 'Finalizar pedido'}
          </button>
          <p className="checkout__hint checkout__hint--center">
            O pedido é criado aguardando pagamento; o estoque é reservado imediatamente e o
            resultado da cobrança aparece na tela do pedido.
          </p>
        </section>
      </form>
    </div>
  )
}
