import { Link } from 'react-router-dom'
import './ProductCard.css'

const currency = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' })

export default function ProductCard({ product }) {
  const soldOut = product.availableStock <= 0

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
      </div>
    </article>
  )
}
