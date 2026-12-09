import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { listCategories, searchProducts } from '../api/catalog.js'
import ProductCard from '../components/catalog/ProductCard.jsx'
import './Catalog.css'

const PAGE_SIZE = 12

function readFilters(queryString) {
  const params = new URLSearchParams(queryString)
  const page = Number.parseInt(params.get('pagina') ?? '0', 10)
  return {
    q: params.get('q') ?? '',
    category: params.get('categoria') ?? '',
    minPrice: params.get('min') ?? '',
    maxPrice: params.get('max') ?? '',
    sort: params.get('ordem') ?? 'newest',
    page: Number.isNaN(page) || page < 0 ? 0 : page,
  }
}

export default function Catalog() {
  const [searchParams, setSearchParams] = useSearchParams()
  const queryString = searchParams.toString()
  const filters = readFilters(queryString)

  const [categories, setCategories] = useState([])
  const [reloadKey, setReloadKey] = useState(0)
  const [result, setResult] = useState({ key: null, pageData: null, error: null })

  const requestKey = `${queryString}|${reloadKey}`
  const loading = result.key !== requestKey

  useEffect(() => {
    listCategories()
      .then(setCategories)
      .catch(() => setCategories([]))
  }, [])

  useEffect(() => {
    let active = true
    const current = readFilters(queryString)

    searchProducts({
      q: current.q || undefined,
      category: current.category || undefined,
      minPrice: current.minPrice || undefined,
      maxPrice: current.maxPrice || undefined,
      sort: current.sort,
      page: current.page,
      size: PAGE_SIZE,
    })
      .then((pageData) => {
        if (active) {
          setResult({ key: requestKey, pageData, error: null })
        }
      })
      .catch(() => {
        if (active) {
          setResult({ key: requestKey, pageData: null, error: 'Não foi possível carregar o catálogo.' })
        }
      })

    return () => {
      active = false
    }
  }, [queryString, requestKey])

  function updateFilters(changes, { resetPage = true } = {}) {
    const next = new URLSearchParams(searchParams)
    Object.entries(changes).forEach(([key, value]) => {
      if (value === '' || value === null || value === undefined) {
        next.delete(key)
      } else {
        next.set(key, value)
      }
    })
    if (resetPage) {
      next.delete('pagina')
    }
    setSearchParams(next)
  }

  function handleSearch(event) {
    event.preventDefault()
    const value = new FormData(event.currentTarget).get('q')
    updateFilters({ q: typeof value === 'string' ? value.trim() : '' })
  }

  function handlePrice(event) {
    event.preventDefault()
    const data = new FormData(event.currentTarget)
    updateFilters({
      min: String(data.get('min') ?? '').trim(),
      max: String(data.get('max') ?? '').trim(),
    })
  }

  function goToPage(page) {
    updateFilters({ pagina: page === 0 ? '' : String(page) }, { resetPage: false })
  }

  const pageData = result.pageData
  const hasFilters = Boolean(filters.q || filters.category || filters.minPrice || filters.maxPrice)
  const total = pageData?.totalElements ?? 0
  const priceKey = `${filters.minPrice}|${filters.maxPrice}`

  return (
    <div className="catalog">
      <header className="catalog__header">
        <div>
          <h1>Catálogo</h1>
          <p>
            {loading ? 'Carregando produtos…' : `${total} ${total === 1 ? 'produto' : 'produtos'}`}
          </p>
        </div>

        <form className="catalog__search" onSubmit={handleSearch} role="search">
          <label className="catalog__search-label" htmlFor="catalog-search">
            Buscar
          </label>
          <div className="catalog__search-row">
            <input
              key={filters.q}
              id="catalog-search"
              name="q"
              type="search"
              placeholder="Nome ou descrição"
              defaultValue={filters.q}
            />
            <button type="submit">Buscar</button>
          </div>
        </form>
      </header>

      <div className="catalog__layout">
        <aside className="catalog__sidebar">
          <section className="catalog__filter">
            <h2>Categorias</h2>
            <div className="catalog__categories">
              <button
                type="button"
                className={filters.category ? '' : 'is-active'}
                onClick={() => updateFilters({ categoria: '' })}
              >
                Todas
              </button>
              {categories.map((category) => (
                <button
                  key={category.id}
                  type="button"
                  className={filters.category === category.slug ? 'is-active' : ''}
                  onClick={() => updateFilters({ categoria: category.slug })}
                >
                  {category.name}
                </button>
              ))}
            </div>
          </section>

          <section className="catalog__filter">
            <h2>Faixa de preço</h2>
            <form className="catalog__price" onSubmit={handlePrice}>
              <label>
                Mínimo
                <input
                  key={`min-${priceKey}`}
                  name="min"
                  type="number"
                  min="0"
                  step="0.01"
                  inputMode="decimal"
                  defaultValue={filters.minPrice}
                />
              </label>
              <label>
                Máximo
                <input
                  key={`max-${priceKey}`}
                  name="max"
                  type="number"
                  min="0"
                  step="0.01"
                  inputMode="decimal"
                  defaultValue={filters.maxPrice}
                />
              </label>
              <button type="submit">Aplicar</button>
            </form>
          </section>

          {hasFilters && (
            <Link to="/catalogo" className="catalog__clear">
              Limpar filtros
            </Link>
          )}
        </aside>

        <section className="catalog__results">
          <div className="catalog__toolbar">
            <span>
              {filters.q ? (
                <>
                  Resultados para <strong>“{filters.q}”</strong>
                </>
              ) : (
                'Todos os produtos'
              )}
            </span>
            <label className="catalog__sort">
              Ordenar por
              <select
                value={filters.sort}
                onChange={(event) => updateFilters({ ordem: event.target.value })}
              >
                <option value="newest">Mais recentes</option>
                <option value="oldest">Mais antigos</option>
                <option value="price-asc">Menor preço</option>
                <option value="price-desc">Maior preço</option>
                <option value="name-asc">Nome (A–Z)</option>
                <option value="name-desc">Nome (Z–A)</option>
              </select>
            </label>
          </div>

          {loading ? (
            <div className="product-grid" aria-hidden="true">
              {[0, 1, 2, 3, 4, 5].map((index) => (
                <div key={index} className="catalog__skeleton" />
              ))}
            </div>
          ) : result.error ? (
            <div className="catalog__feedback">
              <p>{result.error}</p>
              <button type="button" onClick={() => setReloadKey((key) => key + 1)}>
                Tentar novamente
              </button>
            </div>
          ) : pageData && pageData.content.length > 0 ? (
            <>
              <div className="product-grid">
                {pageData.content.map((product) => (
                  <ProductCard key={product.id} product={product} />
                ))}
              </div>

              {pageData.totalPages > 1 && (
                <nav className="catalog__pagination" aria-label="Paginação">
                  <button
                    type="button"
                    disabled={pageData.first}
                    onClick={() => goToPage(pageData.page - 1)}
                  >
                    Anterior
                  </button>
                  <span>
                    Página {pageData.page + 1} de {pageData.totalPages}
                  </span>
                  <button
                    type="button"
                    disabled={pageData.last}
                    onClick={() => goToPage(pageData.page + 1)}
                  >
                    Próxima
                  </button>
                </nav>
              )}
            </>
          ) : (
            <div className="catalog__feedback">
              <p>Nenhum produto encontrado com os filtros atuais.</p>
              {hasFilters && <Link to="/catalogo">Limpar filtros</Link>}
            </div>
          )}
        </section>
      </div>
    </div>
  )
}
