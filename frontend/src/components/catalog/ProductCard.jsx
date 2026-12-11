import { useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '../../context/AuthContext.jsx'
import { useCart } from '../../context/cart-context.js'
import './ProductCard.css'

const currency = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' })

export default function ProductCard({ product }) {
  const { isAuthenticated } = useAuth()
  const { addItem } = useCart()
  const navigate = useNavigate()
  const location = useLocation()
  const [adding, setAdding] = useState(false)
  const [feedback, setFeedback] = useState(null)
  const soldOut = product.availableStock <= 0

  async function handleAdd() {
    if (!isAuthenticated) {
      navigate('/login', { state: { from: `${location.pathname}${location.search}` } })
      return
    }

    setAdding(true)
    setFeedback(null)
    try {
      await addItem(product.id, 1)
      setFeedback({ type: 'success', text: 'Adicionado ao carrinho' })
    } catch (err) {
      setFeedback({
        type: 'error',
        text: err.response?.data?.detail ?? 'Não foi possível adicionar',
      })
    } finally {
      setAdding(false)
    }
  }

  return (
    <article className="product-card">
      <Link to={`/produtos/${product.slug}`} className="product-card__media" tabIndex={-1}>
        {product.imageUrl ? (
          <img src={product.imageUrl} alt={product.name} loading="lazy" />
        ) : (
          <span className="product-card__placeholder" aria-hidden="true">
            {product.name.charAt(0).toUpperCase()}
          </span>
        )}
        {product.featured && <span className="product-card__badge">Destaque</span>}
      </Link>

      <div className="product-card__body">
        <Link to={`/catalogo?categoria=${product.categorySlug}`} className="product-card__category">
          {product.categoryName}
        </Link>
        <h3 className="product-card__name">
          <Link to={`/produtos/${product.slug}`}>{product.name}</Link>
        </h3>
        <div className="product-card__footer">
          <strong className="product-card__price">{currency.format(product.price)}</strong>
          <span className={soldOut ? 'product-card__stock product-card__stock--out' : 'product-card__stock'}>
            {soldOut ? 'Esgotado' : `${product.availableStock} em estoque`}
          </span>
        </div>

        <button
          type="button"
          className="product-card__add"
          disabled={soldOut || adding}
          onClick={handleAdd}
        >
          {soldOut ? 'Esgotado' : adding ? 'Adicionando…' : 'Adicionar ao carrinho'}
        </button>
        {feedback && (
          <p className={`product-card__feedback product-card__feedback--${feedback.type}`}>
            {feedback.text}
          </p>
        )}
      </div>
    </article>
  )
}
