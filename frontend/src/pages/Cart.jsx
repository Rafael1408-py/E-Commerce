import { useState } from 'react'
import { Link } from 'react-router-dom'
import { useCart } from '../context/cart-context.js'
import './Cart.css'

const currency = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' })

export default function Cart() {
  const { cart, loading, error, pending, updateItem, removeItem, clearCart, refresh } = useCart()
  const [busyItem, setBusyItem] = useState(null)
  const [actionError, setActionError] = useState(null)

  async function changeQuantity(item, nextQuantity) {
    if (!item.active) {
      return
    }
    const maximum = Math.max(item.availableStock, 1)
    const quantity = Math.min(Math.max(1, nextQuantity), maximum)
    if (quantity === item.quantity) {
      return
    }

    setBusyItem(item.id)
    setActionError(null)
    try {
      await updateItem(item.id, quantity)
    } catch (err) {
      setActionError(err.response?.data?.detail ?? 'Não foi possível atualizar a quantidade.')
    } finally {
      setBusyItem(null)
    }
  }

  async function handleRemove(item) {
    setBusyItem(item.id)
    setActionError(null)
    try {
      await removeItem(item.id)
    } catch (err) {
      setActionError(err.response?.data?.detail ?? 'Não foi possível remover o item.')
    } finally {
      setBusyItem(null)
    }
  }

  async function handleClear() {
    if (!window.confirm('Remover todos os itens do carrinho?')) {
      return
    }
    setActionError(null)
    try {
      await clearCart()
    } catch (err) {
      setActionError(err.response?.data?.detail ?? 'Não foi possível limpar o carrinho.')
    }
  }

  if (loading) {
    return (
      <div className="cart-page" aria-busy="true">
        <div className="cart-page__heading-skeleton" />
        <div className="cart-page__body-skeleton" />
      </div>
    )
  }

  if (error) {
    return (
      <div className="cart-page__feedback">
        <h1>Não foi possível abrir o carrinho</h1>
        <p>{error}</p>
        <button type="button" onClick={refresh}>
          Tentar novamente
        </button>
      </div>
    )
  }

  const itemCount = cart.totalItems ?? 0
  const hasUnavailableItem = cart.items.some((item) => !item.active || !item.available)

  return (
    <div className="cart-page">
      <header className="cart-page__header">
        <div>
          <h1>Meu carrinho</h1>
          <p>
            {itemCount === 0
              ? 'Nenhum item por aqui.'
              : `${itemCount} ${itemCount === 1 ? 'item' : 'itens'} no carrinho`}
          </p>
        </div>
        <Link to="/catalogo" className="cart-page__continue">
          Continuar comprando
        </Link>
      </header>

      {actionError && (
        <p className="cart-page__error" role="alert">
          {actionError}
        </p>
      )}

      {cart.items.length === 0 ? (
        <div className="cart-page__empty">
          <h2>Seu carrinho está vazio</h2>
          <p>Escolha produtos no catálogo para começar.</p>
          <Link to="/catalogo">Explorar catálogo</Link>
        </div>
      ) : (
        <div className="cart-page__layout">
          <section className="cart-page__items" aria-label="Itens do carrinho">
            {cart.items.map((item) => {
              const busy = busyItem === item.id || pending
              const atMaximum = item.quantity >= item.availableStock
              return (
                <article key={item.id} className="cart-line">
                  <Link to={`/produtos/${item.productSlug}`} className="cart-line__image">
                    {item.imageUrl ? (
                      <img src={item.imageUrl} alt="" />
                    ) : (
                      <span aria-hidden="true">{item.productName.charAt(0).toUpperCase()}</span>
                    )}
                  </Link>

                  <div className="cart-line__info">
                    <Link to={`/produtos/${item.productSlug}`} className="cart-line__name">
                      {item.productName}
                    </Link>
                    <span className="cart-line__unit">{currency.format(item.unitPrice)} cada</span>

                    {!item.active && (
                      <span className="cart-line__warning">Produto indisponível no momento.</span>
                    )}
                    {item.active && !item.available && (
                      <span className="cart-line__warning">
                        Restam apenas {item.availableStock} {item.availableStock === 1 ? 'unidade' : 'unidades'}.
                      </span>
                    )}

                    <div className="cart-line__actions">
                      <div className="cart-line__quantity">
                        <button
                          type="button"
                          aria-label="Diminuir quantidade"
                          disabled={busy || item.quantity <= 1}
                          onClick={() => changeQuantity(item, item.quantity - 1)}
                        >
                          −
                        </button>
                        <input
                          key={`${item.id}-${item.quantity}`}
                          type="number"
                          min="1"
                          max={Math.max(item.availableStock, 1)}
                          defaultValue={item.quantity}
                          disabled={busy || !item.active}
                          aria-label={`Quantidade de ${item.productName}`}
                          onKeyDown={(event) => {
                            if (event.key === 'Enter') {
                              event.currentTarget.blur()
                            }
                          }}
                          onBlur={(event) => {
                            const value = Number.parseInt(event.target.value, 10)
                            if (Number.isNaN(value)) {
                              event.target.value = String(item.quantity)
                              return
                            }
                            changeQuantity(item, value)
                          }}
                        />
                        <button
                          type="button"
                          aria-label="Aumentar quantidade"
                          disabled={busy || !item.active || atMaximum}
                          onClick={() => changeQuantity(item, item.quantity + 1)}
                        >
                          +
                        </button>
                      </div>

                      <button
                        type="button"
                        className="cart-line__remove"
                        disabled={busy}
                        onClick={() => handleRemove(item)}
                      >
                        Remover
                      </button>
                    </div>
                  </div>

                  <strong className="cart-line__total">{currency.format(item.lineTotal)}</strong>
                </article>
              )
            })}

            <button
              type="button"
              className="cart-page__clear"
              disabled={pending}
              onClick={handleClear}
            >
              Limpar carrinho
            </button>
          </section>

          <aside className="cart-summary">
            <h2>Resumo</h2>
            <div className="cart-summary__row">
              <span>Subtotal</span>
              <strong>{currency.format(cart.subtotal)}</strong>
            </div>
            <div className="cart-summary__row">
              <span>Frete</span>
              <strong>Frete grátis</strong>
            </div>
            <div className="cart-summary__row cart-summary__row--total">
              <span>Total</span>
              <strong>{currency.format(cart.total)}</strong>
            </div>
            <p className="cart-summary__note">
              Os preços e o estoque são conferidos novamente pelo servidor ao finalizar o pedido.
            </p>
            {hasUnavailableItem ? (
              <span className="cart-summary__cta cart-summary__cta--disabled" aria-disabled="true">
                Ajuste os itens para continuar
              </span>
            ) : (
              <Link to="/checkout" className="cart-summary__cta">
                Finalizar compra
              </Link>
            )}
          </aside>
        </div>
      )}
    </div>
  )
}
