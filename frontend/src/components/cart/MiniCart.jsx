import { useEffect, useRef, useState } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { useAuth } from '../../context/AuthContext.jsx'
import { useCart } from '../../context/cart-context.js'
import './MiniCart.css'

const currency = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' })

export default function MiniCart() {
  const { isAuthenticated } = useAuth()
  const { cart, loading, error, refresh } = useCart()
  const location = useLocation()
  const [open, setOpen] = useState(false)
  const containerRef = useRef(null)

  useEffect(() => {
    if (!open) {
      return undefined
    }

    function handlePointerDown(event) {
      if (containerRef.current && !containerRef.current.contains(event.target)) {
        setOpen(false)
      }
    }

    function handleKeyDown(event) {
      if (event.key === 'Escape') {
        setOpen(false)
      }
    }

    document.addEventListener('mousedown', handlePointerDown)
    document.addEventListener('keydown', handleKeyDown)
    return () => {
      document.removeEventListener('mousedown', handlePointerDown)
      document.removeEventListener('keydown', handleKeyDown)
    }
  }, [open])

  const count = cart.totalItems ?? 0
  const loginState = { from: `${location.pathname}${location.search}` }

  return (
    <div className="mini-cart" ref={containerRef}>
      <button
        type="button"
        className="mini-cart__trigger"
        aria-expanded={open}
        aria-haspopup="dialog"
        aria-label={`Carrinho com ${count} ${count === 1 ? 'item' : 'itens'}`}
        onClick={() => setOpen((current) => !current)}
      >
        <span className="mini-cart__trigger-label">Carrinho</span>
        <span className="mini-cart__count">{count}</span>
      </button>

      {open && (
        <div className="mini-cart__panel" role="dialog" aria-label="Mini-carrinho">
          {!isAuthenticated ? (
            <div className="mini-cart__empty">
              <strong>Seu carrinho</strong>
              <p>Entre na sua conta para adicionar produtos e continuar de onde parou.</p>
              <Link to="/login" state={loginState} onClick={() => setOpen(false)}>
                Entrar
              </Link>
            </div>
          ) : loading ? (
            <div className="mini-cart__empty">
              <p>Carregando carrinho…</p>
            </div>
          ) : error ? (
            <div className="mini-cart__empty">
              <p>{error}</p>
              <button type="button" onClick={refresh}>
                Tentar novamente
              </button>
            </div>
          ) : cart.items.length === 0 ? (
            <div className="mini-cart__empty">
              <strong>Seu carrinho está vazio</strong>
              <p>Explore o catálogo e escolha seus produtos.</p>
              <Link to="/catalogo" onClick={() => setOpen(false)}>
                Ver catálogo
              </Link>
            </div>
          ) : (
            <>
              <ul className="mini-cart__items">
                {cart.items.map((item) => (
                  <li key={item.id} className="mini-cart__item">
                    <Link
                      to={`/produtos/${item.productSlug}`}
                      className="mini-cart__image"
                      onClick={() => setOpen(false)}
                    >
                      {item.imageUrl ? (
                        <img src={item.imageUrl} alt="" />
                      ) : (
                        <span aria-hidden="true">{item.productName.charAt(0).toUpperCase()}</span>
                      )}
                    </Link>

                    <div className="mini-cart__details">
                      <Link
                        to={`/produtos/${item.productSlug}`}
                        className="mini-cart__name"
                        onClick={() => setOpen(false)}
                      >
                        {item.productName}
                      </Link>
                      <span className="mini-cart__quantity">
                        {item.quantity} × {currency.format(item.unitPrice)}
                      </span>
                      {!item.available && (
                        <span className="mini-cart__warning">
                          {item.active ? `Restam ${item.availableStock}` : 'Indisponível'}
                        </span>
                      )}
                    </div>

                    <strong className="mini-cart__line-total">{currency.format(item.lineTotal)}</strong>
                  </li>
                ))}
              </ul>

              <div className="mini-cart__footer">
                <div className="mini-cart__subtotal">
                  <span>Subtotal</span>
                  <strong>{currency.format(cart.subtotal)}</strong>
                </div>
                <Link to="/carrinho" className="mini-cart__cta" onClick={() => setOpen(false)}>
                  Ver carrinho
                </Link>
              </div>
            </>
          )}
        </div>
      )}
    </div>
  )
}
