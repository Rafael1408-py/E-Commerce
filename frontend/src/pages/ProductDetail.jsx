import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom'
import { getProduct } from '../api/catalog.js'
import { useAuth } from '../context/AuthContext.jsx'
import { useCart } from '../context/cart-context.js'
import './ProductDetail.css'

const currency = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' })

function stockLabel(availableStock) {
  if (availableStock <= 0) return 'Esgotado'
  if (availableStock <= 5) return `Últimas ${availableStock} unidades`
  return `${availableStock} unidades disponíveis`
}

export default function ProductDetail() {
  const { slug } = useParams()
  // A key faz o estado reiniciar quando o usuário navega de um produto para outro.
  return <ProductDetailView key={slug} slug={slug} />
}

function ProductDetailView({ slug }) {
  const { isAuthenticated } = useAuth()
  const { addItem } = useCart()
  const navigate = useNavigate()
  const location = useLocation()
  const [reloadKey, setReloadKey] = useState(0)
  const [selectedImage, setSelectedImage] = useState(0)
  const [quantity, setQuantity] = useState(1)
  const [adding, setAdding] = useState(false)
  const [addFeedback, setAddFeedback] = useState(null)
  const [result, setResult] = useState({ key: null, product: null, error: null, notFound: false })

  const requestKey = `${slug}#${reloadKey}`
  const loading = result.key !== requestKey

  useEffect(() => {
    let active = true

    getProduct(slug)
      .then((product) => {
        if (active) {
          setResult({ key: requestKey, product, error: null, notFound: false })
        }
      })
      .catch((err) => {
        if (!active) {
          return
        }
        if (err.response?.status === 404) {
          setResult({ key: requestKey, product: null, error: null, notFound: true })
        } else {
          setResult({
            key: requestKey,
            product: null,
            error: 'Não foi possível carregar o produto.',
            notFound: false,
          })
        }
      })

    return () => {
      active = false
    }
  }, [slug, requestKey])

  if (loading) {
    return (
      <div className="detail detail--loading" aria-busy="true">
        <div className="detail__gallery-skeleton" />
        <div className="detail__info-skeleton" />
      </div>
    )
  }

  if (result.notFound) {
    return (
      <div className="detail__feedback">
        <h1>Produto não encontrado</h1>
        <p>O produto pode ter sido removido ou o endereço está incorreto.</p>
        <Link to="/catalogo">Voltar ao catálogo</Link>
      </div>
    )
  }

  if (result.error) {
    return (
      <div className="detail__feedback">
        <h1>Algo deu errado</h1>
        <p>{result.error}</p>
        <button type="button" onClick={() => setReloadKey((key) => key + 1)}>
          Tentar novamente
        </button>
      </div>
    )
  }

  const product = result.product
  const images = product.images ?? []
  const currentImage = images[selectedImage] ?? images[0]
  const soldOut = product.availableStock <= 0

  async function handleAdd() {
    if (!isAuthenticated) {
      navigate('/login', { state: { from: `${location.pathname}${location.search}` } })
      return
    }

    setAdding(true)
    setAddFeedback(null)
    try {
      await addItem(product.id, quantity)
      setAddFeedback({ type: 'success', message: 'Produto adicionado ao carrinho.' })
    } catch (err) {
      setAddFeedback({
        type: 'error',
        message: err.response?.data?.detail ?? 'Não foi possível adicionar ao carrinho.',
      })
    } finally {
      setAdding(false)
    }
  }

  function handleQuantityChange(event) {
    const value = Number.parseInt(event.target.value, 10)
    if (Number.isNaN(value)) {
      return
    }
    setQuantity(Math.min(Math.max(value, 1), Math.max(product.availableStock, 1)))
  }

  return (
    <article className="detail">
      <nav className="detail__breadcrumb" aria-label="Navegação">
        <Link to="/">Início</Link>
        <span aria-hidden="true">/</span>
        <Link to="/catalogo">Catálogo</Link>
        <span aria-hidden="true">/</span>
        <Link to={`/catalogo?categoria=${product.category.slug}`}>{product.category.name}</Link>
        <span aria-hidden="true">/</span>
        <span aria-current="page">{product.name}</span>
      </nav>

      <div className="detail__grid">
        <section className="detail__gallery" aria-label="Imagens do produto">
          <div className="detail__main-image">
            {currentImage ? (
              <img src={currentImage.url} alt={currentImage.altText || product.name} />
            ) : (
              <span aria-hidden="true">{product.name.charAt(0).toUpperCase()}</span>
            )}
          </div>

          {images.length > 1 && (
            <div className="detail__thumbnails">
              {images.map((image, index) => (
                <button
                  key={image.id}
                  type="button"
                  className={index === selectedImage ? 'is-active' : ''}
                  onClick={() => setSelectedImage(index)}
                  aria-label={`Ver imagem ${index + 1}`}
                >
                  <img src={image.url} alt="" />
                </button>
              ))}
            </div>
          )}
        </section>

        <section className="detail__info">
          <Link to={`/catalogo?categoria=${product.category.slug}`} className="detail__category">
            {product.category.name}
          </Link>
          <h1>{product.name}</h1>
          <p className="detail__sku">SKU {product.sku}</p>

          <p className="detail__price">{currency.format(product.price)}</p>
          <p
            className={
              product.availableStock > 0 ? 'detail__stock' : 'detail__stock detail__stock--out'
            }
          >
            {stockLabel(product.availableStock)}
          </p>

          <div className="detail__purchase">
            <label className="detail__quantity">
              Quantidade
              <input
                type="number"
                min="1"
                max={Math.max(product.availableStock, 1)}
                value={quantity}
                disabled={soldOut}
                onChange={handleQuantityChange}
              />
            </label>
            <button
              type="button"
              className="detail__add"
              disabled={soldOut || adding}
              onClick={handleAdd}
            >
              {soldOut ? 'Esgotado' : adding ? 'Adicionando…' : 'Adicionar ao carrinho'}
            </button>
          </div>

          {addFeedback && (
            <p className={`detail__add-feedback detail__add-feedback--${addFeedback.type}`}>
              {addFeedback.message}
              {addFeedback.type === 'success' && <Link to="/carrinho">Ver carrinho</Link>}
            </p>
          )}

          <div className="detail__description">
            <h2>Descrição</h2>
            <p>{product.description || 'Sem descrição cadastrada.'}</p>
          </div>

          <dl className="detail__facts">
            <div>
              <dt>Categoria</dt>
              <dd>
                <Link to={`/catalogo?categoria=${product.category.slug}`}>
                  {product.category.name}
                </Link>
              </dd>
            </div>
            <div>
              <dt>SKU</dt>
              <dd>{product.sku}</dd>
            </div>
          </dl>
        </section>
      </div>
    </article>
  )
}
