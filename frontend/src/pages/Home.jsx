import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { listCategories, listFeaturedProducts } from '../api/catalog.js'
import ProductCard from '../components/catalog/ProductCard.jsx'
import './Home.css'

export default function Home() {
  const [reloadKey, setReloadKey] = useState(0)
  const [result, setResult] = useState({ key: null, featured: [], categories: [], error: null })

  // A chave da requisição também define o estado de carregamento: enquanto o resultado
  // guardado não corresponde à requisição atual, a tela mostra o esqueleto.
  const requestKey = `home#${reloadKey}`
  const loading = result.key !== requestKey

  useEffect(() => {
    let active = true

    Promise.all([listFeaturedProducts(), listCategories()])
      .then(([featured, categories]) => {
        if (active) {
          setResult({ key: requestKey, featured, categories, error: null })
        }
      })
      .catch(() => {
        if (active) {
          setResult({
            key: requestKey,
            featured: [],
            categories: [],
            error: 'Não foi possível carregar a vitrine.',
          })
        }
      })

    return () => {
      active = false
    }
  }, [requestKey])

  const { featured, categories, error } = result

  return (
    <div className="home">
      <section className="home-hero">
        <div className="home-hero__content">
          <span className="home-hero__eyebrow">Catálogo</span>
          <h1>Produtos escolhidos para o seu dia a dia.</h1>
          <p>
            Navegue por categorias, busque por nome ou descrição e acompanhe o estoque em tempo
            real.
          </p>
          <Link to="/catalogo" className="home-hero__cta">
            Ver catálogo
          </Link>
        </div>

        <ul className="home-hero__features">
          <li>
            <strong>Busca por trecho</strong>
            <span>Encontre produtos digitando parte do nome ou da descrição.</span>
          </li>
          <li>
            <strong>Filtros combinados</strong>
            <span>Categoria, faixa de preço e ordenação.</span>
          </li>
          <li>
            <strong>Estoque sempre atualizado</strong>
            <span>O que aparece disponível está pronto para venda.</span>
          </li>
        </ul>
      </section>

      {categories.length > 0 && (
        <section className="home-section">
          <div className="home-section__header">
            <h2>Navegue por categoria</h2>
          </div>
          <div className="home-categories">
            {categories.map((category) => (
              <Link
                key={category.id}
                to={`/catalogo?categoria=${category.slug}`}
                className="home-categories__item"
              >
                <strong>{category.name}</strong>
                {category.description && <span>{category.description}</span>}
              </Link>
            ))}
          </div>
        </section>
      )}

      <section className="home-section">
        <div className="home-section__header">
          <h2>Destaques</h2>
          <Link to="/catalogo?ordem=newest">Ver todos</Link>
        </div>

        {loading ? (
          <div className="product-grid" aria-hidden="true">
            {[0, 1, 2, 3].map((index) => (
              <div key={index} className="home-skeleton" />
            ))}
          </div>
        ) : error ? (
          <div className="home-feedback">
            <p>{error}</p>
            <button type="button" onClick={() => setReloadKey((key) => key + 1)}>
              Tentar novamente
            </button>
          </div>
        ) : featured.length === 0 ? (
          <div className="home-feedback">
            <p>Ainda não há produtos em destaque.</p>
            <Link to="/catalogo">Explorar catálogo</Link>
          </div>
        ) : (
          <div className="product-grid">
            {featured.map((product) => (
              <ProductCard key={product.id} product={product} />
            ))}
          </div>
        )}
      </section>
    </div>
  )
}
